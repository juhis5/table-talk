import Foundation
import Shared

/// Keeps the crash report answer in `defaults`; an unknown saved value counts as not asked.
final class UserDefaultsConsentStore: NSObject, ConsentStore {
    private static let key = "crash_report_consent"
    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    var consent: CrashReportConsent {
        get {
            let saved = defaults.string(forKey: Self.key)
            if saved == CrashReportConsent.allowed.name { return .allowed }
            if saved == CrashReportConsent.declined.name { return .declined }
            return .notAsked
        }
        set { defaults.set(newValue.name, forKey: Self.key) }
    }
}
