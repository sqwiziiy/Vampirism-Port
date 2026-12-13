package de.teamlapen.vampirism.effects;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.factions.IFaction;
import de.teamlapen.vampirism.api.entity.factions.IFactionEntity;
import de.teamlapen.vampirism.api.entity.factions.IFactionVillage;
import de.teamlapen.vampirism.util.TotemHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Bad omen effect for faction village raids.
 * Fabric port of Forge BadOmenEffect.
 *
 * <p>Note: does NOT extend VampirismEffect (same as Forge) so other mods can reference it.
 */
public abstract class BadOmenEffect extends MobEffect {

    public BadOmenEffect() {
        super(MobEffectCategory.NEUTRAL, 745784);
    }

    public abstract IFaction<?> getFaction();

    /**
     * Grants the victim faction's Bad Omen when a server player kills its banner carrier.
     */
    public static void handlePotentialBannerKill(@Nullable Entity offender, @NotNull IFactionEntity victim) {
        if (!(offender instanceof ServerPlayer player) || player.level().isClientSide) {
            return;
        }

        IFaction<?> victimFaction = victim.getFaction();
        LivingEntity representedVictim = victim.getRepresentingEntity();
        if (victimFaction == null || representedVictim == null) {
            return;
        }

        IFactionVillage victimVillage = victimFaction.getVillageData();
        if (victimVillage == null || !victimVillage.isBanner(representedVictim.getItemBySlot(EquipmentSlot.HEAD))) {
            return;
        }

        IFaction<?> playerFaction = VampirismAPI.factionRegistry().getFaction(player);
        if (playerFaction == null || playerFaction == victimFaction) {
            return;
        }

        MobEffect badOmen = victimVillage.getBadOmenEffect();
        if (badOmen == null) {
            return;
        }

        MobEffectInstance existing = player.getEffect(badOmen);
        int amplifier = existing == null ? 0 : Math.min(existing.getAmplifier() + 1, 4);
        if (existing != null) {
            player.removeEffectNoUpdate(badOmen);
        }
        player.addEffect(new MobEffectInstance(badOmen, 120000, amplifier, false, false, true));
    }

    @Override
    public void applyEffectTick(@NotNull LivingEntity entity, int amplifier) {
        if (!(entity instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        ServerLevel serverLevel = player.serverLevel();
        if (serverLevel.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        IFaction<?> faction = getFaction();
        if (faction == null) {
            return;
        }

        TotemHelper.getTotemNearPos(serverLevel, player.blockPosition(), true).ifPresent(totem -> {
            if (totem.getControllingFaction() == faction) {
                return;
            }
            int badOmenLevel = Math.min(amplifier, 4) + 1;
            if (totem.initiateCaptureOrIncreaseBadOmenLevel(faction, badOmenLevel)) {
                player.removeEffect(this);
            }
        });
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return true;
    }
}
