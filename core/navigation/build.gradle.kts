plugins {
    id("homelab.android.library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.homelab.core.navigation"
}

dependencies {
    api(libs.androidx.navigation.compose)
    api(libs.kotlinx.serialization.json)

    implementation(project(":core:model"))
}
