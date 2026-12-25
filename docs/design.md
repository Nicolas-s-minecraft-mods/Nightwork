# Design

## Goals

1. Sleep gives time. The things that need time advance during the night.
2. Sleep does not give safety. A player who sleeps in an open place gets an attack.
3. The mod does not run the full simulation faster. It calculates the result of the night for some blocks and animals.
4. An automatic farm continues to operate correctly.

## Night

- The night starts to pass when enough players sleep (game rule of Minecraft).
- The mod replaces the jump to the morning. It increases the rate of the clock. A full night takes `nightSeconds`
  (40 s) of real time.
- The mod calculates the rate again each 20 ticks. Thus a slow server also gets the morning at the correct time.
- When all the players sleep, the game runs at `sleepTickRate` (30 ticks each second), and the villagers walk faster.
- The night stops when a player wakes and not enough players sleep. The clock then has its usual rate.
- The world keeps the usual rate in its data. After a crash, the mod restores this rate.
- With `nightSeconds = 0`, the night jumps to the morning, as in Minecraft.

## Missing ticks

The clock advances by more ticks than the game runs. The difference is the number of missing ticks. In each server tick,
the mod gives the missing ticks to these objects of the loaded chunks:

| Object | Selection | Effect |
|---|---|---|
| Block entities | Tag `nightwork:catch_up` or the capability | More calls of the ticker of the block entity |
| Crops and plants | Block tag `nightwork:grows` | More random ticks, at the frequency of Minecraft |
| Animals | Entity type tag `nightwork:ages` | The age advances |

- `catchUpFactor` changes the quantity. `catchUpBudgetMs` limits the time in one server tick. The mod keeps the work
  that remains for the subsequent ticks.
- A furnace that cannot cook gets no missing ticks. Thus it does not burn its fuel for nothing.

## Automatic farms

- Hoppers, redstone, observers, pistons and the age of the items on the ground get no missing ticks. They run at the
  speed of the game.
- A plant that changes its shape waits 20 game ticks before it gets more random ticks. Thus an observer sees each step of
  a cane, and the piston and the hoppers have time to operate.
- A furnace waits when its input is empty or when its output is full. Thus the hoppers do not lose items.
- A mob farm operates at the speed of the game. The night gives it no more monsters.

## Danger

- Each 60 game ticks, the mod examines each player who sleeps. If a monster in a range of 40 blocks has a path to the
  bed, the monster goes to the player.
- If no monster has a path, the mod tries to make one at 24 blocks or more. The biome, the light and the spawn rules of
  Minecraft apply, and the events of other mods apply.
- A monster comes only when it has a path. Thus a closed house gives protection.
- `attackersPerPlayer` limits the number of attackers. The peaceful difficulty and the game rules for the monsters stop
  the attacks.
- Damage wakes the player, and the night stops.

## Moon on the screen

A half circle shows the path of the moon while the player is in bed. The left end is the start of the night, and the
right end is the morning. The small moon has the phase of the moon in the sky. The text gives the real time to the
morning, from the measured speed of the clock.

## Connection with other mods

- **Tags**: a data pack adds blocks, block entities or animals to the tags above. The tag
  `nightwork:faster_movement` selects the entities that walk faster.
- **Capability** `nightwork:sleep_catch_up` (`SleepCatchUp`): a block entity calculates its own state after the missing
  ticks. The capability has priority over the tag.
- **Events** `SleepTimeEvent.Start`, `Advance` and `End`: for a system with no block, for example a simulation of a
  world.

## Tests with other mods

- The GameTests pass with Lithium, C2ME and Dynamic Trees.
- A night in a closed house in the modpack of Folkhold takes 38.8 s. A furnace smelts 55 items, and this is the quantity
  of a full night.
- Serene Seasons decides the growth of each crop. A crop that is out of season grows slowly, also in a fast night.

## Not checked

- The effect of the tag `nightwork:grows` on the trees of Dynamic Trees.
- The growth in the winter of Serene Seasons.
- The time of the server tick on a large base.
- A server with many players.
