import SwiftUI
import UIKit
import LinksDetektorClient

// Bridges the Kotlin-side UIViewController (Compose UI) into SwiftUI. Swift sees the Kotlin
// function `mainViewController()` as `MainViewControllerKt.mainViewController()`.
struct ComposeView: UIViewControllerRepresentable {
    func makeUIViewController(context: Context) -> UIViewController {
        MainViewControllerKt.mainViewController()
    }

    func updateUIViewController(_ uiViewController: UIViewController, context: Context) {}
}
