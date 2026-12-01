import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.util.Properties


val localProperties = Properties().apply {
    val propsFile = rootProject.file("local.properties")
    if (propsFile.exists()) {
        propsFile.inputStream().use { stream -> load(stream) }
    }
}

fun localProp(name: String): String {
    val raw: String = localProperties.getProperty(name, "") ?: ""
    return "\"" + raw.replace("\\", "\\\\")
        .replace("\"", "\\\"") + "\""
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.objectbox)
}

android {
    namespace = "com.tubeaio"
    ndkVersion = "28.0.12916984 rc3"

    compileSdk {
        version = release(37)
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    defaultConfig {
        applicationId = "com.tubeaio.premium"
        minSdk = 30
        targetSdk = 37
        versionCode = 26
        versionName = "2026.09.02"

        buildConfigField(
            "String", "TMDB_API_KEY",
            localProp("tmdb.api.key")
        )

        buildConfigField(
            "String", "SIMKL_CLIENT_ID",
            localProp("simkl.client.id")
        )

        vectorDrawables {
            useSupportLibrary = true
        }

        ndk {
            abiFilters += setOf(
                "x86",
                "x86_64",
                "armeabi-v7a",
                "arm64-v8a"
            )
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false

            buildConfigField(
                "boolean",
                "IS_DEBUG_MODE_ON",
                "true"
            )
        }

        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }


            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            buildConfigField(
                "boolean",
                "IS_DEBUG_MODE_ON",
                "false"
            )
        }
    }
    packaging {
        jniLibs {
            useLegacyPackaging = true
        }

        resources {
            excludes += setOf(
                "META-INF/LICENSE",
                "META-INF/NOTICE",
                "META-INF/*.kotlin_module"
            )
        }
    }

    splits {
        abi {
            isEnable = true
            reset()
            include(
                "x86",
                "x86_64",
                "armeabi-v7a",
                "arm64-v8a"
            )
            isUniversalApk = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }
}


tasks.withType<KotlinCompile> {
    compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.lifecycle.livedata)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.expandable.selection.view)

    implementation(libs.androidx.core.ktx)
}