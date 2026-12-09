pluginManagement {
    // AGP、Kotlin、KSP 的插件在这两个仓库都有发布，无需再访问 Gradle Plugin Portal
    repositories {
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "MoodTracker"
include(":app")
