plugins {
    java
    alias(libs.plugins.springBoot)
}

description = "실행 가능한 애플리케이션 — 최종 조립, verify() 테스트, 스케줄링 활성화"

dependencies {
    implementation(project(":api:common-api"))
    implementation(project(":api:admin-api"))
    implementation(project(":api:app-api"))
    implementation(project(":api:ai-api"))
    implementation(project(":gateway:auth"))
    implementation(project(":gateway:logging"))
    implementation(project(":gateway:ratelimit"))
    implementation(project(":infrastructure:db"))
    implementation(project(":infrastructure:client"))
    implementation(project(":infrastructure:outbox"))
    implementation(project(":infrastructure:redis"))
    implementation(project(":core:common"))

    implementation(platform(libs.springBootDependenciesBom))
    implementation(libs.springBootStarter)
    implementation(libs.springBootStarterActuator)

    testImplementation(platform(libs.springBootDependenciesBom))
    testImplementation(platform(libs.springModulithBom))
    testImplementation(libs.springBootStarterTest)
    testImplementation(libs.springBootTestcontainers)
    testImplementation(libs.testcontainersMysql)
    testImplementation(libs.testcontainersJunitJupiter)
    testImplementation(libs.springJdbc)   // 동시성 테스트의 데이터 준비·검증 쿼리(JdbcTemplate)
    testImplementation(libs.springModulithStarterTest)
    testImplementation(libs.springModulithDocs)
    testImplementation(libs.archunitJunit5)
    testRuntimeOnly(libs.junitPlatformLauncher)
}
