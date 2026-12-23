package com.example.ui.state

import com.example.data.model.ConnectionState
import java.io.IOException

/** What the Settings row says about the connection, decided in one place. */
enum class ConnectionSummary { CONNECTED, CHECKING, SIGNED_OUT, OFFLINE, UNCHECKED }

/**
 * The row used to answer this from "is a custom server URL saved?", which is blank for everyone
 * who never typed one, so a signed-in app on a reachable server read "Not connected".
 */
fun connectionSummary(connection: ConnectionState): ConnectionSummary = when {
    connection.checking -> ConnectionSummary.CHECKING
    !connection.signedIn -> ConnectionSummary.SIGNED_OUT
    connection.reachable -> ConnectionSummary.CONNECTED
    connection.checkedAt == 0L -> ConnectionSummary.UNCHECKED
    else -> ConnectionSummary.OFFLINE
}

/** Why a Telegram link call failed, in words a person can act on. */
enum class TelegramFailure { SIGNED_OUT, SESSION_EXPIRED, OFFLINE, SERVER }

fun telegramFailure(error: Throwable?): TelegramFailure {
    var cursor: Throwable? = error
    while (cursor != null) {
        val message = cursor.message.orEmpty()
        if (message.contains("SESSION_EXPIRED")) return TelegramFailure.SESSION_EXPIRED
        if (message.contains("NOT_SIGNED_IN")) return TelegramFailure.SIGNED_OUT
        // ApiFailure carries "HTTP <status>: <code>" and is itself an IOException.
        if (cursor is IOException) {
            return if (message.startsWith("HTTP ")) TelegramFailure.SERVER else TelegramFailure.OFFLINE
        }
        cursor = cursor.cause
    }
    return TelegramFailure.SERVER
}
