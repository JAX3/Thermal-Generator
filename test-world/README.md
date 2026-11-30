# Test world

`OG-Test-World.zip` is a creative superflat world with every machine in Overhaul Generators set up and running,
including two Boiler and Steam Turbine stacks. It's built by `./gradlew runClient -PtestWorld`
(`gametest/client/TestWorldBuilder.java`), which makes the world, builds everything, lets it run for four minutes so
the generators settle and the turbines spin up, saves it and quits.

![The test world](../docs/test_world.png)

## Opening it

1. Unzip it into your Minecraft instance's `saves` folder, so you have `saves/OG Test World/`.
2. Start Minecraft 26.1.2 with NeoForge and the mod (JEI optional), and open **Overhaul Generators Test World** from
   the singleplayer list.

Cheats are on, so you can use `/tp` to jump between the scenes. The time is fixed at noon, the weather is clear and
hostile mobs don't spawn. You start at the south edge of the floor (0, -60, 7), facing the machines.

Everything stands on a smooth stone floor in two rows, split by a line of stone bricks, with a floating label over
each scene. Every machine faces south, towards you, and has plenty of fuel already in it: 64 coal for the
generators, 64 Blocks of Biomass for the burners, which lasts about an hour. Nothing in the mod uses FE, so to keep
everything running this world turns off the three `pauseWhenFull` options (Thermal Generator, Biomass Burner, Steam
Turbine) in its own copy of the server config, `serverconfig/overhaulgenerators-server.toml`. Their buffers sit full
and the extra FE is wasted. Delete that file to get the normal behaviour, where a full machine pauses.

## Front row (z = -4)

| Scene | Teleport |
|---|---|
| **Thermal Generator** on its own: it heats up and settles in Hot | `/tp @s -23.5 -60 0.5 180 15` |
| **All three upgrades**: a Water Cooler on top (with water), a Super Charger on its west side, a Heat Exhaust on its east side | `/tp @s -15.5 -60 0.5 180 15` |
| **Two Water Coolers taking turns** (west and east): they make their own water and keep up with what they use | `/tp @s -6.5 -60 0.5 180 15` |
| **Overheating**: three Super Chargers and nothing to cool it. It reaches its maximum, shuts down, cools and restarts, over and over; the front glows red-hot | `/tp @s 2.5 -60 0.5 180 15` |
| **Biomass Burner** with a Water Cooler, Super Charger and Heat Exhaust (its fan works as a flue) | `/tp @s 11.5 -60 0.5 180 15` |
| **Making Biomass**: a Smoker smoking wheat seeds, the Biomass dropping through a hopper into a chest under it | `/tp @s 20.5 -60 0.5 180 15` |

## Back row: steam (z = -18)

| Scene | Teleport |
|---|---|
| **Super Charger, two Water Coolers, Boiler, Steam Turbine**: the Boiler on the generator's east side (its back against it), the two-block Turbine standing on it, two Water Coolers (west and on top) whose spare water keeps the Boiler topped up for good, and a Super Charger (north) whose extra heat keeps the generator over the boil point even with the coolers working. The generator settles at the 40% boil point, the Boiler makes 6 mB/t of steam and the rotor settles at 15%, for 15 FE/t | `/tp @s -18.5 -59 -12.5 180 20` |
| **A Super-Charged generator with two Boilers**: a Super Charger on its north side, a Heat Exhaust on top, and a Boiler and Turbine on each side. It settles just under Hot with the two Boilers making about 11 mB/t between them | `/tp @s -3.5 -59 -12.5 180 20` |
| **Biomass Burner, Boiler, Steam Turbine**: the Boiler on the burner's west side. The burner runs gentler, so its Boiler makes about 2 mB/t and the rotor turns slowly | `/tp @s 11.5 -59 -12.5 180 20` |

Right-click a Boiler to see its water, steam, the heat it's taking and the water the Turbine sends back. Right-click
either half of a Turbine to see its speed dial. The Boilers start full (16,000 mB) and, with the Turbines' condensers
returning water, last about an hour of running before they need topping up with a water bucket. The first stack's
Boiler never does: its Water Coolers keep it full. Each Boiler's feed pump runs on 5 FE/t from its generator.

## Rebuilding it

```bash
./gradlew runClient -PtestWorld
```

Delete `run/config/overhaulgenerators-server.toml` first if you've changed it: the world's config is a copy of it
with the three `pauseWhenFull` options off, and the builder logs an error if it isn't the defaults.

That writes a fresh `run/saves/OG Test World` (it picks a new folder name if one exists), with the world's
`serverconfig` override, and `run/screenshots/og_test_world.png`. Everything is built at fixed coordinates, so the
teleports above stay right. Zip the folder without its `session.lock` to replace `OG-Test-World.zip`.
