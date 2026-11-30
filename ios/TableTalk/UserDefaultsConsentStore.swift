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
            let answers: [CrashReportConsent] = [.allowed, .declined]
            return answers.first(where: { $0.name == saved }) ?? .notAsked
        }
        set { defaults.set(newValue.name, forKey: Self.key) }
    }
}
