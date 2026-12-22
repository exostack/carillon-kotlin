package dev.carillon.sdk

import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Bundle
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class InstallationIdTest {
  private val context get() = RuntimeEnvironment.getApplication()

  @After fun clean() {
    Carillon.engine.adopt(MemoryStore(), Permissions { true })
  }

  @Test fun installationIdsAreOffUntilTheManifestEnablesThem() {
    assertFalse(usesInstallationId(context))

    setManifestFlag(false)
    assertFalse(usesInstallationId(context))

    setManifestFlag(true)
    assertTrue(usesInstallationId(context))
  }

  @Test fun theServiceForwardsARegisteredInstallationId() {
    Carillon.engine.adopt(MemoryStore(), Permissions { true })
    val service = Robolectric.buildService(CarillonMessagingService::class.java).get()

    service.onRegistered(INSTALLATION_ID)

    assertEquals(INSTALLATION_ID, Carillon.debugInfo().token)
  }

  @Test fun anInstallationIdReplacesTheTokenOnTheSameDevice() = runBlocking {
    val transport = FakeTransport()
    val engine = makeEngine(transport = transport)
    engine.setToken(FCM_TOKEN)
    engine.settle()
    val deviceId = engine.debugInfo().deviceId

    engine.setToken(INSTALLATION_ID)
    engine.settle()

    assertEquals(2, transport.bodies.size)
    assertEquals(INSTALLATION_ID, transport.bodies.last()["token"])
    assertEquals(deviceId, transport.bodies.last()["device_id"])
    assertEquals(
      transport.bodies.first()["installation_secret"],
      transport.bodies.last()["installation_secret"],
    )
  }

  private fun setManifestFlag(enabled: Boolean) {
    shadowOf(context.packageManager)
      .getInternalMutablePackageInfo(context.packageName)
      .applicationInfo!!
      .metaData = Bundle().apply { putBoolean("firebase_messaging_installation_id_enabled", enabled) }
  }

  private companion object {
    const val INSTALLATION_ID = "cXy7Z9abcdefghijklmnop"
  }
}
