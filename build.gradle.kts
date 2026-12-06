plugins {
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.shadow) apply false
}

allprojects {
    version = System.getenv("BUNDLE_VERSION") ?: "0.0.0"
}
