package com.jax3.starterpets;

import com.jax3.starterpets.companion.CompanionData;
import com.jax3.starterpets.companion.Companions;
import com.jax3.starterpets.companion.Mode;
import com.jax3.starterpets.companion.Personality;
import com.jax3.starterpets.companion.Progression;
import com.mojang.serialization.JsonOps;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProgressionTest {
    private static CompanionData fresh() {
        return CompanionData.create(UUID.randomUUID(), StarterPets.id("wolf"), "Rex", Personality.LOYAL, null, 20);
    }

    @Test
    void levelCurve() {
        assertEquals(75, Companions.xpForNextLevel(1));
        assertEquals(100, Companions.xpForNextLevel(2));
    }

    @Test
    void experienceLevelsUpAndCarriesOver() {
        CompanionData data = fresh();
        assertEquals(0, Progression.addXp(data, 74, 50));
        assertEquals(1, data.level);
        assertEquals(1, Progression.addXp(data, 1, 50));
        assertEquals(2, data.level);
        assertEquals(0, data.xp);
        assertEquals(2, Progression.addXp(data, 100 + 125 + 10, 50));
        assertEquals(4, data.level);
        assertEquals(10, data.xp);
    }

    @Test
    void levelStopsAtTheMaximum() {
        CompanionData data = fresh();
        Progression.addXp(data, 1_000_000, 5);
        assertEquals(5, data.level);
        assertEquals(0, data.xp);
        assertEquals(0, Progression.addXp(data, 500, 5));
    }

    @Test
    void namesAreCleaned() {
        assertEquals("Rex", Companions.cleanName("  Rex  ", StarterPets.id("wolf")));
        assertEquals("Rex", Companions.cleanName("R§ex", StarterPets.id("wolf")));
        assertEquals(Companions.MAX_NAME, Companions.cleanName("x".repeat(60), StarterPets.id("wolf")).length());
        assertEquals("", Companions.cleanName(null, StarterPets.id("wolf")));
    }

    @Test
    void dataSurvivesSaving() {
        CompanionData data = fresh();
        data.level = 7;
        data.mode = Mode.GUARD;
        data.biomes.add(StarterPets.id("plains"));
        CompanionData back = CompanionData.CODEC.parse(JsonOps.INSTANCE, CompanionData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow()).getOrThrow();
        assertEquals(7, back.level);
        assertEquals(Mode.GUARD, back.mode);
        assertEquals("Rex", back.name);
        assertEquals(data.owner, back.owner);
        assertTrue(back.biomes.contains(StarterPets.id("plains")));
    }

    @Test
    void ordinaryMobsAreNotCompanions() {
        assertTrue(!CompanionData.none().isCompanion());
        assertTrue(fresh().isCompanion());
    }
}
