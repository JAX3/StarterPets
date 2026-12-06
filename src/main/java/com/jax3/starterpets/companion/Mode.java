package com.jax3.starterpets.companion;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** What a companion has been told to do. */
public enum Mode implements StringRepresentable {
    /** Stays close to its owner and teleports to them when left behind. */
    FOLLOW,
    /** Sits where it is. */
    SIT,
    /** Stands where it is, ready to go. */
    STAY,
    /** Roams near the spot it was told to wander. */
    WANDER,
    /** Keeps watch over the spot it was told to guard, fighting off hostile mobs that come near (if it can fight). */
    GUARD;

    public static final Codec<Mode> CODEC = StringRepresentable.fromEnum(Mode::values);

    public String translationKey() {
        return "starterpets.mode." + getSerializedName();
    }

    /** Whether it keeps to a post (where it was told) rather than its owner. */
    public boolean usesPost() {
        return this == SIT || this == STAY || this == WANDER || this == GUARD;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
