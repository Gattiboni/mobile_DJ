plugins {
    id("com.android.application")
}

android {
    namespace = "dev.gattiboni.mobiledj.app"
    compileSdk = 37
    ndkVersion = "30.0.16248370"
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "dev.gattiboni.mobiledj"
        minSdk = 36
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"

        ndk {
            abiFilters += "arm64-v8a"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":biblioteca"))
    implementation(project(":controle"))
    implementation(project(":faixa"))
    implementation(project(":motor"))
    implementation(project(":midi"))
    implementation(project(":tela"))
    testImplementation("junit:junit:4.13.2")
}
