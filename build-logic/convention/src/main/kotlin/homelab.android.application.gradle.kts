import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.artifacts.VersionCatalogsExtension

plugins {
    id("com.android.application")
    id("de.mannodermaus.android-junit5")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

extensions.configure<ApplicationExtension> {
    compileSdk {
        version = release(libs.findVersion("compileSdk").get().requiredVersion.toInt())
    }

    defaultConfig {
        minSdk = libs.findVersion("minSdk").get().requiredVersion.toInt()
        targetSdk = libs.findVersion("targetSdk").get().requiredVersion.toInt()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

// KSP registers empty unit-test source directories in every module, which makes Gradle
// treat the module as "has tests" even when none are declared yet.
tasks.withType<Test>().configureEach {
    failOnNoDiscoveredTests = false
}

dependencies {
    add("testImplementation", libs.findLibrary("junit-jupiter").get())
    add("testImplementation", libs.findLibrary("junit-jupiter-params").get())
    add("testRuntimeOnly", libs.findLibrary("junit-platform-launcher").get())
}
