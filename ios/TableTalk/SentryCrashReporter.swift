import Foundation
import Sentry
import Shared

/// Sends crash reports to Sentry once started, with nothing but the crash itself.
///
/// `reportsDirectory` is a folder only this reporter uses: Sentry queues unsent reports there and
/// keeps its installation id file there, so `stop()` deletes exactly those. A blank `dsn` turns
/// the reporter into a no-op.
///
/// The time of the first `start()` is kept in `consentTimeFile` until `stop()`, and events from
/// before it are dropped. The installation id is scrubbed from every event, so it is never sent;
/// the SDK caches it in memory, so an opt-in in the same process reuses it.
final class SentryCrashReporter: NSObject, CrashReporter {
    private let dsn: String
    private let reportsDirectory: URL
    private let consentTimeFile: URL
    private let bundle: Bundle
    private let clock: () -> Date
    private var startedOptions: Options?

    init(
        dsn: String,
        reportsDirectory: URL,
        consentTimeFile: URL,
        bundle: Bundle = .main,
        clock: @escaping () -> Date
    ) {
        self.dsn = dsn
        self.reportsDirectory = reportsDirectory
        self.consentTimeFile = consentTimeFile
        self.bundle = bundle
        self.clock = clock
    }

    func start() {
        guard !dsn.isEmpty else { return }
        let consentStart = consentTime()
        let options = Options()
        options.dsn = dsn
        options.cacheDirectoryPath = reportsDirectory.path
        options.releaseName = release
        options.dist = buildNumber
        options.limitData()
        options.beforeSend = { event in
            sent(event, after: consentStart).map(scrubbed)
        }
        startedOptions = options
        SentrySDK.start(options: options)
    }

    func stop() {
        // Nothing queued in memory may be sent after opting out, and the caller must not wait.
        startedOptions?.shutdownTimeInterval = 0
        startedOptions = nil
        SentrySDK.close()
        try? FileManager.default.removeItem(at: reportsDirectory)
        try? FileManager.default.removeItem(at: consentTimeFile)
    }

    private var buildNumber: String {
        bundle.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? ""
    }

    private var release: String {
        let version = bundle.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
        return "app.tabletalk@\(version)+\(buildNumber)"
    }

    /// The saved time of consent; when it is missing or unreadable, now, which is saved instead.
    func consentTime() -> Date {
        savedConsentTime() ?? saveConsentTime()
    }

    private func savedConsentTime() -> Date? {
        guard let text = try? String(contentsOf: consentTimeFile, encoding: .utf8),
            let seconds = TimeInterval(text)
        else { return nil }
        return Date(timeIntervalSince1970: seconds)
    }

    private func saveConsentTime() -> Date {
        let now = clock()
        try? String(now.timeIntervalSince1970).write(to: consentTimeFile, atomically: true, encoding: .utf8)
        return now
    }
}

extension Options {
    /// Crashes and app hangs (as ANRs on Android) only: no sessions, breadcrumbs, tracing, profiling,
    /// replay, failed-request events, swizzling or watchdog tracking.
    fileprivate func limitData() {
        enableCrashHandler = true
        sendDefaultPii = false
        enableAutoSessionTracking = false
        enableAutoBreadcrumbTracking = false
        enableNetworkBreadcrumbs = false
        maxBreadcrumbs = 0
        enableUserInteractionTracing = false
        enableNetworkTracking = false
        enableFileIOTracing = false
        enableAutoPerformanceTracing = false
        enableAppHangTracking = true
        enableCaptureFailedRequests = false
        enableSwizzling = false
        enableWatchdogTerminationTracking = false
        attachScreenshot = false
        attachViewHierarchy = false
        tracesSampleRate = nil
        sessionReplay.sessionSampleRate = 0
        sessionReplay.onErrorSampleRate = 0
    }
}
