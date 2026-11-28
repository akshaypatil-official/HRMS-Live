package com.org.Config;

import java.io.IOException;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;


@Configuration
@EnableWebSecurity
public class SecurityConfiguration {

    private final com.org.Service.UserService userService;

    public SecurityConfiguration(com.org.Service.UserService userService) {
        this.userService = userService;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.ignoringRequestMatchers("/material-ledger/**"))
            .addFilterBefore(new OncePerRequestFilter() {
                @Override
                protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                                jakarta.servlet.FilterChain filterChain)
                        throws jakarta.servlet.ServletException, IOException {

                    String path = request.getRequestURI();

                    // Static resources and public routes skip validation
                    if (path.startsWith("/css/") || path.startsWith("/js/") || path.startsWith("/images/")
                            || path.equals("/login") || path.equals("/force-logout") 
                            || path.startsWith("/error") || path.equals("/favicon.ico") || path.equals("/")) {
                        filterChain.doFilter(request, response);
                        return;
                    }

                    Authentication auth = SecurityContextHolder.getContext().getAuthentication();

                    if (auth != null && auth.isAuthenticated() && !(auth instanceof AnonymousAuthenticationToken)) {
                        try {
                            userService.loadUserByUsername(auth.getName());
                        } catch (Exception e) { 
                            HttpSession session = request.getSession(false);
                            if (session != null) {
                                session.invalidate();
                            }
                            SecurityContextHolder.clearContext();
                            response.sendRedirect(request.getContextPath() + "/login?error=account_deleted");
                            return;
                        }
                    }
                    filterChain.doFilter(request, response);
                }
            }, UsernamePasswordAuthenticationFilter.class)

            .authorizeHttpRequests((requests) -> requests
                    // FIX 2: Added "/" explicitly to permitAll so unauthenticated users land cleanly on /login
                    .requestMatchers("/", "/css/**", "/js/**", "/images/**", "/favicon.ico", "/error", "/login", "/force-logout").permitAll()
                    .requestMatchers("/material-ledger/**").authenticated()
                    .requestMatchers("/employees").hasAnyAuthority("admin", "manager", "hr")
                    .requestMatchers("/actuator/**").permitAll()
                    .anyRequest().authenticated())

            .formLogin((form) -> form
                    .loginPage("/login")
                    .defaultSuccessUrl("/timesheets", true)
                    .permitAll())

            .logout(logout -> logout
                    .logoutUrl("/logout")
                    .logoutSuccessUrl("/login?logout")
                    .invalidateHttpSession(true) 
                    .deleteCookies("JSESSIONID") 
                    .permitAll());

        return http.build();
    }
}