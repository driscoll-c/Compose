package org.example.runtime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf

// compositionLocalOf：runtime 追踪谁读了 .current，值变化时只失效那些读者。
private val LocalDynamicTheme = compositionLocalOf { "unset" }

// staticCompositionLocalOf：不做读追踪（读取更便宜），但值变化时 provider 范围内的内容整体重组。
private val LocalStaticTheme = staticCompositionLocalOf { "unset" }

suspend fun compositionLocalExample() {
    println("compositionLocalOf: only the composable that reads .current recomposes.")
    runThemeChange(useStatic = false)

    println()
    println("staticCompositionLocalOf: everything under the provider recomposes (cheap reads, expensive writes).")
    runThemeChange(useStatic = true)
}

private suspend fun runThemeChange(useStatic: Boolean) = runHeadlessComposition(
    label = if (useStatic) "static-local" else "dynamic-local",
) {
    val theme = mutableStateOf("light")

    setContent {
        // 根作用域读了 theme.value（为了 provide），所以它自己每次都会重组；
        // 关键看中间不读 local 的 ThemeSection 会不会被连带重组。
        println("composing provider root")
        val local = if (useStatic) LocalStaticTheme else LocalDynamicTheme
        CompositionLocalProvider(local provides theme.value) {
            ThemeSection(useStatic)
        }
    }
    awaitIdle()
    dumpTree("Initial composition:")

    println(">> theme: light -> dark (watch whether ThemeSection recomposes)")
    Snapshot.withMutableSnapshot { theme.value = "dark" }
    awaitIdle()
    dumpTree("After theme change:")
}

@Composable
private fun ThemeSection(useStatic: Boolean) {
    // 这一层没有读 local：dynamic 模式下它会被跳过；static 模式下它也会被强制重组。
    println("composing ThemeSection (does NOT read the local)")
    RuntimeGroup("section") {
        ThemeLabel(useStatic)
    }
}

@Composable
private fun ThemeLabel(useStatic: Boolean) {
    println("composing ThemeLabel (reads the local)")
    val theme = if (useStatic) LocalStaticTheme.current else LocalDynamicTheme.current
    RuntimeText("theme=$theme")
}
