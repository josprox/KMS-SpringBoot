package com.josprox.kms.controller

import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping

@Controller
class DashboardController(private val accounts: com.josprox.kms.service.AccountService) {

    @GetMapping("/")
    fun index() = if (accounts.requiresInitialSetup()) "redirect:/setup" else "redirect:/dashboard"

    @GetMapping("/login")
    fun login() = if (accounts.requiresInitialSetup()) "redirect:/setup" else "login"

    @GetMapping("/dashboard")
    fun dashboard() = "dashboard"
}
