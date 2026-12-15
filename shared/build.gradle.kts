plugins {
    kotlin("multiplatform")
    id("com.google.devtools.ksp")
    alias(libs.plugins.kotlin.compose)
    id("org.jetbrains.compose") version "1.9.1"
}

kotlin {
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
            implementation(compose.runtime)
            implementation("io.ktor:ktor-client-core:3.3.1")
        }
        iosMain.dependencies {
            implementation(libs.coil3.coil.compose)
            implementation("io.coil-kt.coil3:coil-network-ktor3:${libs.versions.coilComposeVersion.get()}")
            implementation("net.engawapg.lib:zoomable:2.9.0")
            implementation("io.ktor:ktor-client-darwin:3.3.1")
            implementation(compose.material3)
            implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.9.5")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
            implementation("io.ktor:ktor-client-mock:3.3.1")
        }
    }
}

dependencies {
    add("kspJvm", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
