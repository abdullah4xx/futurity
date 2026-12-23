package com.example

import com.example.core.util.JoinLink
import com.example.data.remote.FuturityApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The invite link: the shapes the manifest claims, the code inside them, and the
 * signup URL the app hands to the browser. The server normalises the same way
 * (worker/src/crypto.js), and the worker's own tests pin its side.
 */
class JoinLinkTest {

    @Test
    fun `the app and the api talk to the same host`() {
        assertEquals(FuturityApi.PUBLIC_BASE, JoinLink.BASE_URL)
    }

    @Test
    fun `the code comes out of an https join link`() {
        assertEquals("7K3Q9WXD", JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/FM-7K3Q-9WXD"))
        assertEquals("7K3Q9WXD", JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/FM-7K3Q-9WXD/"))
        assertEquals("7K3Q9WXD", JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/fm-7k3q-9wxd"))
        assertEquals("7K3Q9WXD", JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/7K3Q9WXD"))
        assertEquals("7K3Q9WXD", JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/FM-7K3Q-9WXD?lang=ar"))
    }

    @Test
    fun `the code comes out of the app's own scheme`() {
        assertEquals("7K3Q9WXD", JoinLink.codeFromUrl("futurity://join/FM-7K3Q-9WXD"))
        assertEquals("7K3Q9WXD", JoinLink.codeFromUrl("futurity://join/7K3Q9WXD"))
    }

    @Test
    fun `a link that is not ours is ignored`() {
        assertNull(JoinLink.codeFromUrl(null))
        assertNull(JoinLink.codeFromUrl(""))
        assertNull(JoinLink.codeFromUrl("https://example.com/join/FM-7K3Q-9WXD"))
        assertNull(JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/"))
        assertNull(JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/invite/FM-7K3Q-9WXD"))
        assertNull(JoinLink.codeFromUrl("futurity://settings/FM-7K3Q-9WXD"))
    }

    @Test
    fun `a link with a code of the wrong shape is ignored, never repaired`() {
        assertNull(JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/FM-7K3Q"))
        assertNull(JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/FM-7K3Q-9WXD-EXTRA"))
        assertNull(JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/FM-7K3Q-9WXI"))
        assertNull(JoinLink.codeFromUrl("https://futurity.abdullah684u.workers.dev/join/hello"))
    }

    @Test
    fun `normalising matches the server`() {
        assertEquals("7K3Q9WXD", JoinLink.normalized("fm 7k3q 9wxd"))
        assertEquals("7K3Q9WXD", JoinLink.normalized("FM-7K3Q-9WXD"))
        assertEquals("7K3Q9WXD", JoinLink.normalized(" 7k3q9wxd "))
        assertNull(JoinLink.normalized("FM-7K3Q"))
        assertNull(JoinLink.normalized(""))
        assertNull(JoinLink.normalized(null))
        assertNull(JoinLink.normalized("FM-7K3Q-9WUO"))
    }

    @Test
    fun `the share link carries the code`() {
        assertEquals(
            "https://futurity.abdullah684u.workers.dev/join/FM-7K3Q-9WXD",
            JoinLink.joinUrl("7K3Q9WXD")
        )
        assertEquals(
            "https://futurity.abdullah684u.workers.dev/join/FM-7K3Q-9WXD",
            JoinLink.joinUrl("fm-7k3q-9wxd")
        )
    }

    @Test
    fun `the signup url fills the code in, and stays plain without one`() {
        assertEquals(
            "https://futurity.abdullah684u.workers.dev/?invite=FM-7K3Q-9WXD",
            JoinLink.signupUrl("7K3Q9WXD")
        )
        assertEquals("https://futurity.abdullah684u.workers.dev/", JoinLink.signupUrl(null))
        assertEquals("https://futurity.abdullah684u.workers.dev/", JoinLink.signupUrl("nonsense"))
    }

    @Test
    fun `a displayed code is the form's own spelling`() {
        assertEquals("FM-7K3Q-9WXD", JoinLink.display("7K3Q9WXD"))
        assertEquals("FM-7K3Q-9WXD", JoinLink.display("FM-7K3Q-9WXD"))
    }
}
