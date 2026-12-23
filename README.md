# Starter Pets

![Starter Pets](docs/banner.png)

A NeoForge mod for **Minecraft 26.1, 26.2 and 26.3**: pick a starter companion when you first join, and raise it into a
partner that follows you, fights beside you, and helps in its own way. Companions are the vanilla mobs you know, so
they look and sound like themselves.

This is the first milestone: the core loop. Evolution, accessories, housing, recruiting more mobs, the skill tree and
the journal come later.

## Choosing a starter

The starter screen opens the first time you join (or press **K**, or use `/starterpets starter`). It shows each of the
10 starters turning in a preview, with what it's good at, its star ratings, its abilities and how it can evolve. Name it
and choose: you only get one, and it's yours for good.

**Colours:** the arrows under the preview pick its coat, from the ones its mob comes in: 9 for the Wolf (Pale, Woods,
Ashen, Black, Chestnut, Rusty, Spotted, Striped, Snowy), 11 for the Cat, 6 for the Rabbit, 5 each for the Axolotl and
Parrot, 3 for the Frog and 2 for the Fox. The Bee, Turtle and Allay, which have one coat in vanilla, come in 6 tints
each (the Bee in Natural, Rose, Sky, Mint, Violet and Ember). It keeps its colour when you store and summon it.

| Starter | Always on | Ability (V) |
|---|---|---|
| Wolf | **Loyal Guard**: attacks what hurts you and what you attack | **Howl**: Strength for you and your pets |
| Cat | **Light Paws**: you move faster near it | **Keen Eyes**: hostile mobs nearby glow |
| Fox | **Light Fingers**: picks up items for you | **Treasure Nose**: points out containers nearby |
| Rabbit | **Spring Step**: you jump higher near it | **Quick Hop**: Speed II and Jump Boost II |
| Axolotl | **Soothing Waters**: you regenerate in water near it | **Bubble Blessing**: Water Breathing for you and your pets |
| Parrot | **Lookout**: warns you of hostile mobs and where they are | **Featherfall**: Slow Falling for you and your pets |
| Bee | **Pollinate**: grows crops near it now and then | **Bloom**: grows the crops around it |
| Turtle | **Shell Guard**: Resistance while you sneak near it | **Hard Shell**: Resistance II for you and your pets |
| Frog | **Leap**: you jump higher near it | **Slime Sense**: slimes nearby glow |
| Allay | **Helping Hands**: flies to loose items within 24 blocks and snaps them up for you | **Sweep**: gathers every loose item nearby |

Abilities reach further and last longer as your companion levels up, and come back sooner the better friends you are.

## Looking after your companion

- **Orders**: Follow, Sit, Stay, Wander (roams near where you left it) and Guard (fights hostile mobs that come near
  where you left it, if it can fight). Sneak and use an empty hand on it to switch between Sit and Follow. Passive mode
  stops it starting fights.
- **Following**: it teleports to you when it's left more than 24 blocks behind, follows you through portals, and goes
  with you when you log out.
- **Levels**: it earns experience from fights (its own kills, and yours nearby), new biomes, travelling with you,
  feeding and using its ability. Each level raises its health and, depending on the species, damage, armour or speed.
- **Friendship** (0 to 100): petting (use an empty hand), feeding (its favourite food counts most), sleeping through the
  night nearby, exploring and protecting you. Nothing is lost while you're offline.
- **Personality**: each companion is Playful, Curious, Loyal, Protective, Sleepy, Energetic, Shy or Mischievous, which
  changes what builds friendship fastest and how it fidgets.
- **Knocked out, not killed**: at zero health it's knocked out for a minute, then gets up. Feed it to revive it sooner.
  Falling into the void brings it back to you. `/kill` still kills it, and the config can turn on permanent death.
- **Storing**: put it away and summon it back from the companion screen.

Nobody else can feed, tame, breed or hurt your companion, and neither can you or your other companions by accident.

## Companion screen (K)

Your companions, each with its level, experience, friendship, health, personality, order, favourite food and ability
cooldown, and buttons for orders, passive mode, its ability, Summon and Store. Type in the name box and press Enter to
rename it.

## Commands and config

- `/starterpets starter`: open the starter screen (if you haven't chosen yet).
- `/starterpets reset [players]`, `/starterpets xp <amount>`, `/starterpets friendship <amount>`: operator tools.

`config/starterpets-synced.toml` (editable in game from the mod list): offer the starter on join, maximum level,
experience, friendship and cooldown multipliers, knocked-out time, permanent death and teleport distance.

## Data packs

Each species is a JSON file in `data/<namespace>/starterpets/species/`: its mob, whether it's a starter, ratings, foods,
per-level bonuses, abilities (`aura`, `boost`, `collect`, `detect`, `grow`, `protect`; a passive `collect` can set
how often it picks up with `interval`, in ticks, how many stacks each time with `stacks`, and with `seek` how far
round its owner it goes after items), evolution paths and the colours
it can be picked in (`colours`: either a data component of its mob, such as `minecraft:wolf/variant`, and the values
it can take, or names in `values` with a `"#RRGGBB"` for each in `tints`, which draw the mob from a greyscale copy of
its texture in that colour, `"#FFFFFF"` meaning its own look, plus an optional `lighten` from 0 to 1 that brightens
that copy for a dark mob, as the Turtle's 0.8 does; each is named by `starterpets.colour.<species>.<value>` in the lang
file). Add a file to
add a companion, or override one of the built-in files in
[`src/main/resources/data/starterpets/starterpets/species`](src/main/resources/data/starterpets/starterpets/species) to
change it. NeoForge load conditions work, and `/reload` picks up changes.

## Building and testing

Needs Java 25.

```bash
./gradlew build              # Minecraft 26.3 -> build/libs/starterpets-<version>-mc26.3.jar
./gradlew build -Pmc=26.2    # -> build/mc26.2/libs/
./gradlew build -Pmc=26.1    # -> build/mc26.1/libs/
```

`./gradlew runGameTestServer` runs the GameTests, `./gradlew test` the unit tests, and `./gradlew runClient -PscreenCheck`
makes a flat world, screenshots the mod's screens into `run/screenshots/` and quits (add `-Pmc=...` for another
version). Each version has its own `versions/<mc>.properties` and a `src/mc/<mc>/` folder for the few classes that
differ between versions; everything else in `src/main` is shared.

## Layout

```
src/main/java/com/jax3/starterpets/
  StarterPets.java          the @Mod entry point
  species/                  species and abilities, loaded from data packs
  companion/                companion data, behaviour, abilities, progression, knock-outs, events
  network/                  packets
  client/                   key bindings and screens
  command/, config/, registry/
  gametest/                 GameTests and the screen check (left out of released jars)
src/main/resources/data/starterpets/starterpets/species/   the 10 starters
src/test/java/              unit tests (JUnit 5)
src/mc/<mc>/java            per-version code
```

## License

MIT, see [LICENSE](LICENSE).
