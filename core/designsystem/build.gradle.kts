plugins {
    id("homelab.android.library")
    id("homelab.android.compose")
}

android {
    namespace = "com.homelab.core.designsystem"
}

dependencies {
    api(project(":core:model"))

    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
}
