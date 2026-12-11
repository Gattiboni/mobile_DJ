# Versões da bancada

Fixadas em 09/12/2026 pelo orquestrador (etapa 3B). Conferidas nas fontes oficiais nesse dia.

| Peça | Versão | Onde está fixada | Fonte |
|---|---|---|---|
| Gradle (wrapper) | 9.8.2 | `gradle/wrapper/gradle-wrapper.properties`, com o SHA-256 da distribuição | services.gradle.org/versions/all |
| Android Gradle Plugin | 9.5.3 | `build.gradle.kts` | dl.google.com/dl/android/maven2 (metadados do `com.android.tools.build:gradle`); notas da versão em developer.android.com/build/releases/agp-9-5-0-release-notes |
| Kotlin (plugin do Gradle) | 2.5.0 | `build.gradle.kts`, `buildscript` | repo1.maven.org (metadados do `kotlin-gradle-plugin`); tabela de compatibilidade em kotlinlang.org/docs/gradle-configure-project.html |
| JUnit | 4.13.2 | `app/build.gradle.kts` | repo1.maven.org (metadados do `junit:junit`) |
| compileSdk / targetSdk / minSdk | 37 / 37 / 36 | `app/build.gradle.kts` | instrução-mãe |
| Build-tools | 36.0.0 | `app/build.gradle.kts` | instalado; é o mínimo e o padrão do AGP 9.5 |
| NDK | 30.0.16248370 | `app/build.gradle.kts` | instalado; instrução-mãe |
| CMake | 4.1.2 | `app/build.gradle.kts` | instalado; instrução-mãe |
| JDK do Gradle | 17.0.17 (Temurin, o do PATH) | nenhum lugar: é o do sistema | o AGP 9.5 pede no mínimo o 17, então o `jbr` do Android Studio não foi preciso |

## Por que esta combinação

- **AGP 9.5.3** é a última estável (a 9.6 está em alfa). Suporta até a API 37, pede Gradle 9.6.0 ou mais novo, build-tools 36.0.0 e JDK 17.
- **Kotlin 2.5.0** é o último estável. O AGP 9 já traz o Kotlin embutido (não se aplica mais o plugin `org.jetbrains.kotlin.android`); sem nada declarado, o AGP 9.5 usaria o Kotlin 2.2.10. A linha no `buildscript` é o jeito documentado de escolher outra versão (developer.android.com/build/migrate-to-built-in-kotlin, "Choose a Kotlin Gradle plugin version").
- **Gradle 9.8.2.** A tabela do Kotlin 2.5.0 dá suporte pleno de Gradle 8.14 a 9.8.1 e de AGP 8.8.2 a 9.4.1. O AGP 9.5 exige Gradle 9.6 ou mais novo. O Gradle 9.9.3 é o último, mas fica fora da faixa testada do Kotlin; ficou o 9.8.2, correção da mesma linha 9.8.
- **Fora da faixa testada, conscientemente:** o AGP 9.5.3 está acima do 9.4.1 que a tabela do Kotlin 2.5.0 lista como máximo testado. A documentação do Kotlin diz que versões mais novas funcionam, com possíveis avisos. Compilou sem aviso de compatibilidade. Plano de reversão, se aparecer problema: tirar a linha do `buildscript` (volta o Kotlin 2.2.10 que o próprio AGP 9.5 traz).

## Proteções

- `android.builder.sdkDownload=false` em `gradle.properties`: o Gradle não baixa pacote do SDK por conta própria. Se faltar algo, o build falha em vez de instalar.
- O wrapper foi gerado com a distribuição oficial baixada numa pasta temporária fora do repositório (checksum conferido), apagada depois. Nenhum Gradle instalado no sistema.
