# Changelog

## 0.1.0 (unreleased)

First milestone: the core companion loop.

- Starter screen on first join: 10 starters (Wolf, Cat, Fox, Rabbit, Axolotl, Parrot, Bee, Turtle, Frog, Allay) with a
  turning preview, ratings, abilities and evolution paths, naming, and one permanent pick per player.
- Companions are vanilla mobs: they follow, sit, stay, wander and guard, teleport to their owner, follow through
  dimensions and log out with their owner.
- Levels and experience (fights, new biomes, travel, feeding, abilities), with health and other bonuses per level.
- Friendship from petting, feeding, favourite foods, sleeping nearby, exploring and protecting; 8 personalities.
- One always-on and one active ability per starter (the V key). The Allay's Helping Hands is the keenest collector:
  following you (or wandering) it flies to loose items within 24 blocks, and takes everything within 12 blocks of
  it, up to 16 stacks four times a second. The Fox's Light Fingers stays put: 6 blocks, 4 stacks a second. A
  species' passive `collect` sets these with `range`, `interval`, `stacks` and `seek`. Collectors leave items any
  player threw, so a dropped trade or gift isn't snatched.
- Knocked out instead of dying, revived by food or time; optional permanent death.
- Companion screen (K): stats, orders, passive mode, ability, summon, store, rename.
- `/starterpets` commands, a synced config, and species defined in data-pack JSON.
- Builds for Minecraft 26.3, 26.2 and 26.1; 26 GameTests and 7 unit tests.

### Starter colours

Every starter can be picked in more than one colour. The arrows under the preview on the starter screen step through
them, with the colour's name and its place in the list (such as "Ashen 3/9") between them. The preview shows the
colour you're on, and your companion is born in it.

- **Coats.** The seven starters whose mob has more than one vanilla coat come in those coats:
  - Wolf (9): Pale, Woods, Ashen, Black, Chestnut, Rusty, Spotted, Striped, Snowy.
  - Cat (11): Tabby, Tuxedo, Ginger, Siamese, British Shorthair, Calico, Persian, Ragdoll, White, Jellie, Black.
  - Rabbit (6): Brown, White, Black, Black and White, Gold, Salt and Pepper. The Killer Bunny is left out.
  - Axolotl (5): Pink, Brown, Gold, Cyan, Blue.
  - Parrot (5): Red, Blue, Green, Cyan, Grey.
  - Frog (3): Orange, White, Green.
  - Fox (2): Red, Snow.
- **Tints.** The Bee, Turtle and Allay have one coat in vanilla, so they come in 6 tints each instead, the first
  being their own look:
  - Bee: Natural, Rose, Sky, Mint, Violet, Ember.
  - Turtle: Natural, Sea, Sand, Coral, Pearl, Midnight.
  - Allay: Natural, Rose, Violet, Mint, Sun, Ember.

  A tinted companion is drawn from a greyscale copy of its texture, made the first time it's needed, with the tint
  over it, so the tint is its real colour: a Rose bee is pink with dark stripes, not an orange bee. The Turtle's copy
  is lightened first, because its texture is mostly dark and its pale tints would otherwise look grey.
- **It stays that colour.** The colour is saved with the companion. It's kept when you store and summon it, also
  when it has to be made afresh, and the companion screen's stand-in shows it too. A colour is set after the game
  picks a coat for the biome, so the biome can't change it.
- **Checked by the server.** A colour the species doesn't offer is ignored: the claim still goes through, in the
  coat the mob was born with.
- **Data packs.** A species sets its colours with an optional `colours` block in its JSON, in one of two forms:
  - Coats: `component` (a data component of its mob, such as `minecraft:wolf/variant` or `minecraft:fox/variant`)
    and `values`, written as that component writes them (`minecraft:black` for a wolf, `snow` for a fox).
  - Tints: `values` (names) and `tints` (a `"#RRGGBB"` for each; `"#FFFFFF"` is the mob's own look), plus an
    optional `lighten` from 0 to 1 for a dark mob (the Turtle uses 0.8).

  A block with both or neither form, a tint missing, or a `lighten` outside 0 to 1 is refused with an error in the
  log. Colour names come from `starterpets.colour.<species>.<value>` in the lang file, the value without its
  namespace.
- **Under the hood.** The claim packet carries the colour. Tints use the mod's first mixin, on
  `LivingEntityRenderer` and client only; it changes nothing for a mob without a tint.
- **Fixed:** the mod's metadata used the deprecated `logoFile`, which showed a "mods loaded with warnings" screen at
  start-up. It now uses `iconFile`.
