package com.josprox.kms

import com.josprox.kms.service.PublicEndpointService
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.mock.web.MockHttpServletRequest

class PublicEndpointServiceTests {
    private val service = PublicEndpointService(1688)

    @Test
    fun `uses the public host and protocol forwarded by Coolify`() {
        val request = MockHttpServletRequest().apply {
            scheme = "http"
            serverName = "kms-app"
            serverPort = 8081
            addHeader("X-Forwarded-Host", "kms.example.test")
            addHeader("X-Forwarded-Proto", "https")
        }

        val endpoint = service.from(request)

        assertThat(endpoint.host).isEqualTo("kms.example.test")
        assertThat(endpoint.kmsAddress).isEqualTo("kms.example.test:1688")
        assertThat(endpoint.panelUrl).isEqualTo("https://kms.example.test")
    }

    @Test
    fun `ignores unsafe forwarded authorities`() {
        val request = MockHttpServletRequest().apply {
            scheme = "https"
            serverName = "kms.interno.local"
            serverPort = 443
            addHeader("X-Forwarded-Host", "dominio.com/path")
        }

        val endpoint = service.from(request)

        assertThat(endpoint.host).isEqualTo("kms.interno.local")
        assertThat(endpoint.kmsAddress).isEqualTo("kms.interno.local:1688")
    }
}
