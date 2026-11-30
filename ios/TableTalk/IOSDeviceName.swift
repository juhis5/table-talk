import Shared
import UIKit

/// The name iOS reports for this iPhone.
///
/// Since iOS 16 that is the model ("iPhone") unless the app has Apple's user-assigned device name
/// entitlement.
final class IOSDeviceName: NSObject, DeviceName {
    func current() -> String {
        // The shared view model asks only when the user taps join, which is on the main thread.
        MainActor.assumeIsolated { UIDevice.current.name }
    }
}
