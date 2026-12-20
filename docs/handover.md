# Thorns Rework Engineering Handover

| Item | Baseline |
| --- | --- |
| Mod ID | `thornsrework` |
| Version | `0.1.0-beta` |
| Branch | `main` |
| Source revision | `7bdeba6e298fc8b078ed0d1437a34e32fb8e5436` |
| Runtime | Minecraft Java Edition 1.21.1, Fabric, Java 21 |
| License | Apache License 2.0 |
| Repository | [shenlingfeng233/thorns-rework](https://github.com/shenlingfeng233/thorns-rework) |

## 1. Project scope

Thorns Rework changes how the vanilla `minecraft:thorns` enchantment retaliates, adds projectile protection for its wearer, and gives naturally spawned zombies and skeletons a chance to carry special Thorns armor on Hard difficulty. The server owns combat, equipment generation, and configuration. A dedicated Fabric server can accept vanilla clients. Install the mod on the host for single-player or LAN play. The client source set has an empty initializer and ships in the same JAR.

This handover describes the current beta and its acceptance status. The earlier Chinese requirements describe a fixed three-point weapon durability cost. The current beta scales that cost per level and retains cumulative deductions when multiple pieces trigger. Preserve those two behaviors in follow-up work.

## 2. Gameplay specification

### 2.1 Thorns retaliation

The built-in data pack overrides the `minecraft:thorns` definition while retaining the vanilla victim-side `post_attack` trigger and its per-piece probability. At levels I, II, and III, each eligible equipped item rolls independently at 15%, 30%, and 45%, respectively. A successful roll evaluates the attacker's current main-hand stack. The offhand has no role. Projectile attackers follow vanilla damage attribution, so a skeleton's current bow can lose durability if its shot triggers Thorns.

| Attacker state at the time of each proc | Outcome |
| --- | --- |
| Creative-mode player | Skip the attacker-side effect. |
| Missing attacker or attacker outside `LivingEntity` | Skip the attacker-side effect. Debug traces can distinguish the two cases when the relevant hook runs. |
| Empty main hand | Submit 1.0–5.0 raw `minecraft:thorns` damage attributed to the wearer. Vanilla mitigation and damage rules determine actual health loss. |
| Main hand has the `minecraft:unbreakable` component | Skip the attacker-side effect. |
| Damageable main-hand item | Add `3 × Thorns level` to the item's damage value, capped at its maximum damage. This bypasses the attacker's Unbreaking enchantment. At the cap, decrement the stack and send the normal equipment break notification. |
| Enchanted book in the main hand | Drop one copy with its components intact. Decrement the source stack when the drop call returns an entity. |
| Other non-damageable main-hand item | Decrement the stack by one. |

Thorns I, II, and III deduct 3, 6, and 9 points per successful damageable-item proc. If I and III both trigger and the weapon has enough durability, the total deduction is 12 points. Each proc reads the main hand again, so a later proc can take the empty-hand branch after an earlier proc breaks the item. The same targeted effect retains vanilla `damage_item` with a base cost of two durability on the wearer's triggering piece. The wearer's Unbreaking can mitigate that cost. Keep this distinction when modifying the damage flow.

### 2.2 Projectile protection

Thorns contributes a flat `8.333333` enchantment protection factor (EPF) against damage types tagged `minecraft:is_projectile`, excluding `minecraft:bypasses_invulnerability`. It is independent of the retaliation roll and the Thorns level. The first eligible Thorns item in vanilla equipment iteration supplies the contribution. Further Thorns items add zero projectile EPF. Other protection effects and the vanilla 80% enchantment-protection cap still apply. The single contribution is approximately one-third of the damage at the enchantment-protection stage.

### 2.3 Hard-difficulty elite mobs

Eligibility requires `Difficulty.HARD`, `SpawnReason.NATURAL`, the exact entity type `minecraft:zombie` or `minecraft:skeleton`, and at least 10 in-game days of total world time (240,000 game ticks) since the world began. The 10-day delay applies to both tiers and is measured from the Overworld's total game time, so world-time changes such as `/time set` only affect the day/night cycle, not the gate. Husks, drowned, zombie villagers, strays, bogged, and wither skeletons follow their usual spawn rules. Command summons, spawn eggs, spawners, reinforcements, conversions, and existing mobs are outside the elite initialization path. Debug Mode controls administration and logging. Elite generation uses the configured rates in normal gameplay too.

| Tier | Default roll | Armor added on success | Thorns per piece |
| --- | --- | --- | --- |
| Beyond | 5.0% | 2–3 pieces in distinct slots. Each piece independently selects leather, gold, or chainmail. | I or II, rolled per piece |
| Overlord | 0.2% | 2–4 iron pieces in distinct slots | III |

The code rolls both chances independently and selects Overlord when both succeed. If the configured probabilities as fractions are `B` and `O`, the final Beyond rate is `B × (1 − O)` and the final Overlord rate is `O`. At defaults, the final rates are **4.99% Beyond** and **0.2% Overlord**. Setting Overlord to `100` selects Overlord for every eligible spawn, even when Beyond is also set to `100`.

The armor goes into distinct slots chosen from feet, legs, chest, and head after vanilla equipment initialization. It replaces the equipment in those slots and leaves unselected slots and held items alone. The number in the table counts pieces added by the mod. The code sets the generated pieces' equipment drop chance to zero. Both tiers use ordinary vanilla mobs and items. The tier name appears in the server log when debugging is enabled.

## 3. Build and deployment

### 3.1 Toolchain

| Component | Pinned build value |
| --- | --- |
| JDK and bytecode target | 21 |
| Minecraft | 1.21.1 |
| Fabric Loader | 0.20.1 |
| Fabric API | `0.116.18+1.21.1` |
| Yarn mappings | `1.21.1+build.3` |
| Fabric Loom | 1.11.8 |
| Gradle Wrapper | 8.14 |

Version pins live in [`gradle.properties`](../gradle.properties). The beta's manifest declares Loader `>=0.18.4`, Minecraft `1.21.1`, and Java `>=21`. Use the pinned Loader and Fabric API for acceptance. The wrapper requires network access on first use to download Gradle and resolve uncached dependencies. The wrapper validates the Gradle distribution's SHA-256. An offline build requires a populated cache.

```sh
# Linux or macOS
java -version
./gradlew clean build
```

```powershell
# Windows
java -version
.\gradlew.bat clean build
```

Use the remapped `build/libs/thorns-rework-0.1.0-beta.jar` for deployment. `build.gradle` expands `mod_version` into `fabric.mod.json` and packages the common and client source sets into a single mod JAR. The repository has no tracked automated test suite. A successful build verifies compilation and packaging. Use the runtime acceptance cases below for gameplay verification.

### 3.2 Deployment and recovery

1. Stop the target 1.21.1 Fabric server and back up the world and `config/thornsrework.json` when present.
2. Put the mod JAR and the matching Fabric API JAR into `mods/`. Keep a single Thorns Rework version in that directory.
3. Start the server with Java 21. Check the loaded mod version and look for a pack conflict warning or failed Mixin injection in the startup log. A detected pack conflict no longer stops the server.
4. Run `thornsrework debug status` from the server console to confirm the loaded settings. Prefix player-chat commands with `/`.
5. For rollback, stop the server and restore the previous JAR and matching configuration. Restore the world backup if the test run's world changes must be undone. Elite armor uses vanilla item data and can remain on entities already saved to the world after a JAR downgrade or removal.

The built-in `thornsrework:thorns` data pack is registered as always enabled. At server startup and after successful data-pack reloads, `ThornsConflict` checks the providers for `minecraft:enchantment/thorns.json`. The built-in pack should supply the winning resource. Any additional provider, even one with lower priority, is treated as a conflict. Instead of raising a fatal error, the server logs a warning and keeps running. Modded clients receive an S2C `thornsrework:conflict_warning` payload and show a dismissible in-game warning screen with a Continue button; vanilla clients receive the same bilingual warning in chat. The warning lists the conflicting packs/mods, all providers, and the active resource. Players already online when a reload introduces or changes a conflict are warned as well. Removing the conflicting enabled pack or mod and reloading or restarting restores normal behavior. Resource checks concern that JSON file. Other mods which alter combat, spawning, or registry synchronization through code require compatibility testing in the intended modpack.

## 4. Configuration and support commands

The server uses `config/thornsrework.json` under the Fabric config directory. Values below are percentages. A value of `0.2` represents 0.2 percent.

```json
{
  "debug": false,
  "beyondSpawnPercent": 5.0,
  "overlordSpawnPercent": 0.2
}
```

`debug` is a required boolean. Each absent rate receives its default, which supports legacy config files that contain only `debug`. Rate values must be finite JSON numbers from `0` to `100`, inclusive. The mod creates a default file when it is missing. Rate changes apply to future eligible spawns and are persisted with a temporary file and atomic move. Debug can be forced on for a dedicated server by placing `-Dthornsrework.debug=true` before `-jar` in the JVM command. Under that override, `debug set false` updates the stored flag while effective debugging stays enabled.

All commands under `/thornsrework` require permission level 2. The command literals shown below are case-sensitive.

| Command | Effect |
| --- | --- |
| `/thornsrework debug` or `/thornsrework debug status` | Shows effective debugging, the stored flag, the dedicated-server override, current rates, combat settings, and the config path. |
| `/thornsrework debug set true` or `/thornsrework debug set false` | Updates and persists the stored debug flag. |
| `/thornsrework debug reload` | Reloads the mod's JSON configuration. Vanilla `/reload` reloads data packs and triggers the conflict check. |
| `/thornsrework debug ThornMonsterSpawnRate` | Reports both rates when debugging is enabled. |
| `/thornsrework debug ThornMonsterSpawnRate Beyond change <num>` | Updates the Beyond percentage when debugging is enabled. |
| `/thornsrework debug ThornMonsterSpawnRate Overlord change <num>` | Updates the Overlord percentage when debugging is enabled. |

When Debug Mode is disabled, the beta emits this single bilingual message for the rate commands. The Chinese text below is the literal runtime string.

```text
需要使用/thornsrework debug set true开启调试模式 en-us:Use /thornsrework debug set true to enable debug mode.
```

Combat traces go to the server log and player chat. They include branch, Thorns level, main-hand item, before and after values, expected value, and actual result. `CHANCE_MISS` reuses vanilla's roll. A branch that breaks an item can report an actual durability deduction smaller than the nominal cost. Elite spawn traces appear in the server log with tier, entity type, piece count, and allowed level range. Use entity equipment data to verify the exact per-piece levels.

## 5. Source map and integration points

Java paths below are relative to `src/main/java/dev/thornsrework/` unless stated otherwise.

| File or area | Responsibility |
| --- | --- |
| `ThornsRework.java` | Common entry point. Registers the `thornsrework:retaliate` effect codec, built-in pack, `thornsrework:conflict_warning` S2C payload type, Brigadier commands, and server lifecycle/join callbacks. |
| `RetaliationEffect.java` | Server-side attacker routing, damage and durability operations, stack updates, and combat traces. |
| `ThornMonsterSpawner.java` | Exact spawn eligibility, independent tier rolls, distinct-slot selection, enchantment registry lookup, and equipment assignment. |
| `DebugMode.java` | Commands, effective debug state, rate settings, JSON validation, persistence, and log output. |
| `ThornsConflict.java` | Identifies conflicting resource providers, keeps the current conflict state, logs warnings, and notifies joining/online players by payload or chat fallback. |
| `ConflictWarningPayload.java` | `thornsrework:conflict_warning` S2C payload carrying conflicting sources, all providers, and the active provider. |
| `mixin/EnchantmentDebugMixin.java` | Observes the existing targeted enchantment condition result without consuming another probability roll. |
| `mixin/ProjectileProtectionMixin.java` | Stops duplicate Thorns EPF contributions in `EnchantmentHelper.method_60115`. |
| `mixin/EnchantmentSyncMixin.java` | During `SerializableRegistries.method_56595`, sends an effects-free copy of the vanilla-keyed Thorns enchantment record to clients. The server keeps the original effects. This keeps the custom codec out of the vanilla client's registry payload. |
| `mixin/NaturalThornZombieSpawnMixin.java` | Calls the equip logic at the tail of `ZombieEntity.initialize`. |
| `mixin/NaturalThornMonsterSpawnMixin.java` | Calls the same logic at the tail of `AbstractSkeletonEntity.initialize`. The spawner then checks the exact entity type. |
| `src/main/resources/resourcepacks/thorns/data/minecraft/enchantment/thorns.json` | Vanilla enchantment definition with modified `post_attack` and added projectile `damage_protection` effects. |
| `src/main/resources/thornsrework.mixins.json` | Registers required Mixin hooks. |
| `src/client/java/dev/thornsrework/client/ThornsReworkClient.java` | Optional client initializer. Receives the conflict payload and opens the warning screen on the next tick once no other screen is open. |
| `src/client/java/dev/thornsrework/client/ConflictWarningScreen.java` | Dismissible in-game warning screen with Continue and Copy details buttons; the world pauses in singleplayer until Continue is clicked. |

The named and intermediary Mixin targets and the enchantment JSON format are specific to 1.21.1. Treat a Minecraft upgrade as a port. Recheck runtime injection, data-pack parsing, registry synchronization with a vanilla client, and natural-spawn initialization on any new target.

## 6. Acceptance and evidence

Because elites stay dormant until the Overworld reaches 240,000 total game ticks, run the forced-rate spawn cases on a world already past 10 in-game days (total world time, not just `/time set`); tick the server forward or start from an aged world. Prior work recorded a beta build, dedicated-server startup, probability command changes, and persistence. Earlier builds exercised retaliation branches, cumulative durability damage, single-contribution projectile protection, and startup and reload conflicts. The current build was verified against a dedicated server: startup and reload conflicts no longer crash the server; protocol clients without the mod receive the bilingual chat warning, and a channel-registered protocol client receives the `thornsrework:conflict_warning` payload. The graphical warning screen has compiled but still awaits visual/manual client verification. A headless 1.21.1 protocol client previously joined without the mod and received compatible Thorns registry data. The earlier beta notes list the debug-off prompt as verified, but the available beta command smoke run used the forced debug JVM flag. Recheck the debug-off path with that flag absent. Full natural-spawn validation, statistical sampling, and graphical client and LAN scenarios remain open. [Existing verification notes](verification.md)

| Case | Procedure and pass criteria |
| --- | --- |
| Clean build | Run the wrapper on Java 21. Confirm the remapped JAR contains version `0.1.0-beta`, the pack, and the Mixin manifest. Start a test dedicated server using the pinned dependencies. |
| Weapon retaliation | Use a weapon with enough remaining durability and account for ordinary attack wear in the measurement. Observe Thorns I, II, and III deduct 3, 6, and 9 on successful procs, including on Unbreaking III. Capture a combined I + III proc for 12 and verify that a weapon near its limit breaks cleanly. |
| Other retaliation branches | Test empty hand, a stackable item, an enchanted book with known enchantments, an unbreakable item, Creative, and an offhand-only item. Verify outcomes against §2.1. Recheck a skeleton's bow, an unattributed projectile, and wearer armor loss. |
| Projectile protection | Apply equal projectile damage to identical targets with comparable armor, first without Thorns, then with one and two pieces. Compare damage at equal effective armor and verify that the second piece adds no Thorns protection. Repeat with non-projectile damage. |
| Forced Beyond | On Hard, set Beyond to `100` and Overlord to `0`. Let both target species spawn naturally. Inspect fresh armor with `/data get entity <selector> ArmorItems`. Verify counts, slots, materials, and levels. Keep the spawn area clear of dropped gear during inspection. |
| Forced Overlord and overlap | Set Beyond to `0` and Overlord to `100`. Verify 2–4 iron pieces with Thorns III on both species. Set both rates to `100` and verify Overlord takes precedence. |
| Spawn exclusions and defaults | With a tier forced to `100`, compare natural spawns on Normal with Hard and try command summons and spawners on Hard. Include another zombie or skeleton variant. Restore defaults, record the total number of eligible natural spawns per species and both elite counts, and compare observed rates with §2.3. A small sample with zero Overlords is compatible with a 0.2% rate. |
| Debug and config | Start without the JVM override and set debug to `false`. Run the query and each full change command and check the bilingual error and the file's unchanged rates. Enable debug and test `0`, `0.2`, `100`, and out-of-range values. Reload and restart to check persistence. Verify a non-operator lacks access. |
| Data-pack conflict | In a disposable world, test a second enabled provider for `minecraft:thorns` at startup and on reload, including a lower-priority pack. Confirm the server logs the provider and stays running. A vanilla client should get the bilingual chat warning; a modded client should get the warning screen and resume after clicking Continue. Remove the test pack, reload, and confirm gameplay is unaffected. |
| Client compatibility | Join the dedicated server with a vanilla graphical 1.21.1 client and with a modded client. Open a LAN world from a modded host and join it. In each case verify joining, visible armor/enchantment state, and server-driven combat behavior. |

## 7. Follow-up work for the receiving team

- Complete the open acceptance cases and record exact source revision, artifact checksum, runtime versions, commands, observations, and log excerpts. Prioritize deterministic natural-spawn tests at forced rates before sampling the defaults.
- Review the disabled-debug command integration. The beta uses Brigadier `requires` predicates with a message side effect for the tier nodes. Command parsing, completion, and command-tree synchronization can evaluate these predicates. Check whether messages appear during login or completion and whether valid commands produce an additional generic error.
- Review configuration failure handling. Rate changes restore both in-memory rates on an `IOException`. Configuration reload currently assigns the debug flag and rates sequentially, so a malformed later field can leave an earlier field updated. The debug toggle assigns the stored flag before saving. Treat atomic application of validated settings as a separate hardening change and test file-write failures and invalid JSON if that work is commissioned.
- For future delivery, provide the source revision, remapped JAR, release notes, and completed acceptance results. Keep changes small enough to isolate combat, spawning, and command regressions during review.
