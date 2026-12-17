package com.inspirecamp7.techblog.global.security.details;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import com.inspirecamp7.techblog.domain.user.entitiy.UserRole;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.inspirecamp7.techblog.domain.user.entitiy.User;

import lombok.Getter;

public class CustomUserDetails implements UserDetails, CredentialsContainer {

	@Getter
	private final Long id;

	private final String email;

    @Getter
    private final UserRole role;

	private @Nullable String password;

	private final List<GrantedAuthority> authorities;

	public CustomUserDetails(User user) {
		this.id = user.getId();
		this.email = user.getEmail();
        this.role = user.getRole();
		this.password = user.getPassword();
		this.authorities = List.of(
			new SimpleGrantedAuthority("ROLE_" + user.getRole().name())
		);
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return authorities;
	}

	@Override
	public @Nullable String getPassword() {
		return password;
	}

	@Override
	public String getUsername() {
		return email;
	}

	@Override
	public void eraseCredentials() {
		this.password = null;
	}
}
