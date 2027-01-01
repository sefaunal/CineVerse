package com.sefaunal.cineverse.auth;

import com.sefaunal.cineverse.user.Role;
import com.sefaunal.cineverse.user.User;
import com.sefaunal.cineverse.user.UserStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/** The user of a session, stored there without the password hash ({@link #withoutPassword()}). */
public record CurrentUser(String id, String username, String password, Role role, UserStatus status,
                          int credentialsVersion)
        implements UserDetails {

    static CurrentUser of(User user) {
        return new CurrentUser(user.id(), user.username(), user.passwordHash(), user.role(), user.status(),
                user.credentialsVersion());
    }

    CurrentUser withoutPassword() {
        return new CurrentUser(id, username, null, role, status, credentialsVersion);
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public boolean isAccountNonLocked() {
        return status != UserStatus.BANNED;
    }

    @Override
    public boolean isEnabled() {
        return status == UserStatus.ACTIVE;
    }

    @Override
    public String toString() {
        return "CurrentUser[id=" + id + "]";
    }
}
