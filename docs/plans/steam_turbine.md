# Plan: Boiler and Steam Turbine

Status: **planned, not built.** This is the design to agree on before any code is written.

## The idea

The Thermal Generator's heat is waste: it only lowers efficiency, and every cooling upgrade throws it away. This plan
turns part of that heat into power:

1. A **Boiler** attaches to the generator like the other upgrades. It takes heat the generator doesn't want and uses
   it to boil water from its tank into **Steam**.
2. A **Steam Turbine**, a block with its own custom (non-cube) model, takes that steam and spins a rotor. While the
   rotor turns it makes FE.

The usual build is a vertical stack: the generator, a Boiler half-slab on its top face, then the Turbine on top of the
Boiler.

```
   [ Steam Turbine ]   <- steam in from below, FE out to cables, rotor visible through the front grille
   [ Boiler (slab) ]   <- water in (bucket/pipe), steam out of its top face
   [Thermal Generator] <- heat out into the Boiler
```

## 1. Steam (fluid)

- Register a `overhaulgenerators:steam` fluid and fluid type. It is a gas (negative density, temperature 373 K, light
  grey tint), has no bucket and no placeable block, and only lives in tanks.
- Tag it `c:steam` so other mods' pipes and tanks can move it. The Turbine accepts **any** fluid in `c:steam`, so steam
  from other mods' boilers works too.
- To check before building: the exact 26.1 NeoForge registration for a fluid with no block or bucket
  (`NeoForgeRegistries.FLUID_TYPES` and a source-only `Fluid`). It must not show up as a placeable fluid anywhere.

## 2. Boiler (fourth upgrade)

A half-slab upgrade, `UpgradeType.BOILER`, using the existing attachment code (`UpgradeBlock`, `UpgradeSet`,
`UpgradeHost`). It is placed against a generator face, counted in the face scan, limited per generator, and
right-clicking it says whether it is attached.

**Tanks:** water (8,000 mB) and steam (8,000 mB).
- **Water** comes in from buckets or pipes on its sides, as with the Water Cooler.
- **Steam** leaves through the outer face only. Each tick the Boiler pushes steam into the fluid handler on that face
  (normally the Turbine). Pipes can also pull from that face.
- A broken Boiler keeps its water as an item component, like the Water Cooler. Its steam is lost.

**"Extra heat" only.** The Boiler never cools the generator below a **boil point**, by default 40% of the maximum
temperature (just inside Warm). Each tick:

```
excess   = generator heat − boil point                      (nothing if ≤ 0)
taken    = min(maxHeatPerTick × wₖ, excess, room for steam, water available)
steam    = taken × steamPerHeat
water   −= steam / steamExpansion
```

Here `wₖ` is the usual diminishing-returns weight. So a cold or warming generator keeps all its heat and reaches a
good efficiency quickly, and only heat above the boil point becomes steam.

**When it stops boiling:**
- **Steam tank full:** it stops taking heat. The generator gets hotter, so a missing or stalled Turbine has a cost.
  An optional **safety valve** (config, default off) vents steam into the air with particles instead.
- **No water:** it does nothing. Unlike the Water Cooler, it has no dry-fin cooling.

**Where it fits in the tick order** (`HeatModel` Javadoc and README "Calculation order", step 8, heat out): Boilers go
**last**, after ambient cooling, dissipation, Heat Exhausts and Water Coolers. They see the heat that is still left
after everything else, which is the "extra" heat.

**Biomass Burner:** it has no heat, so `BiomassBurnerBlockEntity.accepts(BOILER)` is false and right-clicking the
Boiler says why. (If the burner is later given heat, this is where it would change.)

### Default numbers (all in a new `[upgrades.boiler]` config section)

| Setting | Default | Notes |
|---|---|---|
| `maxBoilers` | 2 | per generator, and counted in `maxUpgrades` |
| `boilPointPercent` | 40 | of `maxTemperature` |
| `maxHeatPerTick` | 0.3 | heat one Boiler can take per tick |
| `steamPerHeat` | 20 | mB of steam per 1 heat taken |
| `steamExpansion` | 10 | mB of steam per mB of water |
| `waterCapacity` / `steamCapacity` | 8,000 / 8,000 | mB |
| `diminishingReturns` | 0.85 | each extra Boiler |
| `safetyValve` | false | vent steam when full instead of stopping |

**What the defaults do** (worked from the current heat config: 1.2 heat/t in, 0.5 ambient cooling, dissipation 1.0 at
maximum):
- **No upgrades:** the generator settles at about 70% (Hot, 65% efficiency, 52 FE/t).
- **One Boiler:** at 40% heat the generator loses 0.9/t by itself, which leaves 0.3/t for the Boiler. That is exactly
  its maximum, so it settles at about **40% (Warm, 85%, 68 FE/t)**. The Boiler makes **6 mB/t steam** from
  0.6 mB/t water.
- **Compared with a Water Cooler,** which settles at about 30% and makes fuel last 10% longer: the Boiler gives a
  little less cooling but makes steam.
- **With Super Chargers** (×1.6 heat), one or two Boilers can't hold the heat alone; Heat Exhausts or Water Coolers
  are still needed. This is on purpose: Super Charger heat is the "extra" heat the Boilers feed on.

These defaults are a starting point. A balance GameTest (see Tests) will check the settling points so a config change
can't quietly break them.

## 3. Steam Turbine

A full block that faces the player, with a horizontal `FACING`, a `RUNNING` state and a custom model.

**Steam in:** a steam tank (4,000 mB), filled through its fluid capability from below and from the back (a Boiler
under it, or pipes). It only accepts `c:steam`.

**The rotor:** its speed is 0–1000 permille and changes gradually.
- The target speed is `steam available ÷ maxSteamPerTick`, capped at 1.
- The rotor speeds up towards it by `spinUp` per tick and slows down by `spinDown` per tick.

**Power:**

```
steamUsed = min(steam in tank, maxSteamPerTick)
FE        = steamUsed × fePerSteam × rotorSpeed      (milli-FE, fraction carried, as in the generator)
```

While the rotor is spinning up, steam is used but gives less FE. That is the cost of starting and stopping. The FE
buffer is 20,000 FE. It pushes FE to neighbours with the shared `EnergyPush` (not into the Boiler below it), and a
comparator reads the rotor speed.

**Exhaust:** the used steam vents from the top as white puffs (particles only). An optional **condenser return**
(config, default off) sends a share of the used steam back as water into a Boiler directly below. This is a later
step, if wanted.

| Setting (`[steamTurbine]`) | Default |
|---|---|
| `maxSteamPerTick` | 20 mB |
| `fePerSteam` | 2.5 FE per mB |
| `spinUp` / `spinDown` | 0.5% / 0.25% per tick (about 10 s to full speed) |
| `steamCapacity` / `energyCapacity` / `maxOutputPerTick` | 4,000 mB / 20,000 FE / 200 FE/t |

With one Boiler's 6 mB/t, the rotor settles at 30% speed and makes 6 × 2.5 × 0.3 ≈ **4.5 FE/t**. That is low. The
efficiency term rewards feeding it properly: two Boilers on a hard-driven generator make about 12 mB/t, which gives
60% speed and about 18 FE/t. The FE per mB and the speed term should be checked in play before release.
**Open question 3** below asks whether speed should scale FE at all.

### The custom model

- **Housing** (`models/block/steam_turbine.json`, made of JSON elements, not a cube):
  - a low steel base plate;
  - a round casing, built from overlapping boxes, with a front grille window;
  - a steam inlet flange underneath with a copper collar;
  - an exhaust stack on top;
  - an FE terminal with a red bolt on the back, like the Biomass Burner's back;
  - two rivetted bands round the casing.
- **Rotor** (`models/block/steam_turbine_rotor.json`): a hub and six blades, drawn separately by a
  `BlockEntityRenderer` and turned about the turbine's facing axis by the rotor angle. It is visible through the front
  grille and spins at the synced speed, with a smooth spin-down.
  - To check before building: the 26.1 block-entity renderer API (render states and submitting a block model), and a
    fallback that is just an animated blade texture on a fixed rotor if the renderer is a problem.
- **Item model:** the housing with a fixed rotor.
- **Textures:** added to `tools/generate_textures.py` in the same steel/rivet style:
  - turbine casing, grille, stack, inlet and blades;
  - Boiler slab top, side and mount, with a pressure gauge on the side whose needle shows steam fill (block states
    for 0/1/2/3 quarters);
  - the window art.

### Windows

- **Boiler:** water and steam gauges, a "Boiling / Below boil point / Steam full / No water" line, heat taken per tick,
  steam per tick, and the generator's heat and state (like the Water Cooler window).
- **Turbine:** steam gauge, a rotor-speed dial (an animated needle), steam use, FE/t, FE bar, and status
  ("Spinning up / Running / No steam / Output full").

## 4. Everything else

- **Recipes** (proposals):
  - Boiler: copper, bucket, copper / iron, furnace, iron / three copper.
  - Turbine: iron, copper ingots and an iron block around a piston, with redstone.
  - All need a stone pickaxe and drop themselves; the Boiler keeps its water when broken.
- **JEI:**
  - info pages for both;
  - a "Steam Turbine" category showing FE per 1,000 mB at full speed;
  - the Boiler added to the generator's info.
- **Thermal Generator window:** the upgrade row gets a fourth icon (Boiler) with its count.
- **Tooltips, lang, advancement:** e.g. "Full Steam Ahead" for a turbine at 100%.
- **README:** the Boiler and Turbine sections, the new step in "Calculation order", and the config tables.
- **Client harness:** a generator, Boiler and Turbine stack in the scene, plus screenshots of both windows and the
  spinning rotor.

## Tests (GameTests unless noted)

1. The Boiler takes no heat at or below the boil point, and exactly `min(max, excess)` above it.
2. Steam made and water used match `steamPerHeat` and `steamExpansion` exactly over 100 ticks.
3. A full steam tank stops boiling and the generator heats up; with the safety valve on it keeps boiling.
4. No water, no boiling, no cooling.
5. Boilers come last in the heat order: with a Water Cooler too, the Boiler only gets what is left.
6. Boiler limits and diminishing returns; it doesn't attach to the Biomass Burner.
7. The Boiler pushes steam into a Turbine above it, and pipes can pull steam from its outer face.
8. The Turbine spins up and down at the configured rates, and its FE is exactly `steam × fePerSteam × speed` with the
   fraction carried.
9. The Turbine accepts only `c:steam`, and pushes FE but not into the Boiler.
10. Save and load (both blocks, including rotor speed and the carried fraction); the Boiler keeps its water as an
    item.
11. **Balance:** the stack settles in Warm with the default config, and the settling point is asserted (see the
    numbers above).
12. JUnit for the new maths (excess heat, steam conversion, rotor speed) in `src/test`.

## Build order

1. Steam fluid, then the Boiler logic, config and `HeatModel` step, then tests 1–6 and 11.
2. Turbine logic (tank, rotor, FE, push), then tests 7–10.
3. Custom models, rotor renderer, textures, then both windows.
4. JEI, recipes, lang, README, harness scene and screenshots, then release as 1.3.0.

## Open questions

1. **Boiler shape:** a half-slab upgrade like the others (as planned), or a full-block tank beside the generator?
2. **Turbine size:** one block (as planned), or a two-block-tall turbine with a bigger rotor?
3. **Rotor speed:** should it scale FE, as planned (a reward for steady steam), or only make the turbine look
   busy?
4. **Biomass Burner:** should it get heat (and so Boilers), or stay heat-free?
5. **Condenser return:** add it in the first version, or leave it for later?
