package app.tabletalk.android

import android.content.Context
import app.tabletalk.diagnostics.CrashReportConsent
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
class SharedPreferencesConsentStoreTest {
    private val preferences = RuntimeEnvironment.getApplication().getSharedPreferences("test", Context.MODE_PRIVATE)
    private val store = SharedPreferencesConsentStore(preferences)

    @Test
    fun hasNotAskedBeforeAnythingIsSaved() {
        assertEquals(CrashReportConsent.NotAsked, store.consent)
    }

    @Test
    fun remembersEveryAnswerAcrossStoreInstances() {
        for (answer in CrashReportConsent.entries) {
            store.consent = answer

            assertEquals(answer, SharedPreferencesConsentStore(preferences).consent)
        }
    }

    @Test
    fun treatsAnUnknownSavedValueAsNotAsked() {
        preferences.edit().putString("crash_report_consent", "Maybe").commit()

        assertEquals(CrashReportConsent.NotAsked, store.consent)
    }
}
