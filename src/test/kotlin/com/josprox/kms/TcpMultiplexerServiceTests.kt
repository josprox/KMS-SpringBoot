package com.josprox.kms

import com.josprox.kms.service.forwardedHttpHeaders
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class TcpMultiplexerServiceTests {
    @Test
    fun `HTTP forwarding injects the real IP and disables keep alive`() {
        val input = listOf(
            "POST /api/v1/kms-access/authorize HTTP/1.1",
            "Host: kms.example.test:1688",
            "Connection: keep-alive",
            "Proxy-Connection: keep-alive",
            "X-Requiem-Client-IP: 203.0.113.200",
            "Content-Length: 2",
            "",
            ""
        ).joinToString("\r\n")

        val forwarded = forwardedHttpHeaders(input, "198.51.100.25")

        assertThat(forwarded).contains("X-Requiem-Client-IP: 198.51.100.25")
        assertThat(forwarded).contains("Connection: close")
        assertThat(forwarded).contains("Content-Length: 2")
        assertThat(forwarded).doesNotContain("Connection: keep-alive")
        assertThat(forwarded).doesNotContain("Proxy-Connection:")
        assertThat(forwarded).doesNotContain("203.0.113.200")
        assertThat(forwarded).endsWith("\r\n\r\n")
    }
}
