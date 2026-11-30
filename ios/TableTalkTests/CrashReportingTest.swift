import Foundation
import Sentry
import Testing

@testable import TableTalk

struct CrashReportingTest {
    private func identifyingEvent() -> Event {
        let event = Event()
        event.user = User(userId: "installation-id")
        event.serverName = "ben-laptop"
        event.message = SentryMessage(formatted: "Ben opened /Users/ben/secret.txt")
        event.exceptions = [Sentry.Exception(value: "Ben's note", type: "NSInternalInconsistencyException")]
        event.context = ["device": ["name": "Ben's iPhone", "id": "installation-id", "model": "iPhone14,2"]]
        return event
    }

    @Test
    func scrubbingRemovesTheUserServerNameAndDeviceIdentity() {
        let event = scrubbed(identifyingEvent())

        #expect(event.user == nil)
        #expect(event.serverName == nil)
        #expect(event.context?["device"]?["name"] == nil)
        #expect(event.context?["device"]?["id"] == nil)
        #expect(event.context?["device"]?["model"] as? String == "iPhone14,2")
    }

    @Test
    func scrubbingRemovesThePerDeviceAppHash() {
        let event = Event()
        event.context = ["app": ["device_app_hash": "per-device", "app_version": "1.0"]]

        let app = scrubbed(event).context?["app"]

        #expect(app?["device_app_hash"] == nil)
        #expect(app?["app_version"] as? String == "1.0")
    }

    @Test
    func scrubbingDropsFreeTextButKeepsTheExceptionType() {
        let event = scrubbed(identifyingEvent())

        #expect(event.message == nil)
        #expect(event.exceptions?.first?.value == nil)
        #expect(event.exceptions?.first?.type == "NSInternalInconsistencyException")
    }

    @Test
    func eventWithoutATimeIsDropped() {
        let event = Event()
        event.timestamp = nil

        #expect(sent(event, after: Date(timeIntervalSince1970: 200)) == nil)
    }

    @Test
    func missingConsentTimeBecomesNowAndIsKept() throws {
        let root = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        let consentTime = root.appending(path: "consent-time")
        let clock = SteppingClock()
        let reporter = SentryCrashReporter(
            dsn: "",
            reportsDirectory: root,
            consentTimeFile: consentTime,
            clock: clock.next
        )

        let first = reporter.consentTime()

        #expect(reporter.consentTime() == first)
        try? FileManager.default.removeItem(at: root)
    }

    @Test
    func unreadableConsentTimeBecomesNow() throws {
        let root = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
        try FileManager.default.createDirectory(at: root, withIntermediateDirectories: true)
        let consentTime = root.appending(path: "consent-time")
        try Data("garbage".utf8).write(to: consentTime)
        let now = Date(timeIntervalSince1970: 500)
        let reporter = SentryCrashReporter(
            dsn: "",
            reportsDirectory: root,
            consentTimeFile: consentTime,
            clock: { now }
        )

        #expect(reporter.consentTime() == now)
        try? FileManager.default.removeItem(at: root)
    }

    @Test
    func eventFromBeforeConsentIsDropped() {
        let event = Event()
        event.timestamp = Date(timeIntervalSince1970: 100)

        #expect(sent(event, after: Date(timeIntervalSince1970: 200)) == nil)
    }

    @Test
    func eventFromAfterConsentIsKept() {
        let event = Event()
        event.timestamp = Date(timeIntervalSince1970: 300)

        #expect(sent(event, after: Date(timeIntervalSince1970: 200)) === event)
    }

    @Test
    func stopDeletesTheReportsFolderAndTheConsentTime() throws {
        let root = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
        let reports = root.appending(path: "sentry")
        let consentTime = root.appending(path: "consent-time")
        try FileManager.default.createDirectory(at: reports, withIntermediateDirectories: true)
        try Data("queued".utf8).write(to: reports.appending(path: "INSTALLATION"))
        try Data("1".utf8).write(to: consentTime)
        let reporter = SentryCrashReporter(
            dsn: "",
            reportsDirectory: reports,
            consentTimeFile: consentTime,
            clock: Date.init
        )

        reporter.stop()

        #expect(!FileManager.default.fileExists(atPath: reports.path))
        #expect(!FileManager.default.fileExists(atPath: consentTime.path))
        try? FileManager.default.removeItem(at: root)
    }

    @Test
    func startWithoutADSNDoesNothing() {
        let root = FileManager.default.temporaryDirectory.appending(path: UUID().uuidString)
        let consentTime = root.appending(path: "consent-time")
        let reporter = SentryCrashReporter(
            dsn: "",
            reportsDirectory: root,
            consentTimeFile: consentTime,
            clock: Date.init
        )

        reporter.start()

        #expect(!FileManager.default.fileExists(atPath: consentTime.path))
    }
}

/// A clock that moves one second forward on every read, so a value read back can't be mistaken
/// for a fresh one.
private final class SteppingClock {
    private var seconds: TimeInterval = 0

    func next() -> Date {
        seconds += 1
        return Date(timeIntervalSince1970: seconds)
    }
}
