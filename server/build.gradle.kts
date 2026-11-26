plugins { application }
dependencies {
    implementation(project(":common"))
    implementation(project(":tcp-framework"))
    implementation(libs.spring.context)
    implementation(libs.spring.tx)
    implementation(libs.spring.orm)
    implementation(libs.spring.data.jpa)
    implementation(libs.hikari)
    implementation(libs.spring.security.core)
    implementation(libs.spring.security.crypto)
    implementation(libs.spring.security.jose)
    implementation(libs.hibernate.core)
    implementation(libs.jakarta.persistence)
    implementation(libs.jakarta.validation)
    implementation(libs.hibernate.validator)
    implementation(libs.jackson.databind)
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.expressly)
    runtimeOnly(libs.slf4j.jdk14)
}
application { mainClass.set("crm.server.ServerApplication") }
tasks.named<JavaExec>("run") { workingDir = rootProject.projectDir }
