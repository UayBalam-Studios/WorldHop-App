import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
}

java {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_11)
    }
}

dependencies {
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
}

tasks.register<JavaExec>("sharpRelief") {
    group = "globehop"
    description = "Writes the sharp globe's relief.png from codes.png (D48)."
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.uaybalam.worldhop.core.tools.SharpReliefKt")
    maxHeapSize = "3g"
    val dir = rootProject.file("tools/input/sharp")
    args(File(dir, "codes.png").absolutePath, File(dir, "relief.png").absolutePath)
}

tasks.test {
    val dataDir = rootProject.file("app/src/main/assets/data")
    inputs.dir(dataDir)
    systemProperty("dataDir", dataDir.absolutePath)
    val basemapDir = rootProject.file("app/src/main/assets/basemap")
    inputs.dir(basemapDir)
    systemProperty("basemapDir", basemapDir.absolutePath)
    val materialGraph = rootProject.file("tools/globe_materials/GlobeSurface.usda")
    inputs.file(materialGraph)
    systemProperty("materialGraph", materialGraph.absolutePath)
    val materialBundle = rootProject.file("app/src/main/assets/globe_materials.bundle")
    inputs.file(materialBundle)
    systemProperty("materialBundle", materialBundle.absolutePath)
    val gateContract = rootProject.file("server/chupi-gate/contract")
    inputs.dir(gateContract)
    systemProperty("gateContract", gateContract.absolutePath)
}
