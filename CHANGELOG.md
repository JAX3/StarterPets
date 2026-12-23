# Changelog

## 0.1.0 (unreleased)

First milestone: the core companion loop.

- Starter screen on first join: 10 starters (Wolf, Cat, Fox, Rabbit, Axolotl, Parrot, Bee, Turtle, Frog, Allay) with a
  turning preview, ratings, abilities and evolution paths, naming, and one permanent pick per player.
- Starter colours: pick its coat under the preview. Wolf 9, Cat 11, Rabbit 6, Axolotl 5, Parrot 5, Frog 3, Fox 2,
  and 6 tints each for the Bee, Turtle and Allay, which have one coat in vanilla. The colour is kept through storing
  and summoning, and the companion screen's stand-in shows it. Species set theirs with `colours` in their JSON.
- Companions are vanilla mobs: they follow, sit, stay, wander and guard, teleport to their owner, follow through
  dimensions and log out with their owner.
- Levels and experience (fights, new biomes, travel, feeding, abilities), with health and other bonuses per level.
- Friendship from petting, feeding, favourite foods, sleeping nearby, exploring and protecting; 8 personalities.
- One always-on and one active ability per starter (the V key).
- Knocked out instead of dying, revived by food or time; optional permanent death.
- Companion screen (K): stats, orders, passive mode, ability, summon, store, rename.
- `/starterpets` commands, a synced config, and species defined in data-pack JSON.
- Builds for Minecraft 26.3, 26.2 and 26.1; 24 GameTests and 7 unit tests.
