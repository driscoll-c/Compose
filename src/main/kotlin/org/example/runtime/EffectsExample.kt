package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.awaitCancellation

suspend fun effectsExample() = runHeadlessComposition("effects") {
    val user = mutableStateOf("Ada")
    val showDetails = mutableStateOf(true)

    setContent {
        EffectTree(showDetails.value, user.value)
    }
    awaitIdle()
    dumpTree("Initial composition:")

    // key 变化：DisposableEffect 先 dispose 旧的再启动新的；LaunchedEffect 取消旧协程再启动新的；
    // SideEffect 在每次成功 apply 之后都会再跑一次。
    println(">> user: Ada -> Grace (keyed effects restart)")
    Snapshot.withMutableSnapshot { user.value = "Grace" }
    awaitIdle()

    // 整个 Details 离开 composition：所有 effect 收尾，remember 的对象收到 onForgotten。
    println(">> showDetails = false (Details leaves the composition, everything tears down)")
    Snapshot.withMutableSnapshot { showDetails.value = false }
    awaitIdle()
    dumpTree("After hiding details:")
}

@Composable
private fun EffectTree(showDetails: Boolean, user: String) {
    RuntimeGroup("effects-demo") {
        RuntimeText("user=$user")
        if (showDetails) {
            Details(user)
        }
    }
}

@Composable
private fun Details(user: String) {
    RuntimeGroup("details") {
        // remember 的对象实现 RememberObserver 后，能感知自己进入/离开 composition——
        // 这正是 DisposableEffect / LaunchedEffect 在底层依赖的机制。
        remember { LoggingLifecycle("details-cache") }

        // DisposableEffect(key)：进入 composition 或 key 变化时执行 block；
        // key 变化或离开 composition 时先执行 onDispose。
        DisposableEffect(user) {
            println("DisposableEffect: subscribe for $user")
            onDispose { println("DisposableEffect: unsubscribe for $user") }
        }

        // LaunchedEffect(key)：在 Recomposer 的协程上下文里启动协程；
        // key 变化或离开 composition 时协程被取消。
        LaunchedEffect(user) {
            println("LaunchedEffect: coroutine started for $user")
            try {
                awaitCancellation()
            } finally {
                println("LaunchedEffect: coroutine cancelled for $user")
            }
        }

        // SideEffect：每次包含它的（重）组合成功 apply 之后执行，没有 key、没有清理。
        SideEffect { println("SideEffect: composition applied (user=$user)") }

        RuntimeText("details(user=$user)")
    }
}

private class LoggingLifecycle(private val name: String) : RememberObserver {
    override fun onRemembered() = println("RememberObserver: '$name' entered the composition")

    override fun onForgotten() = println("RememberObserver: '$name' left the composition")

    override fun onAbandoned() = println("RememberObserver: '$name' was abandoned")
}
