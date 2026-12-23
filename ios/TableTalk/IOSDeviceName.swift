import Shared
import UIKit

/// The name iOS reports for this iPhone.
///
/// Since iOS 16 that is the model ("iPhone") unless the app has Apple's user-assigned device name
/// entitlement.
final class IOSDeviceName: NSObject, DeviceName {
    func current() -> String {
        // The app asks only when the user joins a table, which is on the main thread.
        MainActor.assumeIsolated { UIDevice.current.name }
    }
}
