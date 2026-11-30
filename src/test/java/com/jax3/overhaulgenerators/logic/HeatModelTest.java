package com.jax3.overhaulgenerators.logic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.jax3.overhaulgenerators.config.Settings;
import org.junit.jupiter.api.Test;

/** The heat and energy maths with the default config. */
class HeatModelTest {
    private static final Settings S = Settings.defaults();

    private static int heatAt(int percent) {
        return S.maxHeatMilli() / 100 * percent;
    }

    @Test
    void defaultsAreThePromisedValues() {
        assertEquals(80, S.baseEnergyPerTick());
        assertEquals(100_000, S.energyCapacity());
        assertEquals(1_000, S.maxOutputPerTick());
        assertEquals(1_000, S.maxTemperature());
    }

    @Test
    void steppedEfficiencyFollowsTheStates() {
        assertEquals(1000, HeatModel.efficiency(0, false, S));
        assertEquals(1000, HeatModel.efficiency(heatAt(24), false, S));
        assertEquals(850, HeatModel.efficiency(heatAt(25), false, S));
        assertEquals(650, HeatModel.efficiency(heatAt(50), false, S));
        assertEquals(400, HeatModel.efficiency(heatAt(75), false, S));
        assertEquals(200, HeatModel.efficiency(heatAt(90), false, S));
        assertEquals(0, HeatModel.efficiency(heatAt(100), false, S));
        assertEquals(0, HeatModel.efficiency(0, true, S), "shut down makes nothing");
    }

    @Test
    void statesFollowTheThresholds() {
        assertEquals(HeatState.OPTIMAL, HeatModel.state(heatAt(10), false, S));
        assertEquals(HeatState.WARM, HeatModel.state(heatAt(30), false, S));
        assertEquals(HeatState.HOT, HeatModel.state(heatAt(60), false, S));
        assertEquals(HeatState.OVERHEATING, HeatModel.state(heatAt(80), false, S));
        assertEquals(HeatState.CRITICAL, HeatModel.state(heatAt(95), false, S));
        assertEquals(HeatState.SHUTDOWN, HeatModel.state(heatAt(100), false, S));
        assertEquals(HeatState.SHUTDOWN, HeatModel.state(0, true, S));
    }

    @Test
    void smoothEfficiencySlidesBetweenStates() {
        Settings smooth = S.with(b -> {
            b.smoothEfficiency = true;
            return b;
        });
        // Halfway from Optimal (100%) to Warm (85%).
        assertEquals(925, HeatModel.efficiency(S.maxHeatMilli() / 1000 * 125, false, smooth));
        assertEquals(850, HeatModel.efficiency(heatAt(25), false, smooth));
    }

    @Test
    void shutdownLatchesUntilTheRestartTemperature() {
        int shutdown = HeatModel.shutdownHeat(S), restart = HeatModel.restartHeat(S);
        assertTrue(HeatModel.shutdown(false, shutdown, S));
        assertFalse(HeatModel.shutdown(false, shutdown - 1, S));
        assertTrue(HeatModel.shutdown(true, restart + 1, S), "stays down above the restart heat");
        assertFalse(HeatModel.shutdown(true, restart, S), "restarts at the restart heat");
    }

    @Test
    void fractionalEnergyIsCarriedExactly() {
        Settings odd = S.with(b -> {
            b.baseEnergyPerTick = 7;
            return b;
        });
        long perTick = HeatModel.energyMilli(odd, 850, 1000, 1000);
        assertEquals(5950, perTick);
        long carried = 0, whole = 0;
        for (int i = 0; i < 1000; i++) {
            long[] split = HeatModel.carry(carried, perTick);
            whole += split[0];
            carried = split[1];
        }
        assertEquals(5950, whole, "1000 ticks of 5.95 FE are exactly 5950 FE");
        assertEquals(0, carried);
    }

    @Test
    void energyMultipliesInOrder() {
        // 80 FE/t × 65% × 1.75 × 1.25 = 113.75 FE/t
        assertEquals(113_750, HeatModel.energyMilli(S, 650, 1750, 1250));
    }

    @Test
    void fuelNumbers() {
        assertEquals(1600, HeatModel.burnTicks(1600, S));
        assertEquals(0, HeatModel.burnTicks(0, S));
        assertEquals(128_000, HeatModel.totalEnergy(1600, 1000, S), "coal: 1600 ticks × 80 FE/t");
        assertEquals(1, HeatModel.fuelRate(0, 0), "never stops burning entirely");
        assertEquals(1350, HeatModel.fuelRate(1500, 900));
    }

    @Test
    void dissipationIsProportional() {
        assertEquals(S.dissipationAtMaxMilli(), HeatModel.dissipation(S.maxHeatMilli(), S));
        assertEquals(S.dissipationAtMaxMilli() / 2, HeatModel.dissipation(S.maxHeatMilli() / 2, S));
        assertEquals(0, HeatModel.dissipation(0, S));
    }
}
