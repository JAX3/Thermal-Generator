package com.jax3.thermalgenerator.block;

import java.util.Locale;

/** The three kinds of generator upgrade. */
public enum UpgradeType {
    WATER_COOLER,
    SUPER_CHARGER,
    HEAT_EXHAUST;

    public String key() {
        return "upgrade.thermalgenerator." + name().toLowerCase(Locale.ROOT);
    }
}
