package org.example.mobile.core.domain.push

import org.example.mobile.core.domain.account.CodeDelivery
import org.junit.Assert.assertEquals
import org.junit.Test

class PushPayloadTest {
    private fun type(text: String) = PushPayload.alertType(text.toByteArray())

    @Test
    fun knownTypesAreRead() {
        assertEquals(PushAlertType.INCIDENT, type("""{"v":1,"type":"incident"}"""))
        assertEquals(PushAlertType.INVESTIGATION, type("""{"v":1, "type" : "investigation"}"""))
        assertEquals(PushAlertType.ACCOUNT, type("""{"type":"account"}"""))
    }

    @Test
    fun unknownMalformedOrOversizedPayloadsAreGenericAlerts() {
        assertEquals(PushAlertType.SECURITY_ALERT, type("""{"type":"security_alert"}"""))
        assertEquals(PushAlertType.SECURITY_ALERT, type("""{"type":"<script>"}"""))
        assertEquals(PushAlertType.SECURITY_ALERT, type("not json"))
        assertEquals(PushAlertType.SECURITY_ALERT, PushPayload.alertType(ByteArray(0)))
        val huge = """{"type":"incident","pad":"${"x".repeat(PushPayload.MAX_BYTES)}"}"""
        assertEquals(PushAlertType.SECURITY_ALERT, type(huge))
    }

    @Test
    fun disabledRegistrarIsUnavailableAndOff() {
        val registrar = DisabledPushRegistrar()
        assertEquals(false, registrar.available)
        assertEquals(PushStatus.OFF, registrar.status.value)
    }

    @Test
    fun codeDeliveryWireValues() {
        assertEquals(CodeDelivery.EMAIL, CodeDelivery.fromWire("email"))
        assertEquals(CodeDelivery.DEVELOPMENT_CODE, CodeDelivery.fromWire("fixed_development_code"))
        assertEquals(CodeDelivery.UNKNOWN, CodeDelivery.fromWire(null))
        assertEquals(CodeDelivery.UNKNOWN, CodeDelivery.fromWire("sms"))
    }
}
