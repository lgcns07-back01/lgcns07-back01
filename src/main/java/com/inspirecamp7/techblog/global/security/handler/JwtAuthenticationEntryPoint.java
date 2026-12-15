package com.inspirecamp7.techblog.global.security.handler;

import java.io.IOException;

import org.springframework.http.HttpHeaders;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import com.inspirecamp7.techblog.global.security.exception.AuthErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

	private final SecurityErrorResponseWriter responseWriter;

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
		throws IOException {
		respond(response, AuthErrorCode.UNAUTHORIZED);
	}

	public void respond(HttpServletResponse response, AuthErrorCode errorCode) throws IOException {
		String challenge = errorCode == AuthErrorCode.UNAUTHORIZED ? "Bearer" : "Bearer error=\"invalid_token\"";
		response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
		responseWriter.write(response, errorCode);
	}
}
