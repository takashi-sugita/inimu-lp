package com.inimu.controller;

import com.inimu.dto.CsrfResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** fetchが更新系リクエストで送信するCSRFトークンを取得する。 */
@RestController
public class CsrfController {
    @GetMapping("/api/csrf")
    public CsrfResponse csrf(CsrfToken token) {
        return new CsrfResponse(token.getToken(), token.getHeaderName());
    }
}
