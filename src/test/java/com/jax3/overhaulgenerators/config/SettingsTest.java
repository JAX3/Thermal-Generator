package com.jax3.overhaulgenerators.config;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Reading and validating the config. */
class SettingsTest {
    @Test
    void defaultsAreInFixedPoint() {
        Settings s = Settings.defaults();
        assertArrayEquals(new int[]{0, 250, 500, 750, 900, 1000}, s.thresholdsPermille());
        assertArrayEquals(new int[]{1000, 850, 650, 400, 200, 0}, s.efficienciesPermille());
        assertEquals(1_000_000, s.maxHeatMilli());
        assertEquals(1200, s.heatPerTickMilli());
        assertEquals(400, s.restartPermille());
        assertEquals(StackingMode.ADDITIVE, s.chargerStacking());
        assertFalse(s.overheatDamage(), "damage is off by default");
        assertFalse(s.overheatExplosion(), "explosions are off by default");
    }

    @Test
    void thresholdValidation() {
        assertTrue(Settings.validThresholds(new int[]{0, 250, 500, 750, 900, 1000}));
        assertFalse(Settings.validThresholds(new int[]{0, 250, 500, 750, 900}), "too few");
        assertFalse(Settings.validThresholds(new int[]{100, 250, 500, 750, 900, 1000}), "must start at 0");
        assertFalse(Settings.validThresholds(new int[]{0, 500, 250, 750, 900, 1000}), "must rise");
        assertFalse(Settings.validThresholds(new int[]{0, 250, 500, 750, 900, 1100}), "over 100%");
    }
}
