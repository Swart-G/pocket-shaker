import java.io.DataOutputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "dev.rodip.pocketshaker"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.rodip.pocketshaker"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
    }

    buildFeatures { compose = true }
    testOptions.unitTests.isIncludeAndroidResources = true
    val privateDir = rootProject.file(".signing")
    val key = privateDir.resolve("pocket-shaker.p12")
    if (key.isFile) {
        signingConfigs.create("localRelease") {
            storeFile = key
            storePassword = privateDir.resolve("password").readText().trim()
            keyAlias = "pocket-shaker"
            keyPassword = storePassword
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("localRelease")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

tasks.withType<Test>().configureEach {
    inputs.property("liveInshaker", providers.environmentVariable("SHAKER_LIVE").orElse("false"))
}

/**
 * Compile the readable index once on the host. Android streams the typed
 * fields directly instead of materialising a large org.json object graph.
 * Keep the field order in sync with readCatalog in Storage.kt.
 */
abstract class CompileCatalog : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: RegularFileProperty
    @get:OutputDirectory abstract val destination: DirectoryProperty

    @TaskAction fun generate() {
        val json = groovy.json.JsonSlurper().parse(source.get().asFile, "UTF-8") as Map<*, *>
        val output = destination.file("catalog.bin").get().asFile
        output.parentFile.mkdirs()
        DataOutputStream(output.outputStream().buffered()).use { out ->
            fun number(value: Any?) = out.writeInt((value as Number).toInt())
            fun string(value: Any?) = out.writeUTF(value as String)
            fun list(value: Any?): List<*> = (value as List<*>).also { number(it.size) }
            fun strings(value: Any?) = list(value).forEach { string(it) }

            out.writeUTF("PS02")
            val groups = json["groups"] as Map<*, *>
            number(groups.size)
            for ((title, options) in groups) {
                string(title)
                strings(options)
            }
            for (record in list(json["products"])) {
                val p = record as Map<*, *>
                number(p["id"])
                string(p["name"])
                out.writeBoolean(p["alcohol"] as Boolean)
                string(p["icon"])
                string(p["brand"])
                number(p["uses"])
                strings(p["tags"])
            }
            val recipes = json["recipes"] as List<*>
            val doses = recipes.flatMap { (it as Map<*, *>)["parts"] as List<*> }
                .map { (it as List<*>)[1] as String }.distinct().withIndex().associate { it.value to it.index }
            strings(doses.keys.toList())
            for (record in list(recipes)) {
                val r = record as Map<*, *>
                number(r["id"])
                string(r["name"])
                for (entry in list(r["parts"])) {
                    val part = entry as List<*>
                    number(part[0])
                    number(doses.getValue(part[1] as String))
                    string(part[2])
                }
                strings(r["tags"])
                string(r["en"])
                string(r["slug"])
                string(r["photo"])
                strings(r["tools"])
                out.writeDouble((r["rating"] as Number).toDouble())
                number(r["votes"])
                number(r["likes"])
                string(r["published"])
                val author = r["author"] as? Map<*, *>
                out.writeBoolean(author != null)
                if (author != null) {
                    string(author["name"])
                    string(author["city"])
                    string(author["slug"])
                }
            }
        }
    }
}

val compileCatalog = tasks.register<CompileCatalog>("compileCatalog") {
    source.set(rootProject.layout.projectDirectory.file("shared/catalog.json"))
    destination.set(layout.buildDirectory.dir("generated/recipe-index"))
}

androidComponents.onVariants { variant ->
    variant.sources.assets?.addGeneratedSourceDirectory(compileCatalog, CompileCatalog::destination)
}

dependencies {
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.compose.material3:material3:1.3.2")
    implementation("androidx.compose.ui:ui:1.7.8")
    implementation("androidx.compose.foundation:foundation:1.7.8")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.18.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.compose.ui:ui-test-junit4:1.7.8")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.7.8")
}
