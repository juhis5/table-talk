package app.tabletalk.android

import io.sentry.SentryEvent

/**
 * Removes what could identify the phone or its owner from [event]: the user (which carries the
 * installation id), the server name, the device name and the device id (the SDK fills it with the
 * same installation id). Exception and event messages go too, because free text could hold
 * anything; the exception types and stack traces stay, and Sentry groups crashes by those. The
 * device model stays, so crashes can be grouped by hardware.
 */
fun scrubbed(event: SentryEvent): SentryEvent {
    event.user = null
    event.serverName = null
    event.contexts.device?.name = null
    event.contexts.device?.id = null
    event.message = null
    event.exceptions?.forEach { it.value = null }
    return event
}

/**
 * Returns [event], or null when it happened before [consentTimeMillis] or has no time. The SDK
 * reports the latest system-recorded ANR from up to 90 days back; this keeps one from before
 * consent from being sent.
 */
fun sentAfter(
    event: SentryEvent,
    consentTimeMillis: Long,
): SentryEvent? = event.takeIf { (it.timestamp?.time ?: return null) >= consentTimeMillis }
