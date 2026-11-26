pluginManagement {
    repositories {
        gradlePluginPortal();
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS);
    repositories { mavenCentral() }
}
rootProject.name = "crm-system"
include("common", "tcp-framework", "server", "client")
