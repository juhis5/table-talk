package app.tabletalk.android

import io.sentry.SentryEvent

/**
 * Removes what could identify the phone or its owner from [event]: the user (which carries the
 * installation id), the server name and the device name. The device model stays, so crashes can be
 * grouped by hardware.
 */
fun scrubbed(event: SentryEvent): SentryEvent {
    event.user = null
    event.serverName = null
    event.contexts.device?.name = null
    return event
}
