package org.example

import kotlinx.coroutines.runBlocking
import org.example.animation.animationExample
import org.example.runtime.compositionLocalExample
import org.example.runtime.effectsExample
import org.example.runtime.keyAndSlotExample
import org.example.runtime.movableContentExample
import org.example.runtime.recompositionExample
import org.example.runtime.rememberExample
import org.example.runtime.skippingExample
import org.example.runtime.snapshotAdvancedExample
import org.example.runtime.snapshotStateExample
import org.example.runtime.stateCollectionsExample

fun main(args: Array<String>) = runBlocking {
    // 每个示例都是一个 suspend 函数，方便在同一个协程环境里运行 Recomposer 和 snapshotFlow。
    // 1~10 是纯 runtime 层示例（org.example.runtime）；
    // 11 用到 runtime 之上的 animation-core 层，单独放在 org.example.animation 包。
    val examples: List<Pair<String, suspend () -> Unit>> = listOf(
        "1. Snapshot 状态：mutableStateOf、derivedStateOf 与 snapshotFlow" to ::snapshotStateExample,
        "2. 用自定义 Applier 观察 composition 与重组" to ::recompositionExample,
        "3. remember 的值与失效 key" to ::rememberExample,
        "4. Slot 身份：plain remember vs remember(item) vs key(item)" to ::keyAndSlotExample,
        "5. 重组作用域：读取位置、参数跳过、derivedStateOf" to ::skippingExample,
        "6. Effect 生命周期：SideEffect、DisposableEffect、LaunchedEffect、RememberObserver" to ::effectsExample,
        "7. CompositionLocal：compositionLocalOf vs staticCompositionLocalOf" to ::compositionLocalExample,
        "8. Snapshot 感知的集合：mutableStateListOf 与 mutableStateMapOf" to ::stateCollectionsExample,
        "9. movableContentOf：移动子树而不丢状态" to ::movableContentExample,
        "10. Snapshot 内部机制：隔离、冲突、合并策略、Snapshot.observe" to ::snapshotAdvancedExample,
        "11. [animation-core 层] Animatable、withFrameNanos 与手动喂帧" to ::animationExample,
    )

    // ./gradlew run 跑全部；./gradlew run --args="4 10" 只跑指定编号的示例。
    val selected = if (args.isEmpty()) {
        examples.indices.toList()
    } else {
        args.mapNotNull { arg ->
            val number = arg.toIntOrNull()
            if (number == null || number !in 1..examples.size) {
                println("跳过未知示例 '$arg'（有效编号：1..${examples.size}）")
                null
            } else {
                number - 1
            }
        }
    }

    selected.forEachIndexed { position, index ->
        val (title, example) = examples[index]
        if (position > 0) println()
        // 用分隔线把每个实验的控制台输出隔开，方便对照观察 runtime 行为。
        println("=".repeat(80))
        println(title)
        println("=".repeat(80))
        example()
    }
}
