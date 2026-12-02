package com.example

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.core.configureAppCheck
import com.example.core.findActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupStabilityTest {

    @Test
    fun `required app name and Firebase resources are bundled`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Vasu AI Studio", context.getString(R.string.app_name))

        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue("firestore_database_id must not be blank", dbId.isNotBlank())

        val webClientIdRes = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        assertTrue("default_web_client_id must be generated from google-services.json", webClientIdRes != 0)
        assertTrue(context.getString(webClientIdRes).isNotBlank())

        val googleAppIdRes = context.resources.getIdentifier(
            "google_app_id",
            "string",
            context.packageName
        )
        assertTrue("google_app_id must be generated from google-services.json", googleAppIdRes != 0)
        assertTrue(context.getString(googleAppIdRes).isNotBlank())
    }

    @Test
    fun `configureAppCheck succeeds without crashing with empty or null intent`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val initializedWithNull = configureAppCheck(context, null)
        val initializedWithEmpty = configureAppCheck(context, Intent())
        assertTrue("Firebase should initialize with bundled google-services.json", initializedWithNull)
        assertTrue("Firebase should remain initialized with empty intent", initializedWithEmpty)
    }

    @Test
    fun `MainActivity launches cleanly without crashing`() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull(activity)
        assertEquals(activity, activity.findActivity())
        assertNull(activity.applicationContext.findActivity())
        controller.pause().stop().destroy()
    }
}
