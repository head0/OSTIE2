import Foundation
import MapLibre

/// The app makes no network request (iP1): every HTTP request, MapLibre's included, fails here and is logged.
/// The style names only files, so the log line below should never appear.
final class NoNetwork: URLProtocol {
    static func install() {
        URLProtocol.registerClass(NoNetwork.self)
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [NoNetwork.self]
        MLNNetworkConfiguration.sharedManager.sessionConfiguration = configuration
    }

    override class func canInit(with request: URLRequest) -> Bool {
        NSLog("OSTIE blocked a network request: %@", request.url?.absoluteString ?? "?")
        return true
    }

    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }

    override func startLoading() {
        client?.urlProtocol(self, didFailWithError: URLError(.notConnectedToInternet))
    }

    override func stopLoading() {}
}
