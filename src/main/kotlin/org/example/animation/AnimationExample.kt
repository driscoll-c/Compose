package org.example.animation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import org.example.runtime.RuntimeText
import org.example.runtime.runHeadlessComposition

// 本示例特意放在 org.example.animation 包：Animatable/tween 来自 animation-core，
// 这已经不是 runtime 层的 API 了——animation-core 位于 runtime 之上（但在 ui 之下），
// 之所以还能 headless 运行，是因为它对下层的全部要求只是一个 MonotonicFrameClock。
suspend fun animationExample() = runHeadlessComposition("animation") {
    // 真实 UI 里帧来自 vsync；这里帧完全由我们手动喂，
    // 每一帧的时间戳都自己说了算，所以动画是确定性的。
    val progress = Animatable(0f)
    val startAnimation = mutableStateOf(false)

    setContent {
        if (startAnimation.value) {
            // LaunchedEffect 的协程上下文来自 Recomposer，里面带着 Recomposer 内部的
            // BroadcastFrameClock：animateTo 内部的 withFrameNanos 循环就挂在它上面，
            // 而 Recomposer 每收到一帧都会把帧时间戳转发给这个内部时钟。
            LaunchedEffect(Unit) {
                println("动画协程启动：animateTo(1f)，时长 80ms，线性缓动")
                progress.animateTo(1f, tween(durationMillis = 80, easing = LinearEasing))
                println("动画协程结束：progress=${"%.2f".format(progress.value)}")
            }
        }
        ProgressLabel(progress.value)
    }
    awaitIdle()
    dumpTree("初始组合（动画未启动）：")

    // 启动动画后手动逐帧推进：每帧时间戳 +16ms，相当于稳定的 60fps。
    // 每一帧发生的事：withFrameNanos 回调按帧时间算出新值 -> 写 state ->
    // 失效读它的 scope -> 同一帧内重组并应用。动画不过是“逐帧的 state 写入”。
    println(">> startAnimation = true，开始手动喂帧（每帧 +16ms）")
    Snapshot.withMutableSnapshot { startAnimation.value = true }

    var frameTime = 0L
    repeat(8) { frame ->
        pumpFrame(frameTime)
        println("帧 $frame（t=${frameTime / 1_000_000}ms）：progress=${"%.2f".format(progress.value)}")
        frameTime += 16_000_000L
    }

    awaitIdle()
    dumpTree("动画结束后：")
}

@Composable
private fun ProgressLabel(progress: Float) {
    // 动画每一帧的值变化都是一次普通的 state 写入，所以这里每帧重组一次。
    println("正在组合 ProgressLabel（progress=${"%.2f".format(progress)}）")
    RuntimeText("progress=${"%.2f".format(progress)}")
}
