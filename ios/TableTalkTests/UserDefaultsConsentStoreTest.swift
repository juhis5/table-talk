import Foundation
import Shared
import Testing

@testable import TableTalk

struct UserDefaultsConsentStoreTest {
    private func freshDefaults() -> UserDefaults {
        let suite = "UserDefaultsConsentStoreTest-\(UUID().uuidString)"
        let defaults = UserDefaults(suiteName: suite) ?? .standard
        defaults.removePersistentDomain(forName: suite)
        return defaults
    }

    @Test
    func nothingSavedMeansNotAsked() {
        #expect(UserDefaultsConsentStore(defaults: freshDefaults()).consent == .notasked)
    }

    @Test
    func aSavedAnswerIsReadBack() {
        let defaults = freshDefaults()
        UserDefaultsConsentStore(defaults: defaults).consent = .declined

        #expect(UserDefaultsConsentStore(defaults: defaults).consent == .declined)
    }

    @Test
    func anUnknownSavedValueMeansNotAsked() {
        let defaults = freshDefaults()
        defaults.set("Maybe", forKey: "crash_report_consent")

        #expect(UserDefaultsConsentStore(defaults: defaults).consent == .notasked)
    }

    @Test
    func theAppShipsAPrivacyManifestForItsDefaults() {
        // The tests run inside the app, so the main bundle is the app.
        #expect(Bundle.main.url(forResource: "PrivacyInfo", withExtension: "xcprivacy") != nil)
    }
}
