plugins {
    id("com.android.library")
}

android {
    namespace = "dev.gattiboni.mobiledj.tela"
    compileSdk = 37
    ndkVersion = "30.0.16248370"
    buildToolsVersion = "36.0.0"

    defaultConfig {
        minSdk = 36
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
    implementation(project(":controle"))
    implementation(project(":biblioteca"))
    testImplementation("junit:junit:4.13.2")
}
