package org.example

import kotlinx.coroutines.runBlocking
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
    val examples: List<Pair<String, suspend () -> Unit>> = listOf(
        "1. Snapshot state, derivedStateOf, and snapshotFlow" to ::snapshotStateExample,
        "2. Composition and recomposition with a custom Applier" to ::recompositionExample,
        "3. remember values and invalidation keys" to ::rememberExample,
        "4. Slot identity: plain remember vs remember(item) vs key(item)" to ::keyAndSlotExample,
        "5. Recompose scopes: read sites, parameter skipping, derivedStateOf" to ::skippingExample,
        "6. Effect lifecycle: SideEffect, DisposableEffect, LaunchedEffect, RememberObserver" to ::effectsExample,
        "7. CompositionLocal: compositionLocalOf vs staticCompositionLocalOf" to ::compositionLocalExample,
        "8. Snapshot-aware collections: mutableStateListOf and mutableStateMapOf" to ::stateCollectionsExample,
        "9. movableContentOf: moving a subtree without losing state" to ::movableContentExample,
        "10. Snapshot internals: isolation, conflicts, merge policies, Snapshot.observe" to ::snapshotAdvancedExample,
    )

    // ./gradlew run 跑全部；./gradlew run --args="4 10" 只跑指定编号的示例。
    val selected = if (args.isEmpty()) {
        examples.indices.toList()
    } else {
        args.mapNotNull { arg ->
            val number = arg.toIntOrNull()
            if (number == null || number !in 1..examples.size) {
                println("Skipping unknown example '$arg' (valid numbers: 1..${examples.size})")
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
