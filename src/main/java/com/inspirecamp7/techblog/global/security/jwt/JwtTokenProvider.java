package com.inspirecamp7.techblog.global.security.jwt;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.MacAlgorithm;

@Component
public class JwtTokenProvider {

	private static final MacAlgorithm ALGORITHM = Jwts.SIG.HS256;
	private final SecretKey secretKey;
	private final JwtParser parser;
	private final long accessTokenExpiration;

	public JwtTokenProvider(
		@Value("${jwt.secret}") String secretKey,
		@Value("${jwt.access-token-expiration}") long accessTokenExpiration
	) {
		this.secretKey = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
		this.parser = Jwts.parser()
			.verifyWith(this.secretKey)
			.sig().clear().add(ALGORITHM).and()
			.build();
		this.accessTokenExpiration = accessTokenExpiration;
	}

	public String createAccessToken(String username) {
		Instant now = Instant.now();
		return Jwts.builder()
			.subject(username)
			.issuedAt(Date.from(now))
			.expiration(Date.from(now.plusMillis(accessTokenExpiration)))
			.signWith(secretKey, ALGORITHM)
			.compact();
	}

	private Claims parseClaims(String token) {
		try {
			return parser.parseSignedClaims(token).getPayload();
		} catch (IllegalArgumentException ex) {
			throw new MalformedJwtException("잘못된 토큰 형식입니다.", ex);
		}
	}

	public String getUsername(String token) {
		Claims claims = parseClaims(token);
		String username = claims.getSubject();
		if (!StringUtils.hasText(username) || claims.getExpiration() == null) {
			throw new MalformedJwtException("토큰에 사용자 또는 만료 시간이 없습니다.");
		}
		return username;
	}

	public Long getAccessTokenExpirationTime() {
		return accessTokenExpiration;
	}
}
