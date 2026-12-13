import OstieCore
import SwiftUI

@main
struct OstieApp: App {
    @UIApplicationDelegateAdaptor private var delegate: AppDelegate
    /// The theme chosen in Settings (see `Maps.theme`).
    @AppStorage("theme") private var theme = "DAY"

    init() {
        NoNetwork.install()
        // Numbers take the decimal mark of the language of the words (U3): English only until the iPhone is translated.
        let words = Locale(identifier: Bundle.main.preferredLocalizations.first ?? "en")
        Numbers.shared.decimalMark = words.decimalSeparator?.utf16.first ?? 46
        // Before any style reads the folder: files of maps replaced or deleted go, maps put in with Finder come in.
        MapFolder.removeRetired()
        MapFolder.takeLooseMaps()
        Downloads.shared.settle()
    }

    var body: some Scene {
        WindowGroup {
            // The clock and battery cannot be red: hidden in red night, so that every light is red (D-74).
            MapScreen().statusBarHidden(theme == "RED_NIGHT").onAppear {
                // *Screen* in Settings (D-89): on while OSTIE is in front until changed.
                PanelView.applyScreen()
                // Landscape first: the app opens turned, the phone can still bring it upright.
                // The launch argument `-portrait YES` opens it upright (screenshots on the simulator).
                guard !UserDefaults.standard.bool(forKey: "portrait") else { return }
                let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene
                scene?.requestGeometryUpdate(.iOS(interfaceOrientations: .landscapeRight))
            }
        }
    }
}

/// iOS wakes OSTIE when background downloads end (`Downloads`): the files are put away before it sleeps again.
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_: UIApplication, handleEventsForBackgroundURLSession _: String, completionHandler: @escaping () -> Void) {
        Downloads.shared.backgroundDone = completionHandler
        Downloads.shared.settle()
    }
}
