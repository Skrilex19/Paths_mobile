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
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven{
            url = uri("https://api.mapbox.com/downloads/v2/releases/maven")
            credentials {
                username = "mapbox"
                val properties = java.util.Properties()
                val propertiesFile = java.io.File(rootDir,"local.properties")
                if(propertiesFile.exists()){
                    properties.load(java.io.FileInputStream(propertiesFile))
                }
                password = properties.getProperty("MAPBOX_DOWNLOADS_TOKEN") ?: ""
            }
            authentication{
                create<BasicAuthentication>("basic")
            }
        }
    }
}

rootProject.name = "Paths-mobile"
include(":app")
