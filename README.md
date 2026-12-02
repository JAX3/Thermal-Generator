# Overhaul Generators

A NeoForge mod for **Minecraft 26.1.2** (NeoForge 26.1.2.127, Java 25) with Forge Energy (FE) generators that run
hot, and a steam plant that turns their extra heat into more power:

- the **Thermal Generator** burns furnace fuel and heats up as it runs. The hotter it gets, the less FE each tick of
  fuel gives, until it shuts itself down to cool. Three half-slab upgrades attach to its faces to change that balance.
- the **Biomass Burner**, brought over from the Biomass Burner mod (1.21.1), ported to 26.1 and redrawn to match,
  burns Biomass made by smoking wheat seeds. It heats up too, more gently, and the three upgrades work on it.
- a **Boiler** against either generator boils water with the heat it doesn't want, and a two-block **Steam Turbine**
  on top turns the steam into FE: the faster its rotor spins, the more it makes.

This mod was called Thermal Generator before 1.1.0. Its mod id is now `overhaulgenerators` (it was `thermalgenerator`),
so a world made with 1.0.0 loses that version's blocks.

![The generators in game](docs/scene.png)

## Blocks

| Block | What it does |
|---|---|
| **Thermal Generator** | Burns anything a furnace burns, modded fuels included, into FE (80 FE/t by default). It has a 100,000 FE buffer and pushes up to 1,000 FE/t into neighbours. |
| **Water Cooler** (half-slab) | Holds 8,000 mB of water. While it has water it takes away 0.4 heat/t (using 1 mB/t) and makes fuel burn 10% slower. It makes 0.75 mB/t of its own water, and a generator's coolers take turns, so one runs dry slowly and two keep up; a full cooler's spare water goes to the generator's Boilers. |
| **Super Charger** (half-slab) | +75% FE per tick, but fuel burns 50% faster and the generator makes 60% more heat. |
| **Heat Exhaust** (half-slab) | Vents 0.2 heat/t all the time. Above 50% heat its fan vents 0.4 more, using 20 FE/t from the buffer. |
| **Biomass Burner** | Burns Biomass into FE (40 FE/t by default). It has a 50,000 FE buffer and pushes up to 500 FE/t into neighbours. It heats up gently and keeps full efficiency until Hot. |
| **Boiler** | A copper tank with its back against a generator. It takes the heat over 40%, up to 0.3 heat/t, and boils water into steam (20 mB per heat). Holds 16,000 mB of water and 8,000 mB of steam. |
| **Steam Turbine** (two blocks) | Stands on a Boiler. Steam sets how fast its rotor wants to spin; the rotor's speed sets the FE: 100 FE/t at full speed, from 40 mB/t of steam. Sends 60% of the water back down to the Boiler. |
| **Block of Biomass** | Nine Biomass. It burns nine times as long in the Biomass Burner. |

All the numbers above are defaults; every one is in the config.

### The Thermal Generator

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
tells you whether it's attached and working. All three also work on the Biomass Burner, in their own way there (see
below).

The generator checks only its six faces, so there's no area scan. It recounts as soon as an upgrade is placed, broken
or replaced, so effects change at once. Upgrades over a limit (by default at most 6 in all, 6 Water Coolers, 3 Super
Chargers and 6 Heat Exhausts) stay attached but do nothing.

Each extra upgrade of a kind works with diminishing returns: the k-th one counts `returns^k` as much (0.85 for Water
Coolers, 0.8 for Super Chargers and 0.75 for Heat Exhausts by default). Super Chargers can stack additively or
multiplicatively.

Water Coolers make their own water: 0.75 mB/t each (`waterCooler.waterMadePerTick`), whether attached or not. A
generator's coolers take turns (`takeTurns`): each tick half of them (rounded up) cool, in rotation, while the rest
rest. One cooler cools every tick, using 1 mB/t against the 0.75 it makes, so it slowly runs dry; two cool one at a
time, each using 0.5 mB/t, so they keep up and have 0.25 mB/t each to spare. A cooler fills its own tank first; once
it's full, the water it makes goes to the generator's Boiler with the least water. Two full coolers give a Boiler
0.5 mB/t, more than a Boiler with a Turbine on it needs (about 0.24 mB/t), so it never runs dry. Coolers cool before
Boilers, though, so they can hold a generator under the boil point: give it a Super Charger too, whose extra heat the
Boiler then turns into steam. Fuel saving counts
every cooler with water, cooling or resting.

Water Coolers also fill from water buckets or any pipe (they have a fluid capability), and an empty bucket takes 1,000 mB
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
   - Water Cooler cooling (using water; the coolers take turns, half of them each tick), or the coolers' dry-fin cooling;
   - **Boilers, last:** each takes up to its limit of the heat still over the boil point (see *Steam*).
9. **Clamp and shutdown:** heat is clamped to 0 … maximum. Reaching the shutdown threshold shuts the generator down
   until it cools to the restart temperature.
10. **Output:** FE is pushed to neighbours, up to the output limit.

This is also written in the Javadoc of `logic/HeatModel.java`.

### The Biomass Burner

- **Fuel:** Biomass and the Block of Biomass. What it burns, and for how long, is the item data map
  `data/overhaulgenerators/data_maps/item/biomass_burner_fuels.json` (Biomass burns 200 ticks, the block 1,800), so a
  datapack can add other items or change the times:

  ```json
  { "values": { "minecraft:dried_kelp": { "burn_time": 100 } } }
  ```
- **Biomass:** smoke wheat seeds in a Smoker. Nine make a Block of Biomass, and a block crafts back into nine.
- **Heat:** it heats up as it burns, like the Thermal Generator but more gently (1.0 heat/t), with its own
  efficiency table: 100% in Optimal and Warm, then 90%, 75%, 50% and 0% (`[biomassBurner.heat]`). On its own it
  settles just under 50%, still at full efficiency. At its maximum it shuts down until it cools to 40%, but it never
  burns things or explodes. Its window has the generator's temperature gauge, and its front glows red-hot when
  overheated.
- **Upgrades:** all three attach to its faces just as they do to the Thermal Generator, with the same limits,
  diminishing returns and stacking from the `upgrades` config:
  - **Super Charger:** +75% FE per tick, but Biomass burns 50% faster and it heats 60% faster.
  - **Water Cooler:** while it has water it cools the burner (0.4 heat/t) and makes Biomass last 10% longer.
  - **Heat Exhaust:** vents heat as on the generator, and is also a flue. Its fan draws air through the firebox
    while the burner burns, for +10% FE per tick (`biomassBurner.heatExhaustEnergyBonusPercent`).
  - **Boiler:** takes its heat over 40%, as on the generator (see *Steam*).

  FE is worked out in milli-FE with the fraction carried over, and burn time in milli-ticks, as in the Thermal Generator.
- **Full buffer:** it pauses while full and doesn't use Biomass (configurable).
- **Automation:** hoppers and pipes can insert Biomass on any side (nothing else goes in, and nothing comes out).
  Cables can pull FE from any side, it pushes FE to neighbours, and a comparator reads how full the buffer is.
- **Looks:** built like the Thermal Generator (the same steel casing and window), with green fittings: a firebox
  with Biomass on its bed at the front, a feed hopper on top and the FE terminal at the back. The firebox burns while
  it runs, with smoke and flames.

![Biomass Burner window](docs/biomass_burner_window.png)

## Steam: the Boiler and Steam Turbine

```
                      [ Steam Turbine (top)    ]  rotor casing and exhaust stack
                      [ Steam Turbine (bottom) ]  steam in from below, FE out, condensate back down
[Thermal Generator] → [ Boiler                 ]  back against the generator; water in; steam out of the top
 or Biomass Burner
```

![Steam stacks](docs/steam_scene.png)

### Boiler

- **Placing:** put it with its **back** against a Thermal Generator's or Biomass Burner's side: placed by clicking a
  generator, it faces away from it. Each generator works with up to 2 (`boiler.maxBoilers`). They don't count towards
  the upgrade limit, and a Boiler only works for the generator its back touches.
- **Only extra heat:** it never cools the generator below its **boil point**, 40% of the maximum temperature by
  default. Boilers come last in the heat-out step, after every other kind of cooling, so they only get the heat that
  is still left over the boil point:

  ```
  excess = heat after all other cooling − boil point
  taken  = min(0.3 × 0.85ᵏ, excess, room for the steam, water left)      (k-th Boiler on the generator)
  steam  = taken × 20 mB                water used = steam ÷ 10
  ```
- **Water:** buckets (right-click, or the window's bucket slot), pipes on any side but the top, the Turbine's
  condenser, and the generator's Water Coolers once their own tanks are full. It keeps its water when broken.
- **Power:** its feed pump takes 5 FE/t (`boiler.energyPerTick`) from the generator's buffer on every tick it boils.
  With no FE there, it doesn't boil (status *No power*). A Turbine on it makes far more than that.
- **Steam:** goes up out of its top into the Steam Turbine (or anything above that takes it). If the steam can't go
  anywhere and the tank fills, it stops taking heat and the generator gets hotter. The `safetyValve` option vents it
  instead.
- **Looks:** a copper tank. The sight glass on the front shows the water and bubbles while boiling, the gauges on the
  sides show the steam pressure, and wisps rise from the top.

**What the defaults give.** A Thermal Generator on its own settles at about 70% heat (Hot, 65% efficiency, 52 FE/t).
With one Boiler it settles at 40% (Warm, 85%, 68 FE/t) and the Boiler makes 6 mB/t of steam. A Biomass Burner with a
Boiler settles at 40% too and makes about 2 mB/t. Super Chargers add heat, so two Boilers (plus coolers or exhausts)
make up to about 12 mB/t.

### Steam Turbine

- **Two blocks tall:** placed and broken together like a door, and it drops one item. Both halves take steam and give
  FE, and the window opens from either.
- **Rotor speed sets the power.** Each tick it uses up to 40 mB of steam. The steam it uses sets the speed the rotor
  wants (40 mB/t is full speed), and the rotor moves towards it by 0.5% a tick when speeding up and 0.25% a tick when
  slowing down:

  ```
  target  = steam used ÷ 40
  speed  → target   (+0.5%/t up, −0.25%/t down: about 10 s to full speed, 20 s to stop)
  FE/t    = 100 × speed       (milli-FE, the fraction carried)
  ```

  It keeps making FE while it slows down. A comparator reads the rotor speed. Reaching full speed earns *Full Steam
  Ahead*.
- **Full buffer:** while its FE buffer is full it stops taking steam and the rotor slows (`steamTurbine.pauseWhenFull`;
  turn it off to keep it running and waste the FE).
- **Condenser:** 60% of the water in the steam it uses goes back down into the Boiler below (`condenserReturnPercent`,
  at most 90%). With one Boiler on a Thermal Generator the Boiler then needs only about 0.24 mB/t of fresh water
  instead of 0.6, so a full tank lasts about 55 minutes of running. Water that can't go anywhere drips away.
- **Looks:** a custom model. The bottom half has a steel base, the steam inlet underneath, the generator housing with
  cooling fins and the FE terminal at the back. The top half has the rotor casing with a grille on the front, rivetted
  bands and an exhaust stack that puffs steam. Behind the grille an eight-bladed rotor turns at its real speed.
- **Steam** is a fluid with no bucket or block; it only lives in tanks. It's in the `c:steam` tag, and the Turbine
  takes any `c:steam` fluid, so other mods' steam and pipes work.

**What the defaults give.** One Boiler on a Thermal Generator (6 mB/t) spins the rotor to 15%, for 15 FE/t. With the
generator's better efficiency that is about +31 FE/t for the stack. Steam from several Boilers piped into one Turbine
drives it towards full speed. The `stack_settles_as_planned` GameTest checks these numbers.

![Boiler window](docs/boiler_window.png) ![Steam Turbine window](docs/steam_turbine_window.png)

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

The upgrade row also shows the generator's Boilers, and their tooltip the heat they take. The Biomass Burner's window
is laid out the same way. The Boiler's window has its bucket slots, water and steam gauges, a readout and a bar of the
generator's heat with the boil point marked. The Steam Turbine's window has a steam gauge, a rotor-speed dial (the
needle is the speed, a blue tick on the rim is where the steam is pushing it), the FE bar and a readout.

## JEI (optional)

With JEI installed you get:
- a **Thermal Generator Fuels** category listing every fuel with its burn time, FE/t, total FE per item and heat per tick;
- a **Biomass Burner Fuels** category listing the data map's items with their burn time and FE;
- a **Steam Turbine** category: steam in, FE out, FE per 1,000 mB and the spin-up time;
- information pages for the generator, the three upgrades, the Biomass Burner, Biomass, the Boiler and the Turbine;
- each generator as its category's catalyst;
- a click area on each window's flame.

The numbers come from the server's config and fuel overrides. The mod runs without JEI.

![JEI fuels](docs/jei_fuels.png) ![JEI Biomass Burner fuels](docs/jei_biomass_fuels.png)

## Config

`config/overhaulgenerators-server.toml` holds every gameplay number. It's per world and synced to clients, and can be
edited in game (Mods → Overhaul Generators → Config). It has these sections: `generator`, `heat`, `overheating` and
`upgrades` for the Thermal Generator, with `waterCooler`, `superCharger` and `heatExhaust` inside `upgrades`;
`biomassBurner` (with its own `heat` inside) for the Biomass Burner; `boiler`; and `steamTurbine`. Values are
range-checked. Every option has its own label on the config screen, with its units in brackets; hovering one shows
what it does.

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
ships `data/overhaulgenerators/thermal_generator_fuels/defaults.json`; a datapack can replace it at the same path.

## Recipes

| Block | Recipe |
|---|---|
| Thermal Generator | Iron and copper ingots around a furnace, redstone below |
| Water Cooler | Copper, bucket, copper over three iron ingots |
| Super Charger | Redstone, copper, redstone over iron, redstone block, iron |
| Heat Exhaust | Copper, piston, copper over three iron ingots |
| Biomass Burner | Iron, copper, iron / Biomass, furnace, Biomass / iron, redstone, iron |
| Biomass | Smoke wheat seeds (Smoker), or one Block of Biomass → 9 |
| Block of Biomass | 9 Biomass |
| Boiler | Copper, bucket, copper / iron, furnace, iron / copper, copper block, copper |
| Steam Turbine | Iron block, piston, iron block / copper, redstone block, copper / iron, iron block, iron |

The machines need a stone pickaxe or better, and drop themselves. As in the Biomass Burner mod, the Block of Biomass
needs an iron shovel or better to drop.

## Building

You need JDK 25. Gradle and the toolchain are fetched by the wrapper.

```bash
./gradlew build
```

The jar is `build/libs/overhaulgenerators-1.5.1-mc26.1.2.jar`.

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
- Water Coolers making their own water, two of them keeping up by taking turns, and a full cooler feeding a Boiler;
- a Boiler needing FE from its generator to boil;
- Water Cooler pipes;
- the Biomass Burner's exact FE, the Block of Biomass's burn time, Biomass-only input, pausing when full, its own
  ticker and lit front, save and load, and the Biomass recipes;
- Super Chargers, Water Coolers and Heat Exhausts on the Biomass Burner, and removing an upgrade from it;
- the Biomass Burner heating up, settling and driving a Boiler, and its upgrades cooling it;
- the Boiler taking only heat over the boil point, exact steam and water, a full steam tank and the safety valve, no
  water, Boilers coming last, limits and mounting, and the bucket slot;
- the Steam Turbine's two halves, rotor speed and FE, steam only, the Boiler feeding it, the condenser, save and load;
- a whole generator, Boiler and Turbine stack settling where this README says.

```bash
./gradlew runClient -PconfigAudit
```

This lists every config entry the way the config screen labels it, with whether it has a translation and how wide
the label is, to `run/config_audit.json`, then screenshots the config screens and quits.

```bash
./gradlew runClient -Pharness
```

This opens a flat test world, builds two Thermal Generators and a Biomass Burner with upgrades and two steam stacks,
saves screenshots of the blocks, the windows and the JEI pages to `run/screenshots`, then quits.

The GameTests and the harness are left out of the released jar.

## Textures

The Thermal Generator, upgrade, Biomass Burner, Boiler, Steam Turbine and steam textures and their windows are original pixel art drawn by
`tools/generate_textures.py`. It needs Pillow; run `python3 tools/generate_textures.py` to redraw them.

Biomass and the Block of Biomass are the Biomass Burner mod's own art. `tools/biomass_textures.py` samples the
original 572×574 Block of Biomass art down to 16×16 (Minecraft can't use the original size).

## Test world

[`test-world/OG-Test-World.zip`](test-world/OG-Test-World.zip) is a creative world with every machine set up and
running, including two Boiler and Steam Turbine stacks. [`test-world/README.md`](test-world/README.md) says how to
open it and where everything is, and `./gradlew runClient -PtestWorld` rebuilds it.

## Design notes

The plan the steam plant was built from is in [docs/plans/steam_turbine.md](docs/plans/steam_turbine.md).

## License

MIT, see `LICENSE`.
