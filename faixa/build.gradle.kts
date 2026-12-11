plugins {
    id("com.android.library")
}

android {
    namespace = "dev.gattiboni.mobiledj.faixa"
    compileSdk = 37
    ndkVersion = "30.0.16248370"
    buildToolsVersion = "36.0.0"

    defaultConfig {
        minSdk = 36
        // Nomes chamados pela parte nativa não podem ser trocados se o app encolher o código.
        consumerProguardFiles("consumer-rules.pro")
        ndk {
            abiFilters += "arm64-v8a"
        }
        externalNativeBuild {
            cmake {
                arguments += "-DANDROID_STL=c++_shared"
                cppFlags += "-std=c++20"
            }
        }
    }

    // Parte nativa: memória da carga e conversão de taxa (r8brain-free-src, baixado pelo CMake, preso a commit).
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
    implementation(project(":biblioteca"))
    implementation(project(":motor"))
    testImplementation("junit:junit:4.13.2")
}
