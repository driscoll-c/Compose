package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot

suspend fun keyAndSlotExample() {
    // 三组对照：默认 remember 把状态留在 slot 位置上；remember(item) 在 item 变化时丢弃重算；
    // key(item) 让整个 group 拥有可移动的身份，状态跟着 item 走，runtime 发出 move 而不是重建。
    println("Plain remember: remembered values stay with slot positions.")
    runListReorder(SlotMode.PLAIN)

    println()
    println("remember(item): each slot recalculates when a different item reaches that position.")
    runListReorder(SlotMode.REMEMBER_KEY)

    println()
    println("key(item): group identity follows the item, so nodes and state MOVE instead of being rebuilt.")
    runListReorder(SlotMode.KEY_GROUP)
}

private enum class SlotMode(val label: String) {
    // 不带 key：remember 的值属于 slot 位置。
    PLAIN("plain-list"),

    // remember(item)：位置上的 item 变了就丢弃旧值、重新计算。
    REMEMBER_KEY("remember-key-list"),

    // key(item)：group 身份跟随 item，重排时 Applier 收到 move 操作，状态原样保留。
    KEY_GROUP("key-group-list"),
}

private suspend fun runListReorder(mode: SlotMode) = runHeadlessComposition(mode.label) {
    // 列表顺序变化后，composition 的调用顺序也会变化，适合观察 slot identity。
    val items = mutableStateOf(listOf("A", "B", "C"))
    val tokens = RowTokenFactory()

    setContent {
        ListTree(items.value, mode, tokens)
    }
    awaitIdle()
    dumpTree("Initial order A, B, C:")

    // 只重排列表，不新增或删除元素，用来专注观察 remember 状态如何跟随 slot/key。
    Snapshot.withMutableSnapshot {
        items.value = listOf("C", "A", "B")
    }
    awaitIdle()
    dumpTree("After reorder to C, A, B:")
}

@Composable
private fun ListTree(items: List<String>, mode: SlotMode, tokens: RowTokenFactory) {
    RuntimeGroup(mode.label) {
        items.forEach { item ->
            when (mode) {
                // key() 给 group 一个跟随 item 的身份；重排时观察 Applier 输出的 move 日志。
                SlotMode.KEY_GROUP -> key(item) { Row(item, tokens, mode) }
                else -> Row(item, tokens, mode)
            }
        }
    }
}

@Composable
private fun Row(item: String, tokens: RowTokenFactory, mode: SlotMode) {
    RuntimeGroup("row($item)") {
        val token = when (mode) {
            // 默认 remember 只看当前位置；列表重排后 token 仍留在原位置，和新 item 错配。
            SlotMode.PLAIN -> remember { tokens.next(item) }
            // item 变了就重新计算，避免错配——但代价是旧状态被丢弃重建（token 编号会继续增长）。
            SlotMode.REMEMBER_KEY -> remember(item) { tokens.next(item) }
            // group 已经由外层 key(item) 锚定到 item，普通 remember 会跟着 group 一起移动。
            SlotMode.KEY_GROUP -> remember { tokens.next(item) }
        }
        RuntimeText("item=$item remembers $token")
    }
}

private class RowTokenFactory {
    private var nextId = 0

    fun next(item: String): String {
        // token 记录“最初是为哪个 item 创建的”，重排后是否错位、是否重建一眼就能看出来。
        nextId += 1
        val token = "token-$nextId-created-for-$item"
        println("create row token -> $token")
        return token
    }
}
