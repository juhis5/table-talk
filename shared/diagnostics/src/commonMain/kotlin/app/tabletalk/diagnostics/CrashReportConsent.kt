package app.tabletalk.diagnostics

/** The user's answer to "send crash reports?". */
enum class CrashReportConsent {
    /** The question has not been put to the user yet; nothing may be collected or sent. */
    NotAsked,
    Allowed,
    Declined,
}
