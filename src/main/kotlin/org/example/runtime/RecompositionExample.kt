package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot

suspend fun recompositionExample() = runHeadlessComposition("recompose") {
    // 这个 state 在 composition 中被读取，因此写入它会让对应 recompose scope 失效。
    val itemCount = mutableStateOf(1)

    setContent {
        CounterTree(itemCount.value)
    }
    awaitIdle()
    dumpTree("Initial composition:")

    // 改成 3 后，Runtime 会复用已有节点，并插入新增的两个 dynamic-child。
    Snapshot.withMutableSnapshot {
        itemCount.value = 3
    }
    awaitIdle()
    dumpTree("After itemCount = 3:")

    // 改成 0 后，Runtime 会删除循环里不再需要的动态子节点。
    Snapshot.withMutableSnapshot {
        itemCount.value = 0
    }
    awaitIdle()
    dumpTree("After itemCount = 0:")
}

@Composable
private fun CounterTree(itemCount: Int) {
    RuntimeGroup("counter") {
        // 这个文本节点会保留位置，只更新 name。
        RuntimeText("itemCount=$itemCount")
        repeat(itemCount) { index ->
            RuntimeText("dynamic-child-$index")
        }
    }
}
