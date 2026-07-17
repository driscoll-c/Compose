package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot

suspend fun skippingExample() {
    // 每个 composable（及 composable lambda）都是一个独立的 recompose scope。
    // state 变化时失效的不是“整棵树”，而是“真正读过这个 state 的那些 scope”。
    println("演示 A：谁读取了 state，谁的 scope 才会重组（donut-hole skipping）。")
    readSiteDemo()

    println()
    println("演示 B：参数没有变化的子 composable 会被跳过。")
    parameterSkippingDemo()

    println()
    println("演示 C：derivedStateOf 只在计算结果变化时才失效读者。")
    derivedInvalidationDemo()
}

private suspend fun readSiteDemo() = runHeadlessComposition("read-site") {
    val counter = mutableStateOf(0)

    setContent {
        println("正在组合 content root")
        // 这里只把 State 对象往下传，没有调用 .value —— 所以根作用域不依赖 counter。
        Outer(counter)
    }
    awaitIdle()
    dumpTree("初始组合：")

    // counter.value 只在 Leaf 里被读取，所以失效并重组的只有 Leaf 这一个 scope。
    println(">> counter = 1（观察哪些“正在组合”行出现）")
    Snapshot.withMutableSnapshot { counter.value = 1 }
    awaitIdle()
    dumpTree("变更之后（只有 Leaf 重组了）：")
}

@Composable
private fun Outer(counter: State<Int>) {
    println("正在组合 Outer")
    RuntimeGroup("outer") {
        Middle(counter)
    }
}

@Composable
private fun Middle(counter: State<Int>) {
    println("正在组合 Middle")
    RuntimeGroup("middle") {
        Leaf(counter)
    }
}

@Composable
private fun Leaf(counter: State<Int>) {
    println("正在组合 Leaf")
    // 真正的 state 读发生在这一行——“在哪里读”决定了“谁因它而重组”。
    RuntimeText("count=${counter.value}")
}

private suspend fun parameterSkippingDemo() = runHeadlessComposition("param-skip") {
    val counter = mutableStateOf(0)

    setContent {
        // 这次故意在根作用域读 .value，让根作用域每次都重组，
        // 用来观察：重组向下传播时，参数没变的子 composable 会被跳过。
        println("正在组合 content root（在这里读取 counter.value）")
        val value = counter.value
        RuntimeGroup("screen") {
            StaticHeader()
            CounterLabel(value)
        }
    }
    awaitIdle()
    dumpTree("初始组合：")

    println(">> counter = 1（根重新执行，StaticHeader 被跳过，CounterLabel 重组）")
    Snapshot.withMutableSnapshot { counter.value = 1 }
    awaitIdle()
    dumpTree("变更之后：")
}

@Composable
private fun StaticHeader() {
    // 没有参数、也没读任何 state：父级重组时它会被直接跳过（看不到这行输出）。
    println("正在组合 StaticHeader")
    RuntimeText("header")
}

@Composable
private fun CounterLabel(value: Int) {
    println("正在组合 CounterLabel")
    RuntimeText("count=$value")
}

private suspend fun derivedInvalidationDemo() = runHeadlessComposition("derived-skip") {
    val count = mutableStateOf(1)
    // derivedStateOf 的失效以“计算结果”为准：依赖变了会重新计算，
    // 但结果和上次相等（默认结构相等）时，不会失效读它的 scope。
    val hasItems = derivedStateOf {
        println("   derived 计算执行（count=${count.value}）")
        count.value > 0
    }

    setContent {
        Badge(hasItems)
    }
    awaitIdle()
    dumpTree("初始组合：")

    println(">> count = 2（重新计算但结果仍为 true -> Badge 不应重组）")
    Snapshot.withMutableSnapshot { count.value = 2 }
    awaitIdle()

    println(">> count = 0（结果翻转为 false -> Badge 重组）")
    Snapshot.withMutableSnapshot { count.value = 0 }
    awaitIdle()
    dumpTree("count = 0 之后：")
}

@Composable
private fun Badge(hasItems: State<Boolean>) {
    println("正在组合 Badge")
    RuntimeText(if (hasItems.value) "badge=visible" else "badge=hidden")
}
