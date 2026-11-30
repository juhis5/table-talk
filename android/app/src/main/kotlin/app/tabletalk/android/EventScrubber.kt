package app.tabletalk.android

import io.sentry.SentryEvent

/**
 * Removes what could identify the phone or its owner from [event]: the user (which carries the
 * installation id), the server name, the device name and the device id (the SDK fills it with the
 * same installation id). The device model stays, so crashes can be grouped by hardware.
 */
fun scrubbed(event: SentryEvent): SentryEvent {
    event.user = null
    event.serverName = null
    event.contexts.device?.name = null
    event.contexts.device?.id = null
    return event
}

/**
 * Returns [event], or null when it happened before [consentTimeMillis]. The SDK reports the latest
 * system-recorded ANR from up to 90 days back; this keeps one from before consent from being sent.
 */
fun sentAfter(
    event: SentryEvent,
    consentTimeMillis: Long,
): SentryEvent? = event.takeUnless { (it.timestamp?.time ?: Long.MAX_VALUE) < consentTimeMillis }
