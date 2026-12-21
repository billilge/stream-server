plugins {
    java
}

description = "Redis 연결과 Redis 기반 구현체"

dependencies {
    implementation(project(":core:common"))

    implementation(platform(libs.springBootDependenciesBom))
    implementation(libs.springBootStarterDataRedis)
    implementation(libs.bucket4jCore)
    implementation(libs.bucket4jLettuce)
}
