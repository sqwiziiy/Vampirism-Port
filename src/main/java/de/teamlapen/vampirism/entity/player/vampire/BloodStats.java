package de.teamlapen.vampirism.entity.player.vampire;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.player.vampire.IBloodStats;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModTags;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.GameRules;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;

/**
 * Manages vampire blood levels. Closely mirrors Forge's BloodStats.
 *
 * Ported from Forge BloodStats. Simplifications:
 * - Player custom attributes may be unavailable if another runtime has not attached them;
 *   in that case exhaustion falls back to Forge's default multiplier of 1.0.
 *
 * NBT keys (same as Forge for save compatibility):
 *   "bloodLevel", "bloodTimer", "bloodSaturation", "bloodExhaustion", "maxBlood"
 */
class BloodStats implements IBloodStats {
    private static final Logger LOGGER = LogManager.getLogger(BloodStats.class);

    private final Player player;
    private int maxBlood = 20;
    private int bloodLevel = 20;
    private float bloodSaturationLevel = 5.0F;
    private float bloodExhaustionLevel;
    private int bloodTimer;
    private int prevBloodLevel = 20;
    private boolean changed = false;

    BloodStats(Player player) {
        this.player = player;
    }

    // ─── IBloodStats ─────────────────────────────────────────────────────────────

    @Override
    public int getBloodLevel() {
        return bloodLevel;
    }

    @Override
    public int getMaxBlood() {
        return maxBlood;
    }

    @Override
    public int getPrevBloodLevel() {
        return prevBloodLevel;
    }

    @Override
    public boolean needsBlood() {
        return bloodLevel < maxBlood;
    }

    // ─── Internal setters ────────────────────────────────────────────────────────

    void setBloodLevel(int amt) {
        bloodLevel = Math.max(0, Math.min(amt, maxBlood));
        changed = true;
    }

    void setMaxBlood(int maxBlood) {
        this.maxBlood = Math.max(1, maxBlood);
        if (this.bloodLevel > this.maxBlood) {
            bloodLevel = this.maxBlood;
        }
        changed = true;
    }

    // ─── Blood operations ────────────────────────────────────────────────────────

    /**
     * Add blood.
     *
     * @return remaining blood that could not be added (overflow)
     */
    int addBlood(int amount, float saturationModifier) {
        int add = Math.min(amount, maxBlood - bloodLevel);
        bloodLevel += add;
        bloodSaturationLevel = Math.min(
                bloodSaturationLevel + (float) add * saturationModifier * 2.0F,
                (float) bloodLevel
        );
        changed = true;
        return amount - add;
    }

    /**
     * Remove blood. If allowPartial is true, succeeds even if blood < amount (drains to 0).
     *
     * @return Whether blood was successfully removed
     */
    boolean removeBlood(int amount, boolean allowPartial) {
        if (bloodLevel >= amount) {
            bloodLevel -= amount;
            changed = true;
            return true;
        } else if (allowPartial) {
            bloodLevel = 0;
            changed = true;
        }
        return false;
    }

    /**
     * Add exhaustion (multiplied by blood exhaustion attribute if available).
     */
    void addExhaustion(float amount) {
        AttributeInstance exhaustion = player.getAttribute(ModAttributes.BLOOD_EXHAUSTION);
        double multiplier = exhaustion == null ? 1.0 : exhaustion.getValue();
        this.bloodExhaustionLevel = Math.min(bloodExhaustionLevel + (float) (amount * multiplier), 40F);
    }

    // ─── Tick update ─────────────────────────────────────────────────────────────

    /**
     * Called once per tick while the player is a vampire.
     * Mirrors Forge BloodStats.onUpdate().
     *
     * @return true if blood level changed (triggers sync)
     */
    public boolean onUpdate() {
        // Keep vanilla food stable so the vanilla hunger system does not affect a vampire.
        // food.setFoodLevel(10) mirrors Forge: prevents vanilla hunger from firing while still
        // allowing vanilla exhaustion to accumulate.
        FoodData food = player.getFoodData();
        food.setFoodLevel(10);
        Difficulty difficulty = player.level().getDifficulty();

        // Intercept ALL vanilla food exhaustion and pipe it into blood exhaustion.
        // FoodData.getExhaustionLevel() / setExhaustion(float) are public Mojmap methods.
        // This matches Forge BloodStats.onUpdate() which read+cleared food.exhaustionLevel
        // via Forge AT (f_38698_ / foodExhaustionLevel). Identical behavior, no mixin needed.
        float vanillaExhaustion = food.getExhaustionLevel();
        food.setExhaustion(0F);
        addExhaustion(vanillaExhaustion);

        this.prevBloodLevel = bloodLevel;

        // Drain blood when exhaustion fills up. Forge uses the vampire biome tag for the 6f gate.
        float exhaustionGate = player.level().getBiome(player.blockPosition()).is(ModTags.Biomes.IS_VAMPIRE_BIOME) ? 6F : 4F;
        if (this.bloodExhaustionLevel > exhaustionGate) {
            this.bloodExhaustionLevel -= exhaustionGate;
            if (bloodSaturationLevel > 0) {
                bloodSaturationLevel = Math.max(bloodSaturationLevel - 1F, 0F);
            } else if (difficulty != Difficulty.PEACEFUL || de.teamlapen.vampirism.config.VampirismConfig.BALANCE.vpBloodUsagePeaceful.get()) {
                this.bloodLevel = Math.max(bloodLevel - 1, 0);
            }
        }

        // Natural regeneration
        boolean regen = player.level().getGameRules().getBoolean(GameRules.RULE_NATURAL_REGENERATION);
        if (regen && bloodSaturationLevel > 0 && player.isHurt() && bloodLevel >= maxBlood) {
            ++bloodTimer;
            if (bloodTimer >= 10) {
                float f = Math.min(bloodSaturationLevel, 6F);
                player.heal((f / 6F) * getHealModifier());
                addExhaustion(f);
                bloodTimer = 0;
            }
        } else if (regen && bloodLevel > 0 && player.isHurt()) {
            ++bloodTimer;
            boolean betterHeal = bloodLevel >= 18 && bloodTimer >= 80;
            boolean heal = bloodTimer >= 300;
            if (betterHeal || heal) {
                player.heal(betterHeal ? getHealModifier() : 0.5F * getHealModifier());
                addExhaustion(betterHeal ? 6F : 3F);
                bloodTimer = 0;
            }
        } else if (bloodLevel <= 0) {
            ++bloodTimer;
            if (bloodTimer >= 80) {
                // Forge parity: only apply NO_BLOOD under the same health/difficulty gate.
                if (player.getHealth() > 10.0F
                        || difficulty == Difficulty.HARD
                        || (player.getHealth() > 1.0F && difficulty == Difficulty.NORMAL)) {
                    player.addEffect(new MobEffectInstance(ModEffects.NO_BLOOD.get(), 150, 0));
                }
                bloodTimer = 0;
            }
        } else {
            bloodTimer = 0;
        }

        if (changed || prevBloodLevel != bloodLevel) {
            changed = false;
            return true;
        }
        return false;
    }

    // ─── NBT ─────────────────────────────────────────────────────────────────────

    /**
     * Load from NBT. Reads keys: "bloodLevel", "bloodTimer", "bloodSaturation", "bloodExhaustion", "maxBlood"
     */
    public void readNBT(@NotNull CompoundTag nbt) {
        if (nbt.contains("bloodLevel")) {
            bloodLevel = nbt.getInt("bloodLevel");
            if (nbt.contains("bloodTimer")) {
                bloodTimer = nbt.getInt("bloodTimer");
                bloodSaturationLevel = nbt.getFloat("bloodSaturation");
                bloodExhaustionLevel = nbt.getFloat("bloodExhaustion");
            }
            if (nbt.contains("maxBlood")) {
                maxBlood = nbt.getInt("maxBlood");
            }
        }
    }

    /**
     * Write all blood data to NBT (full save).
     */
    void writeNBT(@NotNull CompoundTag nbt) {
        nbt.putInt("bloodLevel", bloodLevel);
        nbt.putInt("bloodTimer", bloodTimer);
        nbt.putFloat("bloodSaturation", bloodSaturationLevel);
        nbt.putFloat("bloodExhaustion", bloodExhaustionLevel);
        nbt.putInt("maxBlood", maxBlood);
    }

    /**
     * Write a minimal sync update (bloodLevel + maxBlood only).
     */
    @NotNull
    CompoundTag writeUpdate(@NotNull CompoundTag nbt) {
        nbt.putInt("bloodLevel", bloodLevel);
        nbt.putInt("maxBlood", maxBlood);
        return nbt;
    }

    /**
     * Apply a sync update from server (only bloodLevel + maxBlood).
     */
    void loadUpdate(@NotNull CompoundTag nbt) {
        if (nbt.contains("maxBlood")) setMaxBlood(nbt.getInt("maxBlood"));
        if (nbt.contains("bloodLevel")) setBloodLevel(nbt.getInt("bloodLevel"));
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────────

    private float getHealModifier() {
        return 1 + VampirismAPI.getVampirePlayer(player)
                .map(v -> v.getLevel() / (float) v.getMaxLevel())
                .orElse(0f) * 0.5f;
    }
}
