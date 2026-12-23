package com.jax3.starterpets.gametest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.jax3.starterpets.StarterPets;
import com.jax3.starterpets.companion.Abilities;
import com.jax3.starterpets.companion.CompanionBehaviour;
import com.jax3.starterpets.companion.CompanionData;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.companion.Mode;
import com.jax3.starterpets.companion.PlayerCompanions;
import com.jax3.starterpets.companion.Progression;
import com.jax3.starterpets.compat.McTest;
import com.jax3.starterpets.network.ClaimStarterPayload;
import com.jax3.starterpets.network.CompanionActionPayload;
import com.jax3.starterpets.network.CompanionListPayload;
import com.jax3.starterpets.network.ModNetwork;
import com.jax3.starterpets.network.OpenStarterPayload;
import com.jax3.starterpets.network.RequestCompanionsPayload;
import com.jax3.starterpets.network.SyncSpeciesPayload;
import com.jax3.starterpets.species.Ability;
import com.jax3.starterpets.species.CompanionSpecies;
import com.jax3.starterpets.species.SpeciesColours;
import com.jax3.starterpets.species.SpeciesRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.wolf.WolfVariants;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/** GameTests for companions: claiming, orders, knock-outs, storing, levels, abilities and the packets. */
public final class CompanionGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS = DeferredRegister.create(Registries.TEST_FUNCTION, StarterPets.MOD_ID);
    private static final Identifier STRUCTURE = StarterPets.id("test_platform");
    private static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("starters_load", CompanionGameTests::startersLoad);
        TESTS.put("lang_covers_species", CompanionGameTests::langCoversSpecies);
        TESTS.put("every_packet_is_registered", CompanionGameTests::everyPacketIsRegistered);
        TESTS.put("claim_starter", CompanionGameTests::claimStarter);
        TESTS.put("claim_only_once", CompanionGameTests::claimOnlyOnce);
        TESTS.put("knocked_out_not_killed", CompanionGameTests::knockedOutNotKilled);
        TESTS.put("kill_command_removes", CompanionGameTests::killCommandRemoves);
        TESTS.put("owner_cannot_hurt", CompanionGameTests::ownerCannotHurt);
        TESTS.put("levels_raise_health", CompanionGameTests::levelsRaiseHealth);
        TESTS.put("sit_and_follow", CompanionGameTests::sitAndFollow);
        TESTS.put("follow_teleports", CompanionGameTests::followTeleports);
        TESTS.put("store_and_summon", CompanionGameTests::storeAndSummon);
        TESTS.put("boost_ability", CompanionGameTests::boostAbility);
        TESTS.put("aura_passive", CompanionGameTests::auraPassive);
        TESTS.put("collect_passive", CompanionGameTests::collectPassive);
        TESTS.put("allay_collects_fast", CompanionGameTests::allayCollectsFast);
        TESTS.put("allay_seeks_items", CompanionGameTests::allaySeeksItems);
        TESTS.put("grow_ability", CompanionGameTests::growAbility);
        TESTS.put("detect_ability", CompanionGameTests::detectAbility);
        TESTS.put("feeding_builds_friendship", CompanionGameTests::feedingBuildsFriendship);
        TESTS.put("strangers_cannot_interact", CompanionGameTests::strangersCannotInteract);
        TESTS.put("guard_fights_hostiles", CompanionGameTests::guardFightsHostiles);
        TESTS.put("companion_list", CompanionGameTests::companionList);
        TESTS.put("starter_colours", CompanionGameTests::starterColours);
        TESTS.put("starter_colour_kept", CompanionGameTests::starterColourKept);
        TESTS.forEach((name, fn) -> FUNCTIONS.register(name, () -> fn));
    }

    /** Tests run in a batch of their own (see {@link #registerTests}). */
    private static final java.util.Set<String> ALONE = java.util.Set.of("allay_seeks_items", "allay_collects_fast");

    private CompanionGameTests() {}

    public static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(StarterPets.id("companions"), new TestEnvironmentDefinition.AllOf());
        // An Allay's Helping Hands reaches 12 blocks and seeks 24, which takes the items of the tests beside it: the
        // tests with one out run in their own batch with 32 blocks of space round them, open to the sky so it can
        // fly up.
        Holder<TestEnvironmentDefinition<?>> alone = event.registerEnvironment(StarterPets.id("companions_alone"), new TestEnvironmentDefinition.AllOf());
        TESTS.forEach((name, fn) -> event.registerTest(StarterPets.id(name),
                new FunctionGameTestInstance(net.minecraft.resources.ResourceKey.create(Registries.TEST_FUNCTION, StarterPets.id(name)),
                        ALONE.contains(name) ? McTest.testData(alone, STRUCTURE, 400, true, 32) : new TestData<>(env, STRUCTURE, 400, 0, true))));
    }

    // ------------------------------------------------------------------ helpers

    /** A mock player with a connection to nowhere, so messages and effects sent to it don't fail. */
    private static ServerPlayer mockPlayer(GameTestHelper h) {
        ServerPlayer player = McTest.mockServerPlayer(h, GameType.SURVIVAL);
        var connection = new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
        new io.netty.channel.embedded.EmbeddedChannel(connection);
        player.connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(h.getLevel().getServer(), connection, player,
                net.minecraft.server.network.CommonListenerCookie.createInitial(player.getGameProfile(), false));
        return player;
    }

    private static ServerPlayer owner(GameTestHelper h, BlockPos at) {
        ServerPlayer player = mockPlayer(h);
        Vec3 pos = Vec3.atBottomCenterOf(h.absolutePos(at));
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        player.setOnGround(true);
        Companions.addUnlistedOwner(player);
        return player;
    }

    private static Mob claim(GameTestHelper h, ServerPlayer owner, String species) {
        Component refused = Companions.claimStarter(owner, StarterPets.id(species), "Test " + species);
        if (refused != null) throw h.assertionException("Claim refused: " + refused.getString());
        Mob mob = Companions.find(h.getLevel().getServer(), Companions.records(owner).entries().get(0).uuid);
        if (mob == null) throw h.assertionException("Claimed companion isn't in the world");
        return mob;
    }

    private static CompanionSpecies species(GameTestHelper h, String name) {
        return SpeciesRegistry.server().get(StarterPets.id(name)).orElseThrow(() -> h.assertionException("No species " + name));
    }

    /** A spider: hostile, and doesn't burn in daylight. */
    private static Mob spider(GameTestHelper h, BlockPos at) {
        EntityType<?> type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("spider"));
        return (Mob) h.spawn(type, at);
    }

    private static void check(GameTestHelper h, boolean ok, String message) {
        if (!ok) throw h.assertionException(message);
    }

    // ------------------------------------------------------------------ tests

    private static void startersLoad(GameTestHelper h) {
        List<Identifier> starters = SpeciesRegistry.server().starters();
        List<String> expected = List.of("wolf", "cat", "fox", "rabbit", "axolotl", "parrot", "bee", "turtle", "frog", "allay");
        check(h, starters.stream().map(Identifier::getPath).toList().equals(expected), "Starters in order: " + starters);
        for (Identifier id : starters) {
            CompanionSpecies s = SpeciesRegistry.server().get(id).orElseThrow();
            check(h, s.active().isPresent(), id + " has no active ability");
            check(h, !s.passives().isEmpty(), id + " has no passive ability");
            check(h, !s.evolutions().isEmpty(), id + " has no evolution paths");
            check(h, s.entity().create(h.getLevel(), EntitySpawnReason.LOAD) instanceof Mob, id + " isn't a mob");
        }
        h.succeed();
    }

    private static void langCoversSpecies(GameTestHelper h) {
        JsonObject lang;
        try (var in = CompanionGameTests.class.getResourceAsStream("/assets/starterpets/lang/en_us.json")) {
            lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (Exception e) {
            throw h.assertionException("Can't read en_us.json: " + e);
        }
        for (CompanionSpecies.Entry entry : SpeciesRegistry.server().entries()) {
            CompanionSpecies s = entry.species();
            check(h, lang.has(CompanionSpecies.nameKey(entry.id())), "No name for " + entry.id());
            check(h, lang.has("starterpets.speciality." + s.speciality()), "No speciality text for " + entry.id());
            for (Ability a : s.passives()) check(h, lang.has(a.name()) && lang.has(a.name() + ".desc"), "No text for " + a.name());
            s.active().ifPresent(a -> check(h, lang.has(a.name()) && lang.has(a.name() + ".desc"), "No text for " + a.name()));
            for (List<String> path : s.evolutions()) {
                for (String stage : path) check(h, lang.has(CompanionSpecies.evolutionKey(stage)), "No name for evolution " + stage);
            }
            for (String colour : s.colourValues()) {
                check(h, lang.has(CompanionSpecies.colourKey(entry.id(), colour)), "No name for colour " + CompanionSpecies.colourKey(entry.id(), colour));
            }
        }
        h.succeed();
    }

    private static void everyPacketIsRegistered(GameTestHelper h) {
        var types = List.of(SyncSpeciesPayload.TYPE, OpenStarterPayload.TYPE, CompanionListPayload.TYPE, ClaimStarterPayload.TYPE,
                RequestCompanionsPayload.TYPE, CompanionActionPayload.TYPE);
        for (var type : types) check(h, ModNetwork.registered().contains(type), "Not registered: " + type.id());
        check(h, ModNetwork.registered().size() == types.size(), "Registered packets not listed in this test: " + ModNetwork.registered());
        h.succeed();
    }

    private static void claimStarter(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob wolf = claim(h, owner, "wolf");
        check(h, wolf.getType() == species(h, "wolf").entity(), "Wrong mob");
        check(h, wolf instanceof TamableAnimal t && t.isOwnedBy(owner), "Wolf isn't tamed by its owner");
        CompanionData data = Companions.data(wolf);
        check(h, owner.getUUID().equals(data.owner) && data.level == 1 && data.name.equals("Test wolf"), "Companion data: " + data.name);
        check(h, wolf.getCustomName() != null && wolf.getCustomName().getString().equals("Test wolf"), "Not named");
        check(h, Companions.records(owner).claimed && Companions.records(owner).entries().size() == 1, "Records not updated");
        check(h, wolf.isPersistenceRequired(), "Companion can despawn");
        h.succeed();
    }

    private static void claimOnlyOnce(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        claim(h, owner, "cat");
        check(h, Companions.claimStarter(owner, StarterPets.id("fox"), "") != null, "Second starter allowed");
        check(h, Companions.records(owner).entries().size() == 1, "Second companion made");
        ServerPlayer other = owner(h, new BlockPos(1, 1, 1));
        check(h, Companions.claimStarter(other, StarterPets.id("nope"), "") != null, "Unknown species allowed");
        check(h, !Companions.records(other).claimed, "Refused claim still used up the starter");
        h.succeed();
    }

    private static void knockedOutNotKilled(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob cat = claim(h, owner, "cat");
        cat.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 1000);
        check(h, cat.isAlive(), "Companion died");
        check(h, Companions.data(cat).isDowned(h.getLevel().getGameTime()), "Not knocked out");
        float health = cat.getHealth();
        cat.hurtServer(h.getLevel(), h.getLevel().damageSources().generic(), 5);
        check(h, cat.getHealth() == health, "Hurt while knocked out");
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COD, 3));
        owner.interactOn(cat, InteractionHand.MAIN_HAND, cat.position());
        check(h, !Companions.data(cat).isDowned(h.getLevel().getGameTime()), "Food didn't revive it");
        check(h, owner.getMainHandItem().getCount() == 2, "Reviving food not eaten");
        check(h, cat.getHealth() > 1, "Revived with no health");
        h.succeed();
    }

    private static void killCommandRemoves(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob fox = claim(h, owner, "fox");
        fox.kill(h.getLevel());
        check(h, !fox.isAlive(), "/kill didn't kill it");
        check(h, Companions.records(owner).entries().isEmpty(), "Killed companion still in its owner's records");
        h.succeed();
    }

    private static void ownerCannotHurt(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob rabbit = claim(h, owner, "rabbit");
        float health = rabbit.getHealth();
        rabbit.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(owner), 2);
        check(h, rabbit.getHealth() == health, "Owner hurt their companion");
        h.succeed();
    }

    private static void levelsRaiseHealth(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob wolf = claim(h, owner, "wolf");
        float before = wolf.getMaxHealth();
        Progression.addXp(wolf, 1000);
        CompanionData data = Companions.data(wolf);
        check(h, data.level > 1, "No level up");
        check(h, wolf.getMaxHealth() > before, "Max health didn't grow: " + wolf.getMaxHealth());
        check(h, Companions.records(owner).get(wolf.getUUID()).data.level == data.level, "Owner's record not updated");
        h.succeed();
    }

    private static void sitAndFollow(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob wolf = claim(h, owner, "wolf");
        Component reply = CompanionActionPayload.perform(owner, new CompanionActionPayload(wolf.getUUID(), CompanionActionPayload.Action.SIT));
        check(h, reply != null, "No reply");
        check(h, Companions.data(wolf).mode == Mode.SIT && ((TamableAnimal) wolf).isOrderedToSit(), "Didn't sit");
        check(h, Companions.data(wolf).post != null, "No post");
        CompanionActionPayload.perform(owner, new CompanionActionPayload(wolf.getUUID(), CompanionActionPayload.Action.FOLLOW));
        check(h, Companions.data(wolf).mode == Mode.FOLLOW && !((TamableAnimal) wolf).isOrderedToSit(), "Didn't follow");
        h.succeed();
    }

    private static void followTeleports(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob turtle = claim(h, owner, "turtle");
        Vec3 far = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))).add(30, 0, 0);
        h.getLevel().setBlockAndUpdate(BlockPos.containing(far).below(), Blocks.STONE.defaultBlockState());
        owner.snapTo(far.x, far.y, far.z, 0, 0);
        h.succeedWhen(() -> check(h, turtle.distanceTo(owner) < 4, "Didn't teleport to its owner: " + turtle.distanceTo(owner)));
    }

    private static void storeAndSummon(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob bee = claim(h, owner, "bee");
        java.util.UUID uuid = bee.getUUID();
        Progression.addXp(bee, 300);
        int level = Companions.data(bee).level;
        check(h, Companions.store(owner, uuid), "Store refused");
        check(h, bee.isRemoved(), "Stored companion still in the world");
        PlayerCompanions.Entry entry = Companions.records(owner).get(uuid);
        check(h, entry.place == PlayerCompanions.Place.STORED && entry.snapshot != null, "Not stored with a snapshot");
        h.runAfterDelay(2, () -> {
            Mob back = Companions.summon(owner, uuid);
            check(h, back != null && back.isAlive() && back.getUUID().equals(uuid), "Summon failed");
            check(h, Companions.data(back).level == level, "Lost its level");
            check(h, Companions.data(back).generation == 1, "Generation not bumped");
            check(h, Companions.records(owner).get(uuid).place == PlayerCompanions.Place.OUT, "Record still says stored");
            h.succeed();
        });
    }

    /**
     * Every starter comes in several colours: seven in real coats, the Bee, Turtle and Allay in tints. Claiming in one
     * gives the mob that coat, or records the tint.
     */
    private static void starterColours(GameTestHelper h) {
        List<String> tinted = List.of("bee", "turtle", "allay");
        for (Identifier id : SpeciesRegistry.server().starters()) {
            CompanionSpecies s = SpeciesRegistry.server().get(id).orElseThrow();
            check(h, s.colourValues().size() > 1, id + " colours: " + s.colourValues());
            check(h, tinted.contains(id.getPath()) == s.colours().orElseThrow().component().isEmpty(), id + " is tinted or not wrongly");
            check(h, SpeciesColours.allValid(s, h.getLevel().registryAccess()), id + " has a colour its mob doesn't: " + s.colourValues());
            if (tinted.contains(id.getPath())) check(h, s.tint(s.colourValues().getFirst()) == 0xFFFFFFFF, id + "'s first tint isn't its own look");
        }
        check(h, species(h, "wolf").colourValues().size() == 9 && species(h, "cat").colourValues().size() == 11, "Wolf or cat coats missing");
        // A black wolf.
        ServerPlayer first = owner(h, new BlockPos(2, 1, 2));
        check(h, Companions.claimStarter(first, StarterPets.id("wolf"), "", "minecraft:black") == null, "Black wolf refused");
        Mob wolf = Companions.find(h.getLevel().getServer(), Companions.records(first).entries().get(0).uuid);
        check(h, wolf != null && wolf.get(DataComponents.WOLF_VARIANT).is(WolfVariants.BLACK), "Wolf isn't black");
        check(h, Companions.data(wolf).colour.equals("minecraft:black"), "Colour not recorded: " + Companions.data(wolf).colour);
        // A snow fox (an enum coat rather than a registry one).
        ServerPlayer second = owner(h, new BlockPos(4, 1, 4));
        check(h, Companions.claimStarter(second, StarterPets.id("fox"), "", "snow") == null, "Snow fox refused");
        Mob fox = Companions.find(h.getLevel().getServer(), Companions.records(second).entries().get(0).uuid);
        check(h, fox != null && fox.get(DataComponents.FOX_VARIANT) == Fox.Variant.SNOW, "Fox isn't a snow fox");
        // A colour the cat doesn't come in: claimed all the same, in the coat it was born with.
        ServerPlayer third = owner(h, new BlockPos(6, 1, 2));
        check(h, Companions.claimStarter(third, StarterPets.id("cat"), "", "minecraft:pale") == null, "Claim refused over a bad colour");
        Mob cat = Companions.find(h.getLevel().getServer(), Companions.records(third).entries().get(0).uuid);
        check(h, cat != null && Companions.data(cat).colour.isEmpty(), "A colour it doesn't come in was recorded");
        // A rose bee: nothing changes on the mob, the tint is kept for the client to draw.
        ServerPlayer fourth = owner(h, new BlockPos(2, 1, 6));
        check(h, Companions.claimStarter(fourth, StarterPets.id("bee"), "", "rose") == null, "Rose bee refused");
        Mob bee = Companions.find(h.getLevel().getServer(), Companions.records(fourth).entries().get(0).uuid);
        check(h, bee != null && Companions.data(bee).colour.equals("rose"), "Tint not recorded");
        check(h, species(h, "bee").tint("rose") == 0xFFFF8FB8 && species(h, "bee").tint("nope") == -1, "Wrong tint");
        // Colours must be a component or tints, one tint each.
        var bad = CompanionSpecies.Colours.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                JsonParser.parseString("{\"values\": [\"a\", \"b\"], \"tints\": [\"#FFFFFF\"]}"));
        check(h, bad.error().isPresent(), "Colours with a tint missing were accepted");
        var tooLight = CompanionSpecies.Colours.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                JsonParser.parseString("{\"values\": [\"a\"], \"tints\": [\"#FFFFFF\"], \"lighten\": 2}"));
        check(h, tooLight.error().isPresent(), "A lighten over 1 was accepted");
        // The Turtle is dark, so its greyscale copy is lightened; the Bee and Allay are bright enough as they are.
        check(h, species(h, "turtle").colours().orElseThrow().lighten() > 0 && species(h, "bee").colours().orElseThrow().lighten() == 0,
                "Turtle not lightened, or Bee lightened");
        h.succeed();
    }

    /** Stored and summoned, a companion keeps its coat, whether it comes back from its saved copy or made afresh. */
    private static void starterColourKept(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        check(h, Companions.claimStarter(owner, StarterPets.id("axolotl"), "", "blue") == null, "Blue axolotl refused");
        var uuid = Companions.records(owner).entries().get(0).uuid;
        check(h, Companions.store(owner, uuid), "Store refused");
        h.runAfterDelay(2, () -> {
            Mob back = Companions.summon(owner, uuid);
            check(h, back != null && back.get(DataComponents.AXOLOTL_VARIANT) == Axolotl.Variant.BLUE, "Lost its colour coming back from its saved copy");
            // With no saved copy it's made afresh, and given its colour again.
            check(h, Companions.store(owner, uuid), "Second store refused");
            Companions.records(owner).get(uuid).snapshot = null;
            h.runAfterDelay(2, () -> {
                Mob fresh = Companions.summon(owner, uuid);
                check(h, fresh != null && fresh.get(DataComponents.AXOLOTL_VARIANT) == Axolotl.Variant.BLUE, "Lost its colour made afresh");
                h.succeed();
            });
        });
    }

    private static void boostAbility(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob rabbit = claim(h, owner, "rabbit");
        check(h, Abilities.use(rabbit, owner) == null, "Ability refused");
        check(h, owner.hasEffect(MobEffects.SPEED) && owner.getEffect(MobEffects.SPEED).getAmplifier() == 1, "No Speed II");
        check(h, owner.hasEffect(MobEffects.JUMP_BOOST), "No Jump Boost");
        check(h, Abilities.use(rabbit, owner) != null, "No cooldown");
        check(h, Companions.data(rabbit).xp > 0, "No experience for using it");
        h.succeed();
    }

    private static void auraPassive(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        claim(h, owner, "cat");
        h.succeedWhen(() -> check(h, owner.hasEffect(MobEffects.SPEED), "No Speed from the cat"));
    }

    private static void collectPassive(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob fox = claim(h, owner, "fox");
        CompanionBehaviour.command(fox, Mode.STAY);
        ItemEntity item = new ItemEntity(h.getLevel(), fox.getX() + 1, fox.getY(), fox.getZ(), new ItemStack(Items.DIAMOND, 2));
        item.setPickUpDelay(0);
        h.getLevel().addFreshEntity(item);
        h.succeedWhen(() -> check(h, owner.getInventory().countItem(Items.DIAMOND) == 2, "Fox didn't bring the diamonds"));
    }

    /** The Allay's Helping Hands reaches further than the Fox's and takes a pile of drops at once, within a second. */
    private static void allayCollectsFast(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(1, 1, 1));
        Mob allay = claim(h, owner, "allay");
        CompanionBehaviour.command(allay, Mode.STAY);
        Ability hands = species(h, "allay").passives().getFirst();
        check(h, hands.interval() == 5 && hands.stacks() == 16 && hands.range() == 12, "Helping Hands settings: " + hands);
        Ability fingers = species(h, "fox").passives().getFirst();
        check(h, fingers.interval() == 20 && fingers.stacks() == 4, "The Fox's Light Fingers changed: " + fingers);
        // Twelve different stacks on the far corner of the platform: three times the Fox's four a pickup, all in a
        // second (the Fox would take three).
        List<net.minecraft.world.item.Item> kinds = List.of(Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT,
                Items.COAL, Items.REDSTONE, Items.LAPIS_LAZULI, Items.QUARTZ, Items.COPPER_INGOT, Items.AMETHYST_SHARD,
                Items.FLINT, Items.BONE);
        for (int i = 0; i < kinds.size(); i++) {
            Vec3 corner = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 1, 5)));
            ItemEntity item = new ItemEntity(h.getLevel(), corner.x + (i % 3) * 0.2, corner.y, corner.z + (i / 3) * 0.2,
                    new ItemStack(kinds.get(i)));
            item.setPickUpDelay(0);
            item.setDeltaMovement(Vec3.ZERO);
            h.getLevel().addFreshEntity(item);
        }
        allay.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(1, 1, 1))));
        long start = h.getLevel().getGameTime();
        h.succeedWhen(() -> {
            boolean all = kinds.stream().allMatch(k -> owner.getInventory().countItem(k) == 1);
            check(h, all, "Allay hasn't brought all twelve yet");
            check(h, h.getLevel().getGameTime() - start <= 20, "Took longer than a second");
        });
    }

    /**
     * Following, the Allay goes after a loose item out of its reach (one floating 16 blocks up); told to stay, it
     * leaves it. The Fox doesn't seek.
     */
    private static void allaySeeksItems(GameTestHelper h) {
        check(h, species(h, "allay").passives().getFirst().seek() == 24, "Helping Hands doesn't seek 24 blocks");
        check(h, species(h, "fox").passives().getFirst().seek() == 0, "The Fox seeks");
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob allay = claim(h, owner, "allay");
        allay.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 2))));
        CompanionBehaviour.command(allay, Mode.STAY);
        Vec3 up = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 17, 3)));
        // An item no other test uses, so what it fetches is this one.
        ItemEntity item = new ItemEntity(h.getLevel(), up.x, up.y, up.z, new ItemStack(Items.NAUTILUS_SHELL));
        item.setPickUpDelay(0);
        item.setNoGravity(true);
        item.setDeltaMovement(Vec3.ZERO);
        h.getLevel().addFreshEntity(item);
        h.runAfterDelay(60, () -> {
            check(h, owner.getInventory().countItem(Items.NAUTILUS_SHELL) == 0 && allay.getY() < up.y - 12, "Went for it while staying");
            CompanionBehaviour.command(allay, Mode.FOLLOW);
            h.succeedWhen(() -> {
                check(h, owner.getInventory().countItem(Items.NAUTILUS_SHELL) == 1, "Allay didn't fetch the nautilus shell");
                // It flew above the test area, where the clean-up between tests doesn't reach: left out, it would go
                // after the next batch's items. Stored, it's gone for good (removed, it would be summoned back).
                Companions.store(owner, allay.getUUID());
            });
        });
    }

    private static void growAbility(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob bee = claim(h, owner, "bee");
        CompanionBehaviour.command(bee, Mode.STAY);
        BlockPos farmland = h.absolutePos(new BlockPos(1, 0, 1));
        h.getLevel().setBlockAndUpdate(farmland, Blocks.FARMLAND.defaultBlockState());
        h.getLevel().setBlockAndUpdate(farmland.above(), Blocks.WHEAT.defaultBlockState());
        bee.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(2, 1, 2))));
        check(h, Abilities.use(bee, owner) == null, "Ability refused");
        var state = h.getLevel().getBlockState(farmland.above());
        check(h, state.getBlock() instanceof CropBlock crop && crop.getAge(state) > 0, "Wheat didn't grow");
        h.succeed();
    }

    private static void detectAbility(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob cat = claim(h, owner, "cat");
        CompanionBehaviour.command(cat, Mode.STAY);
        Mob spider = spider(h, new BlockPos(5, 1, 5));
        spider.setNoAi(true);
        check(h, Abilities.use(cat, owner) == null, "Ability refused");
        check(h, spider.hasEffect(MobEffects.GLOWING), "Spider doesn't glow");
        h.succeed();
    }

    private static void feedingBuildsFriendship(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob wolf = claim(h, owner, "wolf");
        int before = Companions.data(wolf).friendship;
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 2));
        owner.interactOn(wolf, InteractionHand.MAIN_HAND, wolf.position());
        check(h, Companions.data(wolf).friendship > before, "No friendship from feeding");
        check(h, owner.getMainHandItem().getCount() == 1, "Food not eaten");
        int fed = Companions.data(wolf).friendship;
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        owner.interactOn(wolf, InteractionHand.MAIN_HAND, wolf.position());
        check(h, Companions.data(wolf).friendship > fed, "No friendship from petting");
        check(h, Companions.data(wolf).mode == Mode.FOLLOW, "Petting changed its order");
        h.succeed();
    }

    private static void strangersCannotInteract(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob wolf = claim(h, owner, "wolf");
        Player stranger = mockPlayer(h);
        stranger.snapTo(wolf.getX() + 1, wolf.getY(), wolf.getZ());
        stranger.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BEEF, 2));
        owner.setShiftKeyDown(false);
        stranger.interactOn(wolf, InteractionHand.MAIN_HAND, wolf.position());
        check(h, stranger.getMainHandItem().getCount() == 2, "Stranger fed someone's companion");
        check(h, ((TamableAnimal) wolf).isOwnedBy(owner), "Owner changed");
        h.succeed();
    }

    private static void guardFightsHostiles(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(0, 1, 0));
        Mob wolf = claim(h, owner, "wolf");
        wolf.snapTo(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 1, 3))));
        CompanionBehaviour.command(wolf, Mode.GUARD);
        Mob spider = spider(h, new BlockPos(5, 1, 5));
        spider.setNoAi(true);
        float health = spider.getHealth();
        h.succeedWhen(() -> check(h, spider.getHealth() < health || !spider.isAlive(), "Guarding wolf didn't attack"));
    }

    private static void companionList(GameTestHelper h) {
        ServerPlayer owner = owner(h, new BlockPos(3, 1, 3));
        Mob axolotl = claim(h, owner, "axolotl");
        CompanionListPayload list = CompanionListPayload.of(owner, true);
        check(h, list.claimed() && list.companions().size() == 1, "List wrong size");
        CompanionListPayload.View view = list.companions().get(0);
        check(h, view.uuid().equals(axolotl.getUUID()) && view.status() == CompanionListPayload.Status.NEARBY, "View: " + view.status());
        check(h, view.health() > 0 && view.entityId() == axolotl.getId(), "Health or id missing");
        Companions.store(owner, axolotl.getUUID());
        check(h, CompanionListPayload.of(owner, false).companions().get(0).status() == CompanionListPayload.Status.STORED, "Not shown stored");
        h.succeed();
    }
}
