package com.example

import com.example.data.remote.FuturityApi
import okhttp3.RequestBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Asking for a Telegram link code is a POST with nothing to say, and OkHttp refuses to build a
 * POST with no body at all. That refusal is what the app reported as "not connected": the request
 * never left the phone, so the server never had a chance to issue a code.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FuturityApiBodyTest {

    private fun text(body: RequestBody?): String {
        val buffer = Buffer()
        requireNotNull(body).writeTo(buffer)
        return buffer.readUtf8()
    }

    @Test fun aWriteWithNothingToSayStillSendsAnEmptyObject() {
        val body = FuturityApi().jsonRequestBody("POST", null)
        assertNotNull(body)
        assertEquals("{}", text(body))
        assertNotNull(FuturityApi().jsonRequestBody("PUT", null))
        assertNotNull(FuturityApi().jsonRequestBody("PATCH", null))
    }

    @Test fun readsAndDeletesStayBodyless() {
        assertNull(FuturityApi().jsonRequestBody("GET", null))
        assertNull(FuturityApi().jsonRequestBody("DELETE", null))
    }

    @Test fun anExplicitBodyIsSentAsItIs() {
        val body = FuturityApi().jsonRequestBody("POST", JSONObject().put("code", "MR3GMSQS"))
        assertEquals("{\"code\":\"MR3GMSQS\"}", text(body))
    }
}
