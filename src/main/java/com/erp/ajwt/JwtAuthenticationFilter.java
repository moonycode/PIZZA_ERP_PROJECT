package com.erp.ajwt;

import com.erp.auth.PrincipalDetails;
import com.erp.dto.ManagerDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

import java.io.IOException;
import java.util.Map;

public class JwtAuthenticationFilter extends UsernamePasswordAuthenticationFilter {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenService tokenService;

    private final String headerName;
    private final String prefix;

    public JwtAuthenticationFilter(AuthenticationManager am,
                                   JwtTokenService tokenService,
                                   String headerName,
                                   String prefix) {
        this.authenticationManager = am;
        this.tokenService = tokenService;
        this.headerName = headerName;
        this.prefix = prefix;

        // ✅ POST /api/login 만 처리
        setRequiresAuthenticationRequestMatcher(new AntPathRequestMatcher("/api/login", "POST"));
        setPostOnly(true);
    }

    @Override
    public Authentication attemptAuthentication(HttpServletRequest request,
                                                HttpServletResponse response) throws AuthenticationException {
        try {
            // Postman/브라우저에서 Content-Type: application/json 필요
            ObjectMapper mapper = new ObjectMapper();
            ManagerDTO input = mapper.readValue(request.getInputStream(), ManagerDTO.class);

            UsernamePasswordAuthenticationToken authRequest =
                    new UsernamePasswordAuthenticationToken(input.getManagerId(), input.getPw());

            return authenticationManager.authenticate(authRequest);

        } catch (IOException e) {
            throw new AuthenticationServiceException("로그인 JSON 파싱 실패", e);
        }
    }

    @Override
    protected void unsuccessfulAuthentication(HttpServletRequest request,
                                              HttpServletResponse response,
                                              AuthenticationException failed) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        new ObjectMapper().writeValue(response.getWriter(),
                Map.of("message", "login failed", "error", failed.getMessage()));
    }

    @Override
    protected void successfulAuthentication(HttpServletRequest request,
                                            HttpServletResponse response,
                                            FilterChain chain,
                                            Authentication authResult) throws IOException {

        PrincipalDetails pd = (PrincipalDetails) authResult.getPrincipal();

        String jwt = tokenService.createToken(pd);
        String fullToken = prefix + jwt;

        // ✅ 응답 헤더에 토큰
        response.addHeader(headerName, fullToken);

        // ✅ 응답 바디에도 토큰+role 내려서 “로그인 페이지 JS”가 이동 결정
        response.setContentType("application/json;charset=UTF-8");
        new ObjectMapper().writeValue(response.getWriter(),
                Map.of(
                        "token", fullToken,
                        "managerId", pd.getUsername(),
                        "role", pd.getManager().getRole()
                )
        );
    }
}
