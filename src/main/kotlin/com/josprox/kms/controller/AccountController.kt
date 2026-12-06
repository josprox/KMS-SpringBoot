package com.josprox.kms.controller

import com.josprox.kms.service.AccountService
import org.springframework.security.core.Authentication
import org.springframework.stereotype.Controller
import org.springframework.ui.Model
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.servlet.mvc.support.RedirectAttributes

@Controller
class AccountController(private val accounts: AccountService) {
    @GetMapping("/setup")
    fun setup(): String = if (accounts.requiresInitialSetup()) "setup" else "redirect:/login"

    @PostMapping("/setup")
    fun createInitialAdmin(
        @RequestParam displayName: String,
        @RequestParam username: String,
        @RequestParam password: String,
        @RequestParam passwordConfirmation: String,
        redirect: RedirectAttributes
    ): String = try {
        accounts.createInitialAdmin(displayName, username, password, passwordConfirmation)
        redirect.addFlashAttribute("message", "Administrador creado. Ya puedes iniciar sesión.")
        "redirect:/login"
    } catch (error: RuntimeException) {
        redirect.addFlashAttribute("error", error.message)
        "redirect:/setup"
    }

    @GetMapping("/admin/users")
    fun users(model: Model): String {
        model.addAttribute("users", accounts.allUsers())
        model.addAttribute("credentials", accounts.allCredentials())
        return "users"
    }

    @PostMapping("/admin/users")
    fun createUser(
        @RequestParam displayName: String,
        @RequestParam username: String,
        @RequestParam password: String,
        @RequestParam passwordConfirmation: String,
        @RequestParam(defaultValue = "false") administrator: Boolean,
        redirect: RedirectAttributes
    ): String = redirectResult(redirect) {
        accounts.createCorporateUser(displayName, username, password, passwordConfirmation, administrator)
        "Usuario corporativo creado correctamente."
    }

    @PostMapping("/admin/users/{id}/toggle")
    fun toggleUser(
        @PathVariable id: Long,
        authentication: Authentication,
        redirect: RedirectAttributes
    ): String = redirectResult(redirect) {
        accounts.toggleUser(id, authentication.name)
        "Estado del usuario actualizado."
    }

    @PostMapping("/admin/users/{id}/api-keys")
    fun issueApiKey(
        @PathVariable id: Long,
        @RequestParam(defaultValue = "Requiem") label: String,
        redirect: RedirectAttributes
    ): String = try {
        val issued = accounts.issueApiKey(id, label)
        redirect.addFlashAttribute("message", "Clave API creada. Cópiala ahora: no volverá a mostrarse.")
        redirect.addFlashAttribute("issuedApiKey", issued.plainText)
        "redirect:/admin/users"
    } catch (error: RuntimeException) {
        redirect.addFlashAttribute("error", error.message)
        "redirect:/admin/users"
    }

    @PostMapping("/admin/api-keys/{id}/toggle")
    fun toggleApiKey(@PathVariable id: Long, redirect: RedirectAttributes): String = redirectResult(redirect) {
        accounts.toggleApiKey(id)
        "Estado de la clave API actualizado."
    }

    private fun redirectResult(redirect: RedirectAttributes, action: () -> String): String {
        try {
            redirect.addFlashAttribute("message", action())
        } catch (error: RuntimeException) {
            redirect.addFlashAttribute("error", error.message)
        }
        return "redirect:/admin/users"
    }
}
