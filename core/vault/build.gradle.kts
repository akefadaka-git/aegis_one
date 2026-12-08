plugins {
 id("org.jetbrains.kotlin.multiplatform")
 id("com.android.library")
}
kotlin {
 androidTarget()
 jvm()
 iosArm64()
 iosSimulatorArm64()
 sourceSets {
  androidMain { dependencies { implementation("org.bouncycastle:bcprov-jdk18on:1.87") } }
  androidUnitTest { dependencies { implementation(kotlin("test")) } }
  commonTest { dependencies { implementation(kotlin("test")) } }
  jvmTest { dependencies { implementation("junit:junit:4.13.2") } }
 }
}
android {
 namespace = "org.akefadaka.aegis.vault"
 compileSdk = 36
 defaultConfig { minSdk = 26 }
}
tasks.named<org.cyclonedx.gradle.CyclonedxDirectTask>("cyclonedxDirectBom") {
 includeConfigs = listOf("jvmCompileClasspath", "jvmRuntimeClasspath", "androidDebugCompileClasspath", "androidDebugRuntimeClasspath")
 failOnUnresolvedDependencies = true
}
