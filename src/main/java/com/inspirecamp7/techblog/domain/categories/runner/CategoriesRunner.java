package com.inspirecamp7.techblog.domain.categories.runner; // 실제 패키지 경로에 맞게 조정

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.inspirecamp7.techblog.domain.categories.entity.Category;
import com.inspirecamp7.techblog.domain.categories.repository.CategoryRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class CategoriesRunner implements CommandLineRunner {

	private static final List<String> DOC_SLUGS = List.of(
		"endpoints",
		"sql",
		"external-config",
		"logging",
		"profiles",
		"spring-application",
		"spring-boot-applications",
		"auto-configuration",
		"spring-beans-and-dependency-injection",
		"structuring-your-code",
		"servlet",
		"spring-security",
		"projections-class",
		"projections-interface",
		"projections-intro",
		"scrolling",
		"entity-persistence",
		"getting-started",
		"locking",
		"query-methods",
		"specifications",
		"transactions",
		"projections",
		"autowired",
		"basics",
		"classpath-scanning",
		"factory-collaborators",
		"introduction",
		"basic-concepts",
		"beanvalidation",
		"annotations",
		"rolling-back",
		"tx-propagation",
		"mvc-ann-rest-exceptions",
		"ann-advice",
		"ann-exceptionhandler",
		"requestbody",
		"responseentity",
		"ann-requestmapping",
		"webmvc-cors",
		"password-storage",
		"request-cache-continue",
		"architecture",
		"dao-authentication-provider",
		"index",
		"user-details-service",
		"session-management",
		"authorize-http-requests",
		"method-security",
		"csrf",
		"cors",
		"jwt"
	);

	// Title Case 예외(약어·프레임워크 표기 고정)
	private static final Map<String, String> SPECIAL_TOKENS = Map.ofEntries(
		Map.entry("sql", "SQL"),
		Map.entry("mvc", "MVC"),
		Map.entry("dao", "DAO"),
		Map.entry("csrf", "CSRF"),
		Map.entry("cors", "CORS"),
		Map.entry("jwt", "JWT"),
		Map.entry("ann", "Annotation"),
		Map.entry("tx", "TX"),
		Map.entry("spring", "Spring"),
		Map.entry("webmvc", "WebMVC"),
		Map.entry("beanvalidation", "Bean Validation"),
		Map.entry("requestbody", "RequestBody"),
		Map.entry("responseentity", "ResponseEntity")
	);

	// 영문 Title Case에서 소문자로 유지할 접속사·전치사(문장 시작/끝 제외)
	private static final Set<String> MINOR_WORDS = Set.of("and", "or", "of", "the", "in", "to", "for");

	private final CategoryRepository categoryRepository;

	@Override
	@Transactional
	public void run(String... args) {
		if (categoryRepository.count() > 0) {
			return;
		}

		Set<String> uniqueNames = new LinkedHashSet<>();
		for (String slug : DOC_SLUGS) {
			uniqueNames.add(toTitleCase(slug));
		}

		List<Category> categories = uniqueNames.stream()
			.map(name -> Category.builder().name(name).build())
			.toList();

		categoryRepository.saveAll(categories);
	}

	private String toTitleCase(String slug) {
		String[] parts = slug.split("-");
		StringBuilder sb = new StringBuilder();

		for (int i = 0; i < parts.length; i++) {
			String token = parts[i].toLowerCase();
			if (token.isBlank()) {
				continue;
			}

			String formatted;
			if (SPECIAL_TOKENS.containsKey(token)) {
				formatted = SPECIAL_TOKENS.get(token);
			} else if (i > 0 && i < parts.length - 1 && MINOR_WORDS.contains(token)) {
				formatted = token;
			} else {
				formatted = Character.toUpperCase(token.charAt(0)) + token.substring(1);
			}

			if (!sb.isEmpty()) {
				sb.append(' ');
			}
			sb.append(formatted);
		}
		return sb.toString();
	}
}