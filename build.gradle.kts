// ============================================================================
// ROOT BUILD SCRIPT
// ============================================================================
// Declares plugins required by subprojects across the multi-project build,
// but sets `apply false` so they are only loaded and resolved at the root level
// and explicitly applied in individual module build scripts where needed.
plugins {
	alias(libs.plugins.android.application) apply false
	alias(libs.plugins.objectbox) apply false
}
