package com.yiner.videodownloader

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkResolverTest {
    @Test
    fun readsTheRedirectTargetWithoutFetchingTheSharePage() {
        val server = MockWebServer()
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", "https://www.iesdouyin.com/share/video/7298145681699622182/?region=CN"),
        )
        server.start()
        try {
            val resolved = LinkResolver(OkHttpClient(), HttpCalls()).resolve(server.url("/abc").toString())
            assertEquals("https://www.iesdouyin.com/share/video/7298145681699622182/?region=CN", resolved)
            assertEquals(1, server.requestCount)
        } finally {
            server.shutdown()
        }
    }
}
