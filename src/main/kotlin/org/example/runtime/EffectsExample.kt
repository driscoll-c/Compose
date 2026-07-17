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
    dumpTree("初始组合：")

    // key 变化：DisposableEffect 先 dispose 旧的再启动新的；LaunchedEffect 取消旧协程再启动新的；
    // SideEffect 在每次成功 apply 之后都会再跑一次。
    println(">> user: Ada -> Grace（带 key 的 effect 重启）")
    Snapshot.withMutableSnapshot { user.value = "Grace" }
    awaitIdle()

    // 整个 Details 离开 composition：所有 effect 收尾，remember 的对象收到 onForgotten。
    println(">> showDetails = false（Details 离开 composition，所有 effect 收尾）")
    Snapshot.withMutableSnapshot { showDetails.value = false }
    awaitIdle()
    dumpTree("隐藏 details 之后：")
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
            println("DisposableEffect: 订阅 $user")
            onDispose { println("DisposableEffect: 取消订阅 $user") }
        }

        // LaunchedEffect(key)：在 Recomposer 的协程上下文里启动协程；
        // key 变化或离开 composition 时协程被取消。
        LaunchedEffect(user) {
            println("LaunchedEffect: 为 $user 启动协程")
            try {
                awaitCancellation()
            } finally {
                println("LaunchedEffect: $user 的协程被取消")
            }
        }

        // SideEffect：每次包含它的（重）组合成功 apply 之后执行，没有 key、没有清理。
        SideEffect { println("SideEffect: 组合已 apply（user=$user）") }

        RuntimeText("details(user=$user)")
    }
}

private class LoggingLifecycle(private val name: String) : RememberObserver {
    override fun onRemembered() = println("RememberObserver: '$name' 进入 composition")

    override fun onForgotten() = println("RememberObserver: '$name' 离开 composition")

    override fun onAbandoned() = println("RememberObserver: '$name' 被废弃（abandoned）")
}
