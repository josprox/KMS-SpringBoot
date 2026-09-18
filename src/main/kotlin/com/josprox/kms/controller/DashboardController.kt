package com.josprox.kms.controller

import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.GetMapping

@Controller
class DashboardController {

    @GetMapping("/")
    fun index() = "redirect:/dashboard"

    @GetMapping("/login")
    fun login() = "login"

    @GetMapping("/dashboard")
    fun dashboard() = "dashboard"
}
