// Versões: as da bancada (spikes/bancada/VERSOES.md).
buildscript {
    dependencies {
        // AGP 9 traz o Kotlin embutido; esta linha fixa a versão do Kotlin, também para os módulos JVM.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0")
    }
}

plugins {
    id("com.android.application") version "9.5.3" apply false
    id("com.android.library") version "9.5.3" apply false
}
