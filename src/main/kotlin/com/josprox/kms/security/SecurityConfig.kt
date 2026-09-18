package com.josprox.kms.security

import com.josprox.kms.repository.AdminUserRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.http.HttpMethod
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain

@Configuration
@EnableWebSecurity
class SecurityConfig(private val adminUserRepository: AdminUserRepository) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .authorizeHttpRequests { auth ->
                auth
                    .requestMatchers("/login", "/api/v1/status", "/css/**", "/js/**", "/images/**").permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/v1/register-activation").permitAll()
                    .anyRequest().authenticated()
            }
            .formLogin { form ->
                form
                    .loginPage("/login")
                    .defaultSuccessUrl("/dashboard", true)
                    .permitAll()
            }
            .logout { logout ->
                logout.logoutSuccessUrl("/login?logout").permitAll()
            }
            .csrf { csrf ->
                csrf.ignoringRequestMatchers("/api/v1/register-activation")
            }
        
        return http.build()
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean
    fun userDetailsService(): UserDetailsService {
        return UserDetailsService { username ->
            val adminUser = adminUserRepository.findByUsername(username)
            println("Login attempt for user: $username - Found in DB: ${adminUser != null}")
            adminUser ?: throw UsernameNotFoundException("User not found")
            
            User.withUsername(adminUser.username)
                .password(adminUser.passwordHash)
                .roles("ADMIN")
                .build()
        }
    }
}
