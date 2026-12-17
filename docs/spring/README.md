# Spring 공식 문서 (RAG 원본)

챗봇이 근거로 쓰는 **Spring 공식 레퍼런스 문서 원본**(`.adoc`)이다. 우리 프로젝트가 쓰는 버전의 태그에서 그대로 받았고, **내용은 고치지 않았다.**

| 기술 | 버전(태그) | 파일 수 | 크기 | 다루는 내용 | 원본 저장소 |
|---|---|---|---|---|---|
| Spring Boot | 4.0.10 | 12 | 396 KB | 설정 · 프로필 · 로깅 · 자동 설정 · 데이터 접속 · 웹 · 액추에이터 · 테스트 | https://github.com/spring-projects/spring-boot |
| Spring Framework | 7.0.11 | 17 | 199 KB | 빈과 의존성 주입 · 검증 · 트랜잭션 · MVC 컨트롤러 · 예외 처리 · CORS | https://github.com/spring-projects/spring-framework |
| Spring Security | 7.0.9 | 14 | 389 KB | 필터 구조 · 인증 · 비밀번호 저장 · 세션 · 인가 · 메서드 보안 · JWT · CSRF · CORS | https://github.com/spring-projects/spring-security |
| Spring Data JPA | 4.0.9 | 7 | 63 KB | 시작하기 · 엔티티 저장 · 쿼리 메서드 · 트랜잭션 · Specification · 잠금 · 프로젝션 | https://github.com/spring-projects/spring-data-jpa |
| Spring Data Commons | 4.0.9 | 4 | 17 KB | Data JPA 문서가 끌어다 쓰는 공통 설명(프로젝션 · 스크롤) | https://github.com/spring-projects/spring-data-commons |

합계 54개 · 약 1066 KB · 받은 날 2026-12-15 (끼워 넣는 글 5개는 2026-12-17)

## 버전을 이렇게 고른 이유

`pom.xml`의 Spring Boot **4.0.10**이 함께 가져오는 버전에 맞췄다: Spring Framework 7.0.11 · Spring Security 7.0.9 · Spring Data JPA 4.0.9.

## 폴더 구조

```text
docs/spring/
├─ spring-boot/        원본의 reference/pages/ 아래 경로 그대로
├─ spring-framework/   원본의 ROOT/pages/ 아래 경로 그대로
├─ spring-security/    원본의 ROOT/pages/ 아래 경로 그대로 (partials/ 는 원본의 ROOT/partials/)
├─ spring-data-jpa/    원본의 ROOT/pages/ 아래 경로 그대로
├─ spring-data-commons/ 원본의 ROOT/pages/ 아래 경로 그대로
├─ manifest.json       파일별 기술 · 버전 · 원본 주소 · 크기 · 해시
└─ LICENSE-APACHE-2.0.txt
```

- 같은 이름의 파일(`architecture.adoc`, `index.adoc` 등)이 여러 개 있으므로, 적재할 때 `source` 이름표는 **`docs/spring` 아래 경로 전체**(`manifest.json`의 `path`)로 쓴다.
- `tech` · `version` 이름표 값은 `manifest.json`에서 읽으면 된다.
- 이 폴더는 클래스패스가 아니다. 적재 코드는 프로젝트 루트 기준 **파일 경로**로 읽는다.

## 알아 둘 점

- 문서는 **영어**다.
- `.adoc` 원본이라 `include::…[]` · `xref:…[]` · `[source,java]` · `{속성}` 같은 표시 글자가 그대로 들어 있다.
- `include::…[]`는 다른 글을 끼워 넣는 자리다. 적재하는 문서에 필요한 글 5개는 받아 두었고, 적재할 때 `AdocIncluder`가 끼워 넣는다. 예제 코드를 넣는 `include-code::…[]`의 파일은 이 폴더에 없다.
- 문서를 더하거나 뺄 때는 `manifest.json`도 같이 고친다. 버전이 섞이지 않게 **같은 태그**에서 받는다.
- 문서를 넣을(적재할) 때마다 임베딩 비용이 든다.

## 라이선스

다섯 저장소 모두 **Apache License 2.0**이다(`LICENSE-APACHE-2.0.txt`). 저작권은 원저작자에게 있으며, 파일별 원본 주소는 `manifest.json`의 `upstream`에 있다.

## 파일 목록

### Spring Boot 4.0.10

- `spring-boot/using/structuring-your-code.adoc` (2 KB)
- `spring-boot/using/auto-configuration.adoc` (3 KB)
- `spring-boot/using/spring-beans-and-dependency-injection.adoc` (1 KB)
- `spring-boot/features/spring-application.adoc` (28 KB)
- `spring-boot/features/external-config.adoc` (70 KB)
- `spring-boot/features/profiles.adoc` (7 KB)
- `spring-boot/features/logging.adoc` (36 KB)
- `spring-boot/data/sql.adoc` (27 KB)
- `spring-boot/web/servlet.adoc` (48 KB)
- `spring-boot/web/spring-security.adoc` (24 KB)
- `spring-boot/actuator/endpoints.adoc` (62 KB)
- `spring-boot/testing/spring-boot-applications.adoc` (81 KB)

### Spring Framework 7.0.11

- `spring-framework/core/beans/introduction.adoc` (2 KB)
- `spring-framework/core/beans/basics.adoc` (14 KB)
- `spring-framework/core/beans/dependencies/factory-collaborators.adoc` (21 KB)
- `spring-framework/core/beans/annotation-config/autowired.adoc` (14 KB)
- `spring-framework/core/beans/java/basic-concepts.adoc` (3 KB)
- `spring-framework/core/beans/classpath-scanning.adoc` (33 KB)
- `spring-framework/core/validation/beanvalidation.adoc` (13 KB)
- `spring-framework/data-access/transaction/declarative/annotations.adoc` (22 KB)
- `spring-framework/data-access/transaction/declarative/rolling-back.adoc` (8 KB)
- `spring-framework/data-access/transaction/declarative/tx-propagation.adoc` (4 KB)
- `spring-framework/web/webmvc-cors.adoc` (10 KB)
- `spring-framework/web/webmvc/mvc-ann-rest-exceptions.adoc` (8 KB)
- `spring-framework/web/webmvc/mvc-controller/ann-advice.adoc` (2 KB)
- `spring-framework/web/webmvc/mvc-controller/ann-exceptionhandler.adoc` (10 KB)
- `spring-framework/web/webmvc/mvc-controller/ann-methods/requestbody.adoc` (2 KB)
- `spring-framework/web/webmvc/mvc-controller/ann-methods/responseentity.adoc` (2 KB)
- `spring-framework/web/webmvc/mvc-controller/ann-requestmapping.adoc` (22 KB)

### Spring Security 7.0.9

- `spring-security/servlet/getting-started.adoc` (8 KB)
- `spring-security/servlet/architecture.adoc` (30 KB)
- `spring-security/servlet/authentication/architecture.adoc` (19 KB)
- `spring-security/servlet/authentication/passwords/index.adoc` (14 KB)
- `spring-security/servlet/authentication/passwords/dao-authentication-provider.adoc` (2 KB)
- `spring-security/servlet/authentication/passwords/user-details-service.adoc` (1 KB)
- `spring-security/servlet/authentication/session-management.adoc` (34 KB)
- `spring-security/features/authentication/password-storage.adoc` (27 KB)
- `spring-security/servlet/authorization/authorize-http-requests.adoc` (44 KB)
- `spring-security/servlet/authorization/method-security.adoc` (98 KB)
- `spring-security/servlet/oauth2/resource-server/jwt.adoc` (49 KB)
- `spring-security/servlet/exploits/csrf.adoc` (50 KB)
- `spring-security/servlet/integrations/cors.adoc` (5 KB)

### Spring Data JPA 4.0.9

- `spring-data-jpa/jpa/getting-started.adoc` (1 KB)
- `spring-data-jpa/jpa/entity-persistence.adoc` (3 KB)
- `spring-data-jpa/jpa/query-methods.adoc` (40 KB)
- `spring-data-jpa/jpa/transactions.adoc` (4 KB)
- `spring-data-jpa/jpa/specifications.adoc` (7 KB)
- `spring-data-jpa/jpa/locking.adoc` (1 KB)
- `spring-data-jpa/repositories/projections.adoc` (4 KB)

### Spring Data Commons 4.0.9 (Data JPA 문서에 끼워 넣는 글)

- `spring-data-commons/repositories/projections-intro.adoc` (1 KB)
- `spring-data-commons/repositories/projections-interface.adoc` (6 KB)
- `spring-data-commons/repositories/projections-class.adoc` (3 KB)
- `spring-data-commons/repositories/scrolling.adoc` (7 KB)

### Spring Security 7.0.9 (Security 문서에 끼워 넣는 글)

- `spring-security/partials/servlet/architecture/request-cache-continue.adoc` (1 KB)
