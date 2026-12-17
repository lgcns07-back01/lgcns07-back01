package com.inspirecamp7.techblog.global.security;

import static org.springframework.security.config.Customizer.withDefaults;
import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.pathPattern;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import com.inspirecamp7.techblog.global.security.handler.JwtAccessDeniedHandler;
import com.inspirecamp7.techblog.global.security.handler.JwtAuthenticationEntryPoint;
import com.inspirecamp7.techblog.global.security.jwt.JwtAuthenticationFilter;
import com.inspirecamp7.techblog.global.security.jwt.JwtTokenProvider;

import jakarta.servlet.DispatcherType;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

	@Bean
	public SecurityFilterChain securityFilterChain(
		HttpSecurity http, JwtTokenProvider tokenProvider, UserDetailsService userDetailsService,
		JwtAuthenticationEntryPoint entryPoint, JwtAccessDeniedHandler deniedHandler
	) throws Exception {
		RequestMatcher authEndpoints = new OrRequestMatcher(
			pathPattern(HttpMethod.POST, "/api/auth/signup"),
			pathPattern(HttpMethod.POST, "/api/auth/login")
		);
		// 서블릿 필터로 중복 등록되지 않도록 보안 체인에서만 생성한다.
		JwtAuthenticationFilter jwtFilter =
			new JwtAuthenticationFilter(tokenProvider, userDetailsService, entryPoint, authEndpoints);

		return http
			.cors(withDefaults())
			// 인증 정보는 쿠키나 세션 대신 Authorization 헤더로만 전달받는다.
			.csrf(AbstractHttpConfigurer::disable)
			.formLogin(AbstractHttpConfigurer::disable)
			.httpBasic(AbstractHttpConfigurer::disable)
			.logout(AbstractHttpConfigurer::disable)
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.exceptionHandling(exceptions -> exceptions
				.authenticationEntryPoint(entryPoint)
				.accessDeniedHandler(deniedHandler))
			.authorizeHttpRequests(requests -> requests
				.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
				.requestMatchers(authEndpoints).permitAll()
				.requestMatchers(HttpMethod.GET, "/api/posts", "/api/posts/{postId:[0-9]+}").permitAll()
				.requestMatchers(HttpMethod.GET, "/api/categories", "/api/categories/{categoryId:[0-9]+}").permitAll()
				.anyRequest().authenticated())
			.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
			.build();
	}

	@Bean
	public UrlBasedCorsConfigurationSource corsConfigurationSource(
		@Value("${app.cors.allowed-origins}") List<String> allowedOrigins
	) {
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(allowedOrigins);
		configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
		configuration.setAllowedHeaders(List.of(HttpHeaders.AUTHORIZATION, HttpHeaders.CONTENT_TYPE));
		configuration.setMaxAge(1800L);

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/api/**", configuration);
		return source;
	}

	@Bean
	public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
		return configuration.getAuthenticationManager();
	}

	@Bean
	public PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}
}
