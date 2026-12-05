plugins {
    id("homelab.android.application")
    id("homelab.android.compose")
    id("homelab.android.hilt")
}

android {
    namespace = "com.homelab.app"

    defaultConfig {
        applicationId = "com.homelab.app"
        versionCode = 1
        versionName = "1.0"
    }
}

dependencies {
    implementation(project(":feature:chat"))
    implementation(project(":feature:connection"))
    implementation(project(":feature:dashboard"))
    implementation(project(":core:navigation"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:common"))
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.compose.material.icons.extended)
}
