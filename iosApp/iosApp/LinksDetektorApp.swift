import SwiftUI

@main
struct LinksDetektorApp: App {
    var body: some Scene {
        WindowGroup {
            // Compose owns the insets, so SwiftUI must not add its own.
            ComposeView()
                .ignoresSafeArea(.all)
                .ignoresSafeArea(.keyboard)
        }
    }
}
