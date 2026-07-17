package org.example.runtime

import androidx.compose.runtime.SnapshotMutationPolicy
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.snapshots.Snapshot

suspend fun snapshotAdvancedExample() {
    println("a) snapshot 隔离：snapshot 是所有 state 的一份冻结、一致的视图")
    isolationSection()

    println()
    println("b) apply 冲突：两个 snapshot 基于同一基线写同一个 state")
    conflictSection()

    println()
    println("c) 自定义合并策略：并发写入可以被合并而不是失败")
    mergePolicySection()

    println()
    println("d) mutation policy 决定什么才算“变更”")
    equalityPolicySection()

    println()
    println("e) Snapshot.observe：重组与 snapshotFlow 背后的读追踪原语")
    readObservationSection()
}

private fun isolationSection() {
    val name = mutableStateOf("v1")
    // takeSnapshot 拿到的是“此刻所有 state”的一致只读视图；之后全局的修改它看不到。
    val frozen = Snapshot.takeSnapshot()
    name.value = "v2"
    println("全局 snapshot 读到 -> ${name.value}")
    frozen.enter { println("冻结的 snapshot 读到 -> ${name.value}") }
    frozen.dispose()
}

private fun conflictSection() {
    val counter = mutableStateOf(0)
    // 两个 mutable snapshot 基于同一个基线；各自在隔离环境里修改同一个 state。
    val first = Snapshot.takeMutableSnapshot()
    val second = Snapshot.takeMutableSnapshot()
    try {
        first.enter { counter.value += 1 }
        second.enter { counter.value += 10 }
        println("apply 第一个 -> succeeded=${first.apply().succeeded}")
        // 默认的 structuralEqualityPolicy 不知道怎么合并两笔并发写入，第二个 apply 失败。
        println("apply 第二个 -> succeeded=${second.apply().succeeded}（写冲突）")
        println("冲突之后 counter = ${counter.value}")
    } finally {
        first.dispose()
        second.dispose()
    }
}

private fun mergePolicySection() {
    // 自定义 policy 告诉 runtime 怎么合并并发写入——这里实现“计数器语义”：增量相加。
    val counter = mutableStateOf(0, counterMergePolicy())
    val first = Snapshot.takeMutableSnapshot()
    val second = Snapshot.takeMutableSnapshot()
    try {
        first.enter { counter.value += 1 }
        second.enter { counter.value += 10 }
        println("apply 第一个 -> succeeded=${first.apply().succeeded}")
        println("apply 第二个 -> succeeded=${second.apply().succeeded}（由策略合并）")
        println("合并后的 counter = ${counter.value}")
    } finally {
        first.dispose()
        second.dispose()
    }
}

// merge(previous, current, applied)：previous = 快照创建时的基线值，
// current = 此刻的全局值，applied = 快照里写入的值。返回 null 表示无法合并（冲突）。
private fun counterMergePolicy(): SnapshotMutationPolicy<Int> = object : SnapshotMutationPolicy<Int> {
    override fun equivalent(a: Int, b: Int): Boolean = a == b

    override fun merge(previous: Int, current: Int, applied: Int): Int = current + (applied - previous)
}

private fun equalityPolicySection() {
    // 默认 structuralEqualityPolicy：写入“相等”的值不算变更（参考示例 1 和 3）。
    val structural = mutableStateOf("same")
    // neverEqualPolicy：每次写入都算变更，即使值相同——用于“事件式”地强制通知观察者。
    val never = mutableStateOf("same", neverEqualPolicy())

    val reported = mutableListOf<String>()
    val handle = Snapshot.registerApplyObserver { changed, _ ->
        if (structural in changed) reported += "structural"
        if (never in changed) reported += "neverEqual"
    }
    try {
        structural.value = "same"
        never.value = "same"
        Snapshot.sendApplyNotifications()
    } finally {
        handle.dispose()
    }
    println("写入相等值之后被报告为变更的 state：$reported")
}

private fun readObservationSection() {
    val flag = mutableStateOf(true)
    val left = mutableStateOf("L")
    val right = mutableStateOf("R")
    val names: Map<Any, String> = mapOf(flag to "flag", left to "left", right to "right")

    fun render(): String = if (flag.value) left.value else right.value

    // Snapshot.observe 能记录 block 里发生的每一次 snapshot 读。
    // Recomposer 用同样的机制为每个 recompose scope 记录“读集合”，
    // 再和 apply observer 上报的“写集合”求交集，决定谁需要重组。
    fun observedReads(): List<String> {
        val reads = mutableListOf<String>()
        Snapshot.observe(readObserver = { state -> names[state]?.let(reads::add) }) {
            render()
        }
        return reads
    }

    println("flag=true  -> render() 读取了 ${observedReads()}")
    flag.value = false
    println("flag=false -> render() 读取了 ${observedReads()}（依赖集合随分支变化）")
}
