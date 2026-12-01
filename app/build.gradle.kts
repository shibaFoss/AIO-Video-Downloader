import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import java.util.Properties

// ============================================================================
// 1. LOCAL PROPERTIES & HELPER FUNCTIONS
// ============================================================================
// Loads sensitive keys (e.g., API keys) from local.properties (ignored in Git).
val localProperties = Properties().apply {
	val propsFile = rootProject.file("local.properties")
	if (propsFile.exists()) {
		propsFile.inputStream().use { stream -> load(stream) }
	}
}

// Safely retrieves and escapes property values for injection into Java/Kotlin code.
fun localProp(name: String): String {
	val raw: String = localProperties.getProperty(name, "") ?: ""
	return "\"" + raw.replace("\\", "\\\\")
		.replace("\"", "\\\"") + "\""
}

// ============================================================================
// 2. PLUGINS
// ============================================================================
// Applies required Gradle plugins for Android application compilation and ObjectBox DB.
plugins {
	alias(libs.plugins.android.application)
	alias(libs.plugins.objectbox)
}

// ============================================================================
// 3. ANDROID SDK & BUILD CONFIGURATION
// ============================================================================
android {
	namespace = "com.tubeaio"
	ndkVersion = "28.0.12916984 rc3"
	
	// Compile SDK version targeting Android API 37
	compileSdk {
		version = release(37)
	}
	
	// Enables compile-time code generation features
	buildFeatures {
		buildConfig = true
		viewBinding = true
	}
	
	// Default configuration applied to all build variants
	defaultConfig {
		applicationId = "com.tubeaio.premium"
		minSdk = 30
		targetSdk = 37
		versionCode = 26
		versionName = "2026.09.02"
		
		// Inject API keys from local.properties into BuildConfig
		buildConfigField(
			"String", "TMDB_API_KEY",
			localProp("tmdb.api.key")
		)
		
		buildConfigField(
			"String", "SIMKL_CLIENT_ID",
			localProp("simkl.client.id")
		)
		
		// Support vector drawables on older Android versions
		vectorDrawables {
			useSupportLibrary = true
		}
		
		// Target CPU architectures for native binaries
		ndk {
			abiFilters += setOf(
				"x86",
				"x86_64",
				"armeabi-v7a",
				"arm64-v8a"
			)
		}
	}
	
	// Build variant configurations (Debug vs Release)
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
	
	// Packaging options for native libraries and duplicate resources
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
	
	// ABI splits for generating architecture-specific binaries or universal APKs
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
	
	// Java language compatibility and desugaring options
	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_17
		targetCompatibility = JavaVersion.VERSION_17
		isCoreLibraryDesugaringEnabled = true
	}
}

// ============================================================================
// 4. KOTLIN COMPILATION TASK TARGETS
// ============================================================================
tasks.withType<KotlinCompile> {
	compilerOptions.jvmTarget.set(JvmTarget.JVM_17)
}

// ============================================================================
// 5. DEPENDENCIES
// ============================================================================
dependencies {
	// Core Desugaring & Debug Tooling
	coreLibraryDesugaring(libs.desugar.jdk.libs)
	debugImplementation(libs.leak.canary)
	
	// AndroidX Core, Support & Lifecycle Libraries
	implementation(libs.objectbox.android)
	implementation(libs.androidx.core.ktx)
	implementation(libs.androidx.appcompat)
	implementation(libs.androidx.biometric)
	implementation(libs.androidx.documentfile)
	implementation(libs.androidx.lifecycle.livedata)
	implementation(libs.androidx.lifecycle.process)
	implementation(libs.androidx.lifecycle.viewmodel)
	
	// Media, Extraction & Parsing Libraries
	implementation(libs.ytdlp)
	implementation(libs.ffmpeg)
	implementation(libs.aria2c)
	implementation(libs.mp4.iso.parser)
	implementation(libs.newpipe.extractor)
	implementation(libs.jsoup)
	implementation(libs.autolink)
	
	implementation(libs.nicehttp)
	implementation(libs.okhttp.sse)
	implementation(libs.retrofit)
	implementation(libs.retrofit.converter.moshi)
	
	// UI & Animation Libraries
	implementation(libs.glide)
	implementation(libs.lottie)
	implementation(libs.expandable.selection.view)
}
