import Shared
import SwiftUI

@main
struct TableTalkApp: App {
    @State private var join = JoinFlow()
    @State private var crashReports = CrashReportsStateObserver(viewModel: Self.crashReportsViewModel())
    @State private var isSettingsOpen = false

    var body: some Scene {
        WindowGroup {
            TableScreen(
                state: join.table.state,
                settingsLabel: crashReports.state.settingsButtonLabel,
                joinProblem: join.problem,
                onJoin: { Task { await join.start() } },
                onLeave: join.table.viewModel.leave,
                onOpenSettings: { isSettingsOpen = true }
            )
            #if DEBUG
                // An inset, so it never covers the buttons under a long list.
                .safeAreaInset(edge: .bottom, alignment: .leading) {
                    LinkStatsOverlay(state: join.table.linkStats)
                    .padding(Tokens.spaceMd)
                    .allowsHitTesting(false)
                }
            #endif
            .sheet(isPresented: isScannerOpen) {
                ScanScreen(state: join.scan, onCancel: join.scanner.closeScanner) {
                    QRScannerView(onScan: join.scanned, onFailure: join.scanner.cameraFailed)
                }
                .tableTalkTheme()
            }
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

    // Swiping the sheet away closes the scanner too.
    private var isScannerOpen: Binding<Bool> {
        Binding(
            get: { join.scan.isScannerOpen },
            set: { if !$0 { join.scanner.closeScanner() } }
        )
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
