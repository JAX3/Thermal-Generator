# Thermal Generator

A NeoForge mod for **Minecraft 26.1.2** (NeoForge 26.1.2.127, Java 25). It adds a generator that burns furnace fuel
into Forge Energy (FE) and heats up as it runs. The hotter it gets, the less FE each tick of fuel gives, until it shuts
itself down to cool. Three half-slab upgrades attach to its faces to change that balance.

![The generators in game](docs/scene.png)

## Blocks

| Block | What it does |
|---|---|
| **Thermal Generator** | Burns anything a furnace burns, modded fuels included, into FE (80 FE/t by default). It has a 100,000 FE buffer and pushes up to 1,000 FE/t into neighbours. |
| **Water Cooler** (half-slab) | Holds 8,000 mB of water. While it has water it takes away 0.4 heat/t (using 1 mB/t) and makes fuel burn 10% slower. |
| **Super Charger** (half-slab) | +75% FE per tick, but fuel burns 50% faster and the generator makes 60% more heat. |
| **Heat Exhaust** (half-slab) | Vents 0.2 heat/t all the time. Above 50% heat its fan vents 0.4 more, using 20 FE/t from the buffer. |

All the numbers above are defaults; every one is in the config.

### The generator

- **Fuel:** the generator uses Minecraft's fuel system (`ItemStack#getBurnTime`), so vanilla fuels, the NeoForge
  `furnace_fuels` data map and any mod's own fuels all work. Datapacks can change or disable fuels (see *Fuel overrides*).
- **Containers:** leftovers such as the empty bucket from lava go to the container slot. If that slot is full, the
  generator waits instead of losing them.
- **Full buffer:** while the FE buffer is full it pauses and doesn't use fuel (configurable).
- **Automation:** hoppers and item pipes can insert fuel on any side (only fuel is accepted) and take from the
  container slot. Cables can pull FE from any side, and the generator pushes FE to neighbours. A comparator reads how
  full the buffer is.
- **Looks:** the front shows a cold, burning or red-hot firebox (three block states). It gives off flames and smoke,
  and crackles while running.

### Heat

Heat rises while the generator burns and falls all the time. Each heat state has its own efficiency, which is the FE
each tick of fuel gives:

| State | From (default) | Efficiency (default) |
|---|---|---|
| Optimal | 0% | 100% |
| Warm | 25% | 85% |
| Hot | 50% | 65% |
| Overheating | 75% | 40% |
| Critical | 90% | 20% |
| Thermal shutdown | 100% | 0% |

At the maximum temperature (1,000 by default) the generator shuts down. It won't start again until it has cooled to the
restart temperature (40% by default). It can also burn things touching it and explode when left at maximum heat; both
are **off by default**.

### Upgrades

Place an upgrade against any face of a generator. It sits flat against that face as a half-slab, and right-clicking it
tells you whether it's attached and working.

The generator checks only its six faces, so there's no area scan. It recounts as soon as an upgrade is placed, broken
or replaced, so effects change at once. Upgrades over a limit (by default at most 6 in all, 6 Water Coolers, 3 Super
Chargers and 6 Heat Exhausts) stay attached but do nothing.

Each extra upgrade of a kind works with diminishing returns: the k-th one counts `returns^k` as much (0.85 for Water
Coolers, 0.8 for Super Chargers and 0.75 for Heat Exhausts by default). Super Chargers can stack additively or
multiplicatively.

Water Coolers fill from water buckets or any pipe (they have a fluid capability), and an empty bucket takes 1,000 mB
back out. A broken Water Cooler keeps its water. Right-click one with an empty hand to see its window: its water,
cooling, water use and fuel saving, and the generator's state.

### Calculation order (each tick)

All maths is whole numbers in fixed point: heat in milli-degrees, factors in permille, FE in milli-FE. The fraction
of an FE left over each tick carries to the next, so nothing is lost or gained to rounding and every machine gets the
same result.

1. **Upgrades** are counted in face order (down, up, north, south, west, east), up to each kind's limit and the total limit.
2. **Super Charger factors**, for energy, fuel and heat:
   - additive: `1 + bonus × (w₀ + w₁ + …)`;
   - multiplicative: `(1 + bonus × w₀) × (1 + bonus × w₁) × …`;
   - where `wₖ = diminishingReturnsᵏ`.
3. **Water Cooler fuel factor** = `(1 − saving × w₀) × (1 − saving × w₁) × …`, counting only coolers that have water.
4. **Fuel rate** = Super Charger fuel factor × Water Cooler fuel factor.
5. **Efficiency** comes from the heat at the start of the tick.
6. **FE** = base FE/t × efficiency × Super Charger energy factor × the fuel's energy multiplier, plus the carried fraction.
7. **Heat in** = heat per tick × Super Charger heat factor × the fuel's heat multiplier (only while burning).
8. **Heat out** = the sum of:
   - ambient cooling;
   - dissipation (in proportion to the heat);
   - Heat Exhaust passive cooling;
   - Heat Exhaust fan cooling (when hot enough, and paid for in FE);
   - Water Cooler cooling (using water), or the coolers' dry-fin cooling.
9. **Clamp and shutdown:** heat is clamped to 0 … maximum. Reaching the shutdown threshold shuts the generator down
   until it cools to the restart temperature.
10. **Output:** FE is pushed to neighbours, up to the output limit.

This is also written in the Javadoc of `logic/HeatModel.java`.

## Window

The generator's window shows:
- the fuel and container slots, with an animated flame that burns down as the item does;
- the FE bar;
- a temperature gauge that changes from green to red, with a mark at each heat state;
- a readout of its status, heat state, efficiency, FE/t, fuel rate, and each kind of upgrade (working/attached);
- an overheat lamp, steady while Overheating and blinking when Critical or shut down.

Hover over anything for the details: the FE formula, heating and cooling per tick, the shutdown and restart
temperatures, and each upgrade's modifiers.

![Generator window](docs/generator_window.png) ![Water Cooler window](docs/water_cooler_window.png)

## JEI (optional)

With JEI installed you get:
- a **Thermal Generator Fuels** category listing every fuel with its burn time, FE/t, total FE per item and heat per tick;
- information pages for the generator and the three upgrades;
- the generator as the category's catalyst;
- a click area on the window's flame.

The numbers come from the server's config and fuel overrides. The mod runs without JEI.

![JEI fuels](docs/jei_fuels.png)

## Config

`config/thermalgenerator-server.toml` holds every gameplay number. It's per world and synced to clients, and can be
edited in game (Mods → Thermal Generator → Config). It has these sections: `generator`, `heat`, `overheating` and
`upgrades`, with `waterCooler`, `superCharger` and `heatExhaust` inside `upgrades`. Values are range-checked.

The heat thresholds must be six rising numbers from 0. The efficiencies must be six numbers, and the restart
temperature must be below the shutdown threshold. A bad value logs a warning and uses the default.

## Fuel overrides (datapacks)

Put JSON files in `data/<namespace>/thermal_generator_fuels/`. They reload with `/reload`.

```json
{
  "values": [
    { "item": "minecraft:blaze_rod", "energy_multiplier": 1.25, "heat_multiplier": 1.5 },
    { "tag": "minecraft:logs", "heat_multiplier": 0.8 },
    { "item": "minecraft:dried_kelp_block", "burn_time": 2400 },
    { "item": "somemod:weird_fuel", "disabled": true }
  ]
}
```

Each entry needs exactly one of `item` or `tag`. The optional fields are:
- `burn_time`: furnace ticks, replacing the furnace value. This also makes non-fuel items burn.
- `energy_multiplier` and `heat_multiplier`: default 1.
- `disabled`: the generator won't burn the item.

An item entry beats a tag entry. Files apply in id order, and a later entry for the same item or tag replaces an
earlier one. Entries for items that aren't installed are skipped, so packs can name other mods' items safely. The mod
ships `data/thermalgenerator/thermal_generator_fuels/defaults.json`; a datapack can replace it at the same path.

## Recipes

| Block | Recipe |
|---|---|
| Thermal Generator | Iron and copper ingots around a furnace, redstone below |
| Water Cooler | Copper, bucket, copper over three iron ingots |
| Super Charger | Redstone, copper, redstone over iron, redstone block, iron |
| Heat Exhaust | Copper, piston, copper over three iron ingots |

All four blocks need a stone pickaxe or better, and drop themselves.

## Building

You need JDK 25. Gradle and the toolchain are fetched by the wrapper.

```bash
./gradlew build
```

The jar is `build/libs/thermalgenerator-1.0.0-mc26.1.2.jar`.

```bash
./gradlew packageZip
```

`packageZip` builds the project ZIP (sources, wrapper and the jar) in `build/distributions`.

Open the folder in IntelliJ IDEA as a Gradle project. The `runClient`, `runServer` and `runGameTestServer` runs are
set up by ModDevGradle.

## Tests

```bash
./gradlew test
```

`test` runs the JUnit tests of the heat, energy, upgrade and config maths (`src/test`).

```bash
./gradlew runGameTestServer
```

`runGameTestServer` runs the GameTests in a headless server. They cover:
- exact FE from coal;
- lava leaving its bucket, and a full container slot blocking;
- pausing when full;
- shutdown and restart;
- efficiency when hot, and idle cooling;
- hopper rules and fuel overrides;
- save and load;
- each upgrade's effect, limits, attachment direction and removal;
- Water Cooler pipes.

```bash
./gradlew runClient -Pharness
```

This opens a flat test world, builds two generators with upgrades, saves screenshots of the blocks, both windows
and the JEI pages to `run/screenshots`, then quits.

The GameTests and the harness are left out of the released jar.

## Textures

Every texture is original pixel art drawn by `tools/generate_textures.py`. It needs Pillow; run
`python3 tools/generate_textures.py` to redraw them.

## License

MIT, see `LICENSE`.
