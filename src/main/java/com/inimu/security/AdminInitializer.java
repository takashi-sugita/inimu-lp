package com.inimu.security;

import com.inimu.entity.Admin;
import com.inimu.mapper.AdminMapper;
import com.inimu.validation.AdminCredentialsValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 管理者が存在しないDBだけに環境変数から初期アカウントを登録する。 */
@Component
public class AdminInitializer implements ApplicationRunner {
    private final AdminMapper admins;
    private final PasswordEncoder encoder;
    private final AdminCredentialsValidator validator;
    private final String username;
    private final String password;

    public AdminInitializer(AdminMapper admins, PasswordEncoder encoder, AdminCredentialsValidator validator,
            @Value("${ADMIN_USERNAME:}") String username, @Value("${ADMIN_PASSWORD:}") String password) {
        this.admins = admins;
        this.encoder = encoder;
        this.validator = validator;
        this.username = username;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (admins.countAll() != 0) return;
        validator.validate(username, password);
        Admin admin = new Admin();
        admin.setUsername(username);
        admin.setPasswordHash(encoder.encode(password));
        admin.setRole("ROLE_ADMIN");
        admin.setEnabled(true);
        admins.insert(admin);
    }
}
