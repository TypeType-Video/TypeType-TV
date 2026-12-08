package video.typetype.tv.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import video.typetype.tv.resources.R
import video.typetype.tv.data.net.ApiException
import video.typetype.tv.data.net.ApiFailure
import video.typetype.tv.data.net.FailureCategory
import video.typetype.tv.ui.util.describeLoadFailure
import java.io.IOException

class LoadFailuresTest {
    private fun failure(category: FailureCategory, status: Int? = null) =
        ApiException(ApiFailure(category, status, null, "failed", "req"))

    @Test
    fun aDroppedConnectionIsRetriedAutomatically() {
        assertTrue(describeLoadFailure(IOException("reset")).transient)
        assertTrue(describeLoadFailure(failure(FailureCategory.Network)).transient)
    }

    @Test
    fun aGatewayThatCannotReachTheServerIsRetriedAutomatically() {
        val message = describeLoadFailure(failure(FailureCategory.Server, 522))
        assertTrue(message.transient)
        assertEquals(R.string.login_error_network, message.textRes)
    }

    @Test
    fun answersThatWaitingCannotFixAreNotRetried() {
        assertFalse(describeLoadFailure(failure(FailureCategory.Server, 500)).transient)
        assertFalse(describeLoadFailure(failure(FailureCategory.Tls)).transient)
        assertFalse(describeLoadFailure(failure(FailureCategory.NotFound, 404)).transient)
    }

    @Test
    fun aScheduledLiveSaysItHasNotStarted() {
        val failure = ApiException(ApiFailure(FailureCategory.Conflict, 409, "live_not_started", "later", "req"))
        assertEquals(R.string.load_error_live_not_started, describeLoadFailure(failure).textRes)
    }

    @Test
    fun aPluginFailureNamesThePluginInsteadOfBlamingTheServer() {
        val failure = ApiException(ApiFailure(FailureCategory.Server, 502, "upstream_unavailable", "down", "req", plugin = "PeerTube"))
        val message = describeLoadFailure(failure)
        assertEquals(R.string.plugin_error_upstream_unavailable, message.textRes)
        assertEquals(listOf("PeerTube"), message.args)
    }

    @Test
    fun aPluginCodeWithoutItsPluginKeepsTheUsualMessage() {
        val failure = ApiException(ApiFailure(FailureCategory.Server, 503, "plugin_disabled", "off", "req"))
        assertEquals(R.string.login_error_network, describeLoadFailure(failure).textRes)
    }
}
