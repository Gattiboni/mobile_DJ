// Kotlin puro (JVM): roda e é testado no computador, sem tablet (CONTRATO.md §2, regra 4).
plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":biblioteca"))
    testImplementation("junit:junit:4.13.2")
}
