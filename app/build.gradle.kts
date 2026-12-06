plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
 namespace="org.akefadaka.aegis"; compileSdk=36
 ndkVersion="27.2.12479018"
 defaultConfig {
  applicationId="org.akefadaka.aegis"; minSdk=26; targetSdk=35; versionCode=1; versionName="0.1.0"
  testInstrumentationRunner="androidx.test.runner.AndroidJUnitRunner"
  ndk { abiFilters += "arm64-v8a" }
  externalNativeBuild { cmake { cppFlags += "-std=c++17" } }
 }
 externalNativeBuild { cmake { path=file("src/main/cpp/CMakeLists.txt"); version="3.22.1" } }
 sourceSets { getByName("main").jniLibs.srcDir(layout.buildDirectory.dir("generated/yaraX/jniLibs")) }
 compileOptions { sourceCompatibility=JavaVersion.VERSION_17; targetCompatibility=JavaVersion.VERSION_17 }
 kotlinOptions { jvmTarget="17" }
}
dependencies {
 implementation(project(":core:security-state")); implementation(project(":core:policy"))
 implementation(project(":core:offline-policy")); implementation(project(":core:audit")); implementation(project(":core:vault"))
 implementation(project(":platform:android-capabilities"))
 testImplementation("junit:junit:4.13.2")
 androidTestImplementation("androidx.test:runner:1.6.2")
 androidTestImplementation("androidx.test:rules:1.6.1")
 androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom") {
 // Exact Android variant configurations used by the CI debug APK.
 includeConfigs = listOf("debugCompileClasspath", "debugRuntimeClasspath")
 failOnUnresolvedDependencies = true
}
