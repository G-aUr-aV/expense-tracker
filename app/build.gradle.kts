plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "dev.gaurav.cointrack"
    compileSdk = 36
    buildToolsVersion = "36.0.0"
    defaultConfig {
        applicationId = "dev.gaurav.cointrack"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }
    testOptions { unitTests.isIncludeAndroidResources = true }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    androidResources.noCompress += "webp"
}

val lintTools = configurations.dependencyScope("lintTools")
configurations.named("androidLintTool") { extendsFrom(lintTools.get()) }

dependencies {
    add(lintTools.name, platform("org.bouncycastle:bc-jdk18on-bom:1.85"))
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")
    constraints {
        testImplementation("com.google.guava:guava:33.7.2-jre")
        testImplementation("org.bouncycastle:bcprov-jdk18on:1.85")
        add(lintTools.name, "com.google.guava:guava:33.7.2-jre")
        add(lintTools.name, "org.apache.commons:commons-lang3:3.18.0")
        add(lintTools.name, "org.apache.httpcomponents:httpclient:4.5.14")
        add("ksp", "com.google.guava:guava:33.7.2-jre")
    }
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
}
ksp { arg("room.schemaLocation", file("schemas").path) }

// Robolectric 4.14 has no native graphics library for ARM Linux. CI runs this suite on x86_64.
if (System.getProperty("os.name") == "Linux" && System.getProperty("os.arch") == "aarch64") {
    tasks.withType<Test>().configureEach {
        exclude("**/JourneyTest.class")
        doFirst { logger.lifecycle("Native JourneyTest runs on the x86_64 CI runner.") }
    }
}
