plugins {
    id("homelab.android.library")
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
}
