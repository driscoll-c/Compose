package org.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Button
import androidx.compose.material.Divider
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.singleWindowApplication

// 真窗口入口：./gradlew runUi
//
// 分层对照（自底向上）：
//   runtime                          —— 和 headless 示例完全同一套：state、remember、key、重组
//   compose.ui                       —— singleWindowApplication（窗口 + 渲染循环）、Layout（测量/布局）、Modifier
//   compose.foundation               —— Column / Row / verticalScroll / background
//   compose.material                 —— MaterialTheme / Button / Text / Divider
//
// headless 仓库里的 LogNode/LoggingApplier 在这里对应 LayoutNode/UiApplier：
// 同一个 Recomposer 驱动，只是 Applier 的目标从“打印日志的树”换成了“会测量、布局、绘制的树”。
fun main() = singleWindowApplication(
    title = "Compose UI 桥接示例：runtime 之上的那几层",
    state = WindowState(size = DpSize(560.dp, 720.dp)),
) {
    MaterialTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            BridgeDemos()
        }
    }
}

@Composable
private fun BridgeDemos() {
    // 根作用域没有读任何 state：点任何按钮它都不该重组（这行只会在启动时打印一次）。
    println("正在组合 BridgeDemos（根）")
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CounterBridge()
        Divider()
        KeyReorderBridge()
        Divider()
        LayoutBridge()
    }
}

// ── ① 桥接 headless 示例 2/3 ─────────────────────────────────────────────────
// 同一套“state 写入 -> 失效 -> 重组”的逻辑，Applier 从 LoggingApplier 换成了 LayoutNode 树。
// 只有这块区域读了 itemCount，所以点按钮时 BridgeDemos/其它区域不会重组（donut-hole，示例 5）。
@Composable
private fun CounterBridge() {
    val itemCount = remember { mutableStateOf(1) }
    // 和示例 3 相同的调试手法：组合期间递增一个普通 var（非 snapshot state，不会引发失效循环），
    // 直接在界面上显示这块内容重组了多少次。
    val compositions = remember { PlainCounter() }
    compositions.value += 1
    println("正在组合 CounterBridge（itemCount=${itemCount.value}，第 ${compositions.value} 次）")

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("① 示例 2 的 CounterTree，跑在真正的 LayoutNode 上", style = MaterialTheme.typography.subtitle1)
        Text("本区域重组次数：${compositions.value}（其它区域不会跟着重组）")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { itemCount.value = (itemCount.value - 1).coerceAtLeast(0) }) { Text("-") }
            Button(onClick = { itemCount.value += 1 }) { Text("+") }
        }
        Text("itemCount=${itemCount.value}")
        repeat(itemCount.value) { index ->
            // 对应 headless 版的 RuntimeText("dynamic-child-$index")：
            // 增删条目时，底下发生的就是示例 2 里看到的 insert/remove。
            Text("dynamic-child-$index")
        }
    }
}

private class PlainCounter {
    var value = 0
}

// ── ② 桥接 headless 示例 4 ──────────────────────────────────────────────────
// key(item) 让每行的身份跟随 item：轮转顺序后 remember 的 token 不重算、不错位。
// headless 版里同一步会打出 Applier 的 move 日志；这里则是 LayoutNode 被真实移动。
@Composable
private fun KeyReorderBridge() {
    val items = remember { mutableStateOf(listOf("A", "B", "C")) }
    val tokens = remember { UiTokenFactory() }
    // 点“轮转顺序”后看终端：这行会重新打印，但下面不会出现新的“创建 row token”——
    // key(item) 让状态跟着 item 移动了（对照 headless 示例 4 的 move 日志）。
    println("正在组合 KeyReorderBridge（顺序=${items.value}）")

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("② 示例 4 的 key(item) 重排：行状态跟随 item", style = MaterialTheme.typography.subtitle1)
        // key() 依旧要作为循环体的直接内容（示例 4 里踩过的坑在 UI 层同样成立）。
        items.value.forEach { item ->
            key(item) {
                val token = remember { tokens.next(item) }
                Text("item=$item remembers $token")
            }
        }
        Button(onClick = { items.value = items.value.drop(1) + items.value.first() }) {
            Text("轮转顺序")
        }
    }
}

private class UiTokenFactory {
    private var nextId = 0

    fun next(item: String): String {
        nextId += 1
        val token = "token-$nextId-created-for-$item"
        println("创建 row token -> $token")
        return token
    }
}

// ── ③ ui 层真正新增的东西：测量与布局 ───────────────────────────────────────
// Layout {} 底下就是 ComposeNode<LayoutNode, ...>——与 HeadlessRuntime 里的 RuntimeGroup
// 完全同构；区别在于 LayoutNode 多了 runtime 一无所知的 measure/place 阶段和绘制能力。
@Composable
private fun LayoutBridge() {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("③ 自定义 Layout：ui 层新增的测量/布局阶段", style = MaterialTheme.typography.subtitle1)
        DiagonalStack {
            layerColors.forEachIndexed { index, color ->
                Text(
                    "layer-$index",
                    modifier = Modifier.background(color).padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

private val layerColors = listOf(
    Color(0xFFBBDEFB),
    Color(0xFFC8E6C9),
    Color(0xFFFFF9C4),
    Color(0xFFFFCCBC),
)

@Composable
private fun DiagonalStack(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content = content, modifier = modifier) { measurables, constraints ->
        // 测量：runtime 只负责“把节点放进树”，孩子多大、摆在哪，全是 ui 层在这里决定的。
        // 注意：拖动窗口大小时这行会打印，但不会出现任何“正在组合”——
        // 测量/布局是 ui 层独立于重组的阶段，约束变化不需要重组。
        println("测量 DiagonalStack（maxWidth=${constraints.maxWidth}px）")
        val placeables = measurables.map { it.measure(constraints) }
        val step = 28.dp.roundToPx()
        val offset = step * (placeables.size - 1).coerceAtLeast(0)
        val width = ((placeables.maxOfOrNull { it.width } ?: 0) + offset).coerceAtMost(constraints.maxWidth)
        val height = (placeables.maxOfOrNull { it.height } ?: 0) + offset
        layout(width, height) {
            // 布局：每个孩子沿对角线错开摆放。
            placeables.forEachIndexed { index, placeable ->
                placeable.placeRelative(x = index * step, y = index * step)
            }
        }
    }
}
