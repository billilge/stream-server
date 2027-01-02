plugins {
    java
}

description = "Redis 연결과 Redis 기반 구현체 (rate limit, 리프레시 토큰)"

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:domain:auth"))

    implementation(platform(libs.springBootDependenciesBom))
    implementation(libs.springBootStarterDataRedis)
    implementation(libs.bucket4jCore)
    implementation(libs.bucket4jLettuce)
}
