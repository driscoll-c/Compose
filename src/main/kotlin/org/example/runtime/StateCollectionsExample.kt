package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.snapshots.SnapshotStateMap

suspend fun stateCollectionsExample() = runHeadlessComposition("state-collections") {
    // 反面教材：把普通可变 List 装进 mutableStateOf。state 追踪的是“List 引用”这一个值，
    // 对 List 的原地修改完全绕开 snapshot 系统，runtime 根本不知道发生了什么。
    val plainList = mutableStateOf(mutableListOf("A"))

    // mutableStateListOf / mutableStateMapOf：每一次元素级的 add/set/remove 都是 snapshot 写，
    // 可以被精确追踪，只失效真正读过它的 scope。
    val stateList = mutableStateListOf("A")
    val stateMap = mutableStateMapOf("volume" to 1)

    setContent {
        RuntimeGroup("collections") {
            PlainListView(plainList.value)
            StateListView(stateList)
            StateMapView(stateMap)
        }
    }
    awaitIdle()
    dumpTree("Initial composition:")

    println(">> plainList.value.add(\"B\"): in-place mutation is invisible to the snapshot system")
    plainList.value.add("B")
    awaitIdle()
    println("underlying data = ${plainList.value}, but the tree is stale:")
    dumpTree("After mutating the plain list in place (no recomposition):")

    println(">> stateList.add / stateList[0] = ... / stateMap[...] = ...: element-level snapshot writes")
    Snapshot.withMutableSnapshot {
        stateList.add("B")
        stateList[0] = "A*"
        stateMap["volume"] = 11
    }
    awaitIdle()
    dumpTree("After mutating the state collections:")
}

@Composable
private fun PlainListView(items: List<String>) {
    RuntimeGroup("plain-list") {
        items.forEach { item -> RuntimeText("plain-$item") }
    }
}

@Composable
private fun StateListView(items: SnapshotStateList<String>) {
    RuntimeGroup("state-list") {
        // 迭代 state list 就是一次 snapshot 读，这个 scope 因此订阅了列表的结构变化。
        items.forEach { item -> RuntimeText("state-$item") }
    }
}

@Composable
private fun StateMapView(map: SnapshotStateMap<String, Int>) {
    RuntimeGroup("state-map") {
        map.entries.forEach { (name, value) -> RuntimeText("$name=$value") }
    }
}
