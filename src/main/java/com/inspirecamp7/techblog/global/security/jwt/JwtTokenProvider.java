package com.inspirecamp7.techblog.global.security.jwt;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.time.Instant;

import javax.crypto.SecretKey;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.SecureDigestAlgorithm;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.io.Decoders;

import javax.crypto.SecretKey;

/**
 * JWT 생성 및 검증
 */

@Component

public class JwtTokenProvider {
	private static final SecureDigestAlgorithm<SecretKey, SecretKey> ALGORITHM = Jwts.SIG.HS256;
	private final SecretKey secretKey;
	private final long accessTokenExpiration;

	public JwtTokenProvider(
		@Value("${jwt.secret}")
		String secretKey,
		@Value("${jwt.access-token-expiration}")
		long accessTokenExpiration

		// validateToken이 없는 이유 parseSignedClaims()에서 서명 검증과 만료 시간 검증을 수행함. JJWT 공식 문서 (https://github.com/jwtk/jjwt#reading-a-jws)
	) {
		this.secretKey = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
		this.accessTokenExpiration = accessTokenExpiration;
	}

	public String createAccessToken(String userName) {
		Date expireDate = Date.from(Instant.now().plusMillis(accessTokenExpiration));

		return Jwts.builder()
			.subject(userName)
			.expiration(expireDate)
			.issuedAt(new Date())
			.signWith(secretKey, ALGORITHM)
			.compact();
	}
	private Claims parseClaims(String token) {
		return Jwts.parser()
			.verifyWith(secretKey)
			.build()
			.parseSignedClaims(token)
			.getPayload();
	}

	/**
	 *
	 * @param token
	 * @return Email 유저 식별자
	 */
	public String getUsername(String token) {
		return parseClaims(token).getSubject();
	}

}
