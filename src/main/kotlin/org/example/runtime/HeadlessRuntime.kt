package org.example.runtime

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ComposeNode
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import androidx.compose.runtime.Updater
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

// 一个最小的“虚拟 UI 节点”。它不渲染界面，只记录 Compose Runtime 生成的树结构。
class LogNode(var name: String) {
    val children: MutableList<LogNode> = mutableListOf()

    fun dump(indent: String = ""): String = buildString {
        append(indent).append("- ").append(name).appendLine()
        children.forEach { child -> append(child.dump("$indent  ")) }
    }
}

/**
 * Applier 是 Compose Runtime 和具体 UI 树之间的桥。
 *
 * 在 Android/Compose UI 里，Applier 会操作真实的 LayoutNode；这里为了学习 runtime，
 * 我们只维护一棵 LogNode 树，并把插入、删除、移动操作打印出来。
 */
class LoggingApplier(root: LogNode, private val label: String) : AbstractApplier<LogNode>(root) {
    override fun insertTopDown(index: Int, instance: LogNode) {
        current.children.add(index, instance)
        log("insert '${instance.name}' into '${current.name}' at $index")
    }

    // 这个示例在 top-down 阶段就把节点接到树上，因此 bottom-up 阶段不需要额外处理。
    override fun insertBottomUp(index: Int, instance: LogNode) = Unit

    override fun remove(index: Int, count: Int) {
        val removed = current.children.subList(index, index + count).map { it.name }
        repeat(count) { current.children.removeAt(index) }
        log("remove $removed from '${current.name}' at $index")
    }

    override fun move(from: Int, to: Int, count: Int) {
        if (from == to || count == 0) return

        val moving = current.children.subList(from, from + count).toList()
        current.children.subList(from, from + count).clear()
        val destination = if (to > from) to - count else to
        current.children.addAll(destination, moving)

        log("move ${moving.map { it.name }} in '${current.name}' from $from to $to")
    }

    override fun onClear() {
        // Composition.dispose 的清理路径会触发不止一次 clear；树已经为空时直接跳过，
        // 避免每个示例结尾出现重复的 clear 日志。
        if (root.children.isEmpty()) return
        root.children.clear()
        log("clear '${root.name}'")
    }

    private fun log(message: String) {
        println("[$label] $message")
    }
}

class HeadlessCompositionHarness internal constructor(
    private val composition: Composition,
    private val recomposer: Recomposer,
    private val frameClock: BroadcastFrameClock,
    val root: LogNode,
) {
    private var objectsInitialized = false

    fun setContent(content: @Composable () -> Unit) {
        composition.setContent(content)
    }

    suspend fun awaitIdle() {
        // headless 环境没有真实屏幕帧，所以要手动发送 snapshot 通知和 frame，
        // 让 Recomposer 有机会把失效的 scope 重组并应用到 Applier。
        var iterations = 0
        do {
            Snapshot.sendApplyNotifications()
            frameClock.sendFrame(System.nanoTime())
            yield()
            iterations += 1
            if (iterations % 5000 == 0) {
                val field = Recomposer::class.java.getDeclaredField("movableContentAwaitingInsert")
                field.isAccessible = true
                val queue = field.get(recomposer) as List<*>
                println(
                    "[debug] awaitIdle spinning: state=${recomposer.currentState.value} " +
                        "hasPendingWork=${recomposer.hasPendingWork} awaitingInsert=${queue.size} " +
                        "refs=$queue"
                )
                check(iterations < 20000) { "awaitIdle stuck" }
            }
        } while (recomposer.currentState.value > Recomposer.State.Idle || recomposer.hasPendingWork)

        if (!objectsInitialized) {
            // 首次 composition 完成后通知 snapshot 系统：这些对象已经初始化完毕，
            // 后续 state 写入才应该作为“变更”触发观察者。
            Snapshot.notifyObjectsInitialized()
            objectsInitialized = true
        }
    }

    fun dumpTree(title: String) {
        println(title)
        print(root.dump())
    }
}

suspend fun runHeadlessComposition(
    label: String,
    block: suspend HeadlessCompositionHarness.() -> Unit,
) = coroutineScope {
    // 搭出一个最小 Compose Runtime 运行环境：Recomposer + Applier + Composition。
    val root = LogNode("$label-root")
    val frameClock = BroadcastFrameClock()
    val recomposer = Recomposer(coroutineContext + frameClock)
    val applier = LoggingApplier(root, label)
    val composition = Composition(applier, recomposer)
    val recomposerJob = launch(frameClock) { recomposer.runRecomposeAndApplyChanges() }

    try {
        // 等 Recomposer 真正开始运行后再 setContent，否则它还没有注册 snapshot apply observer。
        recomposer.currentState.first { state -> state >= Recomposer.State.Idle }
        HeadlessCompositionHarness(composition, recomposer, frameClock, root).block()
    } finally {
        composition.dispose()
        recomposer.close()
        recomposerJob.cancelAndJoin()
    }
}

// RuntimeGroup 对应“有子节点的 Compose 节点”，可以理解成这个学习版里的容器。
@Composable
fun RuntimeGroup(name: String, content: @Composable () -> Unit) {
    ComposeNode<LogNode, LoggingApplier>(
        factory = { LogNode(name) },
        update = { setName(name) },
        content = content,
    )
}

// RuntimeText 对应叶子节点，用来观察文本更新时节点是否复用。
@Composable
fun RuntimeText(text: String) {
    ComposeNode<LogNode, LoggingApplier>(
        factory = { LogNode(text) },
        update = { setName(text) },
    )
}

private fun Updater<LogNode>.setName(name: String) {
    // set 会在参数变化时更新已有节点，而不是每次都重新创建节点。
    set(name) { this.name = it }
}
