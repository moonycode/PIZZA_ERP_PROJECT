package com.erp.auth;

import com.erp.ajwt.JwtAuthenticationFilter;
import com.erp.ajwt.JwtBasicAuthenticationFilter;
import com.erp.ajwt.JwtTokenService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final LoginSuccessHandler loginSuccessHandler;
    private final PrincipalDetailsService principalDetailsService;
    private final JwtTokenService jwtTokenService;

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // ✅ 커스텀 필터에서 AuthenticationManager 필요
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration ac) throws Exception {
        return ac.getAuthenticationManager();
    }

    /**
     * 1) /api/** : JWT 체인 (세션 사용 안 함)
     */
    @Bean
    @Order(1)
    public SecurityFilterChain apiChain(HttpSecurity http, AuthenticationManager am) throws Exception {

        http.securityMatcher("/api/**");

        http.csrf(csrf -> csrf.disable());
        http.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        http.formLogin(form -> form.disable());
        http.httpBasic(basic -> basic.disable());

        // ✅ /api/login : JSON 로그인 -> JWT 발급
        http.addFilterAt(new JwtAuthenticationFilter(am, jwtTokenService),
                UsernamePasswordAuthenticationFilter.class);

        // ✅ 그 외 /api/** : JWT 검증 + SecurityContext 도장 (BasicAuthenticationFilter 스타일)
        http.addFilterAfter(new JwtBasicAuthenticationFilter(am, jwtTokenService, principalDetailsService),
                JwtAuthenticationFilter.class);

        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/login").permitAll()
                // 필요하면 여기에서 /api 경로별 권한을 설계하세요
                .anyRequest().authenticated()
        );

        return http.build();
    }

    /**
     * 2) UI : 기존 formLogin(세션) 그대로 유지
     */
    @Bean
    @Order(2)
    public SecurityFilterChain uiChain(HttpSecurity http) throws Exception {

        http.csrf(csrf -> csrf.disable());

        http.authorizeHttpRequests(auth ->
                auth
                        .requestMatchers("/image/**", "/css/**", "/js/**").permitAll()
                        .requestMatchers("/loginView").permitAll()
                        .requestMatchers("/admin/**").hasRole("ADMIN")
                        .requestMatchers("/manager/**").hasAnyRole("ADMIN", "MANAGER")
                        .requestMatchers("/store/**").hasRole("STORE")
                        .anyRequest().authenticated()
        );

//        http.formLogin(form -> form
//                .loginPage("/loginView")
//                .loginProcessingUrl("/login")
//                .usernameParameter("managerId")
//                .passwordParameter("pw")
//                .successHandler(loginSuccessHandler)
//                .failureUrl("/loginView")
//        );

        http.exceptionHandling(ex -> ex.accessDeniedHandler(new AccessDeniedHandler() {
            @Override
            public void handle(HttpServletRequest request,
                               HttpServletResponse response,
                               AccessDeniedException accessDeniedException) throws IOException, ServletException {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                // ✅ 정문님 코드에 오타처럼 보이던 부분 수정: "/noP ermission" -> "/noPermission"
                request.getRequestDispatcher("/noPermission").forward(request, response);
            }
        }));

        return http.build();
    }
}
