package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot

suspend fun keyAndSlotExample() {
    // 三组对照：默认 remember 把状态留在 slot 位置上；remember(item) 在 item 变化时丢弃重算；
    // key(item) 让整个 group 拥有可移动的身份，状态跟着 item 走，runtime 发出 move 而不是重建。
    println("plain remember：remembered 值留在 slot 位置上。")
    runListReorder(SlotMode.PLAIN)

    println()
    println("remember(item)：当不同的 item 来到某个位置时，该 slot 丢弃旧值重新计算。")
    runListReorder(SlotMode.REMEMBER_KEY)

    println()
    println("key(item)：group 身份跟随 item，节点和状态被移动（move）而不是重建。")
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
    dumpTree("初始顺序 A, B, C：")

    // 只重排列表，不新增或删除元素，用来专注观察 remember 状态如何跟随 slot/key。
    Snapshot.withMutableSnapshot {
        items.value = listOf("C", "A", "B")
    }
    awaitIdle()
    dumpTree("重排为 C, A, B 之后：")
}

@Composable
private fun ListTree(items: List<String>, mode: SlotMode, tokens: RowTokenFactory) {
    RuntimeGroup(mode.label) {
        if (mode == SlotMode.KEY_GROUP) {
            items.forEach { item ->
                // key() 给 group 一个跟随 item 的身份；重排时观察 Applier 输出的 move 日志。
                //
                // 注意：movable group 只在“同一个父 group 的兄弟”之间匹配。key() 必须是循环体的
                // 直接内容——如果把它包进每次迭代各自的 if/when 分支组里，每个 key group 都成了
                // 自己包装组的独生子，兄弟间无从匹配，重排就退化成整行销毁重建（key 等于白加）。
                // 所以这里把 mode 判断提到循环外面，而不是写在循环体内。
                key(item) { Row(item, tokens, mode) }
            }
        } else {
            items.forEach { item ->
                Row(item, tokens, mode)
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
        println("创建 row token -> $token")
        return token
    }
}
