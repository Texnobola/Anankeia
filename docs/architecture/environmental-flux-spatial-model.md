# Architecture Decision Record: Environmental Flux Spatial Representation & Storage

- **Status:** Proposed — Design Only (Awaiting Explicit Author Canon Decisions)
- **Task:** Task E — Environmental Flux Spatial Model
- **Repository:** `Texnobola/Anankeia` (`main`)
- **Baseline:** Commit `14dd041b9c2338aca7ff0cc4b5cf9d50bba35153` (`the D`)
- **Platform:** Minecraft `26.2` | NeoForge `26.2.0.95` | Java `25` | Mod ID `anankor`

---

## 1. Purpose and Scope

Task D established the minimal server-authoritative query domain for Environmental Flux inside `com.anankor.mod.flux.environment`:
- `EnvironmentalFluxConcentration`
- `EnvironmentalFluxSample`
- `EnvironmentalFluxProvider` (`UNCONFIGURED` default)
- `EnvironmentalFluxService`

Because `EnvironmentalFluxService` currently delegates to `EnvironmentalFluxProvider.UNCONFIGURED` and returns unavailable samples, the next major architectural question is:

> **How should local Environmental Flux be spatially represented, persisted, updated over time, and queried in the Minecraft world?**

**Scope boundary:** This document is strictly an Architecture Decision Record (ADR). It evaluates options, recommends a technical architecture, and isolates unresolved lore/design decisions requiring explicit author approval. It does **not** implement storage, simulation mechanics, persistence schemas, or gameplay effects, and it preserves all Task A–D behavior unchanged.

---

## 2. Established Canon Constraints vs. Unresolved Canon

### 2.1 Established Anankeia Canon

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

### 2.2 Unresolved Canon Decisions (Must Not Be Assumed or Invented)

The following rules are **unresolved** and must remain configurable or abstracted behind interfaces until explicitly decided by the project author:
- Spatial extent of a local Environmental Flux area (chunk, multi-chunk region, custom zone, or layered field).
- Numerical density units, concentration values, or thresholds mapping state to the 5 tiers.
- Local reservoir capacity.
- Replenishment and depletion rates or formulas.
- Neighboring diffusion or current-flow rules across boundaries.
- Collision, mixing, chaos, and natural/unnatural environmental generation formulas.
- Exact leakage absorption ratios or dispersion conditions.
- Suffocated Flux accumulation thresholds, progression, and plant reconditioning conditions/rates.
- Overwhelm/intoxication concentration thresholds, exposure durations, and exact status-effect mechanics.

---

## 3. Current Task D Architecture & Compatibility

### 3.1 Existing Task D Surface

- `src/main/java/com/anankor/mod/flux/environment/EnvironmentalFluxConcentration.java`: Five-tier enum (`LOW`, `NORMAL`, `HIGH`, `EXTREME`, `CRITICAL`) with lowercase IDs, `StringRepresentable`, `CODEC`, and non-fallback `fromId(...)`. No unavailable sentinel or numerical values.
- `src/main/java/com/anankor/mod/flux/environment/EnvironmentalFluxSample.java`: Immutable `(boolean available, @Nullable EnvironmentalFluxConcentration concentration)` enforcing that available samples always carry a tier and unavailable samples carry `null` (never defaulting to `NORMAL`).
- `src/main/java/com/anankor/mod/flux/environment/EnvironmentalFluxProvider.java`: `@FunctionalInterface` with `getConcentration(ServerLevel level, BlockPos pos)` and `UNCONFIGURED` neutral default.
- `src/main/java/com/anankor/mod/flux/environment/EnvironmentalFluxService.java`: Static server-authoritative facade validating non-null `ServerLevel`, non-client execution (`!level.isClientSide()`), immutable `BlockPos`, and safe coercion of missing/null responses to `EnvironmentalFluxSample.unavailable()`.

### 3.2 Compatibility Across All Four Spatial Models

Every spatial model examined in Section 4 evaluates at `(ServerLevel, BlockPos)` on the authoritative server thread:
- **Chunk reservoirs (Option A)** derive `ChunkPos.containing(pos)` directly from `(level, pos)`.
- **Multi-chunk regions (Option B)** derive region coordinates from `(pos.getX() >> shift, pos.getZ() >> shift)` or chunk floor-division cleanly inside the provider.
- **Continuous fields (Option C)** evaluate deterministically at `(level.dimension(), pos.getX(), pos.getY(), pos.getZ())`.
- **Hybrid layers (Option D)** combine `(level, pos)` field sampling with local cell/overlay lookup inside a single provider without changing callers.

No caller of `EnvironmentalFluxService.queryConcentration(...)` needs to know whether storage is chunk-based, region-based, field-based, or hybrid.

### 3.3 Proposed Minimal Future Query API Extensions (Design Only)

Future gameplay systems (intoxication checks, sensory perception, plants, environmental drawing/interactions, debug inspection) will likely need richer state than concentration tier alone without leaking storage units or coupling capacity to tier:

```java
// DESIGN-ONLY SKETCH — NOT IMPLEMENTED IN TASK E
public interface EnvironmentalFluxSnapshot {
    boolean available();
    @Nullable EnvironmentalFluxConcentration concentration();
    EnvironmentalSupplyState supplyState();       // e.g., AVAILABLE, STRAINED, DEPLETED, UNKNOWN
    ReplenishmentState replenishmentState();    // e.g., STEADY, OVERDRAWN, SURPLUS, UNKNOWN
    AccumulationState accumulationState();      // e.g., NONE, SUFFOCATED, RECONDITIONING, UNKNOWN
}
```

Design rules for future query extensions:
1. Keep the five `EnvironmentalFluxConcentration` tiers independent of local storage capacity (capacity limits volume; concentration reflects density/intensity).
2. `unavailable` must remain an explicit state and never silently collapse into `NORMAL`.
3. Detailed internal numbers (if introduced after canon sign-off) stay inside provider internals or debug/inspection diagnostics rather than hardcoding unfinalized units into public gameplay contracts.

---

## 4. Analysis of Four Spatial Architecture Options

### Option A — Chunk-Based Reservoirs (`16 × 16` full-height columns)

Each Minecraft `LevelChunk` owns an Environmental Flux record (e.g., via a NeoForge `AttachmentType<T>` attached to `LevelChunk`).

- **Storage & lifecycle:** Attached state loads/saves automatically inside chunk region `.mca` files via NeoForge's `IAttachmentHolder` (`LevelChunk` implements `IAttachmentHolder`), and unloads automatically when the chunk unloads.
- **Boundary behavior:** Adjacent blocks separated by 1 meter across a chunk line belong to completely independent reservoirs unless explicit cross-chunk diffusion runs constantly.
- **Trade-offs:**
  - *Pros:* Automatic persistence tied to chunk lifecycle; trivial `O(1)` lookup on already-loaded chunks (`level.getChunkAt(pos)`).
  - *Cons:* Conflates technical chunk geometry (`16 × 16`) with a canon spatial unit; forces storing/tracking potentially tens of thousands of reservoirs across explored worlds (unless non-default state is omitted); high risk of sharp "checkerboard" concentration seams and artificial edge-farming (standing 1 block across a chunk border to exploit fresh Flux). Also, querying an unloaded coordinate either forces chunk loading (severe lag risk) or returns unavailable.

### Option B — Multi-Chunk Region Grid (Coarse Spatial Cells)

World space is partitioned per dimension into configurable coarse spatial cells covering $K \times K$ chunks (or $M \times M$ blocks), without choosing $K$ in this ADR (kept as server config until finalized).

- **Coordinate mapping:** A block at `(x, z)` maps cleanly to cell `(rx, rz) = (Math.floorDiv(SectionPos.blockToSectionCoord(x), K), Math.floorDiv(SectionPos.blockToSectionCoord(z), K))` (or power-of-two bit-shift when constrained cleanly), isolated per `ResourceKey<Level>` dimension. Vertical slicing (single column vs. broad Y-band layers, if canon later desires depth differentiation between sky/surface/deep underground) stays orthogonal via optional `ry` indexing.
- **Query performance & borders:** Direct arithmetic lookup in an in-memory spatial map + LRU eviction (`O(1)` hash/long-key lookup using packed cell coordinates). Because cells are larger than single action radii, artificial single-chunk seams happen far less often; optional spatial blending/sampling at borders can smooth visual/tier transitions without forcing per-tick chunk neighbor simulation.
- **Persistence:** Works best with **sparse persistence**: cells in baseline equilibrium need zero disk footprint until modified by depletion, leakage, collisions, or Suffocated Flux.
- **Trade-offs:**
  - *Pros:* Cell scale aligns with gameplay "areas" rather than arbitrary `16 × 16` build chunks; sparse allocation avoids bloating every explored chunk; decouples cell size ($K$) from chunk size; avoids forcing chunk loads on queries.
  - *Cons:* Needs explicit lazy persistence/eviction management rather than riding `LevelChunk` automatically; hard borders still exist unless query sampling blends across cell centers or diffusion is later implemented.

### Option C — Continuous Spatial Field

Concentration and local conditions are computed from deterministic spatial functions (dimension seed + world coordinates + time) with optional sparse localized perturbation stamps.

- **Sampling & cost:** Deterministic queries evaluate mathematically in `O(1)` per `(level, pos)` anywhere in any dimension, producing smooth organic gradients with zero border seams and minimal baseline memory/disk cost.
- **Finite local supply problem:** Pure procedural fields are stateless functions—they naturally represent spatial *variation* (broad currents/fog density), **not** stateful finite consumption, localized depletion, or lingering Suffocated Flux unless backed by mutable localized state deltas!
- **Persistence of modifications:** Representing arbitrary depletion deltas over a continuous field quickly requires storing spatial delta blobs (falling back toward Option B or Option D anyway).
- **Trade-offs:**
  - *Pros:* Ideal match for "invisible fog and currents", smooth world-wide gradients, zero storage overhead for untouched terrain, zero seam artifacts.
  - *Cons:* Cannot enforce "consumption > replenishment causes local depletion" or "Suffocated Flux accumulation" cleanly on its own without mutable state storage.

### Option D — Hybrid Spatial Model (Baseline Field + Local Cell Reservoirs + Localized Conditions)

Separates Environmental Flux into three cleanly composable layers keyed per dimension:

1. **Broad Background Field (Stateless / Deterministic):** Optional spatial baseline representing natural world fog/current variation and dimension character (with configurable fallback when uniform baseline is desired).
2. **Coarse Finite Local Reservoirs / Deviations (Stateful, Sparse Multi-Chunk Cells):** Mutable local supply/deviation cells storing local depletion, replenishment deficit, and collision/action surges only where non-baseline activity exists.
3. **Localized Accumulation Overlay (Condition State):** Suffocated Flux intensity/condition tracked cleanly alongside cell state (or localized sub-cell hotspots) so accumulation is modeled as a condition of Environmental Flux rather than a second Flux substance, allowing plant reconditioning to act locally.

- **Query composition:** At `(ServerLevel, BlockPos)`, the provider evaluates lazy time catch-up on the active coarse cell (if present), combines baseline field + local supply deviation + localized accumulation, and maps the result to `(EnvironmentalFluxSample / EnvironmentalFluxConcentration)` via a replaceable policy interface.
- **Trade-offs:**
  - *Pros:* Matches canon semantics natively—infinite global fog & currents (Layer 1) + finite depletable local supply (Layer 2) + Suffocated Flux & plant reconditioning (Layer 3); eliminates disk bloat on untouched explored chunks via sparse cell storage; isolates unresolved numeric constants into independent layer policies.
  - *Cons:* Higher initial architectural design discipline needed to keep layers cleanly separated and prevent over-engineering simple behavior before canon numbers exist.

---

## 5. Storage and Persistence Comparison (Minecraft 26.2 / NeoForge 26.2.0.95)

Inspected actual Minecraft `26.2` (`minecraft-patched-26.2.0.95.jar`) and NeoForge `26.2.0.95` (`neoforge-26.2.0.95-universal.jar`) APIs available in this workspace:

1. **NeoForge Chunk Attachments (`AttachmentType` on `LevelChunk implements IAttachmentHolder`)**
   - *Save/Load:* Serialized automatically inside chunk `.mca` NBT via `AttachmentType.Builder.serialize(Codec<T>)`; loads on chunk load and drops when chunk unloads.
   - *Scaling & Risk:* Scoped automatically per dimension (`LevelChunk`). Poor fit for multi-chunk cells (Option B/D) because one region would have to elect a single anchor chunk (failing whenever anchor chunk is unloaded while edge chunks are loaded). Even for Option A, only attaching/serializing non-baseline state avoids disk bloat across unexplored/untouched chunks, though `getData` auto-creates defaults unless `getExistingDataOrNull` is used carefully.

2. **NeoForge Level Attachments (`AttachmentType` on `Level implements IAttachmentHolder`)**
   - *Save/Load:* Attaches directly to each `ServerLevel` (natural dimension separation via Overworld/Nether/End/custom dimensions).
   - *Scaling & Risk:* Entire attached object stays in memory for the lifetime of the dimension and serializes monolithically on level save. On large multiplayer worlds (e.g., 50,000+ explored regions), keeping all world environmental state in a single `Level` attachment causes unbounded RAM growth and save-thread hitches. Suitable only for small dimension-wide metadata or a thin manager registry referencing sharded storage.

3. **Single Per-Dimension `SavedData` (`ServerLevel.getDataStorage()` -> `SavedDataStorage` + `SavedDataType`)**
   - *Save/Load:* Codec-backed persistence (`SavedDataType(Identifier, Supplier<T>, Codec<T>)`), saved asynchronously via `SavedDataStorage.scheduleSave()` when `setDirty()` is marked.
   - *Scaling & Risk:* Same scaling flaw as monolithic Level attachments if *all* regions live in one `.dat` file—every minor Flux change marks the entire dimension `SavedData` dirty, serializing the whole map on autosave (`O(N_total)` save cost) and keeping it in memory forever.

4. **Sharded Region-File `SavedData` / Managed Per-Macro-Region Storage (`SavedDataStorage` per super-region, e.g. `"anankor/env_flux/r_X_Z"`) + In-Memory LRU Cache**
   - *Save/Load:* Groups multiple coarse reservoir cells (say a macro-shard of $8 \times 8$ or $16 \times 16$ cells) into a dedicated `SavedDataType` per macro-region inside `ServerLevel.getDataStorage()`, loaded lazily into an LRU cache on demand and dirtied individually only when cells within that shard deviate from equilibrium.
   - *Scaling & Risk:* Strictly per-dimension (`ServerLevel.getDataStorage()` is already dimension-scoped). Untouched explored chunks generate **zero** files. Active areas stay in fast in-memory `O(1)` cache; inactive shards flush cleanly via Minecraft's native `SavedDataStorage` (`atomicWrite` / `CompletableFuture` IO workers) and can be evicted from memory without losing modifications.
   - *Migration & Multiplayer:* Codec-driven schema version field makes future migrations clean; strictly server-thread authoritative with zero cross-dimension bleed and native multiplayer support.

5. **Custom Binary Region Files (Custom World-Dir IO)**
   - *Save/Load:* Direct custom `RandomAccessFile` / compressed region format bypassing `SavedDataStorage`.
   - *Scaling & Risk:* High engineering complexity, higher risk of partial-write corruption, manual shutdown-flush coordination, and custom backup/tooling friction—overkill unless millions of high-frequency mutable nodes overwhelm Codec NBT IO.

**Storage Verdict:** Sharded Codec-backed `SavedData` (via `ServerLevel.getDataStorage()` and `SavedDataType`) storing **sparse non-equilibrium cells** inside an in-memory LRU cache gives NeoForge-native durability, dimension separation, chunk-unload safety, clean migrations, and bounded RAM/autosave cost on massive multiplayer worlds.

---

## 6. Time and Simulation Considerations

To support large multiplayer worlds without per-block or all-chunk tick loops:

1. **Lazy Elapsed-Time Evaluation (`lastSimulatedGameTime`):**
   - Each stateful reservoir record stores the server's monotonic world/game tick timestamp (`lastUpdatedTick`) when last evaluated.
   - Instead of ticking idle reservoirs every tick, replenishment catch-up over `elapsedTicks = max(0, currentTick - lastUpdatedTick)` runs **lazily** when a cell is queried, modified (ability cast, leakage event, plant action), or visited by nearby players.
2. **Active-Vicinity / Dirty-Set Bounded Tick:**
   - Only cells currently actively observed/strained (e.g., containing players, active intoxication zones, or recovering Suffocated Flux near loaded plants) are queued for periodic evaluation on a coarse interval (analogous to `FluxGenerationService.DEFAULT_TICK_INTERVAL`), keeping idle loaded chunks at ~0 CPU cost.
3. **Unload, Reload, and Restart Continuity:**
   - Persisting `lastUpdatedTick` inside the cell's Codec snapshot handles chunk unload/reload and server restarts deterministically. If world time skips far ahead (e.g., `/time` or long offline periods), future replenishment rules can clamp catch-up delta (`clamp` / asymptotic equilibrium restoration) cleanly behind the simulation interface—without hardcoding rates or offline caps now.
4. **Future Policy Separation:**
   - No replenishment interval, rate constant, decay half-life, or offline cap is decided here; the time-catch-up interface will simply accept `(cellState, elapsedTicks, environmentalContext)` once canon rules are chosen.

---

## 7. Environmental Interactions Architecture

### 7.1 Flux Leakage (`FluxLeakageContext` & `FluxLeakageSink`)

Task C and C.1 already provide:
- `FluxConsumptionPolicy` -> computes `(effectiveCharge, leakedFlux)` where `0 <= leakedFlux <= actualConsumed`
- `FluxConsumptionResult` -> includes `leakedFlux()` and `refundableAmount()`
- `FluxLeakageContext` -> carries `(sourcePlayer, level, position, usageContext, leakedFlux, EnvironmentalReception)`

When Task D/E progresses into implementation, the Environmental Flux system can register a `FluxLeakageSink` (or delegate inside a composite sink) that receives `(level, position, leakedFlux)` directly without altering `FluxApi.consumeFlux` personal accounting or Radiant Lance refund semantics. Future dispersal/absorption policies determine whether `(level, position)` receives part or all of `leakedFlux`, updating local supply or accumulation and classifying `EnvironmentalReception` cleanly—**never** assuming `EnvironmentalReception.ACCEPTED` today implies an existing reservoir.

### 7.2 Suffocated Flux

Suffocated Flux is canonically an **environmental accumulation condition**, not a separate Flux substance. In the spatial model (Options B/D), local cell state models supply (`localSupply` / `equilibriumDeviation`) alongside an orthogonal accumulation state (`suffocatedCondition` / accumulation load), keeping it attached to Environmental Flux cleanly without creating a second reservoir system.

### 7.3 Plants & Reconditioning

Future plant reconditioning hooks (block ticks, passive world checks, or custom plant behavior) will query/interact with local Environmental Flux accumulation through dedicated server-side service methods (e.g., `EnvironmentalFluxService` / future `EnvironmentalConditionMutator`), keeping block entities and crops decoupled from internal shard storage.

### 7.4 Deriving Concentration Tiers

`EnvironmentalFluxConcentration` (`LOW`, `NORMAL`, `HIGH`, `EXTREME`, `CRITICAL`) will be resolved from the provider's internal `(field, localSupply, accumulation)` state via an injected tier-classification policy (`TierClassificationPolicy`), keeping numerical thresholds configurable and completely outside `EnvironmentalFluxConcentration` itself.

---

## 8. Performance and Scalability Comparison Table

*Note: Complexity and cost indicators below are theoretical estimates; no fabricated runtime benchmarks are claimed.*

| Dimension | Option A: Chunk Reservoirs | Option B: Multi-Chunk Region Grid | Option C: Continuous Field | Option D: Hybrid Model (Recommended) |
|---|---|---|---|---|
| **Spatial Unit** | Fixed `16 × 16` chunk | Configurable $K \times K$ chunks / cell | Coordinate-continuous (`BlockPos` + seed) | Background field + coarse cells + condition layer |
| **Stored Records (Explored World)** | $O(N_{\text{explored chunks}})$ unless sparse | $O(N_{\text{modified coarse cells}})$ (sparse) | $O(1)$ (stateless) unless deltas stored | $O(N_{\text{modified coarse cells}})$ (sparse) |
| **Memory Growth** | Scales with all loaded chunks (`getLoadedChunks`) | Bounded by LRU cache of active coarse cells | $O(1)$ static constants | Bounded by LRU cache + lightweight field eval |
| **Disk Usage** | Distributed in chunk `.mca` NBT headers | Sparse sharded `SavedData`; zero bytes for untouched areas | Zero for pure field | Sparse sharded `SavedData`; untouched areas cost 0 bytes |
| **Save Frequency & Cost** | Coupled to chunk dirty/unload saves | Only dirty macro-shards saved on autosave (`O(N_dirty)`) | None (or same as deltas) | Only dirty macro-shards saved on autosave |
| **Query Complexity (Est.)** | $O(1)$ if loaded; chunk-load stall or unavailable if unloaded | $O(1)$ arithmetic cell key + cache/shard lookup | $O(1)$ deterministic math (no disk IO) | $O(1)$ field eval + $O(1)$ cache lookup |
| **Tick Cost** | Scales poorly across many active chunks | Low (`O(N_active_cells)` + lazy catch-up) | Zero background state tick (stateless) | Low (`O(N_active_cells)` + lazy catch-up) |
| **Chunk Load Overhead** | Attachment deserialize + init on every chunk load | Zero overhead on untouched chunks | Zero | Zero overhead on untouched chunks |
| **Borders & Seams** | Sharp `16 × 16` chunk seams; edge-exploitation risk | Reduced seams via larger cells; optional query interpolation | Completely seamless gradients | Natural gradients via field + optional cell smoothing |
| **Finite Local Supply** | Yes (per chunk) | Yes (per area cell) | No (unless backed by stateful storage) | Yes (native in Layer 2) |
| **Suffocated Flux Support** | Awkward per-chunk only | Supported inside cell state | Requires separate mutable overlay anyway | Native Layer 3 environmental condition |
| **Deterministic / Multiplayer** | Server-authoritative per chunk | Server-authoritative, sparse, dimension-clean | Fully deterministic everywhere | Server-authoritative, sparse, dimension-clean |

---

## 9. Technical Recommendation

**Technically Recommended Architecture:** **Option D — Hybrid Spatial Model** (backed by **Option B sparse multi-chunk reservoir cells** inside **sharded per-dimension `SavedData`** + **lazy timestamp simulation**), while keeping **Option B alone** as the clean simplified variant if broad background field gradients are not desired.

### Why This Is Technically Preferred (Separate from Canon)

1. **Matches every established canon rule cleanly:**
   - The deterministic/configurable background layer models seamless **invisible fog & currents** with an **effectively infinite global baseline**.
   - Sparse coarse cells natively track **finite local supply, depletion, and replenishment** without tying Anankor's world mechanics to Minecraft's arbitrary `16 × 16` build-chunk boundaries.
   - Modeling **Suffocated Flux** as an environmental condition inside the local cell/overlay avoids inventing a separate Flux substance and cleanly exposes future **plant reconditioning** targets.
2. **Multiplayer scalability:** Using sparse persistence (only non-equilibrium/dirty regions hit `SavedDataStorage`) ensures exploring 100,000 chunks adds near-zero disk/RAM/autosave cost, while an LRU cache + lazy `lastUpdatedTick` evaluation prevents idle-world CPU lag.
3. **Preserves Task D contracts:** Implements `EnvironmentalFluxProvider` cleanly behind `EnvironmentalFluxService`, requiring zero breaking changes to callers.

### Trade-Offs of the Recommendation

- Slightly higher internal architecture than a raw chunk attachment (needs explicit cell-coordinate indexing, macro-shard LRU lifecycle, and lazy timestamp updates).
- If the author prefers flat/uniform equilibrium concentration globally outside localized anomalies, Option D collapses cleanly into **Option B** simply by installing a uniform baseline field implementation—no storage rewrite required.

*Note: Recommending Option D / B is a software engineering preference for scalability and decoupling—it is **not** an established Anankeia lore rule.*

---

## 10. Decisions Requiring Explicit Author Approval

Before any storage or simulation code is implemented in Task F+, the author should confirm or adjust:

1. **Spatial Model Choice:** Confirm **Option D (Hybrid: baseline field + local coarse cells)** vs. **Option B (Coarse cells only)** vs. **Option A (Chunk reservoirs)**.
2. **Spatial Area Scale (`K`):** Approximate block/chunk radius representing one "local Environmental Flux area" (and whether vertical Y layers such as underground/surface/high altitude should differ later or start column-uniform).
3. **Boundary Semantics:** Whether concentration and depletion transitions between adjacent areas should blend smoothly at query time, diffuse over time, or remain cell-discrete.
4. **Dimension Baseline Behavior:** Whether Overworld, Nether, End, and modded dimensions share a single default equilibrium (`NORMAL` vs. dimension-dependent baseline) once configured.
5. **Local Reservoir Supply vs. Tier Mapping:** General relationship between finite local supply depletion/surge and the 5 tiers (`LOW`..`CRITICAL`) and relative capacity bounds.
6. **Replenishment & Offline Catch-Up Rules:** Qualitative pacing of replenishment and whether unloaded areas replenish passively based on elapsed time (or cap at equilibrium).
7. **Leakage & Chaos Input:** Whether all `FluxConsumptionResult` leakage always enters Environmental Flux (subject to local conditions) or varies by Nature/ability/environment.
8. **Suffocated Flux Trigger & Effects:** What causes Environmental Flux to enter a Suffocated condition (over-accumulation, stagnation, chaos) and whether it shifts tiers or applies a parallel condition flag.
9. **Plant Reconditioning Scope:** Whether all vanilla/modded foliage/crops or specific plant tags/conditions recondition Suffocated Flux.
10. **Intoxication / Overwhelm Exposure:** Which tier(s) (`HIGH`/`EXTREME`/`CRITICAL`) begin triggering dizziness/faintness/intoxication and whether Personal Flux users vs. non-users differ.

---

## 11. Proposed Implementation Roadmap

Each step remains modular behind `EnvironmentalFluxProvider` without altering Personal Flux:

1. **Phase E.1 (Author Sign-Off & Config Schema):** Lock Decisions 1–4; define server configuration for spatial scale/cell size and schema versioning.
2. **Phase F.1 (Sparse Sharded Cell Storage & Lazy Time Catch-Up):** Implement dimension-scoped sharded `SavedDataType` storage, LRU active cache, `lastUpdatedTick` tracking, and `EnvironmentalFluxProvider` implementation (`queryConcentration` + internal snapshot).
3. **Phase F.2 (Debug & Inspection Tooling):** Extend `/anankor debug` inspection commands (no gameplay imbalance) to inspect server environmental cells, test tier transitions, and verify save/reload in `runGameTestServer`.
4. **Phase G (Replenishment, Depletion & Leakage Integration):** Connect finalized replenishment/depletion math and register Environmental Flux absorption with `FluxLeakageSink` (still preserving Personal Flux independence).
5. **Phase H (Suffocated Flux, Plants & Player Effects):** Implement Suffocated Flux accumulation states, plant reconditioning interactions, and server-side exposure/intoxication effects + optional sensory hooks.

---

## 12. Risks and Migration Considerations

- **Save Schema Evolution:** Include an explicit integer `schema_version` inside shard `Codec`s from day one so future structural changes (e.g., adding Suffocated Flux fields or changing optional defaults) upgrade smoothly via optional Codec fields like `PlayerFluxData` does for Task B legacy saves.
- **Unresolved Unit / Scale Shifts:** If early test constants are swapped after canon numbers finalize, stored absolute numerical reservoirs could fall out of scale with new thresholds. Mitigate by either storing normalized depletion/accumulation ratios or resetting/versioning experimental dev-world shards on schema bumps.
- **Hot-Cell Contention & Cross-Border Actions:** Keep all mutations strictly on the server thread inside `ServerLevel` tick/action execution; pass immutable `BlockPos` snapshots; avoid chunk-loading cascades during edge queries (return `UNAVAILABLE` if an off-thread or ungenerated/non-active constraint applies rather than stalling chunk gen).
- **Personal Flux Contamination Risk:** Never let environmental read/write paths invoke `FluxApi.addFlux` automatically for ordinary players—preserve the Task B/D invariant that Personal Flux and Environmental Flux remain distinct systems.
