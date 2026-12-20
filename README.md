# Realistic Fire Physics

A dropped torch can light the grass at your feet. Wind carries the fire through the undergrowth, heat climbs the trunks, and burning trees fall with their branches still alight.

[Download](https://github.com/shikyo13/Realistic-Fire-Physics/releases/latest) · [Gameplay](https://www.youtube.com/watch?v=JK-a3Bw5uwI) · [Settings and commands](#configuration) · [Issues](https://github.com/shikyo13/Realistic-Fire-Physics/issues) · [Discord](https://discord.gg/P82Rt5xS6e)

![Fire spreads outward through a grove, leaving charred ground behind the flames](docs/images/grove.jpg)

## Installation

1. Set up Minecraft Java Edition **1.21.1** with Java 21 and NeoForge **21.1.206** or a later 21.1 release.
2. Download the mod JAR from [Releases](https://github.com/shikyo13/Realistic-Fire-Physics/releases/latest) and put it in your `mods` folder. For multiplayer, install the same version on the server and every client.
3. Start the game with `doFireTick` enabled. Light a patch of grass with flint and steel or drop a lit torch onto dry grass.

Shaders are optional. The screenshots use Iris and Complementary Reimagined.

## Falling trees

| Heat reaches the canopy | The trunk gives way |
|---|---|
| ![Flames reach the upper leaves of an oak at sunset](docs/images/oak.jpg) | ![The same oak tips toward the ground, trailing smoke](docs/images/falling-oak.jpg) |

A fallen tree can start a second fire where it lands. Use `/rfp extinguish` to put out active fires and embers while keeping the burn marks.

### Dynamic Trees

[Version 0.3.3](https://github.com/shikyo13/Realistic-Fire-Physics/releases/tag/v0.3.3) adds support for Dynamic Trees 1.7.2 on NeoForge 1.21.1. Dynamic Trees is optional.

You can light a thick trunk by using flint and steel or a fire charge on its outer bark. A grass fire can also reach a tree along a connected surface root. Wet bark resists ignition. When you chop a burning tree, Dynamic Trees handles the fall and the wood drops, even with falling timber enabled in Realistic Fire Physics.

When updating from 0.3.2, remove `realistic-fire-physics-0.3.2.jar` before installing `realistic-fire-physics-neoforge-1.21.1-0.3.3.jar` on the server and clients.

## Features

- Fire spreads across ground, wood, and leaves at finer than block resolution. Stone, gaps, water, and removed fuel interrupt its path.
- Burning surfaces glow and char. Ground smolders after the flames subside, then cools. Burn marks survive saving and reopening. Exposed rain slowly restores cooled ground as pixels of the original grass texture spread from neighboring grass and scattered surviving patches.
- Jump onto burning ground to stamp out small patches. Partially burned grass and ferns retain their scorched appearance.
- Flames bend with local gusts, and held or dropped torch flames trail their movement. Torch sound responds to airflow, with gentle crackling at rest and stronger flutter in motion.
- Fire spreads faster downwind. Rising heat helps it climb trunks and reach exposed canopies.
- Solid terrain redirects nearby airflow, enclosed spaces shelter flames, and tree canopies remain porous to wind. Rising heat follows the local airflow as it travels upward.
- Hot air subtly distorts the scenery behind flames while foreground objects remain clear. Distortion works with the standard renderer and supported Iris shader packs.
- Rare hot embers drift away from established fires and can ignite dry ground, wood, or leaves when they land. They cool during flight, and water or exposed rain extinguishes them.
- Fire sounds follow their sources, including thrown torches and falling timber, and fade with distance. Throwing a torch produces a brief rush of flame as it flies away.
- Burning trunks and branches lose support, fall with their attached canopy, and settle into the terrain. Flames trail each branch as it swings down. Fallen wood can ignite nearby fuel until it burns out or water extinguishes it.
- As patches of fire meet, they draw air into a shared updraft. Flames roll together, smoke billows outward, and sparks ride the rising air. The roar grows fuller as more wood and vegetation catch.
- A dropped torch gradually dries and ignites the grass beneath it. Picking it up or wetting the ground interrupts ignition.
- Water and rain extinguish fire and torches. Placed torches can be relit with flint and steel.
- Candles and candle cakes use animated flames at each wick.
- Fire casts warm light onto nearby terrain. Iris and Complementary Reimagined provide optional shader effects.

## Fire spread

Use flint and steel or a fire charge on grass, moss, podzol, mycelium and flammable structures. Ground fire follows connected fuel up one-block slopes and under vines or low leaves. On structures, flames travel along individual block faces and spread between adjacent wood and leaves. Active fire and smoldering ground damage living entities. Cooled char is safe.

Fire follows Minecraft's chunk ticking rules. Combustion pauses outside the ticking area and resumes when that area becomes active again, including after saving and reopening the world. Visible flames keep animating while paused. Chunks kept active by another player or a chunk-loading mechanism continue burning normally.

![A forest fire reflected in the river at night](docs/images/river.jpg)

## Configuration

Settings are stored in `config/realisticfirephysics-server.toml`. A world-specific file in `serverconfig/` can override them.

- `maxBurnCells` limits ground coverage for each connected outbreak. The default is 65,536 cells, equivalent to 1,024 fully covered blocks.
- `maxStructureBurnCells` limits structure face cells ignited by each connected outbreak. The default is 262,144 cells.
- `spreadWorkPerTick` and `structureWorkPerTick` control simulation work budgets.
- `spreadSpeedMultiplier` controls ground and structure propagation speed. The default is `1.3`.
- `windDrivenSpread` enables directional spread, and `risingHeatIgnites` enables upward heat transfer. Both default to `true`. `heatWorkPerTick` bounds heat-transfer terrain queries (default `1024`).
- `terrainAwareWind` enables local terrain sheltering and airflow deflection. It defaults to `true`.
- `embersIgnite` enables hot ember ignition. `emberReleaseChance` sets the chance per burning block's heat pulse, default `0.002`. Hot embers share their source fire's spread allowance, with at most 24 in flight per dimension.
- `fallingLogs` enables support loss and falling wood. `maxFallingTimberBodies` caps simultaneously moving groups per dimension (default `24`), and `maxLogsPerFallingBody` limits each group (default `64` logs). Larger connected structures stay in place.
- `rainExtinguishesTorches` controls whether rain extinguishes exposed torches.
- `lavaIgnitesGround` and `lightningIgnitesGround` control ignition from lava and lightning.
- `rainRecoveryMinutes` sets the regrowth rate during exposed rain. Pixels of the original grass texture spread from living grass and scattered surviving root or seed sites, joining over unchanged scorched soil. The default is `30` minutes for growth to travel about two blocks. Completion depends on the positions of those sources. Recovery pauses in inactive chunks. Roofs shelter the ground. Set it to `0` to preserve ground scars.
- `burnHistoryRetentionSeconds` optionally removes cold scars after this many seconds. The default, `0`, disables age-based cleanup.
- `maxRetainedGroundCells` and `maxRetainedStructureBlocks` optionally set history storage targets. Both default to `0`, which disables capacity cleanup. Active fire and smoldering material are protected even when a target is exceeded.
- `historyCleanupWorkPerTick` controls the amount of optional cleanup work per tick.

Independent ignitions receive separate spread allowances. Connected fronts share one budget, with their previously burned coverage added together. Joining fires does not reset that coverage. Finished burns retain their scars without preventing new fires elsewhere. Ground and structures share outbreak identity but have separate coverage limits. A separate safety ceiling bounds total live outbreak coverage in each dimension.

Age and capacity cleanup are disabled by default. Enabling them removes eligible cold burn marks as chunks are visited, allowing remaining fuel there to burn again. Rain recovery gradually restores the ground surface. Consumed trees and structures stay gone. Replacing burned terrain removes its old scars. Cooled scars are stored with their chunks and are separate from active combustion, lighting and damage. Existing worlds and configuration files migrate automatically.

Local rendering settings are in `config/realisticfirephysics-client.toml`. `heatHaze` enables heat distortion, and `heatHazeStrength` adjusts its intensity from `0` to `2` (default `1`). `retainedFireGeometry` keeps burning ground and block surfaces on the GPU between frames (default `true`). Disable it only if another rendering mod shows missing or frozen fire glow.

`grassGrowthStyle` changes the appearance of recovering grass without changing its recovery rate. `SCATTERED` restores individual texture pixels, `PATCHES` joins them into small clusters, and `TEXTURE` grows connected paths from small starting patches. `TUFTS` builds small groups along details in the grass texture. `RUNNERS` extends narrow, branching growth between them. Each style preserves the block's original texture and biome color over the scorched soil.

`grassGrowthEffect` adds an optional treatment to emerging grass. `FRESH` gives new grass a subtle warm tint that matures into its original color. `RELIEF` adds shallow surface lighting based on the native texture. `EMERGING` lets small marks lengthen and widen into complete pixels. The default is `NONE`. All treatments finish at the original grass appearance.

### Operator commands

- `/rfp status` reports the dimension's fire state.
- `/rfp extinguish` stops current fires and hot embers while preserving burn marks.
- `/rfp clear` stops fire in the dimension and removes burn marks. Consumed vegetation is not restored.

The full `/realisticfirephysics` command and the previous `/surfacefire` spelling are aliases of `/rfp`.

## Build

Run `./gradlew build` with Java 21. The distributable JAR is written to `build/libs/`.

## License

Realistic Fire Physics License 1.0. Modpacks and unmodified official releases may be redistributed without asking. See [LICENSE](LICENSE) for the full terms.
