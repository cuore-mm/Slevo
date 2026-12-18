plugins {
    kotlin("multiplatform")
    alias(libs.plugins.android.kmp.library)
    id("com.google.devtools.ksp")
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("org.jetbrains.compose")
}

kotlin {
    androidLibrary {
        namespace = "com.websarva.wings.android.slevo.shared"
        compileSdk = 36
        minSdk = 24
    }

    jvm()
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "SlevoShared"
            isStatic = true
        }
    }
    sourceSets {
        commonMain.dependencies {
            implementation(libs.androidx.room.runtime)
            implementation("androidx.sqlite:sqlite-bundled:2.5.0")
            implementation(libs.androidx.datastore.preferences)
            implementation("com.fleeksoft.ksoup:ksoup:0.2.5")
            implementation("org.jetbrains.compose.runtime:runtime:1.9.3")
            implementation("io.ktor:ktor-client-core:3.3.1")
            implementation(libs.kotlinx.serialization.json)
            implementation("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
        }
        iosMain.dependencies {
            implementation(project(":composeApp"))
            implementation(libs.coil3.coil.compose)
            implementation("io.coil-kt.coil3:coil-network-ktor3:${libs.versions.coilComposeVersion.get()}")
            implementation("net.engawapg.lib:zoomable:2.9.0")
            implementation("io.ktor:ktor-client-darwin:3.3.1")
            implementation("org.jetbrains.compose.material3:material3:1.9.0")
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.9.5")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation("io.ktor:ktor-client-mock:3.3.1")
        }
        commonTest { kotlin.srcDir("src/testFixtures/kotlin") }
        iosTest.dependencies {
            implementation("org.jetbrains.compose.ui:ui-test:1.9.3")
        }
    }
}

dependencies {
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspJvm", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
