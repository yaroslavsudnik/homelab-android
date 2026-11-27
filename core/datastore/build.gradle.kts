plugins {
    id("homelab.android.library")
    id("homelab.android.hilt")
}

android {
    namespace = "com.homelab.core.datastore"
}

dependencies {
    api(project(":core:model"))
    api(project(":core:common"))

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.tink.android)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.androidx.datastore.preferences.core)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    testImplementation(libs.mockk)
}
