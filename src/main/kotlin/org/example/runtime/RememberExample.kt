package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot

suspend fun rememberExample() = runHeadlessComposition("remember") {
    // label 既会显示在树上，也会作为 remember(label) 的 key。
    val label = mutableStateOf("alpha")
    val tokens = TokenFactory()
    // SideEffect 在每次成功 apply 的（重）组合之后执行一次，用它统计内容到底重组了几次，
    // 让“没有发生重组”成为可见的正向证据，而不是只能靠“没有输出”来推断。
    var compositions = 0

    setContent {
        SideEffect { compositions += 1 }
        RememberTree(label.value, tokens)
    }
    awaitIdle()
    dumpTree("Initial composition (compositions=$compositions):")

    // label 改变会触发重组，同时让 remember(label) 重新计算。
    Snapshot.withMutableSnapshot {
        label.value = "beta"
    }
    awaitIdle()
    dumpTree("After label = beta (compositions=$compositions):")

    // mutableStateOf 默认使用结构相等策略；再次赋相同的 beta 不会触发有效失效。
    Snapshot.withMutableSnapshot {
        label.value = "beta"
    }
    awaitIdle()
    dumpTree("After assigning beta again; structural equality prevents invalidation (compositions=$compositions):")

    Snapshot.withMutableSnapshot {
        label.value = "gamma"
    }
    awaitIdle()
    dumpTree("After label = gamma (compositions=$compositions):")
}

@Composable
private fun RememberTree(label: String, tokens: TokenFactory) {
    RuntimeGroup("remember-demo") {
        // 无 key 的 remember 只在这个 slot 第一次进入 composition 时计算。
        val createdOnce = remember { tokens.next("remember") }
        // 带 key 的 remember 会在 key 变化时丢弃旧值并重新计算。
        val createdWhenLabelChanges = remember(label) { tokens.next("remember(label=$label)") }

        RuntimeText("label=$label")
        RuntimeText("remember=$createdOnce")
        RuntimeText("remember(label)=$createdWhenLabelChanges")
    }
}

private class TokenFactory {
    private var nextId = 0

    fun next(reason: String): String {
        // token 的递增可以直观看出 remember block 到底有没有重新执行。
        nextId += 1
        val token = "token-$nextId"
        println("calculate $reason -> $token")
        return token
    }
}
