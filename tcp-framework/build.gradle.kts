plugins { `java-library` }
dependencies {
    implementation(project(":common"))
    compileOnly(libs.spring.context)
    implementation(libs.jakarta.validation)
    implementation(libs.jackson.databind)
}
