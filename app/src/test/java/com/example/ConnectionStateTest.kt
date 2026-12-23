package com.example

import com.example.data.model.ConnectionState
import com.example.data.remote.ApiFailure
import com.example.ui.state.ConnectionSummary
import com.example.ui.state.TelegramFailure
import com.example.ui.state.connectionSummary
import com.example.ui.state.telegramFailure
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The Settings row and the Telegram card used to answer "is this connected?" for themselves.
 * These are the two answers they now share.
 */
class ConnectionStateTest {

    @Test fun aSignedInAppOnAReachableServerIsConnected() {
        val state = ConnectionState(signedIn = true, reachable = true, latencyMs = 240, checkedAt = 1L)
        assertEquals(ConnectionSummary.CONNECTED, connectionSummary(state))
        assertEquals(true, state.connected)
    }

    @Test fun aSavedCustomUrlIsNotWhatMakesItConnected() {
        // The old row read this preference, which is blank for everyone who never typed a server
        // URL: the row said "Not connected" while the connection page said "Connected".
        val state = ConnectionState(signedIn = true, reachable = true, publicUrl = "", checkedAt = 1L)
        assertEquals(ConnectionSummary.CONNECTED, connectionSummary(state))
    }

    @Test fun noSessionIsReportedAsSignedOutRatherThanOffline() {
        val state = ConnectionState(signedIn = false, reachable = true, checkedAt = 1L)
        assertEquals(ConnectionSummary.SIGNED_OUT, connectionSummary(state))
        assertEquals(false, state.connected)
    }

    @Test fun aServerThatDidNotAnswerIsOffline() {
        val state = ConnectionState(signedIn = true, reachable = false, checkedAt = 1L, errorCode = "unreachable")
        assertEquals(ConnectionSummary.OFFLINE, connectionSummary(state))
    }

    @Test fun anUncheckedStateSaysSoInsteadOfGuessing() {
        assertEquals(ConnectionSummary.UNCHECKED, connectionSummary(ConnectionState(signedIn = true)))
        assertEquals(ConnectionSummary.CHECKING, connectionSummary(ConnectionState(signedIn = true, checking = true)))
    }

    @Test fun telegramFailuresAreToldApart() {
        assertEquals(TelegramFailure.SIGNED_OUT, telegramFailure(IllegalStateException("NOT_SIGNED_IN")))
        assertEquals(TelegramFailure.SESSION_EXPIRED, telegramFailure(IllegalStateException("SESSION_EXPIRED")))
        assertEquals(TelegramFailure.OFFLINE, telegramFailure(IOException("timeout")))
        assertEquals(
            TelegramFailure.SERVER,
            telegramFailure(ApiFailure(401, "unauthorized", null))
        )
    }

    @Test fun aWrappedCauseStillClassifies() {
        val wrapped = IllegalStateException("call failed", IllegalStateException("SESSION_EXPIRED"))
        assertEquals(TelegramFailure.SESSION_EXPIRED, telegramFailure(wrapped))
    }
}
