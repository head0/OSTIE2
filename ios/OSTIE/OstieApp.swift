import SwiftUI

@main
struct OstieApp: App {
    init() {
        NoNetwork.install()
    }

    var body: some Scene {
        WindowGroup {
            MapScreen().ignoresSafeArea().onAppear {
                // Landscape first: the app opens turned, the phone can still bring it upright.
                let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene
                scene?.requestGeometryUpdate(.iOS(interfaceOrientations: .landscapeRight))
            }
        }
    }
}
