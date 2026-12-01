import Foundation
import Sentry

/// Removes what could identify the phone or its owner from `event`: the user (which carries the
/// installation id), the server name, the device name and id in the device context, the per-device
/// app hash in the app context, and the free text of the message and of each exception, which could
/// hold personal data. The device model, the exception types and the stack traces stay, so crashes
/// can be grouped.
func scrubbed(_ event: Event) -> Event {
    event.user = nil
    event.serverName = nil
    event.message = nil
    event.exceptions?.forEach { $0.value = nil }
    if var device = event.context?["device"] {
        for key in ["name", "id", "device_unique_identifier"] {
            device[key] = nil
        }
        event.context?["device"] = device
    }
    event.context?["app"]?["device_app_hash"] = nil
    return event
}

/// Returns `event`, or nil when it happened before `consentTime`, so nothing from before consent
/// is sent. An event without a time is dropped too, because its age can't be told.
func sent(_ event: Event, after consentTime: Date) -> Event? {
    guard let timestamp = event.timestamp, timestamp >= consentTime else { return nil }
    return event
}
