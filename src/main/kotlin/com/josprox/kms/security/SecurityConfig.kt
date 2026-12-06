package com.josprox.kms.security

import com.josprox.kms.repository.AdminUserRepository
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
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
                    .requestMatchers("/setup", "/login", "/api/v1/status", "/api/v1/kms-access/**", "/css/**", "/js/**", "/images/**").permitAll()
                    .requestMatchers("/admin/**").hasRole("ADMIN")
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
                csrf.ignoringRequestMatchers("/api/v1/kms-access/**")
            }
        
        return http.build()
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder(12)

    @Bean
    fun userDetailsService(): UserDetailsService {
        return UserDetailsService { username ->
            val adminUser = adminUserRepository.findByUsername(username)
            adminUser ?: throw UsernameNotFoundException("User not found")
            
            User.withUsername(adminUser.username)
                .password(adminUser.passwordHash)
                .roles(adminUser.role.removePrefix("ROLE_"))
                .disabled(!adminUser.enabled)
                .build()
        }
    }
}
