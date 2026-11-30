package com.jax3.overhaulgenerators.block;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What the generator block looks like: off (not burning), on (burning) or overheated (Overheating or hotter). */
public enum GeneratorStatus implements StringRepresentable {
    OFF(0),
    ON(13),
    OVERHEATED(15);

    private final int lightLevel;

    GeneratorStatus(int lightLevel) {
        this.lightLevel = lightLevel;
    }

    public int lightLevel() {
        return lightLevel;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
