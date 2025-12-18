package com.erp.controller;

import com.erp.auth.PrincipalDetails;
import com.erp.dto.ManagerDTO;
import com.erp.dto.StoreDTO;
import com.erp.service.StoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class AuthRestController {

    private final StoreService storeService;

    @GetMapping("/me")
    public ResponseEntity<?> me(@AuthenticationPrincipal PrincipalDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(401).body(Map.of("message", "UNAUTHORIZED"));
        }

        ManagerDTO m = principal.getManager();
        StoreDTO s = principal.getStore();

        // STORE 계정인데 principal.store가 비어있으면 DB에서 보강
        if (s == null && "ROLE_STORE".equals(m.getRole())) {
            s = storeService.getStore(m.getManagerId());
        }

        Map<String, Object> body = new HashMap<>();
        body.put("managerId", m.getManagerId());
        body.put("managerName", m.getManagerName());
        body.put("role", m.getRole());

        if (s != null) {
            body.put("storeNo", s.getStoreNo());
            body.put("storeName", s.getStoreName());
        }

        return ResponseEntity.ok(body);
    }
}
