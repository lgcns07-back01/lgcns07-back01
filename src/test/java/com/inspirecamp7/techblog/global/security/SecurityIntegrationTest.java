package com.inspirecamp7.techblog.global.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.ORIGIN;
import static org.springframework.http.HttpHeaders.WWW_AUTHENTICATE;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import javax.crypto.SecretKey;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.MethodArgumentNotValidException;

import com.inspirecamp7.techblog.domain.auth.controller.AuthController;
import com.inspirecamp7.techblog.domain.auth.service.AuthService;
import com.inspirecamp7.techblog.domain.user.controller.UserController;
import com.inspirecamp7.techblog.domain.user.entitiy.User;
import com.inspirecamp7.techblog.domain.user.entitiy.UserRole;
import com.inspirecamp7.techblog.domain.user.exception.UserErrorCode;
import com.inspirecamp7.techblog.domain.user.repository.UserRepository;
import com.inspirecamp7.techblog.domain.user.service.UserService;
import com.inspirecamp7.techblog.global.exception.CommonErrorCode;
import com.inspirecamp7.techblog.global.exception.ErrorCode;
import com.inspirecamp7.techblog.global.exception.resolver.ConstraintViolationErrorResolver;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetails;
import com.inspirecamp7.techblog.global.security.details.CustomUserDetailsService;
import com.inspirecamp7.techblog.global.security.exception.AuthErrorCode;
import com.inspirecamp7.techblog.global.security.handler.JwtAccessDeniedHandler;
import com.inspirecamp7.techblog.global.security.handler.JwtAuthenticationEntryPoint;
import com.inspirecamp7.techblog.global.security.handler.SecurityErrorResponseWriter;
import com.inspirecamp7.techblog.global.security.jwt.JwtTokenProvider;

import com.jayway.jsonpath.JsonPath;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

@WebMvcTest(controllers = {UserController.class, AuthController.class}, properties = {
	"jwt.secret=" + SecurityIntegrationTest.TEST_SECRET, "jwt.access-token-expiration=1800000",
	"CORS_ALLOWED_ORIGINS=http://localhost:3000,https://blog.example.org"
})
@Import({SecurityIntegrationTest.TestController.class, AuthService.class, UserService.class, SecurityConfig.class,
	JwtTokenProvider.class, CustomUserDetailsService.class, JwtAuthenticationEntryPoint.class,
	JwtAccessDeniedHandler.class, SecurityErrorResponseWriter.class, ConstraintViolationErrorResolver.class})
class SecurityIntegrationTest {

	static final String TEST_SECRET = "test-only-0123456789abcdefghijklmnopqrstuvwxyz-0123456789abcdefg";
	private static final SecretKey KEY = Keys.hmacShaKeyFor(TEST_SECRET.getBytes(StandardCharsets.UTF_8));
	private static final String EMAIL = "tester@example.org";
	private static final String SIGNUP_PATH = "/api/auth/signup";
	private static final String LOGIN_PATH = "/api/auth/login";
	private static final String ME_PATH = "/api/user/me";
	private static final String SIGNUP_JSON = """
		{"email":"tester@example.org","password":"test-password","nickname":"tester"}
		""";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JwtTokenProvider tokenProvider;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@MockitoBean
	private UserRepository userRepository;

	@ParameterizedTest
	@CsvSource({
		"http://localhost:3000, GET, /api/user/me",
		"https://blog.example.org, POST, /api/ai/chat",
		"http://localhost:3000, PUT, /api/posts/42",
		"http://localhost:3000, PATCH, /api/posts/42",
		"http://localhost:3000, DELETE, /api/posts/42"
	})
	void allowsPreflightBeforeJwtAuthentication(String origin, String method, String path) throws Exception {
		mvc.perform(options(path)
				.header(ORIGIN, origin)
				.header(ACCESS_CONTROL_REQUEST_METHOD, method)
				.header(ACCESS_CONTROL_REQUEST_HEADERS, "authorization, content-type"))
			.andExpect(status().isOk())
			.andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, origin))
			.andExpect(header().string(ACCESS_CONTROL_ALLOW_METHODS, containsString(method)))
			.andExpect(header().string(ACCESS_CONTROL_ALLOW_HEADERS, containsString("authorization")))
			.andExpect(header().string(ACCESS_CONTROL_ALLOW_HEADERS, containsString("content-type")))
			.andExpect(header().doesNotExist(ACCESS_CONTROL_ALLOW_CREDENTIALS));
		verifyNoInteractions(userRepository);
	}

	@Test
	void rejectsPreflightFromUnknownOrigin() throws Exception {
		mvc.perform(options(ME_PATH)
				.header(ORIGIN, "https://untrusted.example.org")
				.header(ACCESS_CONTROL_REQUEST_METHOD, "GET")
				.header(ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
			.andExpect(status().isForbidden())
			.andExpect(header().doesNotExist(ACCESS_CONTROL_ALLOW_ORIGIN));
	}

	@Test
	void allowedOriginCanReadAuthenticationErrorsButStillNeedsToken() throws Exception {
		assertError(mvc.perform(get(ME_PATH).header(ORIGIN, "http://localhost:3000")), AuthErrorCode.UNAUTHORIZED)
			.andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:3000"));
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void signupReturnsOnlyPublicUserFields(boolean includeInvalidToken) throws Exception {
		when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
			User user = invocation.getArgument(0);
			assertThat(passwordEncoder.matches("test-password", user.getPassword())).isTrue();
			ReflectionTestUtils.setField(user, "id", 42L);
			return user;
		});
		var request = post(SIGNUP_PATH).contentType(MediaType.APPLICATION_JSON).content(SIGNUP_JSON);
		if (includeInvalidToken) {
			request.header(AUTHORIZATION, "Bearer invalid");
		}

		mvc.perform(request)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$").value(aMapWithSize(1)))
			.andExpect(jsonPath("$.data").value(aMapWithSize(3)))
			.andExpect(jsonPath("$.data.id").value(42))
			.andExpect(jsonPath("$.data.email").value(EMAIL))
			.andExpect(jsonPath("$.data.nickname").value("tester"))
			.andExpect(jsonPath("$.data.password").doesNotExist());
	}

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void loginIssuesUsableToken(boolean includeInvalidToken) throws Exception {
		mockLoginUser();
		var request = post(LOGIN_PATH).contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"email":"tester@example.org","password":"test-password"}
				""");
		if (includeInvalidToken) {
			request.header(AUTHORIZATION, "Bearer invalid");
		}

		String response = mvc.perform(request)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").value(aMapWithSize(1)))
			.andExpect(jsonPath("$.data").value(aMapWithSize(5)))
			.andExpect(jsonPath("$.data.accessToken").isNotEmpty())
			.andExpect(jsonPath("$.data.accessTokenType").value("Bearer"))
			.andExpect(jsonPath("$.data.accessTokenExpirationTime").value(1800000))
			.andExpect(jsonPath("$.data.email").value(EMAIL))
            .andExpect(jsonPath("$.data.isAdmin").value(false))
			.andReturn().getResponse().getContentAsString();
		String token = JsonPath.read(response, "$.data.accessToken");
		mvc.perform(get("/api/test/protected").header(AUTHORIZATION, "Bearer " + token))
			.andExpect(status().isOk())
			.andExpect(content().string(EMAIL));
	}

    @Test
    void loginReturnsIsAdminTrueForAdmin() throws Exception {
        User admin = User.builder().email(EMAIL).nickname("tester")
                .password(passwordEncoder.encode("test-password")).build();
        ReflectionTestUtils.setField(admin, "role", UserRole.ADMIN);
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(admin));

        mvc.perform(post(LOGIN_PATH).contentType(MediaType.APPLICATION_JSON)
                        .content("""
					{"email":"tester@example.org","password":"test-password"}
					"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isAdmin").value(true));
        verify(userRepository).findByEmail(EMAIL);
    }

	@ParameterizedTest
	@ValueSource(booleans = {false, true})
	void invalidLoginReturnsSameError(boolean registered) throws Exception {
		if (registered) {
			mockLoginUser();
		}
		assertError(mvc.perform(post(LOGIN_PATH).contentType(MediaType.APPLICATION_JSON)
			.content("""
				{"email":"tester@example.org","password":"wrong-password"}
				""")), AuthErrorCode.INVALID_CREDENTIALS);
	}

	@Test
	void missingLoginFieldsReturnRequiredMessages() throws Exception {
		assertValidationErrors(LOGIN_PATH, "{}")
			.andExpect(jsonPath("$.errors").value(aMapWithSize(2)))
			.andExpect(jsonPath("$.errors.email").value("이메일을 입력해 주세요."))
			.andExpect(jsonPath("$.errors.password").value("비밀번호를 입력해 주세요."));
	}

	@Test
	void invalidLoginEmailReturnsOnlyEmailError() throws Exception {
		assertValidationErrors(LOGIN_PATH, """
			{"email":"invalid","password":"test-password"}
			""")
			.andExpect(jsonPath("$.errors").value(aMapWithSize(1)))
			.andExpect(jsonPath("$.errors.email").value("올바른 이메일 형식이 아닙니다."));
	}

	@Test
	void blankLoginPasswordReturnsOnlyPasswordError() throws Exception {
		assertValidationErrors(LOGIN_PATH, """
			{"email":"tester@example.org","password":" "}
			""")
			.andExpect(jsonPath("$.errors").value(aMapWithSize(1)))
			.andExpect(jsonPath("$.errors.password").value("비밀번호를 입력해 주세요."));
	}

	@Test
	void malformedLoginJsonOmitsFieldErrors() throws Exception {
		assertError(mvc.perform(post(LOGIN_PATH).contentType(MediaType.APPLICATION_JSON)
			.content("{")), CommonErrorCode.INVALID_REQUEST);
		verifyNoInteractions(userRepository);
	}

	private void mockLoginUser() {
		User user = User.builder().email(EMAIL).nickname("tester")
			.password(passwordEncoder.encode("test-password")).build();
		when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
	}

	@ParameterizedTest
	@ValueSource(strings = {"/api/user", ME_PATH, SIGNUP_PATH, LOGIN_PATH, "/api/auth/other",
		"/api/test/protected", "/error"})
	void allGetRequestsRequireAuthentication(String path) throws Exception {
		assertError(mvc.perform(get(path)), AuthErrorCode.UNAUTHORIZED)
			.andExpect(header().string(WWW_AUTHENTICATE, "Bearer"));
	}

	@Test
	void otherPostsRequireAuthentication() throws Exception {
		assertError(mvc.perform(post("/api/user")), AuthErrorCode.UNAUTHORIZED);
		assertError(mvc.perform(post("/api/auth/other")), AuthErrorCode.UNAUTHORIZED);
	}

	@ParameterizedTest
	@CsvSource({"USER, false", "ADMIN, true"})
	void meReturnsAuthenticatedUserProfile(UserRole role, boolean expectedAdmin) throws Exception {
		User user = mockUser();
		ReflectionTestUtils.setField(user, "role", role);
		when(userRepository.findById(42L)).thenReturn(Optional.of(user));

		mvc.perform(get(ME_PATH).header(AUTHORIZATION, bearer()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$").value(aMapWithSize(1)))
			.andExpect(jsonPath("$.data").value(aMapWithSize(4)))
			.andExpect(jsonPath("$.data.id").value(42))
			.andExpect(jsonPath("$.data.email").value(EMAIL))
			.andExpect(jsonPath("$.data.nickname").value("tester"))
			.andExpect(jsonPath("$.data.isAdmin").value(expectedAdmin));
	}

	@Test
	void meReturnsNotFoundWhenUserDisappearsAfterAuthentication() throws Exception {
		mockUser();
		when(userRepository.findById(42L)).thenReturn(Optional.empty());

		assertError(mvc.perform(get(ME_PATH).header(AUTHORIZATION, bearer())), UserErrorCode.USER_NOT_FOUND);
	}

	@Test
	void validTokenLoadsUserOnceAndDoesNotPersistCredentialsOrSession() throws Exception {
		mockUser();
		mvc.perform(get("/api/test/protected").header(AUTHORIZATION, bearer()))
			.andExpect(status().isOk())
			.andExpect(content().string(EMAIL))
			.andExpect(result -> assertThat(result.getRequest().getSession(false)).isNull());
		verify(userRepository).findByEmail(EMAIL);
		assertError(mvc.perform(get("/api/test/protected")), AuthErrorCode.UNAUTHORIZED);
	}

	@Test
	void missingUserIsAnInvalidToken() throws Exception {
		assertError(mvc.perform(get("/api/test/protected").header(AUTHORIZATION, bearer())), AuthErrorCode.INVALID_TOKEN);
	}

	@Test
	void methodSecurityDeniesInsufficientAuthorities() throws Exception {
		mockUser();
		assertError(mvc.perform(get("/api/admin").header(AUTHORIZATION, bearer())), AuthErrorCode.ACCESS_DENIED);
	}

	@Test
	void expiredTokenHasItsOwnErrorCode() throws Exception {
		String expired = Jwts.builder().subject(EMAIL).expiration(Date.from(Instant.now().minusSeconds(60)))
			.signWith(KEY, Jwts.SIG.HS256).compact();
		assertError(mvc.perform(get("/api/test/protected").header(AUTHORIZATION, "Bearer " + expired)),
			AuthErrorCode.EXPIRED_TOKEN);
		verifyNoInteractions(userRepository);
	}

	@Test
	void rejectsInvalidSignatureAlgorithmOrRequiredClaimsBeforeLookup() throws Exception {
		Date expiry = Date.from(Instant.now().plusSeconds(60));
		String wrongKey = Jwts.builder().subject(EMAIL).expiration(expiry)
			.signWith(Jwts.SIG.HS256.key().build()).compact();
		String wrongAlgorithm = Jwts.builder().subject(EMAIL).expiration(expiry).signWith(KEY, Jwts.SIG.HS384).compact();
		String noSubject = Jwts.builder().expiration(expiry).signWith(KEY, Jwts.SIG.HS256).compact();
		String noExpiry = Jwts.builder().subject(EMAIL).signWith(KEY, Jwts.SIG.HS256).compact();

		for (String token : new String[] {wrongKey, wrongAlgorithm, noSubject, noExpiry, "invalid", ""}) {
			assertError(mvc.perform(get("/api/test/protected").header(AUTHORIZATION, "Bearer " + token)),
				AuthErrorCode.INVALID_TOKEN)
				.andExpect(header().string(WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""));
		}
		verifyNoInteractions(userRepository);
	}

	@Test
	void duplicateHeadersAreRejected() throws Exception {
		assertError(mvc.perform(get("/api/test/protected").header(AUTHORIZATION, bearer(), bearer())),
			AuthErrorCode.INVALID_TOKEN);
		verifyNoInteractions(userRepository);
	}

	@ParameterizedTest
	@ValueSource(strings = {"{}", """
		{"email":" ", "password":" ", "nickname":" "}
		"""})
	void signupPrioritizesRequiredFieldMessages(String request) throws Exception {
		assertValidationErrors(SIGNUP_PATH, request)
			.andExpect(jsonPath("$.errors").value(aMapWithSize(3)))
			.andExpect(jsonPath("$.errors.email").value("이메일을 입력해 주세요."))
			.andExpect(jsonPath("$.errors.password").value("비밀번호를 입력해 주세요."))
			.andExpect(jsonPath("$.errors.nickname").value("닉네임을 입력해 주세요."));
	}

	@Test
	void signupReturnsOnlyInvalidFieldsWithoutEchoingInput() throws Exception {
		assertValidationErrors(SIGNUP_PATH, """
			{"email":"invalid-email","password":"secret","nickname":"tester"}
			""")
			.andExpect(jsonPath("$.errors").value(aMapWithSize(2)))
			.andExpect(jsonPath("$.errors.email").value("올바른 이메일 형식이 아닙니다."))
                .andExpect(jsonPath("$.errors.password").value("비밀번호는 8자 이상 72자 이하여야 합니다."))
			.andExpect(jsonPath("$.errors.nickname").doesNotExist())
			.andExpect(result -> assertThat(result.getResponse().getContentAsString())
				.doesNotContain("secret", "invalid-email"));
	}

	@Test
	void signupReportsNicknameLengthLimit() throws Exception {
		assertValidationErrors(SIGNUP_PATH, SIGNUP_JSON.replace("\"tester\"", "\"" + "가".repeat(33) + "\""))
			.andExpect(jsonPath("$.errors").value(aMapWithSize(1)))
			.andExpect(jsonPath("$.errors.nickname").value("닉네임은 32자 이하여야 합니다."));
	}

	@Test
	void malformedSignupRequestsOmitFieldErrors() throws Exception {
		assertError(mvc.perform(post(SIGNUP_PATH)
			.contentType(MediaType.APPLICATION_JSON).content("{")), CommonErrorCode.INVALID_REQUEST);
		assertError(mvc.perform(post(SIGNUP_PATH)
			.contentType(MediaType.TEXT_PLAIN).content(SIGNUP_JSON)), CommonErrorCode.UNSUPPORTED_MEDIA_TYPE);
	}

	@Test
	void signupReturnsDuplicateEmailConflict() throws Exception {
		when(userRepository.existsByEmail(EMAIL)).thenReturn(true);

		assertError(mvc.perform(post(SIGNUP_PATH)
			.contentType(MediaType.APPLICATION_JSON).content(SIGNUP_JSON)), UserErrorCode.DUPLICATE_EMAIL);
	}

	@Test
	void signupReturnsDuplicateNicknameConflict() throws Exception {
		when(userRepository.existsByNickname("tester")).thenReturn(true);

		assertError(mvc.perform(post(SIGNUP_PATH)
			.contentType(MediaType.APPLICATION_JSON).content(SIGNUP_JSON)), UserErrorCode.DUPLICATE_NICKNAME);
	}

	@Test
	void unexpectedErrorsReturnOnlyPublicCodeAndMessage() throws Exception {
		when(userRepository.existsByEmail(EMAIL)).thenThrow(new IllegalStateException("internal details"));

		assertError(mvc.perform(post(SIGNUP_PATH)
			.contentType(MediaType.APPLICATION_JSON).content(SIGNUP_JSON)), CommonErrorCode.INTERNAL_SERVER_ERROR);
	}

	@Test
	void mvcPreservesNotFoundAndMethodNotAllowed() throws Exception {
		mockUser();
		assertError(mvc.perform(get("/api/missing").header(AUTHORIZATION, bearer())), CommonErrorCode.NOT_FOUND);
		assertError(mvc.perform(post("/api/test/protected").header(AUTHORIZATION, bearer())), CommonErrorCode.METHOD_NOT_ALLOWED)
			.andExpect(header().exists("Allow"));
	}

	private User mockUser() {
		User user = User.builder().email(EMAIL).password("password-hash").nickname("tester").build();
		ReflectionTestUtils.setField(user, "id", 42L);
		when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user));
		return user;
	}

	private String bearer() {
		return "Bearer " + tokenProvider.createAccessToken(EMAIL);
	}

	private ResultActions assertValidationErrors(String path, String request) throws Exception {
		ResultActions result = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(request));
		verifyNoInteractions(userRepository);
		return assertErrorEnvelope(result, CommonErrorCode.INVALID_REQUEST)
			.andExpect(jsonPath("$").value(aMapWithSize(3)))
			.andExpect(response -> assertThat(response.getResolvedException())
				.isInstanceOf(MethodArgumentNotValidException.class));
	}

	private ResultActions assertError(ResultActions result, ErrorCode error) throws Exception {
		return assertErrorEnvelope(result, error).andExpect(jsonPath("$").value(aMapWithSize(2)));
	}

	private ResultActions assertErrorEnvelope(ResultActions result, ErrorCode error) throws Exception {
		return result.andExpect(status().is(error.getStatus().value()))
			.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
			.andExpect(jsonPath("$.code").value(error.getCode()))
			.andExpect(jsonPath("$.message").value(error.getMessage()))
            .andExpect(jsonPath("$.data").doesNotExist());
	}

	@RestController
	static class TestController {

		@GetMapping("/api/test/protected")
		@PreAuthorize("hasRole('USER')")
		public String posts(@AuthenticationPrincipal CustomUserDetails user) {
			assertThat(user.getPassword()).isNull();
			return user.getUsername();
		}

		@GetMapping("/api/admin")
		@PreAuthorize("hasRole('ADMIN')")
		public void admin() {
		}
	}
}
