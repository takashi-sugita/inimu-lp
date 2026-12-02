package com.inimu.controller;

import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 画面ファイルは公開ディレクトリ外に置き、各URLへの認可を経由して返す。 */
@Controller
public class AdminPageController {
    @GetMapping("/admin/login")
    public ResponseEntity<Resource> login() {
        return page("login.html");
    }

    @GetMapping({"/admin/reservations", "/admin/reservations/{id}", "/admin/reservations/{id}/edit"})
    public ResponseEntity<Resource> reservations() {
        return page("reservations.html");
    }

    private ResponseEntity<Resource> page(String name) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.TEXT_HTML).body(new ClassPathResource("admin/" + name));
    }
}
