plugins {
    id("homelab.android.library")
    id("homelab.android.compose")
    id("homelab.android.hilt")
}

android {
    namespace = "com.homelab.feature.chat"
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:datastore"))
    implementation(project(":core:network"))
    implementation(project(":core:designsystem"))

    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(libs.orbit.viewmodel)

    implementation(libs.androidx.compose.material.icons.extended)

    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.turbine)
    testImplementation(libs.orbit.test)
}
