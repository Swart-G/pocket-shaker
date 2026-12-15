import PocketShared
import SwiftUI
import UIKit

@main
struct PocketShakerApp: App {
    var body: some Scene {
        WindowGroup {
            ShakerView()
                // Compose handles system bars, the home indicator and keyboard insets.
                .ignoresSafeArea()
        }
    }
}

private struct ShakerView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.MainViewController()
    }

    func updateUIViewController(_ controller: UIViewController, context: Context) {}
}
