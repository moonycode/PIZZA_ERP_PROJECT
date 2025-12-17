package com.erp.ajwt;

import com.erp.auth.PrincipalDetails;
import com.erp.dto.ManagerDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.util.Map;

public class JwtAuthenticationFilter extends UsernamePasswordAuthenticationFilter {

    private final AuthenticationManager authenticationManager;
    private final JwtTokenService tokenService;

    public JwtAuthenticationFilter(AuthenticationManager am, JwtTokenService tokenService) {
        this.authenticationManager = am;
        this.tokenService = tokenService;
        setFilterProcessesUrl("/api/login"); // UI /login(세션)과 분리
    }

    @Override
    public Authentication attemptAuthentication(HttpServletRequest request,
                                                HttpServletResponse response) throws AuthenticationException {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ManagerDTO input = mapper.readValue(request.getInputStream(), ManagerDTO.class);

            UsernamePasswordAuthenticationToken authRequest =
                    new UsernamePasswordAuthenticationToken(input.getManagerId(), input.getPw());

            return authenticationManager.authenticate(authRequest);

        } catch (IOException e) {
            throw new RuntimeException("로그인 JSON 파싱 실패", e);
        }
    }

    @Override
    protected void successfulAuthentication(HttpServletRequest request,
                                            HttpServletResponse response,
                                            FilterChain chain,
                                            Authentication authResult) throws IOException {

        PrincipalDetails pd = (PrincipalDetails) authResult.getPrincipal();

        String jwt = tokenService.createToken(pd);
        String fullToken = JwtProperties.TOKEN_PREFIX + jwt;

        response.addHeader(JwtProperties.HEADER_STRING, fullToken);

        response.setContentType("application/json;charset=UTF-8");
        new ObjectMapper().writeValue(response.getWriter(),
                Map.of("token", fullToken,
                        "managerId", pd.getUsername(),
                        "role", pd.getManager().getRole())
        );
    }
}
