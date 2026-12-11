# DragonMine Z: Expanded Worlds

DragonMine Z and DMZ Sparking build their worlds out of their own stones:
Namek stone and its deepslate, the Makai strata under the demon realm,
Sacred Kai rock, the hell stone beneath Otherworld, the beehay, vampa and
beerus rocks of the far worlds. Outside Namek, almost none of those worlds
have any ores at all - you can mine a whole dimension of Sacred Kai rock
and never find a piece of coal.

This mod gives every one of those stones the eight ores vanilla gives its
own: coal, copper, iron, gold, lapis, redstone, emerald and diamond,
generated in the layers where the host stone actually forms, dropping the
same items and carrying the same tags as the vanilla ore they mirror.
Every one of those blocks already exists with those drops, tags and
furnace recipes, drawn on the texture of the stone it will sit in; the
worlds start placing them as their piece of the work below lands.

## What it does

The work is tracked in this repository's issues; each piece lands behind
its own issue:

- **Sacred Kai rock** - the full ore set in `rocky_stone`, which today has
  no working ore generation at all.
- **Makai strata** - ores in the demon realm's stones (`demon_rock`,
  `makai_stone`, `makai_strata_stone`, `turquoise_rock`), alongside the
  majilite that already lives there.
- **Hell stone** - the ore set in the hell band under Otherworld
  (`hell_stone`, `hell_deepstone`).
- **Far world rocks** - ores in beehay, vampa and beerus stone, and ore
  generation for the far worlds built on vanilla stone, sandstone and
  terracotta, which currently generate with none.

## Status

In development - the content is tracked in this repository's issues. Every
feature ships behind its own config knob, and nothing is generated unless
its setting is on.

## Dependencies

| | Mod | Why |
|---|---|---|
| Required | Minecraft | - |
| Required | Forge | - |
| Required | MMD OreSpawn | The engine that places this mod's ore rules. Without it they do nothing - and this mod's suppression keeps the stock ore steps stripped while it is loaded, so those dimensions then hold no ores at all. Put OreSpawn back, or remove this mod as well. |
| Optional | DragonMine Z | Its stones and dimensions are this mod's hosts; without it those features find no host and place nothing. |
| Optional | DMZ Sparking | Its far-world stones are this mod's hosts; without it those features find no host and place nothing. |

## Changing what generates

Two things decide what those dimensions contain. While this mod is
loaded, its `forge:remove_features` biome modifiers strip every stock
DragonMine Z and DMZ Sparking ore step from the biomes that carry one,
so the stock ores never double against this mod's rules; removing the
mod puts those steps back exactly as they were. The vanilla overworld,
Nether and End are never touched.

Ore rules ship inside the mod, and MMD OreSpawn (the engine that places them)
merges them into a snapshot saved in each world at
`<world>/serverconfig/orespawn-worldgen.json`. A world started after an update
takes the rules the mod shipped with. A world you have already been playing
keeps its own snapshot, so updating the mod changes nothing in it until you
edit that file, or delete it to take the shipped rules again, then run
`/orespawn reload`.

Three commands cover the rest.

- `/orespawn status` reports which rules are live and whether chunks are
  waiting to regenerate.
- `/orespawn reload` re-reads the rules and the world snapshot without a
  restart.
- `/orespawn retrogen [radius]` queues chunks that are already loaded, which
  is how a change reaches ground you have already walked over.

If the packaged rules are ever malformed, OreSpawn marks this mod's rules
inactive instead of running part of them, so nothing from this mod generates
until they read cleanly again - and with the stock steps stripped too, the
affected dimensions sit empty rather than doubled. Removing the mod restores
the worlds' stock generation. Pack authors tuning a released pack should edit
the world snapshot and reload rather than wait for a mod update, because the
snapshot is what the world actually reads.

## Credits

- Built on [Minecraft Forge](https://files.minecraftforge.net/).
- Ore placement by [MMD OreSpawn](https://github.com/SkyBlade1978/OreSpawn).
- [DragonMine Z](https://www.curseforge.com/minecraft/mc-mods/dragonminez).
- [DMZ Sparking](https://www.curseforge.com/minecraft/mc-mods/dmzsparking).

## License

GNU Lesser General Public License v2.1 - see [`LICENSE`](LICENSE).
Copyright (c) 2026 Bitwise Madness.

## AI disclosure

Parts of this project were written with the assistance of AI coding tools.
AI-assisted code, data and documentation ship only after human review by the
maintainers.
