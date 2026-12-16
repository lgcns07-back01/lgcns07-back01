package com.inspirecamp7.techblog.global.security;

import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.pathPattern;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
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
                pathPattern(HttpMethod.POST, "/api/user"),
                pathPattern(HttpMethod.POST, "/api/auth/login")
        );
        RequestMatcher publicEndpoints = new OrRequestMatcher(
                authEndpoints,
                pathPattern("/api/ai/**")
        );

        // 서블릿 필터로 중복 등록되지 않도록 보안 체인에서만 생성한다.
        JwtAuthenticationFilter jwtFilter =
                new JwtAuthenticationFilter(tokenProvider, userDetailsService, entryPoint, publicEndpoints);

        return http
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
                        .requestMatchers("/api/ai/**").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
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