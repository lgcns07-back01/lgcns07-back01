package com.inspirecamp7.techblog.global.security.jwt;

import java.io.IOException;
import java.util.Enumeration;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import com.inspirecamp7.techblog.global.security.exception.AuthErrorCode;
import com.inspirecamp7.techblog.global.security.handler.JwtAuthenticationEntryPoint;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtTokenProvider jwtTokenProvider;
	private final UserDetailsService userDetailsService;
	private final JwtAuthenticationEntryPoint entryPoint;
	private final RequestMatcher authEndpoints;

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return authEndpoints.matches(request);
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
		FilterChain filterChain) throws ServletException, IOException {

		if (SecurityContextHolder.getContext().getAuthentication() == null) {
			try {
				String token = resolveToken(request);
				if (token != null) {
					authenticate(jwtTokenProvider.getUsername(token));
				}
			} catch (ExpiredJwtException ex) {
				reject(response, AuthErrorCode.EXPIRED_TOKEN);
				return;
			} catch (JwtException | UsernameNotFoundException ex) {
				reject(response, AuthErrorCode.INVALID_TOKEN);
				return;
			}
		}
		filterChain.doFilter(request, response);
	}

	private @Nullable String resolveToken(HttpServletRequest request) {
		Enumeration<String> headers = request.getHeaders(HttpHeaders.AUTHORIZATION);
		if (!headers.hasMoreElements()) {
			return null;
		}
		String header = headers.nextElement();
		if (headers.hasMoreElements() || header.equalsIgnoreCase("Bearer")) {
			throw new MalformedJwtException("잘못된 Authorization 헤더입니다.");
		}
		if (!header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
			return null;
		}
		return header.substring(BEARER_PREFIX.length()).strip();
	}

	private void authenticate(String username) {
		UserDetails user = userDetailsService.loadUserByUsername(username);
		UsernamePasswordAuthenticationToken authentication =
			UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
		authentication.eraseCredentials();

		SecurityContext context = SecurityContextHolder.createEmptyContext();
		context.setAuthentication(authentication);
		SecurityContextHolder.setContext(context);
	}

	private void reject(HttpServletResponse response, AuthErrorCode errorCode) throws IOException {
		SecurityContextHolder.clearContext();
		entryPoint.respond(response, errorCode);
	}
}
