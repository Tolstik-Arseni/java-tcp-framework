plugins { `java-library` }

tasks.withType<JavaCompile>().configureEach {
    options.compilerArgs.add("-parameters")
}
dependencies {
    implementation(project(":common"))
    compileOnly(libs.spring.context)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.security.jose)
    compileOnly("org.springframework.security:spring-security-oauth2-resource-server:7.0.2")
    implementation(libs.jakarta.validation)
    implementation(libs.jackson.databind)
    testImplementation("org.hibernate.validator:hibernate-validator:9.0.1.Final")
    testImplementation(libs.spring.context)
    testImplementation(libs.spring.security.core)
    testImplementation(libs.spring.security.jose)
    testImplementation("org.springframework.security:spring-security-config:7.0.2")
    testImplementation("org.springframework.security:spring-security-oauth2-resource-server:7.0.2")
}

sourceSets {
    main {
        java.exclude("core/old/**")
    }
}
