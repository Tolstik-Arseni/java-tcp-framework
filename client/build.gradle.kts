plugins { application; alias(libs.plugins.javafx) }
dependencies { implementation(project(":common")); implementation(libs.jackson.databind) }
javafx { version = libs.versions.javafx.asProvider().get(); modules = listOf("javafx.controls", "javafx.fxml") }
application { mainClass.set("crm.client.ClientApplication") }


tasks.named<JavaExec>("run") { workingDir = rootProject.projectDir }
