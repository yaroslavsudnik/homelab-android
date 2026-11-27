plugins {
    id("homelab.android.library")
    id("homelab.android.hilt")
}

android {
    namespace = "com.homelab.core.datastore"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.tink.android)
    implementation(libs.kotlinx.coroutines.core)
}
