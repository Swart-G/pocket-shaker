import java.io.DataOutputStream

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
}

kotlin {
    androidTarget {
        compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { target ->
        target.binaries.framework {
            baseName = "PocketShared"
            isStatic = true
            binaryOption("bundleId", "dev.rodip.pocketshaker.shared")
        }
    }

    sourceSets {
        all { languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi") }
        commonMain {
            dependencies {
                implementation(compose.runtime)
                implementation(compose.foundation)
                implementation(compose.ui)
                implementation("org.jetbrains.compose.material3:material3:1.9.0")
                implementation("org.jetbrains.compose.ui:ui-backhandler:1.9.3")
                implementation(compose.components.resources)
                implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
                implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
                implementation("com.squareup.okio:okio:3.16.0")
                implementation("com.fleeksoft.ksoup:ksoup:0.2.4")
                implementation("io.coil-kt.coil3:coil-compose:3.3.0")
            }
        }
        iosMain.dependencies {
            implementation("io.coil-kt.coil3:coil-network-ktor3:3.3.0")
            implementation("io.ktor:ktor-client-darwin:3.3.3")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
        }
    }
}

android {
    namespace = "dev.rodip.pocketshaker.shared"
    compileSdk = 36
    defaultConfig.minSdk = 24
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

/**
 * Compile the readable index once on the host. Both platforms read the typed
 * fields directly instead of materialising a large org.json object graph.
 * Keep the field order in sync with readCatalog in CatalogIndex.kt.
 */
abstract class CompileCatalog : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val source: RegularFileProperty
    @get:OutputDirectory abstract val destination: DirectoryProperty

    @TaskAction fun generate() {
        val json = groovy.json.JsonSlurper().parse(source.get().asFile, "UTF-8") as Map<*, *>
        val output = destination.file("files/catalog.bin").get().asFile
        output.parentFile.mkdirs()
        DataOutputStream(output.outputStream().buffered()).use { out ->
            fun number(value: Any?) = out.writeInt((value as Number).toInt())
            fun string(value: Any?) {
                // Use standard UTF-8, including for non-BMP characters, on both hosts.
                val bytes = (value as String).toByteArray(Charsets.UTF_8)
                require(bytes.size <= 65535)
                out.writeShort(bytes.size)
                out.write(bytes)
            }
            fun list(value: Any?): List<*> = (value as List<*>).also { number(it.size) }
            fun strings(value: Any?) = list(value).forEach { string(it) }

            string("PS02")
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
            doses.keys.forEach { require(it.matches(Regex("""[0-9]{1,6}(\.[0-9]{1,3})?"""))) { "Unsupported dose: $it" } }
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
    source.set(layout.projectDirectory.file("catalog.json"))
    destination.set(layout.buildDirectory.dir("generated/recipe-index"))
}

// Compose uses one resource root per source set. Keep generated data out of src/.
val prepareResources = tasks.register<Sync>("prepareResources") {
    from("src/commonMain/composeResources")
    from(compileCatalog)
    into(layout.buildDirectory.dir("generated/commonResources"))
}

compose.resources {
    packageOfResClass = "dev.rodip.pocketshaker.resources"
    customDirectory("commonMain", layout.dir(prepareResources.map { it.destinationDir }))
}
