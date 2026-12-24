package de.teamlapen.vampirism.entity.player;

import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.util.Helper;
import de.teamlapen.vampirism.entity.player.hunter.HunterPlayer;
import dev.onyxstudios.cca.api.v3.component.ComponentProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * Shared stealth-state checks for renderer mixins and server targeting logic.
 */
public final class PlayerStealthHelper {
    private static final ResourceLocation VAMPIRE_INVISIBILITY_ID = id("vampire_invisibility");
    private static final ResourceLocation VAMPIRE_DISGUISE_ID = id("disguise_vampire");
    private static final ResourceLocation HUNTER_DISGUISE_ID = id("disguise_hunter");

    private PlayerStealthHelper() {
    }

    public static boolean isVampireInvisible(@NotNull Player player) {
        // Entity.isInvisible() can be queried even during construction. CCA's getNullable()
        // accepts a provider without this component, but not a null component container.
        if (((ComponentProvider) player).getComponentContainer() == null) return false;
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        // Owner and observer snapshots both include the active actions. The legacy visual
        // boolean may be stale in old player data and must not grant invisibility on its own.
        return vampire != null && vampire.getActionHandler().isActionActive(VAMPIRE_INVISIBILITY_ID);
    }

    public static boolean isVampireDisguised(@NotNull Player player) {
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.getNullable(player);
        if (vampire == null) {
            return false;
        }
        // Phase 25R FIX: ONLY check if action is actively ticking
        return vampire.getActionHandler().isActionActive(VAMPIRE_DISGUISE_ID);
    }

    public static boolean isHunterDisguised(@NotNull Player player) {
        IHunterPlayer hunter = VampirismComponentKeys.HUNTER_PLAYER.getNullable(player);
        if (hunter == null) {
            return false;
        }
        // Phase 25R FIX: ONLY check if action is actively ticking
        return hunter.getActionHandler().isActionActive(HUNTER_DISGUISE_ID);
    }

    public static boolean hasDisguiseVisual(@NotNull Player player) {
        return isVampireDisguised(player) || isHunterDisguised(player);
    }

    /** True only where Vampirism's own undead target/avoid predicates should retain vampire immunity. */
    public static boolean isProtectedFromVampirismMobTargeting(@NotNull LivingEntity entity) {
        if (!Helper.isVampire(entity)) {
            return false;
        }
        if (entity instanceof Player player
                && VampirismConfig.BALANCE.vaDisguiseMobsTreatAsHuman.get()
                && isVampireDisguised(player)) {
            return false;
        }
        return true;
    }

    private static @NotNull ResourceLocation id(@NotNull String path) {
        return new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, path);
    }
}
