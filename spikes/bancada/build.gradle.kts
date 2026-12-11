// Versões e fonte de cada uma: VERSOES.md.
buildscript {
    dependencies {
        // AGP 9 traz o Kotlin embutido; esta linha só fixa a versão do Kotlin (padrão do AGP 9.5 é 2.2.10).
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
}
