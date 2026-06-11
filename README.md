# Compose Runtime Examples

Run all examples:

```bash
./gradlew run
```

Run only specific examples by number:

```bash
./gradlew run --args="5"
./gradlew run --args="4 10"
```

The examples are intentionally headless. They use Compose Runtime without Compose UI, so the console
output shows the runtime mechanics directly.

## Examples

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

The shared runtime sandbox lives in `HeadlessRuntime.kt`.
# Compose
