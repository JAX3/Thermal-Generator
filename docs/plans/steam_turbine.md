# Plan: Boiler and Steam Turbine

Status: **built in 1.3.0.** The decisions:
- **Boiler:** a full-block machine, not a half-slab upgrade.
- **Steam Turbine:** two blocks tall, with a big rotor.
- **Power:** the rotor's speed sets the power. The steam supply only decides how fast it spins.
- **Biomass Burner:** gets heat, so it can drive a Boiler too.
- **Condenser return:** yes. The Turbine condenses part of its used steam back into water for the Boiler below.

## The idea

The heat a generator makes is waste: it only lowers efficiency, and the cooling upgrades throw it away. This plan
turns the extra heat into power:

1. A **Boiler**, a full block placed against a Thermal Generator or Biomass Burner, takes the heat the generator
   doesn't want and boils water from its tank into **Steam**.
2. A **Steam Turbine**, two blocks tall with a custom model, stands on the Boiler and takes its steam. The steam spins
   a big rotor, and **how fast the rotor spins decides how much FE it makes.**

```
                      [ Turbine (top)    ]  rotor casing, exhaust stack
                      [ Turbine (bottom) ]  steam inlet underneath, FE terminal on the back, condensate back down
[Thermal Generator] → [ Boiler           ]  back against the generator; water in; steam out of the top
 or Biomass Burner
```

## 1. Steam (fluid)

- Register a `overhaulgenerators:steam` fluid and fluid type. It is a gas (negative density, temperature 373 K, light
  grey tint), has no bucket and no placeable block, and only lives in tanks.
- Tag it `c:steam` so other mods' pipes and tanks can move it. The Turbine accepts **any** `c:steam` fluid.
- To check before building: the exact 26.1 NeoForge registration for a fluid with no block or bucket. It must never
  be placeable.

## 2. Biomass Burner heat (decision 4)

The Biomass Burner gets a heat model, so it can drive a Boiler. It reuses `HeatModel`, but has its own `[biomassBurner.heat]`
section, so it runs gentler than the Thermal Generator and today's setups don't suddenly lose power.

| Setting | Default | Notes |
|---|---|---|
| `heatPerTick` | 1.0 | Thermal Generator: 1.2 |
| `ambientCooling` / `dissipationAtMax` | 0.5 / 1.0 | same as the generator |
| `stateThresholds` | 0, 25, 50, 75, 90, 100 | same heat states |
| `stateEfficiencies` | 100, 100, 90, 75, 50, 0 | gentler: no loss until Hot |
| `restartTemperaturePercent` | 40 | shuts down and restarts like the generator |

- **On its own** it settles at about 50% heat (Hot, 90% efficiency, 36 FE/t instead of 40).
- **With Super Chargers** it now runs hotter, because they add heat on the burner too, just as on the generator.
- **Upgrades** change with this:
  - **Water Coolers:** now also cool the burner (their normal cooling), as well as saving Biomass.
  - **Heat Exhausts:** keep their flue bonus (+10% FE) and **also** vent heat as they do on the generator. Their fan
    runs while the burner burns.
- **Window:** a temperature gauge like the generator's, and its heat state in the readout.
- **Looks:** the burner's front gets the generator's overheated look (a hot rim and a blinking lamp) when it reaches
  Overheating.
- **Saves:** old burner saves load with 0 heat.

## 3. Boiler (full block)

A machine block with a `FACING`. Its **back** is placed against a generator face (Thermal Generator or Biomass
Burner), the same way upgrades are mounted.
- The generator finds Boilers in its six-face scan (`UpgradeSet` gets a separate Boiler list).
- They are limited by `maxBoilers` (default 2) and **don't** count towards `maxUpgrades`, because they are machines, not
  upgrades.
- A Boiler only heats from the one generator its back touches, so a Boiler between two generators is never counted
  twice.

**Tanks and slots:**
- **Water tank (16,000 mB):** filled through its fluid capability on any side but the top, or with water buckets in its
  bucket slot (the empty bucket comes back out).
- **Steam tank (8,000 mB):** emptied out of the **top** only. Each tick the Boiler pushes steam into the fluid handler
  above it (normally the Turbine), and pipes can pull from the top.
- A broken Boiler keeps its water as an item component. Its steam is lost.

**Only extra heat.** The Boiler never cools the generator below the **boil point** (40% of the maximum temperature by
default). Each tick:

```
excess   = generator heat − boil point                          (nothing if ≤ 0)
taken    = min(maxHeatPerTick × wₖ, excess, room for steam, water available)
steam    = taken × steamPerHeat
water   −= steam / steamExpansion
```

`wₖ` is the usual diminishing-returns weight. Boilers come **last** in the heat-out step, after ambient cooling,
dissipation, Heat Exhausts and Water Coolers. They only get the heat still left over (added to the `HeatModel`
Javadoc and the README's "Calculation order").

**When it stops boiling:**
- **Steam tank full:** it stops taking heat, so the generator gets hotter. An optional **safety valve** (config,
  default off) vents steam into the air instead.
- **No water:** nothing happens.

**Looks:**
- a copper tank body with rivetted bands;
- a sight glass on the front showing the water level (block state 0–4);
- a pressure gauge whose needle follows the steam fill;
- steam wisps from the top while boiling.

### Boiler defaults (`[boiler]` config)

| Setting | Default |
|---|---|
| `maxBoilers` (per generator) | 2 |
| `boilPointPercent` | 40 |
| `maxHeatPerTick` | 0.3 |
| `steamPerHeat` | 20 mB per heat |
| `steamExpansion` | 10 mB steam per mB water |
| `waterCapacity` / `steamCapacity` | 16,000 / 8,000 mB |
| `diminishingReturns` | 0.85 |
| `safetyValve` | false |

**What the defaults do** (worked from the current heat settings):
- **Thermal Generator, no Boiler:** settles at about 70% (Hot, 65%, 52 FE/t).
- **Thermal Generator, one Boiler:** at 40% heat it loses 0.9/t by itself, which leaves 0.3/t for the Boiler. So it
  settles at about **40% (Warm, 85%, 68 FE/t)** and makes **6 mB/t of steam**.
- **Biomass Burner, one Boiler:** settles at about 40% (Warm, 100%, 40 FE/t), with 0.1 heat/t left over, so
  **2 mB/t of steam**.
- **With Super Chargers** the heat rises fast. Two Boilers plus Heat Exhausts or Water Coolers hold it, and make up to
  12 mB/t.

## 4. Steam Turbine (two blocks tall)

A two-block machine, like a door.
- **States:** `HALF` (lower/upper), a horizontal `FACING` and `RUNNING`.
- **Placing** needs the block above to be free, and both halves are placed together.
- **Breaking** either half breaks both. It drops one item, from the lower half.
- **The block entity** lives in the lower half. The upper half passes its capabilities and right-clicks down to it.
- **Steam in:** from below (a Boiler) or from the back of the lower half. It holds 8,000 mB and only accepts
  `c:steam`.
- **FE out:** from the lower half's back terminal and its sides, through the shared `EnergyPush` (never into the Boiler
  below).

### Condenser return (decision 5)

The steam a Turbine uses doesn't all escape. A condenser in its base turns part of it back into water and sends it
down into the block below (normally the Boiler that feeds it), through that block's fluid handler from above.

```
water back = steamUsed ÷ steamExpansion × condenserReturn          (milli-mB, fraction carried)
```

- **Default `condenserReturn`:** 60%. One Boiler on a Thermal Generator makes 6 mB/t of steam from 0.6 mB/t of water.
  With 0.36 mB/t returned, it only needs **0.24 mB/t of fresh water**, and a full 16,000 mB tank lasts about 55
  minutes of running instead of about 22.
- **Water only goes down,** and only into a handler that takes water: a Boiler, or another mod's tank or pipe.
- **If it can't go anywhere,** because the Boiler is full or nothing is below, it drips away. It shows as falling
  water particles under the turbine, and there's no other penalty.
- **Never a loop of free water:** the return is always less than the water boiled (`condenserReturn` is capped at
  90%), so a Boiler still needs topping up.
- **The rest of the steam** leaves through the exhaust stack as white puffs, as before.
- **Window:** the Turbine shows "Condensate: x mB/t back", and the Boiler shows "Returned: x mB/t" next to its water
  gauge.

### Rotor speed sets the power (decision 3)

The steam supply only sets how fast the rotor **wants** to spin. The rotor's actual speed is what makes the FE.

```
steamUsed   = min(steam in tank, maxSteamPerTick)
targetSpeed = steamUsed ÷ maxSteamPerTick                            (0 … 100%)
speed       → moves toward targetSpeed: + spinUp per tick, − spinDown per tick
FE per tick = ratedEnergyPerTick × speed                              (milli-FE, fraction carried)
```

- **A steady supply** spins it up to its target speed and holds it there.
- **Starting up** uses steam right away, but FE only follows as the rotor speeds up (about 10 s from rest to full).
- **When the steam stops** it keeps making FE for a while as it slows down (about 20 s from full speed to rest).
- **The rotor** turns visibly at its speed, and a comparator reads the speed (0–15).
- **At full flow** it makes 100 FE/t from 40 mB/t, which is 2.5 FE per mB.

| Setting (`[steamTurbine]`) | Default |
|---|---|
| `maxSteamPerTick` | 40 mB |
| `ratedEnergyPerTick` | 100 FE/t at full speed |
| `spinUp` / `spinDown` | 0.5% / 0.25% per tick |
| `steamCapacity` / `energyCapacity` / `maxOutputPerTick` | 8,000 mB / 40,000 FE / 400 FE/t |
| `condenserReturnPercent` | 60 (0–90) |

**What that gives:**
- **One Boiler on a Thermal Generator** (6 mB/t): 15% speed, **15 FE/t**. Together with the generator's better
  efficiency (52 → 68 FE/t), that is about +31 FE/t for the stack.
- **Two Boilers on a Super-Charged generator** (12 mB/t): 30% speed, 30 FE/t.
- **Several generators' Boilers piped into one Turbine** can drive it towards full speed. That is what the big rotor
  is for.

These numbers need checking in play before release. A balance GameTest pins them down (see Tests).

### The custom model (two blocks)

- **Lower half** (`steam_turbine_lower.json`, made of JSON elements):
  - a heavy steel base plate;
  - a steam inlet flange underneath with a copper collar;
  - the generator housing, with cooling fins on the sides;
  - an FE terminal with a red bolt on the back;
  - the lower part of the round rotor casing.
- **Upper half** (`steam_turbine_upper.json`):
  - the upper part of the rotor casing;
  - a tall grille window on the front;
  - rivetted bands;
  - an exhaust stack on top, which puffs white steam while running.
- **Rotor** (`steam_turbine_rotor.json`): a hub and eight long blades, about 1.5 blocks across.
  - It is centred where the two halves meet and turns about the facing axis.
  - A `BlockEntityRenderer` on the lower half draws it at the synced angle, so it is seen through the grille.
  - To check before building: the 26.1 block-entity renderer API (render states, submitting a model). The fallback is
    animated blade textures on a fixed rotor.
- **Item model:** both halves with a still rotor, scaled to fit an inventory slot.
- **Textures:** added to `tools/generate_textures.py` in the same steel-and-rivet style as the other machines,
  including the Boiler's sight glass and gauge states and the window art.

## 5. Windows

- **Boiler:**
  - bucket slot;
  - water and steam gauges;
  - a status line: Boiling / Below boil point / Steam full / No water / Not attached;
  - heat taken per tick and steam per tick;
  - the generator's heat and state, with a mark at the boil point on the gauge.
- **Turbine:**
  - steam gauge;
  - a rotor-speed dial with an animated needle and a target-speed mark;
  - steam use, FE/t and the FE bar;
  - a status line: Spinning up / Running / Spinning down / No steam / Output full.
- **Thermal Generator and Biomass Burner windows:** the Boiler count added to the upgrade row; the burner's new
  temperature gauge.

## 6. Everything else

- **Recipes** (proposals):
  - Boiler: copper, bucket, copper / iron, furnace, iron / copper block.
  - Turbine: iron block, piston, iron block / copper, redstone block, copper / iron, iron block, iron.
  - Both need a stone pickaxe, and the Boiler keeps its water when broken.
- **JEI:**
  - info pages for both;
  - a "Steam Turbine" category: FE per 1,000 mB, rated FE/t, spin-up time;
  - updated burner and upgrade pages.
- **Advancement:** "Full Steam Ahead", for a turbine at 100% speed.
- **README:** Boiler, Turbine and burner heat sections; the calculation order; the config tables.
- **Client harness:** a generator, Boiler and Turbine stack and a burner, Boiler and Turbine stack, plus screenshots
  of every window and the spinning rotor.

## Tests (GameTests unless noted)

1. The Boiler takes no heat at or below the boil point, and exactly `min(max, excess)` above it.
2. Steam made and water used match `steamPerHeat` and `steamExpansion` exactly over 100 ticks.
3. A full steam tank stops boiling and the generator heats up; the safety valve keeps it boiling.
4. No water, no boiling.
5. Boilers come last in the heat order: with a Water Cooler too, the Boiler only gets what is left.
6. Boiler limits and diminishing returns, attaching only by its back, and never counted by two generators.
7. The Boiler fills from a water bucket and pushes steam up into a Turbine.
8. Turbine placement and breaking: both halves or neither, one drop, and the upper half's capabilities reach the
   lower half.
9. The rotor spins up and down at the configured rates. FE per tick equals `rated × speed` exactly, with the fraction
   carried, including while it slows down with no steam.
10. The Turbine accepts only `c:steam`, and pushes FE but not into the Boiler.
11. Condenser return: exactly `steamUsed ÷ steamExpansion × return` of water goes into the Boiler below, with the
    fraction carried over 100 ticks. Nothing is returned when the Boiler is full or absent, and the setting is capped
    at 90%.
12. The Biomass Burner heats up, settles at about 50%, and drives a Boiler. Its efficiency follows its own table, and
    old saves load with 0 heat.
13. Water Coolers and Heat Exhausts on the burner: cooling plus their burner bonuses.
14. Save and load for all three machines (rotor speed, carried fractions, tanks); the Boiler keeps its water as an
    item.
15. **Balance:** with default config, each stack settles at the points in this plan, including the net water use with
    the condenser.
16. JUnit tests for the new maths: excess heat, steam conversion, rotor speed and FE, condensate, and the burner's
    heat.

## Build order

1. Steam fluid, then Biomass Burner heat (its config, logic, window gauge, tests 12–13).
2. Boiler: block, tanks, bucket slot, `HeatModel` step, then tests 1–7.
3. Turbine: two-block placement, rotor logic, FE, condenser return, then tests 8–11 and 14–15.
4. Models, rotor renderer, textures, and the windows.
5. JEI, recipes, advancement, lang, README, harness scenes and screenshots, then release as 1.3.0.

## As built (1.3.0)

Built as planned, with these differences:
- **Rotor size:** the rotor is about one block across (14 px), not 1.5 blocks, so the turbine's casing and rotor stay
  inside its two blocks.
- **Item tooltip:** the Boiler keeps its water as an item, and its tooltip shows it, like the Water Cooler.
- **JUnit:** the boiler, turbine and condenser maths are tested by GameTests, including the balance test of a
  whole stack, not by separate JUnit tests.
