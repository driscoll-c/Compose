plugins {
    application
    kotlin("jvm") version "2.3.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.3.21"
    // Compose Multiplatform 插件：提供 runtime 之上的各层（ui / foundation / material），
    // 桌面上经 Skiko/Skia 渲染，并统一管理各 compose 依赖的版本。
    id("org.jetbrains.compose") version "1.11.1"
}

group = "org.example"
version = "1.0-SNAPSHOT"

repositories {
    google()
    mavenCentral()
}

dependencies {
    // runtime 层：示例 1~10（org.example.runtime）只用到这一层。
    implementation(compose.runtime)
    // animation-core 层（runtime 之上、ui 之下）：示例 11（org.example.animation）使用。
    // 它对下层的要求只是一个 frame clock，所以可以在 headless 环境手动喂帧驱动。
    implementation("org.jetbrains.compose.animation:animation-core:1.11.1")
    // ui/foundation/material 层：真窗口入口（org.example.ui.UiMainKt，./gradlew runUi）使用。
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
    testImplementation(kotlin("test"))
}

application {
    // ./gradlew run（可带 --args="编号"）：跑 headless 示例。
    mainClass.set("org.example.MainKt")
}

// ./gradlew runUi：打开真实窗口版的 UI 桥接示例。
// 窗口是阻塞的，所以和 headless 入口分成两个任务，互不干扰。
tasks.register<JavaExec>("runUi") {
    group = ApplicationPlugin.APPLICATION_GROUP
    description = "运行 Compose UI 桥接示例（打开桌面窗口）"
    mainClass.set("org.example.ui.UiMainKt")
    classpath = sourceSets["main"].runtimeClasspath
}

kotlin {
    jvmToolchain(17)
}

tasks.test {
    useJUnitPlatform()
}
