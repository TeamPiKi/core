plugins {
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"
    kotlin("plugin.jpa") version "2.3.21"
    id("org.springframework.boot") version "4.1.2"
    id("io.spring.dependency-management") version "1.1.7"
    id("org.jlleitschuh.gradle.ktlint") version "12.1.2"
    id("com.google.protobuf") version "0.10.0"
}

ktlint {
    version.set("1.4.1")
}

group = "com.depromeet"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

repositories {
    mavenCentral()
    // 아래 두 라이브러리를 Maven Central 에 올리면 삭제
    maven("https://jitpack.io") {
        content { includeGroup("com.github.m-a-king") }
    }
}

// Spring Boot platform 은 testcontainers 2.x 를 관리하지만, 우리가 쓰는 junit-jupiter / mysql 모듈 이름은
// 1.21.x 가 마지막이다(2.x 는 testcontainers-mysql 처럼 접두 붙은 이름). 모듈 이름을 옮길 때까지 BOM 을 1.21.4 로 고정.
val testcontainersVersion = "1.21.4"
val awsSdkVersion = "2.44.11"

// Spring Boot BOM 이 protobuf 를 관리하지 않아 명시한다. protoc 도 같은 버전으로 맞춘다(생성 코드와 런타임의 호환).
val protobufVersion = "4.35.0"

// Spring Boot BOM 이 관리하지 않는다. 2.1.x 가 Boot 4.1 기준이라 Boot 마이너를 올릴 땐 이 라인도 함께 올린다.
val springModulithVersion = "2.1.2"

dependencyManagement {
    imports {
        mavenBom("org.testcontainers:testcontainers-bom:$testcontainersVersion")
        mavenBom("software.amazon.awssdk:bom:$awsSdkVersion")
        mavenBom("org.springframework.modulith:spring-modulith-bom:$springModulithVersion")
    }
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")

    implementation("com.google.protobuf:protobuf-java:$protobufVersion")
    implementation("com.google.protobuf:protobuf-java-util:$protobufVersion")

    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-mysql")
    runtimeOnly("com.mysql:mysql-connector-j")

    implementation("org.springframework.modulith:spring-modulith-events-api")
    runtimeOnly("org.springframework.modulith:spring-modulith-events-jdbc")
    runtimeOnly("org.springframework.modulith:spring-modulith-events-jackson")

    runtimeOnly("com.github.m-a-king:spring-modulith-events-redis:v0.1.0")
    implementation("com.github.m-a-king:spring-redis-streams:v0.1.0")

    // springdoc 은 Boot 마이너 버전마다 라인이 갈린다. Boot 를 올릴 땐 springdoc pom 의 parent(Boot) 버전으로 라인을 맞춘다.
    // Swagger UI 없이 /v3/api-docs 만 제공 (UI는 Stoplight Elements 사용)
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-api:3.2.0")

    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
    // Lettuce 의 TCP_USER_TIMEOUT 은 epoll 에서만 걸린다(RedisConfig). 배포 서버는 arm64, CI 는 x86_64.
    runtimeOnly("io.netty:netty-transport-native-epoll::linux-aarch_64")
    runtimeOnly("io.netty:netty-transport-native-epoll::linux-x86_64")

    // admin 백오피스 세션을 톰캣 메모리가 아니라 Redis 에 둔다(#885). 인메모리면 blue-green 배포로 컨테이너가
    // 교체될 때마다 세션이 통째로 사라져, AdminAccessFilter 가 404 를 내고 배포마다 Discord grant 링크를 다시 받아야 했다.
    // Redis 컨테이너는 앱 배포와 독립적으로 유지되므로 세션이 배포를 견딘다.
    // 세션에는 신원뿐 아니라 CSRF 토큰도 실려 있어(AdminCsrfPreloadInterceptor) 함께 영속된다.
    //
    // Spring Session 라이브러리(org.springframework.session:spring-session-data-redis)가 아니라 Boot 의 이 모듈을
    // 선언한다 — Boot 4 는 auto-configuration 을 기술별 모듈로 쪼갰고, 라이브러리만 넣으면 SessionRepository 빈이
    // 아예 만들어지지 않아 세션이 조용히 인메모리로 남는다. 이 모듈이 spring-boot-session·spring-session-data-redis 를
    // 함께 끌고 온다. 버전은 Spring Boot BOM 이 관리한다.
    implementation("org.springframework.boot:spring-boot-session-data-redis")

    // Discord 슬래시커맨드(admin 접근 #654) 인터랙션의 Ed25519 서명 검증용. raw 32B 공개키를 BouncyCastle 로 다룬다
    // (JDK EdEC raw-key 디코딩이 까다로움). Spring Boot BOM 미관리라 버전 명시(Maven Central 최신 안정).
    implementation("org.bouncycastle:bcprov-jdk18on:1.84")

    // admin 백오피스 SSR 뷰(로그인·관리 화면). #505 가 옛 dev 백오피스와 함께 제거했고, prod 운영 백오피스(#249)로 재도입.
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")

    // 알림 템플릿 플레이스홀더 치환 (StringSubstitutor). Spring Boot BOM 미관리라 버전 명시 (Maven Central 최신 안정).
    implementation("org.apache.commons:commons-text:1.15.0")

    // 출처 몰 표시명 fallback 유도 — InternetDomainName(Public Suffix List)로 host 의 등록 가능 도메인 첫 라벨을 뽑는다
    // (SourcePlatformFallback). firebase-admin 이 transitive 로 끌고 오지만 직접 사용하므로 명시 선언 —
    // 제공자가 Guava 를 떨구면 조용히 깨진다. Spring Boot BOM 미관리라 버전 명시 (Maven Central 최신 안정).
    implementation("com.google.guava:guava:33.6.0-jre")

    // SSRF IP-pin: 가드가 검증한 IP 로만 연결하도록 HttpClient5 의 DnsResolver 를 끼운다 (#440).
    // JDK HttpURLConnection 은 IP pin 시 TLS SNI·인증서를 수동 복구해야 해 깨지기 쉬운데(JDK-8144566 등), HttpClient5 는
    // IP 만 바꾸고 SNI·인증서·Host 헤더는 원 도메인을 유지한다. 버전은 Spring Boot BOM 관리(이미 transitive).
    implementation("org.apache.httpcomponents.client5:httpclient5")

    // 옵저버빌리티: Actuator 로 health/metrics 노출 + Micrometer Prometheus 레지스트리로
    // /actuator/prometheus 텍스트 포맷 export. 수집은 EC2 의 Grafana Alloy → Grafana Cloud (별도 PR).
    // 버전은 Spring Boot BOM 이 관리한다.
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("io.micrometer:micrometer-registry-prometheus")

    // 분산 추적: 요청마다 traceId/spanId 생성 → MDC·로그 correlation·응답 body(traceId) 노출 +
    // OTLP 로 export 해 Grafana Cloud Traces(Tempo)에서 trace waterfall·구간 latency 로 본다(#380). 버전은 BOM 관리.
    //
    // Spring Boot 4 는 autoconfigure 를 모듈로 쪼갰다(brave / opentelemetry 분리). tracing 코어만 있으면
    // NoopTracerAutoConfiguration 이 NOOP Tracer 를 등록해 traceId 가 비어 버린다. 실제 Tracer + export 엔 셋이 필요:
    //  - spring-boot-micrometer-tracing-opentelemetry: Spring Boot 의 OpenTelemetry autoconfig
    //  - micrometer-tracing-bridge-otel: micrometer Tracer ↔ OpenTelemetry 구현
    //  - opentelemetry-exporter-otlp: span 을 OTLP 로 export (endpoint 는 application.yml, 운영만 로컬 Alloy 로 보낸다)
    //
    // brave 가 아니라 OTel 을 택한 이유는 PR 본문 참고: 공식(Spring·Grafana)·업계 표준이고(Zipkin exporter 는 deprecate),
    // 우리 스택(Alloy = OTel Collector, Tempo = OTLP native)과 직결된다. 코드는 micrometer 추상(Tracer)에만
    // 의존해(brave 직접 import 0건) 브리지 교체에 애플리케이션·테스트 코드 변경이 없다.
    implementation("org.springframework.boot:spring-boot-micrometer-tracing-opentelemetry")
    implementation("io.micrometer:micrometer-tracing-bridge-otel")
    implementation("io.opentelemetry:opentelemetry-exporter-otlp")

    // JDBC 쿼리를 trace span 으로 계측 (DataSource proxy 자동 설정 → SQL 이 trace 의 한 구간으로 보인다).
    // Spring Boot BOM 미관리라 버전 명시(2.2.1, 현재 최신). 2.x 가 Boot 4 대응 라인이나(이슈 #78) 릴리스 노트가 호환을 명시하진 않아 부팅으로 검증한다.
    implementation("net.ttddyy.observation:datasource-micrometer-spring-boot:2.2.1")

    // 크롭한 상품 이미지를 S3 에 업로드 (#144). 버전은 BOM 이 관리.
    implementation("software.amazon.awssdk:s3")

    // FCM 푸시 (#242) — Firebase Admin SDK. Spring Boot BOM 미관리라 버전 명시 (Maven Central 최신 안정).
    // 자체 Jackson 2(com.fasterxml) 를 번들하나 우리 Jackson 3(tools.jackson)와 그룹이 달라 공존한다.
    implementation("com.google.firebase:firebase-admin:9.9.0")

    // JJWT - Jackson 2.x 와 3.x 는 그룹 ID 가 달라 공존 가능 (com.fasterxml vs tools.jackson)
    val jjwtVersion = "0.13.0"
    implementation("io.jsonwebtoken:jjwt-api:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-impl:$jjwtVersion")
    runtimeOnly("io.jsonwebtoken:jjwt-jackson:$jjwtVersion")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.security:spring-security-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:mysql")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict", "-Xannotation-default-target=param-property")
    }
}

// 정본이 소스 트리 밖이라 경로가 규약이다. 로컬은 infra 의 install.sh 가, CI 는 checkout 이 같은 자리에 놓는다.
protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:$protobufVersion"
    }
}

sourceSets {
    main {
        proto {
            srcDir("shared-infra/contracts")
        }
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
    // JDK 21+부터 동적 에이전트 로딩이 제한됨. Mockito(ByteBuddy)가 런타임에 에이전트를 붙이므로 명시적 허용 필요.
    jvmArgs("-XX:+EnableDynamicAgentLoading")
    // nginx 설정은 소스·리소스가 아니라 테스트가 파일로 읽는 자료다(NginxErrorPayloadTest). 입력으로 선언하지
    // 않으면 설정만 바뀐 변경에서 Gradle 이 테스트를 UP-TO-DATE 로 건너뛰어, 드리프트 가드가 조용히 꺼진다.
    inputs
        .files(fileTree("infra/nginx"))
        .withPropertyName("nginxConfigs")
        .withPathSensitivity(PathSensitivity.RELATIVE)
}

// Spring Boot 플러그인은 실행 가능한 boot jar 와 라이브러리용 plain jar 를 함께 만든다. 이 앱은 라이브러리로
// 쓰이지 않아 plain jar 가 불필요하고, build/libs 에 jar 가 2개면 배포·CI 의 `COPY build/libs/*.jar` 와
// 아티팩트 전달이 어느 jar 인지 모호해져 깨진다. plain jar 를 꺼 산출물을 boot jar 하나로 고정한다.
tasks.named("jar") {
    enabled = false
}
