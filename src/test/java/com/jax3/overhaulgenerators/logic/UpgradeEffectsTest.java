package com.jax3.overhaulgenerators.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.jax3.overhaulgenerators.config.Settings;
import com.jax3.overhaulgenerators.config.StackingMode;
import org.junit.jupiter.api.Test;

/** How upgrades of a kind combine. */
class UpgradeEffectsTest {
    private static final Settings S = Settings.defaults();

    @Test
    void oneChargerGivesTheConfiguredBonuses() {
        assertEquals(1750, UpgradeEffects.chargerEnergy(1, S));
        assertEquals(1500, UpgradeEffects.chargerFuel(1, S));
        assertEquals(1600, UpgradeEffects.chargerHeat(1, S));
        assertEquals(1000, UpgradeEffects.chargerEnergy(0, S));
    }

    @Test
    void additiveStackingWithDiminishingReturns() {
        // 1 + 0.75 + 0.75 × 0.8 = 2.35
        assertEquals(2350, UpgradeEffects.chargerFactor(2, 750, StackingMode.ADDITIVE, 0.8));
        // + 0.75 × 0.64 = 0.48 → 2.83
        assertEquals(2830, UpgradeEffects.chargerFactor(3, 750, StackingMode.ADDITIVE, 0.8));
    }

    @Test
    void multiplicativeStackingWithDiminishingReturns() {
        // 1.75 × 1.6 = 2.8
        assertEquals(2800, UpgradeEffects.chargerFactor(2, 750, StackingMode.MULTIPLICATIVE, 0.8));
        // × 1.48 = 4.144
        assertEquals(4144, UpgradeEffects.chargerFactor(3, 750, StackingMode.MULTIPLICATIVE, 0.8));
    }

    @Test
    void noDiminishingMeansEqualShares() {
        assertEquals(3250, UpgradeEffects.chargerFactor(3, 750, StackingMode.ADDITIVE, 1.0));
    }

    @Test
    void coolerFuelSavingMultiplies() {
        assertEquals(1000, UpgradeEffects.coolerFuel(0, S));
        assertEquals(900, UpgradeEffects.coolerFuel(1, S));
        // 0.9 × (1 − 0.1 × 0.85) = 0.9 × 0.915 = 0.8235 → 823 (rounded down once)
        assertEquals(823, UpgradeEffects.coolerFuel(2, S));
    }

    @Test
    void exhaustCoolingSumsWithDiminishingReturns() {
        assertEquals(200, UpgradeEffects.exhaustPassive(1, S));
        assertEquals(350, UpgradeEffects.exhaustPassive(2, S), "0.2 + 0.2 × 0.75");
        assertEquals(400, UpgradeEffects.exhaustActive(1, S));
    }

    @Test
    void fanRunsFromItsThreshold() {
        int max = S.maxHeatMilli();
        assertEquals(false, UpgradeEffects.exhaustFanRuns(max / 100 * 49, S));
        assertEquals(true, UpgradeEffects.exhaustFanRuns(max / 2, S));
    }
}
