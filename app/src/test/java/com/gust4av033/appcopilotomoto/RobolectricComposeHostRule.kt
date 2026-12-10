package com.gust4av033.appcopilotomoto

import android.content.ComponentName
import androidx.activity.ComponentActivity
import org.junit.rules.ExternalResource
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/** Registers the Compose host in Robolectric before the Compose rule launches it. */
class RobolectricComposeHostRule : ExternalResource() {
    override fun before() {
        // Release's resource APK does not include debugImplementation(ui-test-manifest).
        val application = RuntimeEnvironment.getApplication()
        shadowOf(application.packageManager).addActivityIfNotPresent(
            ComponentName(application, ComponentActivity::class.java)
        )
    }
}
