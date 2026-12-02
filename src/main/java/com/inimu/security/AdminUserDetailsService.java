package com.inimu.security;

import com.inimu.entity.Admin;
import com.inimu.mapper.AdminMapper;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/** 有効な管理者のみを認証対象として取得する。 */
@Service
public class AdminUserDetailsService implements UserDetailsService {
    private final AdminMapper admins;

    public AdminUserDetailsService(AdminMapper admins) { this.admins = admins; }

    @Override
    public UserDetails loadUserByUsername(String username) {
        Admin admin = admins.findByUsername(username);
        if (admin == null) throw new UsernameNotFoundException("認証に失敗しました。");
        return User.withUsername(admin.getUsername()).password(admin.getPasswordHash())
                .authorities(admin.getRole()).build();
    }
}
