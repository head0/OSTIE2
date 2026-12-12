import SwiftUI

@main
struct OstieApp: App {
    /// The theme of the Settings app (see `Maps.theme`).
    @AppStorage("theme") private var theme = "DAY"

    init() {
        NoNetwork.install()
    }

    var body: some Scene {
        WindowGroup {
            // The clock and battery cannot be red: hidden in red night, so that every light is red (D-74).
            MapScreen().statusBarHidden(theme == "RED_NIGHT").onAppear {
                // The screen stays on while OSTIE is in front: a map glanced at should not go dark.
                UIApplication.shared.isIdleTimerDisabled = true
                // Landscape first: the app opens turned, the phone can still bring it upright.
                // The launch argument `-portrait YES` opens it upright (screenshots on the simulator).
                guard !UserDefaults.standard.bool(forKey: "portrait") else { return }
                let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene
                scene?.requestGeometryUpdate(.iOS(interfaceOrientations: .landscapeRight))
            }
        }
    }
}
