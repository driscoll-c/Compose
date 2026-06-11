package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot

suspend fun movableContentExample() {
    // 普通 composable 的身份绑定在“调用位置”上：换一个父节点出现，等于旧的销毁、新的重建。
    println("Without movableContentOf: content re-appearing under a new parent is rebuilt from scratch.")
    runPaneSwitch(useMovable = false)

    println()
    // movableContentOf 给内容一个独立于调用位置的身份：同一帧里从一处消失、另一处出现，
    // runtime 会把节点和 remembered 状态整体搬过去（观察 Applier 的 remove + insert 和 token）。
    println("With movableContentOf: the same nodes and remembered state MOVE to the new parent.")
    runPaneSwitch(useMovable = true)
}

private suspend fun runPaneSwitch(useMovable: Boolean) = runHeadlessComposition(
    label = if (useMovable) "movable" else "recreate",
) {
    val showInLeft = mutableStateOf(true)
    val tokens = PlayerTokenFactory()

    setContent {
        val player: @Composable () -> Unit =
            if (useMovable) {
                // movableContentOf 必须配合 remember：如果每次重组都新建一个 movable content，
                // 旧实例的状态就直接作废了，等于白做。
                remember { movableContentOf { Player(tokens) } }
            } else {
                { Player(tokens) }
            }

        RuntimeGroup("screen") {
            RuntimeGroup("left-pane") {
                if (showInLeft.value) player()
            }
            RuntimeGroup("right-pane") {
                if (!showInLeft.value) player()
            }
        }
    }
    awaitIdle()
    dumpTree("Player in the left pane:")

    println(">> move the player to the right pane")
    Snapshot.withMutableSnapshot { showInLeft.value = false }
    awaitIdle()
    dumpTree("After switching panes:")
}

@Composable
private fun Player(tokens: PlayerTokenFactory) {
    RuntimeGroup("player") {
        // token 没变 => 节点和 remembered 状态被移动；token 变了 => 内容被销毁后重建。
        val token = remember { tokens.next() }
        RuntimeText("video remembers $token")
    }
}

private class PlayerTokenFactory {
    private var nextId = 0

    fun next(): String {
        nextId += 1
        val token = "token-$nextId"
        println("create player state -> $token")
        return token
    }
}
