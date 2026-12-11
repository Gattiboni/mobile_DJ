// Projeto do app mobile_DJ. Sete módulos (CONTRATO.md §2). spikes/ fica à parte.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "mobile_DJ"
include(":biblioteca", ":controle", ":faixa", ":motor", ":midi", ":tela", ":app")
