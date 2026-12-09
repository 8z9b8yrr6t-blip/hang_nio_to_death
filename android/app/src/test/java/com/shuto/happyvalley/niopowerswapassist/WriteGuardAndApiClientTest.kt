package com.shuto.happyvalley.niopowerswapassist

import com.shuto.happyvalley.niopowerswapassist.core.domain.VehicleControlAction
import com.shuto.happyvalley.niopowerswapassist.core.network.BackendApiClient
import com.shuto.happyvalley.niopowerswapassist.core.network.BackendApiException
import com.shuto.happyvalley.niopowerswapassist.core.security.BackendConfig
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WriteGuardAndApiClientTest {
    private lateinit var server: MockWebServer
    private lateinit var config: BackendConfig
    private lateinit var client: BackendApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        config = BackendConfig(
            baseUrl = server.url("/").toString().trimEnd('/'),
            apiKey = "a".repeat(36),
            controlKey = "b".repeat(36)
        )
        client = BackendApiClient(configProvider = { config })
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun widgetInfo404OnOnvoReturnsNullSilently() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":"not_found"}"""))
        val res = client.getWidgetInfoOrNull()
        assertNull(res)
    }

    @Test
    fun actionSendsExactHeadersAndMirrorConfirmationRules() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"action":"guard-on","status":"ok","verified":true,"mirrors":"expanded"}""")
        )
        val inputWithMirror = VehicleControlAction.buildActionInput(
            action = VehicleControlAction.GUARD_ON,
            expandMirrors = true
        )
        val outcome = client.executeVehicleAction(inputWithMirror)
        assertTrue(outcome.verified)

        val recorded = server.takeRequest()
        assertEquals("/api/v1/vehicle/action", recorded.path)
        assertEquals("Bearer ${"a".repeat(36)}", recorded.getHeader("Authorization"))
        assertEquals("b".repeat(36), recorded.getHeader("X-Vehicle-Control-Key"))
        val body = recorded.body.readUtf8()
        assertTrue(body.contains("ENABLE GUARD MODE"))
        assertTrue(body.contains("EXPAND MIRRORS"))

        val inputWithoutMirror = VehicleControlAction.buildActionInput(
            action = VehicleControlAction.GUARD_ON,
            expandMirrors = false
        )
        assertNull(inputWithoutMirror.mirrorConfirmation)
        assertNull(inputWithoutMirror.expandMirrors)

        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"action":"guard-on","status":"ok","verified":true}""")
        )
        client.executeVehicleAction(inputWithoutMirror)
        val recordedNoMirror = server.takeRequest().body.readUtf8()
        assertTrue(recordedNoMirror.contains("ENABLE GUARD MODE"))
        assertFalse(recordedNoMirror.contains("mirror_confirmation"))
        assertFalse(recordedNoMirror.contains("EXPAND MIRRORS"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun acTemperatureOutOfRangeIsRejected() {
        VehicleControlAction.buildActionInput(
            action = VehicleControlAction.AC_ON,
            acTemperatureCelsius = 32.0
        )
    }

    @Test
    fun swapOrderUsesCreateSwapOrderConfirmationAndRejectsMissingControlKey() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200)
                .setBody("""{"order_id":"ord_123","station_id":"st_9","requested_battery_cap_level":2,"latitude":31.2,"longitude":121.4}""")
        )
        val outcome = client.createSwapOrder("st_9")
        assertEquals("ord_123", outcome.orderId)
        val recorded = server.takeRequest()
        assertTrue(recorded.body.readUtf8().contains("CREATE SWAP ORDER"))

        config = config.copy(controlKey = "")
        var thrown: BackendApiException? = null
        try {
            client.createSwapOrder("st_9")
        } catch (e: BackendApiException) {
            thrown = e
        }
        assertEquals("control_key_missing", thrown?.errorCode)
        assertFalse(server.requestCount > 1)
    }
}
