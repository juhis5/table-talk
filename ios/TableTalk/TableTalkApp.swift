import Shared
import SwiftUI

@main
struct TableTalkApp: App {
    @State private var table = TableStateObserver(viewModel: TableViewModel(deviceName: IOSDeviceName()))

    var body: some Scene {
        WindowGroup {
            TableScreen(state: table.state, onJoin: table.viewModel.join, onLeave: table.viewModel.leave)
                .tableTalkTheme()
        }
    }
}
