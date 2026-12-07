# Architecture Decision Record: Environmental Flux Spatial Representation & Storage

- **Status:** **Approved Architectural Direction — Option D (Hybrid Spatial Model)** (Approved December 7, 2026; spatial scale, vertical subdivision, and numerical mechanics remain unresolved)
- **Tasks:** Task E (Initial Spatial ADR) & Task E.1 (Option D Approval, Region Geometry Contract & Persistence Feasibility Review)
- **Repository:** `Texnobola/Anankeia` (`main`)
- **Baseline:** Commit `d041a82fcdc1f01d77fab6f5745323d634ab2b36` (`the E`)
- **Platform:** Minecraft `26.2` | NeoForge `26.2.0.95` | Java `25` | Mod ID `anankor`

---

## 1. Purpose and Scope

Task D established the minimal server-authoritative query domain for Environmental Flux inside `com.anankor.mod.flux.environment`:
- `EnvironmentalFluxConcentration`
- `EnvironmentalFluxSample`
- `EnvironmentalFluxProvider` (`UNCONFIGURED` default)
- `EnvironmentalFluxService`

Task E evaluated four spatial candidates for representing and storing Environmental Flux across the Minecraft world. On **December 7, 2026**, the project author approved **Option D — Hybrid Environmental Flux Spatial Model** as the target technical architecture.

**Task E.1 additions:**
1. Record explicit author approval of **Option D** and distinguish the approved three-layer software architecture from unresolved lore and numeric rules.
2. Specify the formal **Region Geometry Contract** (including negative-coordinate floor-division math and optional vertical subdivision evaluation).
3. Specify the **Server Configuration Contract** and safe unconfigured/schema-migration guarantees.
4. Correct earlier `SavedDataStorage` + LRU cache assumptions based on bytecode/API inspection of Minecraft `26.2` and NeoForge `26.2.0.95`.

**Scope boundary:** This ADR defines design contracts only. It does **not** implement configuration registration, coordinate types, storage, caching, depletion, replenishment, leakage deposits, plant mechanics, or gameplay effects, and it preserves all Task A–D behavior unchanged.

---

## 2. Approved Architecture, Canon Constraints & Unresolved Decisions

### 2.1 Approved Technical Direction (Option D — Hybrid Spatial Model, Approved Dec 7, 2026)

Option D separates Environmental Flux into three distinct layers behind `EnvironmentalFluxProvider`:

1. **Layer 1 — Broad Environmental Background Field:** Represents broad Environmental Flux distribution across the world, supporting invisible fog and currents. Generation algorithm, spatial variation, and dimension baseline distribution remain unresolved and pluggable.
2. **Layer 2 — Sparse Finite Local Reservoirs:** Stores mutable local Environmental Flux supply and deviations from the background using **coarse multi-chunk spatial cells**, rather than treating every individual Minecraft chunk as an independent canonical reservoir. Only areas deviating from equilibrium require persistent state.
3. **Layer 3 — Localized Accumulation Conditions:** Tracks localized accumulation states such as **Suffocated Flux**. Suffocated Flux remains an accumulation condition of Environmental Flux—not a separate substance or independent resource pool.

*Important distinction:* Approving Option D establishes a **software engineering architecture**, not new lore or numerical constants.

### 2.2 Established Anankeia Canon

1. **Ubiquitous medium:** Environmental Flux exists throughout the world as invisible fog and currents.
2. **Global vs. local supply:** Global Environmental Flux is effectively infinite, whereas local environmental supply in an area is finite.
3. **Replenishment & depletion:** Environmental Flux replenishes steadily; local depletion occurs when consumption exceeds local replenishment.
4. **Generation sources:** Flux collisions, mixing, chaos, natural and unnatural actions, and usage leakage can contribute to new Environmental Flux.
5. **Exact five concentration tiers:**
   - `LOW` (`"low"`)
   - `NORMAL` (`"normal"`)
   - `HIGH` (`"high"`)
   - `EXTREME` (`"extreme"`)
   - `CRITICAL` (`"critical"`)
6. **Overwhelm effects:** Excessive Environmental Flux concentration can overwhelm users, producing dizziness, faintness, and intoxication-like effects.
7. **Suffocated Flux & plants:** Suffocated Flux is an environmental Flux accumulation condition—not a distinct substance—and plants can recondition Suffocated Flux.
8. **Strict separation from Personal Flux:** Ordinary living beings generate and store Personal Flux internally (`PlayerFluxData`) and do not normally draw or auto-refill Personal Flux from Environmental Flux.

### 2.3 Remaining Unresolved Decisions (Must Not Be Assumed or Invented)

Until explicitly decided by the project author, no implementation may hardcode defaults for:
- Number of chunks per spatial cell or exact block dimensions of a cell.
- Whether spatial cells are vertically uniform (`(dimension, regionX, regionZ)`) or vertically subdivided (`(dimension, regionX, regionY, regionZ)`).
- Cell-boundary interpolation, smoothing, or cross-cell diffusion.
- Background field algorithm and dimension concentration distribution.
- Local reservoir capacity, numerical concentration values, or density thresholds mapping state to the 5 tiers.
- Replenishment rates, depletion formulas, collision/mixing generation quantities, or leakage absorption ratios.
- Offline or unloaded-area catch-up simulation rules.
- Suffocated Flux accumulation thresholds, plant reconditioning rates/conditions, and player overwhelm/intoxication parameters.

---

## 3. Current Task D Compatibility & Future Provider Composition

### 3.1 Existing Task D Surface (Preserved Unchanged)

- `src/main/java/com/anankor/mod/flux/environment/EnvironmentalFluxConcentration.java`: Five-tier enum (`LOW`, `NORMAL`, `HIGH`, `EXTREME`, `CRITICAL`) with lowercase IDs, `StringRepresentable`, `CODEC`, and non-fallback `fromId(...)`. No unavailable sentinel or numeric values.
- `src/main/java/com/anankor/mod/flux/environment/EnvironmentalFluxSample.java`: Immutable `(boolean available, @Nullable EnvironmentalFluxConcentration concentration)` enforcing that available samples always carry a tier and unavailable samples carry `null` (never defaulting to `NORMAL`).
- `src/main/java/com/anankor/mod/flux/environment/EnvironmentalFluxProvider.java`: `@FunctionalInterface` with `getConcentration(ServerLevel level, BlockPos pos)` and `UNCONFIGURED` neutral default.
- `src/main/java/com/anankor/mod/flux/environment/EnvironmentalFluxService.java`: Static server-authoritative facade validating non-null `ServerLevel`, non-client execution (`!level.isClientSide()`), immutable `BlockPos`, and safe coercion of missing/null responses to `EnvironmentalFluxSample.unavailable()`.

### 3.2 Hybrid Layer Composition Behind `EnvironmentalFluxProvider`

Every spatial option—including the approved Option D three-layer pipeline—evaluates server-side at `(ServerLevel, BlockPos)` inside `EnvironmentalFluxProvider`:
1. If geometry or configuration is missing/unconfigured, return `EnvironmentalFluxSample.unavailable()` immediately.
2. Map `(level.dimension(), pos)` arithmetically to a coarse cell coordinate without loading chunks.
3. Sample Layer 1 (Background Field) for `(level, pos)`.
4. Look up Layer 2 (Sparse Local Reservoir) if an active/persisted deviation exists, applying lazy elapsed-time catch-up if appropriate.
5. Check Layer 3 (Localized Accumulation Conditions such as Suffocated Flux).
6. Compose Layers 1–3 via a policy into one of the five `EnvironmentalFluxConcentration` tiers wrapped in `EnvironmentalFluxSample.of(...)`.

### 3.3 Proposed Minimal Future Query Extensions (Design Only)

Future callers requiring supply, replenishment, or accumulation awareness beyond concentration tier should read a minimal snapshot contract without coupling concentration tiers to capacity or leaking unfinalized units:

```java
// DESIGN-ONLY SKETCH — NOT IMPLEMENTED IN TASK E.1
public interface EnvironmentalFluxSnapshot {
    boolean available();
    @Nullable EnvironmentalFluxConcentration concentration();
    EnvironmentalSupplyState supplyState();       // e.g., AVAILABLE, STRAINED, DEPLETED, UNKNOWN
    ReplenishmentState replenishmentState();    // e.g., STEADY, OVERDRAWN, SURPLUS, UNKNOWN
    AccumulationState accumulationState();      // e.g., NONE, SUFFOCATED, RECONDITIONING, UNKNOWN
}
```

Invariants preserved across future extensions:
- `EnvironmentalFluxConcentration` remains strictly a five-tier state independent of local storage capacity.
- Unavailable or unconfigured queries remain explicitly unavailable and never fall back to `NORMAL`.

---

## 4. Summary of Evaluated Spatial Options

| Option | Core Concept | Summary Verdict |
|---|---|---|
| **Option A — Chunk Reservoirs** | Independent reservoir per `16 × 16` chunk | Rejected: couples world mechanics to arbitrary build-chunk seams and scales poorly with explored chunks. |
| **Option B — Multi-Chunk Region Grid** | Configurable coarse multi-chunk cells | Adopted as Layer 2 storage foundation; lacks natural continuous baseline fog/currents alone. |
| **Option C — Continuous Spatial Field** | Deterministic position/dimension math | Adopted as Layer 1 baseline concept; stateless alone, cannot model finite local depletion. |
| **Option D — Hybrid Spatial Model** | Field (L1) + Coarse Cells (L2) + Accumulation (L3) | **Approved Dec 7, 2026:** models global fog + finite local pools + Suffocated Flux condition cleanly. |

---

## 5. Region Geometry Contract (Design Specification)

Future Layer 2 and Layer 3 storage must map world block coordinates into immutable, deterministic, dimension-isolated coarse spatial identifiers without touching chunks or level loading.

### 5.1 Coordinate Models: 2D Column vs. Optional 3D Vertical Subdivision

- **2D Horizontal Column Model (`RegionCoord2D`):**
  - Conceptual key: `(ResourceKey<Level> dimension, int regionX, int regionZ)`
  - Fits vertically uniform Environmental Flux columns across full dimension height.
- **3D Vertical Subdivision Model (`RegionCoord3D`):**
  - Conceptual key: `(ResourceKey<Level> dimension, int regionX, int regionY, int regionZ)`
  - Supports vertical separation (for example sky vs. surface vs. deep underground) if canon later requires altitude-distinct reservoirs.

**Open Author Decision:** Do **not** lock 2D vs. 3D yet. The geometry abstraction should define an immutable coordinate/key contract capable of supporting either column-uniform (`regionY = 0` or vertical stride disabled) or subdivided vertical cells once approved cleanly through configuration.

### 5.2 Coordinate Requirements

Every geometry implementation must satisfy all of the following invariants:
1. **Correct negative-coordinate floor division:** Never use Java integer `/` division (which truncates toward zero and doubles the width of cell `0` across `[-S+1 .. +S-1]`). Always use `Math.floorDiv(...)`.
2. **Dimension isolation:** Every coordinate key carries `ResourceKey<Level>` (or resolves strictly within a dimension-scoped store) so identical `(regionX, regionZ)` values in Overworld, Nether, End, and custom dimensions never collide.
3. **Zero chunk-loading side effects:** Mapping `(BlockPos -> RegionKey)` is pure integer arithmetic; it must never call `Level.getChunk(...)`, load chunks, or require `isLoaded(...)`.
4. **Independence from chunk boundaries:** Cell horizontal size $W_{\text{blocks}}$ is configurable (either directly in blocks or as $K \times 16$ blocks for chunk-aligned scales $K \ge 1$); arithmetic operates directly on block coordinates cleanly regardless of whether $W_{\text{blocks}}$ aligns to `16`.
5. **Deterministic and immutable:** Coordinates are immutable value objects (`record`) with stable `equals`, `hashCode`, `floorMod`-based local offsets, and exact inclusive world block bounds:
   - `minBlockX = Math.multiplyExact(regionX, horizontalSizeBlocks)` (using checked/long arithmetic for bounds near `int` extremes)
   - `maxBlockX = minBlockX + horizontalSizeBlocks - 1`
6. **Valid geometry bounds:** Reject `horizontalSizeBlocks <= 0` (and `verticalSizeBlocks <= 0` when vertical mode is enabled); never coerce invalid scale values to an arbitrary fallback size.

### 5.3 Exact Transformation Formulas

Given valid `horizontalSizeBlocks > 0` (optionally configured as `chunksPerCell * 16` if chunk-multiple units are selected):

```text
regionX = Math.floorDiv(blockX, horizontalSizeBlocks)
regionZ = Math.floorDiv(blockZ, horizontalSizeBlocks)

// If optional vertical subdivision is active with verticalSizeBlocks > 0:
regionY = Math.floorDiv(blockY, verticalSizeBlocks)
// Otherwise (column-uniform):
// regionY is omitted (or fixed canonical sentinel 0 in column-only coordinate type)

localOffsetX = Math.floorMod(blockX, horizontalSizeBlocks)   // always in [0, horizontalSizeBlocks - 1]
localOffsetZ = Math.floorMod(blockZ, horizontalSizeBlocks)   // always in [0, horizontalSizeBlocks - 1]
```

And if chunk coordinates `(chunkX = Math.floorDiv(blockX, 16), chunkZ = Math.floorDiv(blockZ, 16))` are used alongside chunk-multiple horizontal size `K`:
`Math.floorDiv(chunkX, K) == Math.floorDiv(blockX, 16 * K)` holds identically across all positive and negative integers!

### 5.4 Hypothetical Calculation Examples (Illustrative Only — Not Approved Sizes)

*Disclaimer: The sample sizes `64` blocks (`4` chunks) horizontally and `64` blocks vertically below are strictly arithmetic examples to prove boundary continuity across zero and negative coordinates—they are **NOT** approved Anankeia region dimensions.*

Assuming a **hypothetical** horizontal size $W = 64$ blocks (`2D`):

| World `(blockX, blockZ)` | `Math.floorDiv(blockX, 64)` | `Math.floorDiv(blockZ, 64)` | Resulting `(regionX, regionZ)` | Block Span Covered by Cell |
|---|---|---|---|---|
| `(0, 0)` | `0` | `0` | `(0, 0)` | `X: [0..63], Z: [0..63]` |
| `(63, 63)` | `0` | `0` | `(0, 0)` | `X: [0..63], Z: [0..63]` |
| `(64, 0)` | `1` | `0` | `(1, 0)` | `X: [64..127], Z: [0..63]` |
| `(-1, -1)` | `-1` | `-1` | `(-1, -1)` | `X: [-64..-1], Z: [-64..-1]` |
| `(-64, -1)` | `-1` | `-1` | `(-1, -1)` | `X: [-64..-1], Z: [-64..-1]` |
| `(-65, -65)` | `-2` | `-2` | `(-2, -2)` | `X: [-128..-65], Z: [-128..-65]` |
| `(-200, 128)` | `-4` | `2` | `(-4, 2)` | `X: [-256..-193], Z: [128..191]` |

Notice how `blockX = 0` starts `[0..63]` and `blockX = -1` starts `[-64..-1]` with exact symmetry—no `128`-block double cell around zero. If a **hypothetical** vertical size $H = 64$ blocks were also active (`3D`), `(blockX = -65, blockY = -1, blockZ = 64)` would yield `(regionX = -2, regionY = -1, regionZ = 1)`, cleanly separating sub-bedrock negative-Y layers from `[0..63]` without special-casing `Y = 0`.

---

## 6. Configuration Contract (Design Specification)

Future geometry parameters must enter through server/world-authoritative configuration (`ModConfig.Type.SERVER`)—never client config—without hardcoding unapproved spatial defaults.

### 6.1 Required Configuration Surface

1. **Horizontal Scale (`regionHorizontalScale`):**
   - Represents either chunk-multiple count or explicit block span (unit format decided before Task F implementation), or an explicit unconfigured sentinel (`UNCONFIGURED` / `<= 0` / empty).
2. **Vertical Mode & Optional Vertical Scale (`verticalMode`, `regionVerticalScale`):**
   - Explicitly separates `UNCONFIGURED`, `COLUMN_UNIFORM`, or future `SUBDIVIDED` (`regionVerticalScale > 0`), without assuming column uniformity or vertical height in advance.
3. **Validation & Safe Unconfigured Behavior:**
   - Missing, zero, negative, non-finite, or unconfigured geometry config must **NOT** silently assume a region size (no silent fallback to e.g. 4 chunks or `NORMAL` tier).
   - When geometry configuration is unconfigured or invalid, log a single clear server diagnostic warning and keep the environmental provider in its safe unavailable state (`EnvironmentalFluxSample.unavailable()`), preserving `UNCONFIGURED` safety guarantees from Task D.

### 6.2 Configuration Persistence, World Binding & Geometry Changes

Region coordinates `(regionX, [regionY,] regionZ)` only remain meaningful relative to the geometry parameters used to write them. Changing scale mid-world without tracking geometry breaks spatial alignment. Therefore, the persistence metadata for a world's Environmental Flux store must record a small header:

- `schema_version` (integer format version)
- `geometry_spec` (active geometry mode, horizontal scale, vertical mode/scale active when the store was initialized)

On world load (`ServerLevel` initialization), the server compares active server config against persisted `geometry_spec`:
- **No prior environmental data exists:** Persist `geometry_spec` alongside the first dirty cell write.
- **Config matches persisted `geometry_spec`:** Load normally.
- **Config differs from persisted `geometry_spec`:** Handle explicitly according to a future migration policy rather than silently indexing old cells with new math:
  1. **Option M1 — World-Bound Lock (Safest default):** Respect the world's persisted `geometry_spec` until an explicit admin/migration action runs, logging a clear mismatch notice.
  2. **Option M2 — Explicit Remap / Regrid Migration:** If canon guarantees deterministic ratio migration (e.g., splitting or merging aligned reservoirs), migrate persisted records and update `schema_version` / `geometry_spec` cleanly.
  3. **Option M3 — Schema Reset / Archive:** Bump `schema_version` (or reset un-migrated experimental data) only on explicit schema upgrade or operator command—never silently discard production data.

---

## 7. Persistence Feasibility Review (Minecraft `26.2` / NeoForge `26.2.0.95`)

Direct inspection of `minecraft-patched-26.2.0.95.jar` and `neoforge-26.2.0.95-universal.jar` revealed critical constraints in Minecraft's `SavedDataStorage` that invalidate Task E's initial "sharded `SavedData` + external LRU cache" recommendation.

### 7.1 Inspected Platform Findings

1. **`SavedDataStorage` (`net.minecraft.world.level.storage.SavedDataStorage`, via `ServerLevel.getDataStorage()` -> `ServerChunkCache.getDataStorage()`):**
   - **Dimension isolation:** Each `ServerLevel` owns its own `SavedDataStorage` rooted at that dimension's `dataFolder`. Dimension isolation is natively satisfied.
   - **File path mapping (`getDataFile(Identifier)`):** Maps `id` -> `<dimensionDataFolder>/<namespace>/<path>.dat` (`id.withSuffix(".dat").resolveAgainst(dataFolder)` with an absolute-path containment guard).
   - **NO eviction or unload support (`private final Map<SavedDataType<?>, Optional<SavedData>> cache`):**
     - `get(SavedDataType)` reads `this.cache.get(type)`. On a miss, it calls `readSavedData(type)` and stores `Optional.ofNullable(loaded)` permanently into `this.cache`—including `Optional.empty()` for non-existent files!
     - `SavedDataStorage`'s entire public API consists of `computeIfAbsent`, `get`, `set`, `readTagFromDisk`, `scheduleSave`, `saveAndJoin`, and `close`. **There is no `remove`, `unload`, `invalidate`, or eviction method.**
   - **Why external LRU caching fails with `SavedDataStorage`:** If a mod holds an external LRU cache over dynamically created `SavedDataType` shards and evicts entries from its LRU map, `SavedDataStorage.cache` **still retains strong references** to every `SavedData` instance (and every `SavedDataType` miss!) for the entire runtime of that `ServerLevel`. Memory is **never** freed until server/dimension shutdown, and `collectDirtyTagsToSave()` iterates every entry in `SavedDataStorage.cache` (`forEach`) on every autosave.
   - **File-count scaling hazard:** Creating one `SavedDataType` per macro-region creates one `.dat` file per touched macro-region inside `data/anankor/...`, causing unbounded directory file growth and unbounded `SavedDataStorage.cache` growth on large multiplayer worlds.
   - **Async save interaction (`scheduleSave()` & `collectDirtyTagsToSave()`):** On the server thread, `scheduleSave()` synchronously scans `cache` for `isDirty()`, encodes each dirty `SavedData` via `Codec` into an immutable `CompoundTag` snapshot (`encodeUnchecked`), sets `setDirty(false)` immediately on the server thread, and then writes those immutable snapshots asynchronously via `IOUtilities.writeNbtCompressed` + `IOUtilities.atomicWrite` on `pendingWriteFuture`. Thus async IO writes do not race with subsequent server-thread edits, *provided* serialization occurs cleanly on the server thread before handoff.

2. **Chunk Attachments (`LevelChunk implements IAttachmentHolder`):**
   - Native `.mca` persistence tied directly to chunk load/unload, freeing memory automatically when chunks unload.
   - Unsuitable as the primary store for coarse multi-chunk cells (Option D Layer 2), because one coarse cell spans multiple chunks and cannot safely anchor itself to a single chunk that might unload independently while sibling chunks remain loaded.

3. **Level Attachments (`Level implements IAttachmentHolder`):**
   - Dimension-isolated, automatically loaded and saved per `ServerLevel`, **but** keeps the entire attached payload resident in memory for the lifetime of the dimension and serializes monolithically on save. Unbounded growth risk on large worlds unless storing only small metadata (`geometry_spec`, config header).

4. **Minecraft Region Files (`net.minecraft.world.level.chunk.storage.RegionFileStorage`) & Custom Managed Region Storage (`IOUtilities`):**
   - `RegionFileStorage(RegionStorageInfo, Path, boolean sync)` exposes `read(ChunkPos)`, `write(ChunkPos, CompoundTag)`, `flush()`, and `close()`, packing up to $32 \times 32 = 1024$ compressed NBT slot records inside each `.mca` file in a custom dimension subdirectory (e.g., `<dim>/data/anankor/env_flux_regions/` or custom storage path), completely separate from `SavedDataStorage.cache`!
   - Alternatively, custom compressed NBT shard files managed directly via `net.minecraft.nbt.NbtIo` and `net.neoforged.neoforge.common.IOUtilities` (`writeNbtCompressed` + `atomicWrite`), hooked into `LevelEvent.Save`, `LevelEvent.Unload`, and `ServerStoppedEvent`, avoid `SavedDataStorage.cache` lock-in altogether.

### 7.2 Corrected Persistence Architecture Decision

Because `SavedDataStorage` **does not support eviction**, the original ADR claim that "sharded `SavedData` + an LRU cache bounds memory" was **incorrect** and is hereby withdrawn.

Two supported strategies remain viable once storage is implemented in Task F+:

| Strategy | How Eviction & Memory Work | File Scaling | Server Save/Unload Integration | Recommendation |
|---|---|---|---|---|
| **Strategy P1 — Dedicated Managed Region Storage (`RegionFileStorage` or managed shard files via `IOUtilities`) + Active LRU Cache** | Custom spatial store outside `SavedDataStorage` loads active coarse cells into a bounded LRU cache. Evicting a dirty cell flushes/stages it to disk and drops heap references cleanly. | **Bounded:** `RegionFileStorage` packs `1024` indexed slots per `.mca` file; untouched areas allocate nothing. | Explicit flush/save on `LevelEvent.Save` + `LevelEvent.Unload` + `ServerStoppedEvent` + dirty eviction hook. | **Preferred for large/long-lived multiplayer worlds** where real memory bounding and low file count matter. |
| **Strategy P2 — Sparse `SavedData` (fixed bucket count or explicit non-evicted registry) + Small World-Metadata Header** | Acknowledge no LRU eviction of `SavedData`; memory scales strictly with **modified non-equilibrium cells only** (untouched areas cost zero bytes). Fixed hash buckets bound `.dat` file count if `SavedDataStorage` is preferred. | **Bounded if bucketed** (`N` files total); **unbounded** if one `.dat` per region. | Automatic via `ServerLevel.getDataStorage()` (`scheduleSave` / `saveAndJoin`). | **Simpler NeoForge-native alternative** if expected modified-cell memory footprint stays small and fixed-bucket autosave overhead is acceptable. |

*Correction recorded:* Future Task F persistence must use **Strategy P1** (true evictable region storage outside `SavedDataStorage`) if bounded heap under exploration is required, or explicitly adopt **Strategy P2** without claiming `SavedDataStorage` eviction works. In both cases, world-level geometry metadata (`geometry_spec`, `schema_version`) can safely live in one tiny per-dimension `SavedData` (or `Level` attachment).

---

## 8. Time Simulation, Interactions & Scalability Considerations

### 8.1 Lazy Time Simulation

- Modified Layer 2/Layer 3 records carry `lastUpdatedTick` (server game time).
- Idle untouched areas run zero per-tick updates; replenishment/recovery catch-up executes lazily over `elapsedTicks` on query or mutation, and active nearby regions tick on a bounded server interval (analogous to `FluxGenerationService.DEFAULT_TICK_INTERVAL`).
- Exact replenishment rates, intervals, and offline time-gap clamps stay behind a simulation policy interface until canon rules are finalized.

### 8.2 Leakage, Suffocated Flux & Plant Reconditioning

- **Leakage (`FluxLeakageContext` & `FluxLeakageSink`):** Future environmental absorption subscribes via `FluxLeakageSink` using `(level, position, leakedFlux, usageContext)` without touching `FluxApi.consumeFlux` personal accounting or `RadiantLanceAbility` refunds. `EnvironmentalReception.ACCEPTED` stays classification metadata, not proof of an active reservoir.
- **Suffocated Flux (Layer 3):** Represented as an environmental accumulation condition on the spatial cell/overlay, never a separate resource pool.
- **Plants & Tiers:** Future plant ticks interact via server service hooks to reduce local accumulation conditions; tier mapping derives `LOW`..`CRITICAL` cleanly from combined Layer 1–3 state behind a configurable classifier.

### 8.3 Qualitative Scalability Summary (Corrected Persistence Model)

With **Option D + Strategy P1 (Managed Evictable Sparse Region Storage)** vs. **Options A–C**:
- **Untouched terrain:** `O(1)` Layer 1 field evaluation; **0 bytes** on disk and **0 entries** in cell maps.
- **Explored/active world memory:** Bounded strictly by the active LRU working set (`O(cache_capacity)`), unlike chunk attachments (`O(loaded_chunks)`) or non-evictable `SavedData` shards (`O(all_ever_loaded_shards)`).
- **Disk file count:** Bounded `.mca` packing via `RegionFileStorage` (or fixed buckets) instead of `1` file per touched region.
- **Query complexity (estimated):** `O(1)` arithmetic coordinate mapping + `O(1)` cache lookup + `O(1)` Layer 1 field sample, strictly isolated per `ServerLevel` dimension.

---

## 9. Proposed Implementation Roadmap (Updated Post-Approval)

Because **Option D** is approved while **region geometry and numeric canon remain unresolved**, implementation should proceed strictly in gated phases:

1. **Phase E.2 / Author Canon Sign-Off (Prerequisite Gate):** Confirm Region Scale (`horizontalSizeBlocks` / chunk count), 2D column vs. 3D vertical cells, boundary behavior, and basic numerical/qualitative rules for supply, replenishment, Suffocated Flux, and tier mapping.
2. **Phase F.1 — Geometry & Config Contract:** Implement immutable `EnvironmentalRegionPos` (`Math.floorDiv` / `ResourceKey<Level>`), server config schema with explicit `UNCONFIGURED` state, `geometry_spec` + `schema_version` world binding, and unit/GameTests for negative-coordinate & config edge cases.
3. **Phase F.2 — Sparse Evictable Storage & Layer 1–3 Provider:** Implement Strategy P1 persistence (e.g., per-dimension `RegionFileStorage` + LRU cache flushing dirty slots on eviction/`LevelEvent.Save`, or bounded `SavedData` buckets if chosen), lazy timestamp tracking, and the live `EnvironmentalFluxProvider`.
4. **Phase F.3 — Inspection & Debug Tooling:** Extend `/anankor debug` commands to inspect Layer 1–3 state, geometry coordinates, and reload persistence in `runGameTestServer`.
5. **Phase G — Dynamic Replenishment, Depletion & `FluxLeakageSink` Integration:** Wire finalized replenishment/depletion math and leakage absorption into Layer 2 without altering Personal Flux.
6. **Phase H — Suffocated Flux, Plant Reconditioning & Exposure Effects:** Connect Layer 3 accumulation triggers, plant reconditioning hooks, player overwhelm effects, and optional sensory perception.

---

## 10. Risks and Migration Considerations

- **No silent `SavedDataStorage` memory leaks:** By explicitly avoiding unbounded dynamic `SavedDataType` registration without eviction, server heap usage stays bounded during long multiplayer exploration sessions.
- **Configuration mismatch protection:** Binding `geometry_spec` + `schema_version` into persistent dimension metadata prevents silent coordinate misalignment if server admins edit region scale on an existing world.
- **Atomic dirty flush before eviction/shutdown:** Any future LRU cache eviction of a dirty cell must serialize and write/stage the dirty `CompoundTag` cleanly before dropping the in-memory reference, and flush all pending writes on `LevelEvent.Save` / server stop (`saveAndJoin` / `RegionFileStorage.flush()` + `close()`).
- **Personal Flux invariant:** No Layer 1–3 read or write path may automatically add Personal Flux (`FluxApi.addFlux`) or weaken `EnvironmentalFluxSample.unavailable()` when unconfigured.
