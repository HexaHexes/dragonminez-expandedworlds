# Repo rules - dragonminez-expandedworlds

Repo-specific rules and notes. The org-wide `AGENTS.md` beside this file is
maintained in [`neoforge-mod-template`](https://github.com/HexaHexes/neoforge-mod-template)
and pulled in verbatim - **never hand-edit it.** Everything in this file is this
repo's own and is edited freely; keep it aligned with the org rules rather than
restating them.

**Repo:** `HexaHexes/dragonminez-expandedworlds` · **Mod ID:** `dragonminez_expandedworlds` · **Branch:** `main` (one-tree rule; all four Stonecutter nodes)
**Platform:** Minecraft 1.20.1 / Forge (pack line) with the full template tree · **Jar:** `versions/<node>/build/libs/dragonminez_expandedworlds-<loader>-<mc_version>-<version>.jar`

Ore-variety mod for the Dragon Ball pack: the eight vanilla ores in the stone
types DragonMine Z and DMZ Sparking build their worlds from (Namek stone and
deepslate are already covered by DMZ itself; this mod covers rocky_stone, the
Makai strata, hell stone, the far-world rocks, and ore-less far worlds on
vanilla hosts). Inventory and gap matrix:
`C:\Users\kurok\AppData\Local\Temp\opencode\research\worldgen-stone-inventory.md`
(session research; re-derive from the jars if lost).

**Dependencies**
- Required: Minecraft, Forge (pack line).
- Optional: DragonMine Z, DMZ Sparking. All ore features are block-match /
  tag-targeted, so with either mod absent the features match nothing and
  place nothing - no gating code needed, but never assume the host exists
  when writing a feature.

**Compatibility policy**
- Our mods target the **official** DragonMine Z / DMZ Sparking releases - deps
  pin official Modrinth/CurseMaven artifacts, and shipped content may only rely
  on ids and behaviours the official line carries. **Changes to DMZ's default
  behaviour ship from our addons** (datapack overrides, biome modifiers, mixins
  per `docs/mixin-rules.md`) - never from the `HexaHexes/dragonminez` fork,
  which stays a port/fix line pending upstream 3.0. Behaviour changes then apply
  uniformly to every player running our mod, fork or not, and stock DMZ stays
  untouched when our mod is absent. Keep the `required: false` tag discipline so
  our files load with DMZ present or absent, and use forge-only conditional
  datagen for overrides whose foreign `type` fields would fail the 1.21.1 node.
- **FTB Chunks features belong to `dragonminez-ftb`** (its scope policy says
  the same): that mod owns every claim, map, marker and team behaviour. This
  repo ships only the *data* side - structure tags, datapacks - and references
  it; never implement FTB Chunks behaviour here.

**Test:** `./gradlew runGameTestServer` - `SmokeGameTests` (3 tests) and, on the
forge node, `ForgeSmokeGameTests` (5 tests). `expectedTests` in
`build.gradle` / `build.neoforge.gradle` (3) and `build.forge.gradle` (5) must match
the `@GameTest` counts. The harness grades the run on the
`All N required tests passed` line in `run/logs/latest.log` (exit code is unreliable).

**Gotchas**
- **GameTest hang remedy (2026-12-09):** if the run prints the `[ ]` progress banner
  forever instead of `[+]`, the structure chunks never become entity-ticking
  (`GameTestInfo.tick` gates on `isPositionEntityTicking`, and the timeout only starts
  counting after that gate - so it hangs rather than fails). Fix: delete the node's
  `versions/<node>/run/world` (and, if needed, `versions/<node>/build`) and rerun.
  Verified green after that in all three states: active=`1.21.1-neoforge`,
  active=`1.20.1-forge`, and active=`1.20.1-forge` with a wiped node `build/`
  (CI-equivalent). Do not trust a run that only prints `[ ]`.
- Hosts live in OTHER mods' registries: a feature targeting
  `dragonminez:rocky_stone` is inert until DragonMine Z loads. Production
  proof for any worldgen change needs a pack boot, not just GameTest.
- DMZ's namek ores are the reference implementation (custom
  `*_ore_replaceables` tags + biome feature steps + vanilla `*_ores` tag
  membership + recipes/loot); match that plumbing for new hosts.
- DMZ Sparking's far worlds are flat dimensions whose terrain comes from
  code features (`*_Land` classes), not noise - ores there are added as
  biome features targeting the blocks those classes place (see inventory
  section 2.1), never as noise-settings edits.
- The `rocky` biome already lists vanilla `minecraft:ore_*` features that
  place nothing (rocky_stone is not in the vanilla replaceable tags). Do
  not "fix" that by adding our hosts to vanilla tags - ship our own
  features instead, so stock DMZ behaviour stays untouched when the knob
  is off.
- Client-array mixins load nowhere in CI (gametests run a dedicated server):
  never `@Shadow` inherited Minecraft members, and launch `runClient` once
  before a release - full rules in `docs/mixin-rules.md`.
