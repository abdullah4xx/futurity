pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

plugins { id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0" }

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    // Maven Central answers shared CI addresses with HTTP 429 Too Many Requests, which is what
    // has been failing the Robolectric android-all download (and then the whole test task).
    // Google's mirror serves the same Central artifacts; Central stays as the fallback.
    maven("https://maven-central.storage-download.googleapis.com/maven2/") {
      content { includeGroup("org.robolectric") }
    }
    google()
    mavenCentral()
  }
}

rootProject.name = "FutureMe"

include(":app")
