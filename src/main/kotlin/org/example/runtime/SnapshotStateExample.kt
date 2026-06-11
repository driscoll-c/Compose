package org.example.runtime

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

suspend fun snapshotStateExample() = coroutineScope {
    // mutableStateOf 创建的是 snapshot-aware state，Compose 可以追踪它的读写。
    val firstName = mutableStateOf("Ada")
    val lastName = mutableStateOf("Lovelace")

    var derivedRuns = 0
    // derivedStateOf 会缓存计算结果；只有它读取过的 state 变化后，下一次读取才重新计算。
    val fullName = derivedStateOf {
        derivedRuns += 1
        "${firstName.value} ${lastName.value}"
    }

    println("derivedStateOf caches its calculation until one of its snapshot reads changes.")
    println("read #1 -> ${fullName.value}; derived calculations = $derivedRuns")
    println("read #2 -> ${fullName.value}; derived calculations = $derivedRuns")

    firstName.value = "Grace"
    println("after firstName change -> ${fullName.value}; derived calculations = $derivedRuns")

    // withMutableSnapshot 把多次写入放进同一个 snapshot 事务里，一起 apply。
    Snapshot.withMutableSnapshot {
        firstName.value = "Katherine"
        lastName.value = "Johnson"
    }
    println("after one mutable snapshot transaction -> ${fullName.value}; derived calculations = $derivedRuns")

    // 默认的 structuralEqualityPolicy 下，写入和当前值“相等”的内容根本不算变更：
    // state 不会通知观察者，derived 也不会重算。（示例 5 会展示它对重组的影响。）
    firstName.value = "Katherine"
    println("after writing an equal value -> ${fullName.value}; derived calculations = $derivedRuns")

    println()
    println("snapshotFlow observes snapshot reads and emits when those reads are invalidated.")
    val counter = mutableStateOf(0)
    val flowJob = launch {
        // snapshotFlow 会记录 block 里读取到的 snapshot state，并在这些 state 变化后重新发射。
        snapshotFlow { counter.value }
            .take(3)
            .collect { value -> println("snapshotFlow emitted $value") }
    }

    yield()
    counter.value = 1
    // 非 UI 环境下手动发送 apply 通知，让 snapshotFlow 立即看到这次变更。
    Snapshot.sendApplyNotifications()
    yield()

    counter.value = 2
    Snapshot.sendApplyNotifications()
    flowJob.join()
}
