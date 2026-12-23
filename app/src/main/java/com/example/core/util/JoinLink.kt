package com.example.core.util

import java.net.URI
import java.net.URLDecoder

/**
 * The invite link, in one place.
 *
 * A share link carries the code itself — `https://futurity.abdullah684u.workers.dev/join/FM-7K3Q-9WXD`
 * — so the code the person would have typed is the only thing that decides
 * whether they get in. The server's page and the app agree on the same shapes:
 * this object mirrors `normalizeInvite`, `inviteShapeOk` and `displayInvite` in
 * `worker/src/crypto.js`, and the two hosts it accepts are the ones the manifest
 * claims (`futurity.abdullah684u.workers.dev/join/…` and `futurity://join/…`).
 *
 * Nothing here creates an account or validates a code against the server: the
 * signup call still does that, and still spends the invite exactly once.
 */
object JoinLink {

    /** Must equal FuturityApi.PUBLIC_BASE; JoinLinkTest pins the two together. */
    const val BASE_URL: String = "https://futurity.abdullah684u.workers.dev"

    const val HOST: String = "futurity.abdullah684u.workers.dev"
    const val SCHEME: String = "futurity"
    const val SCHEME_HOST: String = "join"
    const val PATH_PREFIX: String = "/join/"

    /** Crockford's alphabet, the one the server issues codes in. No I, L, O or U. */
    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

    /**
     * The normalised eight characters a link or a typed code carries, or null
     * when the text is not an invite at all.
     */
    fun normalized(raw: String?): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        value = value.uppercase().replace(" ", "").replace("-", "")
        if (value.length == 10 && value.startsWith("FM")) value = value.substring(2)
        if (value.length != 8) return null
        if (!value.all { it in ALPHABET }) return null
        return value
    }

    /** "7K3Q9WXD" becomes "FM-7K3Q-9WXD", the way the signup form writes it. */
    fun display(code: String): String {
        val normalized = normalized(code) ?: return code
        return "FM-" + normalized.substring(0, 4) + "-" + normalized.substring(4)
    }

    /**
     * The code inside a tapped link, from either form the manifest claims:
     * `https://<host>/join/FM-7K3Q-9WXD` or `futurity://join/FM-7K3Q-9WXD`.
     */
    fun codeFromUrl(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val uri = try {
            URI(text)
        } catch (e: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val rawPath = uri.rawPath ?: return null

        val segment = when {
            scheme == "https" && host == HOST -> {
                if (!rawPath.startsWith(PATH_PREFIX)) return null
                rawPath.substring(PATH_PREFIX.length)
            }
            scheme == SCHEME && host == SCHEME_HOST -> rawPath.removePrefix("/")
            else -> return null
        }
        val decoded = try {
            URLDecoder.decode(segment, "UTF-8")
        } catch (e: Exception) {
            segment
        }
        // "/join/FM-7K3Q-9WXD/" is the same link as the one without the slash.
        return normalized(decoded.trimEnd('/'))
    }

    /** The link to send: the code travels inside it. */
    fun joinUrl(code: String): String {
        val normalized = normalized(code) ?: return BASE_URL + "/"
        return "$BASE_URL/join/${display(normalized)}"
    }

    /**
     * Where signup lives. With a code, the web page fills the invite field
     * before the person types anything.
     */
    fun signupUrl(code: String? = null): String {
        val normalized = normalized(code) ?: return "$BASE_URL/"
        return "$BASE_URL/?invite=${display(normalized)}"
    }
}
