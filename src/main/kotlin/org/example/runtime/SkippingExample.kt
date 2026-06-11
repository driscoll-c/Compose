package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot

suspend fun skippingExample() {
    // 每个 composable（及 composable lambda）都是一个独立的 recompose scope。
    // state 变化时失效的不是“整棵树”，而是“真正读过这个 state 的那些 scope”。
    println("Demo A: the scope that READS state is the scope that recomposes (donut-hole skipping).")
    readSiteDemo()

    println()
    println("Demo B: a child whose parameters did not change is skipped.")
    parameterSkippingDemo()

    println()
    println("Demo C: derivedStateOf only invalidates readers when the RESULT changes.")
    derivedInvalidationDemo()
}

private suspend fun readSiteDemo() = runHeadlessComposition("read-site") {
    val counter = mutableStateOf(0)

    setContent {
        println("composing content root")
        // 这里只把 State 对象往下传，没有调用 .value —— 所以根作用域不依赖 counter。
        Outer(counter)
    }
    awaitIdle()
    dumpTree("Initial composition:")

    // counter.value 只在 Leaf 里被读取，所以失效并重组的只有 Leaf 这一个 scope。
    println(">> counter = 1 (watch which 'composing ...' lines appear)")
    Snapshot.withMutableSnapshot { counter.value = 1 }
    awaitIdle()
    dumpTree("After the change (only Leaf recomposed):")
}

@Composable
private fun Outer(counter: State<Int>) {
    println("composing Outer")
    RuntimeGroup("outer") {
        Middle(counter)
    }
}

@Composable
private fun Middle(counter: State<Int>) {
    println("composing Middle")
    RuntimeGroup("middle") {
        Leaf(counter)
    }
}

@Composable
private fun Leaf(counter: State<Int>) {
    println("composing Leaf")
    // 真正的 state 读发生在这一行——“在哪里读”决定了“谁因它而重组”。
    RuntimeText("count=${counter.value}")
}

private suspend fun parameterSkippingDemo() = runHeadlessComposition("param-skip") {
    val counter = mutableStateOf(0)

    setContent {
        // 这次故意在根作用域读 .value，让根作用域每次都重组，
        // 用来观察：重组向下传播时，参数没变的子 composable 会被跳过。
        println("composing content root (reads counter.value here)")
        val value = counter.value
        RuntimeGroup("screen") {
            StaticHeader()
            CounterLabel(value)
        }
    }
    awaitIdle()
    dumpTree("Initial composition:")

    println(">> counter = 1 (root re-runs, StaticHeader is skipped, CounterLabel recomposes)")
    Snapshot.withMutableSnapshot { counter.value = 1 }
    awaitIdle()
    dumpTree("After the change:")
}

@Composable
private fun StaticHeader() {
    // 没有参数、也没读任何 state：父级重组时它会被直接跳过（看不到这行输出）。
    println("composing StaticHeader")
    RuntimeText("header")
}

@Composable
private fun CounterLabel(value: Int) {
    println("composing CounterLabel")
    RuntimeText("count=$value")
}

private suspend fun derivedInvalidationDemo() = runHeadlessComposition("derived-skip") {
    val count = mutableStateOf(1)
    // derivedStateOf 的失效以“计算结果”为准：依赖变了会重新计算，
    // 但结果和上次相等（默认结构相等）时，不会失效读它的 scope。
    val hasItems = derivedStateOf {
        println("   derived calculation runs (count=${count.value})")
        count.value > 0
    }

    setContent {
        Badge(hasItems)
    }
    awaitIdle()
    dumpTree("Initial composition:")

    println(">> count = 2 (calculation re-runs, result is still true -> Badge must NOT recompose)")
    Snapshot.withMutableSnapshot { count.value = 2 }
    awaitIdle()

    println(">> count = 0 (result flips to false -> Badge recomposes)")
    Snapshot.withMutableSnapshot { count.value = 0 }
    awaitIdle()
    dumpTree("After count = 0:")
}

@Composable
private fun Badge(hasItems: State<Boolean>) {
    println("composing Badge")
    RuntimeText(if (hasItems.value) "badge=visible" else "badge=hidden")
}
