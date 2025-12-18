package com.erp.auth;

import com.erp.ajwt.JwtAuthenticationFilter;
import com.erp.ajwt.JwtBasicAuthenticationFilter;
import com.erp.ajwt.JwtTokenService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true, securedEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final PrincipalDetailsService principalDetailsService;
    private final JwtTokenService jwtTokenService;

    @Value("${jwt.header:Authorization}")
    private String jwtHeader;

    @Value("${jwt.prefix:Bearer }")
    private String jwtPrefix;

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration ac) throws Exception {
        return ac.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, AuthenticationManager am) throws Exception {

        http.csrf(csrf -> csrf.disable());

        // ✅ 세션/쿠키 기반 인증 완전 OFF
        http.sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        // ✅ SecurityContext도 세션에 저장하지 않게(= JSESSIONID 유발 최소화)
        http.securityContext(sc -> sc.securityContextRepository(new NullSecurityContextRepository()));

        // ✅ requestCache(로그인페이지로 저장/리다이렉트)도 OFF
        http.requestCache(rc -> rc.disable());

        http.formLogin(form -> form.disable());
        http.httpBasic(basic -> basic.disable());
        http.logout(logout -> logout.disable());

        // ✅ 인증/인가 실패 시 HTML 리다이렉트 말고 JSON으로
        http.exceptionHandling(ex -> ex
                .authenticationEntryPoint((req, res, e) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"message\":\"UNAUTHORIZED\"}");
                })
                .accessDeniedHandler((req, res, e) -> {
                    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    res.setContentType("application/json;charset=UTF-8");
                    res.getWriter().write("{\"message\":\"FORBIDDEN\"}");
                })
        );

        // ✅ /api/login(로그인) 필터
        http.addFilterAt(
                new JwtAuthenticationFilter(am, jwtTokenService, jwtHeader, jwtPrefix),
                UsernamePasswordAuthenticationFilter.class
        );

        // ✅ 매 요청 Authorization 검사 → SecurityContext에 Authentication 도장
        http.addFilterBefore(
                new JwtBasicAuthenticationFilter(am, jwtTokenService, principalDetailsService, jwtHeader, jwtPrefix),
                UsernamePasswordAuthenticationFilter.class
        );

        // ✅ “페이지(html)”는 토큰을 헤더로 못 붙이므로 서버에서 막을 수가 없음(쿠키 없으면).
        //    대신 “데이터 API”만 인증 필수로 막고, 화면은 JS가 401/403이면 /loginView로 보내는 방식으로 갑니다.
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/loginView", "/noPermission", "/error",
                        "/image/**", "/css/**", "/js/**").permitAll()
                .requestMatchers("/api/login").permitAll()

                // ✅ 인증이 필요한 “데이터 엔드포인트들”
                .requestMatchers("/api/**").authenticated()
                .requestMatchers("/salesDetail", "/salesList", "/KPI", "/salesChart",
                        "/totalStoreSales", "/menuRatio").authenticated()
                .requestMatchers("/store/menuRatio", "/store/salesList", "/store/KPI", "/store/salesChart").authenticated()
                .requestMatchers("/admin/member/**").authenticated()

                // 나머지(페이지)는 일단 permit
                .anyRequest().permitAll()
        );

        return http.build();
    }
}
