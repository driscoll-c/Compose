# Compose Runtime Examples

Run all headless examples:

```bash
./gradlew run
```

Run only specific examples by number:

```bash
./gradlew run --args="5"
./gradlew run --args="4 10"
```

Open the windowed UI bridge demo (compose.ui / foundation / material on desktop):

```bash
./gradlew runUi
```

The examples are intentionally headless. They use Compose Runtime without Compose UI, so the console
output shows the runtime mechanics directly.

## Layering

Each package maps to exactly one layer:

```
material        design system: Button, Text, MaterialTheme       org.example.ui
foundation      building blocks: Column, Row, scroll, background  org.example.ui
ui              LayoutNode tree (the real Applier), Modifier,     org.example.ui
                measure/layout/draw via Skiko/Skia, input
animation-core  Animatable/tween, driven by a frame clock only    org.example.animation (example 11)
runtime         slot table, Recomposer, snapshots, Applier API    org.example.runtime (examples 1-10)
```

## Headless examples — runtime layer (`org.example.runtime`)

1. `SnapshotStateExample.kt`
   - `mutableStateOf`
   - `derivedStateOf` caching
   - structural equality: writing an equal value is not a change
   - `Snapshot.withMutableSnapshot`
   - `snapshotFlow`

2. `RecompositionExample.kt`
   - a custom `Applier`
   - node insertion and removal
   - state-driven recomposition

3. `RememberExample.kt`
   - plain `remember`
   - keyed `remember(label)`
   - structural equality avoiding invalidation
   - counting recompositions with `SideEffect`

4. `KeyAndSlotExample.kt`
   - state belongs to slot positions by default
   - `remember(item)` recalculates when the item at a slot changes
   - `key(item)` moves group identity with the item — the applier emits `move` instead of rebuilding

5. `SkippingExample.kt`
   - the scope that reads state is the scope that recomposes (donut-hole skipping)
   - children with unchanged parameters are skipped
   - `derivedStateOf` only invalidates readers when its result changes

6. `EffectsExample.kt`
   - `SideEffect`, `DisposableEffect`, `LaunchedEffect` timing and teardown
   - keyed effects restarting when the key changes
   - `RememberObserver`: objects that observe entering/leaving the composition

7. `CompositionLocalExample.kt`
   - `compositionLocalOf`: only readers of `.current` recompose
   - `staticCompositionLocalOf`: the whole provider subtree recomposes

8. `StateCollectionsExample.kt`
   - mutating a plain list inside `mutableStateOf` is invisible to the runtime
   - `mutableStateListOf` / `mutableStateMapOf` track element-level writes

9. `MovableContentExample.kt`
   - without `movableContentOf`, content moved to a new parent is rebuilt
   - with `movableContentOf`, nodes and remembered state move intact

10. `SnapshotAdvancedExample.kt`
    - snapshot isolation (`takeSnapshot`)
    - apply conflicts between mutable snapshots
    - custom `SnapshotMutationPolicy` merging and `neverEqualPolicy`
    - `Snapshot.observe` read tracking — the primitive behind invalidation

## Headless example — animation-core layer (`org.example.animation`)

Still headless, but one layer above runtime: `Animatable`/`tween` are not runtime APIs.
The example lives in its own package to keep the layer boundary visible.

11. `AnimationExample.kt`
    - `Animatable` from `animation-core` running headless
    - `withFrameNanos` driven by hand-fed frame timestamps (deterministic 60fps)
    - each animation frame is just a state write followed by one recomposition

## UI bridge (`org.example.ui.UiMain.kt`)

A real desktop window (Compose Multiplatform) mirroring the headless examples:

- section 1: example 2's `CounterTree` on a real `LayoutNode` tree, with a live recomposition counter
- section 2: example 4's `key(item)` reorder — row state follows the item when the list rotates
- section 3: a custom `Layout {}` showing what the ui layer adds on top of runtime: measure and placement

`LogNode`/`LoggingApplier` in `HeadlessRuntime.kt` correspond to `LayoutNode`/`UiApplier` in compose.ui —
same Recomposer, different Applier target.

The shared runtime sandbox lives in `HeadlessRuntime.kt`.
# Compose
