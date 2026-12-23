import Foundation

/// The launch arguments that drive the simulator (`-tool follow`, `-pasteText …`, `-reset YES`…): demo and test helpers that
/// change the session, the clipboard or the screen by themselves. In a build for a real phone they read as absent.
enum Launch {
    static func string(_ key: String) -> String? {
        #if targetEnvironment(simulator)
        UserDefaults.standard.string(forKey: key)
        #else
        nil
        #endif
    }

    static func bool(_ key: String) -> Bool { string(key).map { ["1", "YES", "true"].contains($0) } ?? false }

    static func integer(_ key: String) -> Int { string(key).flatMap(Int.init) ?? 0 }
}
