package app.tabletalk.android

import android.content.SharedPreferences
import androidx.core.content.edit
import app.tabletalk.diagnostics.ConsentStore
import app.tabletalk.diagnostics.CrashReportConsent

private const val KEY = "crash_report_consent"

/** Keeps the crash report answer in [preferences]; an unknown saved value counts as not asked. */
class SharedPreferencesConsentStore(
    private val preferences: SharedPreferences,
) : ConsentStore {
    override var consent: CrashReportConsent
        get() =
            CrashReportConsent.entries.firstOrNull { it.name == preferences.getString(KEY, null) }
                ?: CrashReportConsent.NotAsked
        set(value) = preferences.edit { putString(KEY, value.name) }
}
