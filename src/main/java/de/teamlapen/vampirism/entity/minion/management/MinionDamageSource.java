package de.teamlapen.vampirism.entity.minion.management;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Damage attribution used by Forge minions: the minion is the direct entity and its lord is the attacker. */
public final class MinionDamageSource extends DamageSource {
    private final LivingEntity minion;
    @Nullable
    private final Player lord;

    public MinionDamageSource(@NotNull Holder<DamageType> type, @NotNull LivingEntity minion, @Nullable Player lord) {
        super(type, minion, lord);
        this.minion = minion;
        this.lord = lord;
    }

    @Override
    public @NotNull Component getLocalizedDeathMessage(@NotNull LivingEntity victim) {
        Component minionName = this.minion.getDisplayName();
        ItemStack weapon = this.minion.getMainHandItem();
        String baseKey = "death.attack." + this.type().msgId();
        MutableComponent message = !weapon.isEmpty() && weapon.hasCustomHoverName()
                ? Component.translatable(baseKey + ".item", victim.getDisplayName(), minionName, weapon.getDisplayName())
                : Component.translatable(baseKey, victim.getDisplayName(), minionName);
        if (this.lord != null) {
            message.append(Component.literal(" ")).append(Component.translatable("death.minion.on_behalf", this.lord.getDisplayName()));
        }
        return message;
    }
}
