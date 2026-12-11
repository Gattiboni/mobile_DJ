plugins {
    id("com.android.application")
}

android {
    namespace = "dev.gattiboni.bancada"
    compileSdk = 37
    ndkVersion = "30.0.16248370"
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "dev.gattiboni.bancada"
        minSdk = 36
        targetSdk = 37
        versionCode = 1
        versionName = "0.1"

        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                // c++_shared: libcomum e as bibliotecas do T5 dividem a mesma libc++.
                arguments += "-DANDROID_STL=c++_shared"
                cppFlags += "-std=c++20"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "4.1.2"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
