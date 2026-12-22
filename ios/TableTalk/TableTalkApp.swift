import Shared
import SwiftUI

@main
struct TableTalkApp: App {
    @State private var table = TableStateObserver(viewModel: TableViewModel(deviceName: IOSDeviceName()))
    @State private var crashReports = CrashReportsStateObserver(viewModel: Self.crashReportsViewModel())
    @State private var isSettingsOpen = false

    var body: some Scene {
        WindowGroup {
            TableScreen(
                state: table.state,
                settingsLabel: crashReports.state.settingsButtonLabel,
                onJoin: table.viewModel.join,
                onLeave: table.viewModel.leave,
                onOpenSettings: { isSettingsOpen = true }
            )
            .firstLaunchQuestion(
                crashReports.state,
                onAllow: crashReports.viewModel.allow,
                onDecline: crashReports.viewModel.decline
            )
            .sheet(isPresented: $isSettingsOpen) {
                SettingsScreen(
                    state: crashReports.state,
                    onAllow: crashReports.viewModel.allow,
                    onDecline: crashReports.viewModel.decline
                )
                .tableTalkTheme()
            }
            .tableTalkTheme()
            #if DEBUG
                .task { await AudioLoopback.runIfRequested() }
            #endif
        }
    }

    private static func crashReportsViewModel() -> CrashReportsViewModel {
        let support = URL.applicationSupportDirectory
        let cache = URL.cachesDirectory
        try? FileManager.default.createDirectory(at: support, withIntermediateDirectories: true)
        let dsn = Bundle.main.object(forInfoDictionaryKey: "SentryDSN") as? String ?? ""
        return CrashReportsViewModel(
            store: UserDefaultsConsentStore(),
            reporter: SentryCrashReporter(
                dsn: dsn,
                reportsDirectory: cache.appending(path: "sentry"),
                consentTimeFile: support.appending(path: "crash-reports-consent-time"),
                clock: Date.init
            )
        )
    }
}
