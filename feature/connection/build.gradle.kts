plugins {
    id("homelab.android.library")
    id("homelab.android.compose")
    id("homelab.android.hilt")
}

android {
    namespace = "com.homelab.feature.connection"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:navigation"))

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.orbit.viewmodel)

    implementation(libs.androidx.compose.material.icons.extended)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.orbit.test)
}
