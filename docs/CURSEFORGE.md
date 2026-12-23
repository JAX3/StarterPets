<!-- CurseForge description: paste this whole file into the project description with the editor set to Markdown. Images load from the GitHub repository, so they show the latest pushed screenshots. Upload docs/logo.png as the project logo. -->

# Starter Pets

![Starter Pets: the ten starters lined up on a hill](https://raw.githubusercontent.com/JAX3/StarterPets/main/docs/banner.png)

A NeoForge mod for **Minecraft 26.1, 26.2 and 26.3**. **Pick a starter companion when you first join, and raise it into a partner** that follows you, fights beside you and helps in its own way.

Companions are the vanilla mobs you already know, so they look and sound like themselves. It works in single player and on servers.

## Choose your starter

The starter screen opens the first time you join. Each of the 10 starters turns in a preview, with its star ratings, its abilities and how it can evolve. Pick its colour (wolves come in 9 coats, cats in 11, and every starter has at least 2), give it a name and choose. You only get one, and it's yours for good.

![The starter screen with the Wolf selected](https://raw.githubusercontent.com/JAX3/StarterPets/main/docs/screenshots/starter_screen.png)

| Starter | Always on | Ability (press V) |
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

## Raise it

- **Levels:** it earns experience from fights, new biomes, travelling with you, feeding and using its ability. Each level makes it tougher, and its abilities reach further and last longer.
- **Friendship:** pet it, feed it (its favourite food counts most), sleep through the night nearby and explore together. Better friends get their ability back sooner.
- **Personality:** each companion is Playful, Curious, Loyal, Protective, Sleepy, Energetic, Shy or Mischievous, which changes what builds friendship fastest.
- **Orders:** Follow, Sit, Stay, Wander or Guard, plus a Passive mode that stops it starting fights. Sneak and use an empty hand on it to switch between Sit and Follow.
- **Always with you:** it teleports to you when it's left behind, follows you through portals and logs out with you.

## Companion screen (K)

See every companion's level, friendship, health, personality, favourite food and ability cooldown. Give orders, use its ability, rename it, put it away and summon it back.

![The companion screen for a wolf called Rex](https://raw.githubusercontent.com/JAX3/StarterPets/main/docs/screenshots/companion_screen.png)

## Knocked out, not killed

At zero health your companion is knocked out for a minute, then gets back up. Feed it to revive it sooner, and if it falls into the void it comes back to you. Nobody else can hurt, feed, tame or breed your companion. Permanent death can be turned on in the config if you want the risk.

![The companion screen showing Rex knocked out](https://raw.githubusercontent.com/JAX3/StarterPets/main/docs/screenshots/knocked_out.png)

## Make it your own

- **Config:** starter on join, maximum level, experience, friendship and cooldown speeds, knocked-out time, permanent death and teleport distance. You can edit it in game from the mod list.
- **Data packs:** every companion is one JSON file, with its mob, ratings, foods, level bonuses, abilities and evolutions. Add a file to add a companion, or override one to change it.
- **Commands:** `/starterpets starter` opens the starter screen, and operators can use `reset`, `xp` and `friendship`.

## Coming next

This is the first release, covering choosing, raising and looking after your companion. Evolution, accessories, housing, recruiting more mobs, a skill tree and a companion journal are planned.

---

Requires NeoForge for Minecraft 26.1, 26.2 or 26.3 (download the jar for your Minecraft version) and Java 25. MIT licensed. Source code: [GitHub](https://github.com/JAX3/StarterPets).
