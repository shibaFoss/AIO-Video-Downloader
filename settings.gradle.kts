import org.gradle.api.initialization.resolve.RepositoriesMode

// ============================================================================
// 1. PLUGIN MANAGEMENT
// ============================================================================
// Configures repositories used to download Gradle plugins and build tools.
pluginManagement {
	repositories {
		google {
			content {
				includeGroupByRegex("com\\.android.*")
				includeGroupByRegex("com\\.google.*")
				includeGroupByRegex("androidx.*")
			}
		}
		mavenCentral()
		mavenLocal()
		gradlePluginPortal()
		maven { url = uri("https://jitpack.io") }
	}
}

// ============================================================================
// 2. PLUGINS RESOLVER CONVENTION
// ============================================================================
// Automatically resolves Java toolchains via Foojay toolchain resolver.
plugins {
	id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

// ============================================================================
// 3. DEPENDENCY RESOLUTION MANAGEMENT
// ============================================================================
// Enforces centralized repository declarations and blocks module-level repositories.
dependencyResolutionManagement {
	repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
	repositories {
		google()
		mavenCentral()
		mavenLocal()
		maven { url = uri("https://jitpack.io") }
	}
}

// ============================================================================
// 4. PROJECT STRUCTURE & INCLUDED MODULES
// ============================================================================
rootProject.name = "TubeAIO-NextGen"
include(":app")
