package com.jax3.starterpets.companion;

import com.mojang.serialization.Codec;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

/**
 * A companion's personality, rolled when it's created. It changes how much each kind of attention builds friendship
 * and how fast some kinds of experience come, and gives it its own idle mannerisms.
 */
public enum Personality implements StringRepresentable {
    PLAYFUL(2.0, 1.0, 1.0, 1.0, 1.0),
    CURIOUS(1.0, 1.0, 1.0, 2.0, 1.0),
    LOYAL(1.0, 1.0, 1.0, 1.0, 2.0),
    PROTECTIVE(1.0, 1.0, 1.0, 1.0, 1.5),
    SLEEPY(1.0, 1.0, 2.0, 1.0, 1.0),
    ENERGETIC(1.0, 1.0, 1.0, 1.5, 1.0),
    SHY(0.75, 1.5, 1.0, 1.0, 1.0),
    MISCHIEVOUS(1.5, 1.0, 1.0, 1.0, 1.0);

    public static final Codec<Personality> CODEC = StringRepresentable.fromEnum(Personality::values);

    /** Multipliers on friendship from petting, feeding, sleeping nearby and exploring, and on combat experience. */
    public final double petting;
    public final double feeding;
    public final double sleeping;
    public final double exploring;
    public final double protecting;

    Personality(double petting, double feeding, double sleeping, double exploring, double protecting) {
        this.petting = petting;
        this.feeding = feeding;
        this.sleeping = sleeping;
        this.exploring = exploring;
        this.protecting = protecting;
    }

    public static Personality random(RandomSource random) {
        return values()[random.nextInt(values().length)];
    }

    public String translationKey() {
        return "starterpets.personality." + getSerializedName();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
