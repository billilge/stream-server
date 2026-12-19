plugins {
    java
}

description = "요청 한도 — 경로 규칙에 맞는 요청을 세어 한도를 넘으면 429로 막는다"

dependencies {
    implementation(project(":core:common"))

    implementation(platform(libs.springBootDependenciesBom))
    implementation(libs.springBootStarterWebmvc)
}
