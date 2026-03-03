import org.springframework.boot.gradle.tasks.run.BootRun

plugins {
  id("org.springframework.boot") version "3.3.2"
  id("io.spring.dependency-management") version "1.1.6"
  java
  application
}

java { toolchain { languageVersion.set(JavaLanguageVersion.of(17)) } }
repositories { mavenCentral() }

dependencies {
  implementation("org.springframework.boot:spring-boot-starter-web")
  implementation("org.springframework.boot:spring-boot-starter-data-jpa")
  implementation("org.springframework.boot:spring-boot-starter-security")
  implementation("org.springframework.boot:spring-boot-starter-webflux")
  implementation("org.springframework.boot:spring-boot-starter-validation")
  implementation("org.springframework.boot:spring-boot-starter-cache")
  // Enable @EnableRetry and proxying support with minimal scope impact
  implementation("org.springframework.retry:spring-retry:2.0.6")
  implementation("org.springframework.boot:spring-boot-starter-aop")
  implementation("com.fasterxml.jackson.core:jackson-databind:2.17.2")
  implementation("org.apache.commons:commons-lang3:3.14.0")
  compileOnly("org.projectlombok:lombok:1.18.30")
  annotationProcessor("org.projectlombok:lombok:1.18.30")
  runtimeOnly("com.h2database:h2")
  testImplementation("org.springframework.boot:spring-boot-starter-test")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.withType<Test> { useJUnitPlatform() }

// Ensure UTF-8 source encoding for all Java compilation
tasks.withType<JavaCompile> {
  options.encoding = "UTF-8"
}

application {
  mainClass.set("com.project.ProjectApplication")
}

tasks.named<BootRun>("bootRun") {
  val portFromGradle = project.findProperty("serverPort") as String?
  val fallbackPort = System.getenv("SERVER_PORT")
  systemProperty("server.port", portFromGradle ?: fallbackPort ?: "8080")
}
