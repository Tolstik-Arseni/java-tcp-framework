plugins { `java-library` }
dependencies {
    implementation(project(":common"))
    compileOnly(libs.spring.context)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.security.jose)
    compileOnly("org.springframework.security:spring-security-oauth2-resource-server:7.0.2")
    implementation(libs.jakarta.validation)
    implementation(libs.jackson.databind)
}

sourceSets {
    main {
        java.exclude("core/old/**")
    }
}
