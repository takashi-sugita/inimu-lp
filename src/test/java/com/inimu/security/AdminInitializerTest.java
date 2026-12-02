package com.inimu.security;

import com.inimu.entity.Admin;
import com.inimu.exception.BusinessValidationException;
import com.inimu.mapper.AdminMapper;
import com.inimu.validation.AdminCredentialsValidator;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminInitializerTest {
    @Test
    void createsHashedAdminOnlyWhenNoAccountExists() {
        AdminMapper admins = mock(AdminMapper.class);
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        AdminInitializer initializer = new AdminInitializer(admins, encoder, new AdminCredentialsValidator(), "demo", "test-only-password");
        initializer.run(null);
        ArgumentCaptor<Admin> saved = ArgumentCaptor.forClass(Admin.class);
        verify(admins).insert(saved.capture());
        assertThat(saved.getValue().getUsername()).isEqualTo("demo");
        assertThat(encoder.matches("test-only-password", saved.getValue().getPasswordHash())).isTrue();
        assertThat(saved.getValue().getRole()).isEqualTo("ROLE_ADMIN");
        when(admins.countAll()).thenReturn(1L);
        initializer.run(null);
        verify(admins, times(1)).insert(any());
    }

    @Test
    void invalidCredentialsDoNotCreateAccount() {
        AdminMapper admins = mock(AdminMapper.class);
        AdminInitializer initializer = new AdminInitializer(admins, new BCryptPasswordEncoder(), new AdminCredentialsValidator(), "demo", "あ".repeat(25));
        assertThatThrownBy(() -> initializer.run(null)).isInstanceOf(BusinessValidationException.class);
        verify(admins, never()).insert(any());
    }
}
