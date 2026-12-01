package app.tabletalk.diagnostics

/** Port for remembering the user's [CrashReportConsent] between launches; each platform implements it. */
interface ConsentStore {
    /** The saved answer, or [CrashReportConsent.NotAsked] before the user has answered. */
    var consent: CrashReportConsent
}

/** Port for the crash reporting SDK of a platform; it does nothing until [start] is called. */
interface CrashReporter {
    /** Begins collecting crashes and sending them when the phone is online. */
    fun start()

    /**
     * Stops collecting and deletes reports queued on the phone and the consent time, so none is
     * sent later. Safe to call when [start] was not called.
     */
    fun stop()
}
