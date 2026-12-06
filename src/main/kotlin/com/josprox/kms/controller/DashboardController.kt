package com.josprox.kms.controller

import com.josprox.kms.service.AccountService
import com.josprox.kms.service.PublicEndpointService
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping

@Controller
class DashboardController(
    private val accounts: AccountService,
    private val publicEndpoints: PublicEndpointService,
) {

    @GetMapping("/")
    fun index() = if (accounts.requiresInitialSetup()) "redirect:/setup" else "redirect:/dashboard"

    @GetMapping("/login")
    fun login() = if (accounts.requiresInitialSetup()) "redirect:/setup" else "login"

    @GetMapping("/dashboard")
    fun dashboard(request: HttpServletRequest, model: Model): String {
        val endpoint = publicEndpoints.from(request)
        model.addAttribute("publicHost", endpoint.host)
        model.addAttribute("kmsPort", endpoint.kmsPort)
        model.addAttribute("kmsAddress", endpoint.kmsAddress)
        model.addAttribute("panelUrl", endpoint.panelUrl)
        return "dashboard"
    }
}
