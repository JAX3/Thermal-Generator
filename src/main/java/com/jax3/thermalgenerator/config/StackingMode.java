package com.jax3.thermalgenerator.config;

/** How several Super Chargers combine (see {@link com.jax3.thermalgenerator.logic.UpgradeEffects}). */
public enum StackingMode {
    /** Bonuses add up: 1 + b·(w₀ + w₁ + …). */
    ADDITIVE,
    /** Bonuses multiply: (1 + b·w₀) × (1 + b·w₁) × …. */
    MULTIPLICATIVE
}
