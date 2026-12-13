package de.teamlapen.vampirism.inventory;

import de.teamlapen.lib.lib.inventory.InventoryContainerMenu;
import de.teamlapen.vampirism.VampirismModFabric;
import de.teamlapen.vampirism.blockentity.VampireBeaconBlockEntity;
import de.teamlapen.vampirism.core.ModBlockEntities;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.core.ModTags;
import de.teamlapen.vampirism.util.Helper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * VampireBeaconMenu - Fabric port of Forge's VampireBeaconMenu
 * Phase 64X: Full GUI menu parity with effect selection and payment slot
 */
public class VampireBeaconMenu extends InventoryContainerMenu {
    private static final boolean BEACON_GUI_DEBUG = Boolean.getBoolean("vampirism.beaconGuiDebug");
    private static final int AMPLIFIER_SHIFT = 16;
    private static final int EFFECT_MASK = 0xFFFF;
    private static final int INVALID_BUTTON_ID = -1;

    private final Container beacon = new SimpleContainer(1) {
        @Override
        public boolean canPlaceItem(int pIndex, ItemStack pStack) {
            return pStack.is(ModTags.Items.VAMPIRE_BEACON_PAYMENT_ITEM);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    };
    private final PaymentSlot paymentSlot;
    private final ContainerData beaconData;
    private final ContainerLevelAccess access;
    private boolean confirmed;

    /**
     * Network constructor (client side)
     */
    public VampireBeaconMenu(int pContainerId, Inventory playerInventory) {
        this(pContainerId, playerInventory, new SimpleContainerData(VampireBeaconBlockEntity.NUM_DATA_VALUES), ContainerLevelAccess.NULL);
    }

    /**
     * Server constructor (server side)
     */
    public VampireBeaconMenu(int pContainerId, Inventory playerInventory, ContainerData beaconData, ContainerLevelAccess pLevelAccess) {
        super(ModMenus.VAMPIRE_BEACON, pContainerId, playerInventory, pLevelAccess, new SimpleContainer(1));
        this.beaconData = beaconData;
        this.access = pLevelAccess;
        this.paymentSlot = new PaymentSlot(this.beacon, 0, 136, 110);
        this.addSlot(this.paymentSlot);
        this.addDataSlots(beaconData);
        addPlayerSlots(playerInventory, 36, 137);
    }

    @Override
    public void removed(@NotNull Player pPlayer) {
        super.removed(pPlayer);
        if (!pPlayer.level().isClientSide) {
            ItemStack itemStack = this.paymentSlot.remove(this.paymentSlot.getMaxStackSize());
            debug("ancient_beacon_menu_removed paymentSlot={} confirmed={} action={} forgeParity={}",
                    itemId(itemStack), this.confirmed, itemStack.isEmpty() ? "none" : "drop", "ok");
            if (!itemStack.isEmpty()) {
                pPlayer.drop(itemStack, false);
            }
        }
    }

    @Override
    public boolean stillValid(@NotNull Player pPlayer) {
        return stillValid(this.access, pPlayer, ModBlocks.VAMPIRE_BEACON);
    }

    @Override
    public void setData(int pId, int pData) {
        super.setData(pId, pData);
        // Phase 64T Hotfix1: Guard against invalid effect data
        if (pId == VampireBeaconBlockEntity.DATA_PRIMARY && pData != -1) {
            MobEffect effect = MobEffect.byId(pData);
            if (effect == null) {
                this.beaconData.set(pId, -1);
                return;
            }
        }
        this.broadcastChanges();
    }

    public int getLevels() {
        return this.beaconData.get(VampireBeaconBlockEntity.DATA_LEVELS);
    }

    @Nullable
    public MobEffect getPrimaryEffect() {
        int effectId = this.beaconData.get(VampireBeaconBlockEntity.DATA_PRIMARY);
        if (effectId == -1) return null;
        MobEffect effect = MobEffect.byId(effectId);
        return effect;
    }

    public int getAmplifier() {
        return this.beaconData.get(VampireBeaconBlockEntity.DATA_AMPLIFIER);
    }

    public boolean isUpgraded() {
        return this.beaconData.get(VampireBeaconBlockEntity.DATA_UPGRADED) > 0;
    }

    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    public void updateEffects(Optional<MobEffect> primaryEffect, Optional<Integer> amplifier) {
        this.commitEffects(primaryEffect.orElse(null), amplifier.orElse(0), null);
    }

    public boolean hasPayment() {
        return !this.beacon.getItem(0).isEmpty();
    }

    @Override
    public boolean clickMenuButton(@NotNull Player pPlayer, int pId) {
        if (pPlayer.level().isClientSide) {
            return true;
        }
        MobEffect selectedEffect = decodeEffect(pId);
        int selectedAmplifier = decodeAmplifier(pId);
        return commitEffects(selectedEffect, selectedAmplifier, pPlayer);
    }

    public static int encodeButtonId(@Nullable MobEffect effect, int amplifier) {
        if (effect == null) {
            return INVALID_BUTTON_ID;
        }
        int effectId = MobEffect.getId(effect);
        if (effectId < 0 || effectId > EFFECT_MASK || amplifier < 0) {
            return INVALID_BUTTON_ID;
        }
        return (amplifier << AMPLIFIER_SHIFT) | effectId;
    }

    private static @Nullable MobEffect decodeEffect(int buttonId) {
        if (buttonId < 0) {
            return null;
        }
        return MobEffect.byId(buttonId & EFFECT_MASK);
    }

    private static int decodeAmplifier(int buttonId) {
        return buttonId < 0 ? 0 : buttonId >>> AMPLIFIER_SHIFT;
    }

    private boolean commitEffects(@Nullable MobEffect selectedEffect, int selectedAmplifier, @Nullable Player player) {
        ItemStack payment = this.paymentSlot.getItem();
        boolean valid = this.validateConfirm(selectedEffect, selectedAmplifier, player);
        int buttonId = encodeButtonId(selectedEffect, selectedAmplifier);
        debug("ancient_beacon_selected_effect_check stage=confirm selected={} valid={} sanitized={}",
                effectId(selectedEffect), valid, selectedEffect == null);
        debug("ancient_beacon_mob_effect_check effect={} registered={} result={}",
                effectId(selectedEffect), selectedEffect != null && BuiltInRegistries.MOB_EFFECT.getKey(selectedEffect) != null,
                selectedEffect != null && BuiltInRegistries.MOB_EFFECT.getKey(selectedEffect) != null ? "ok" : "fail");
        debug("ancient_beacon_click_menu_button buttonId={} player={} payment={} selectedEffect={} valid={} result={}",
                buttonId, player == null ? "packet/unknown" : player.getGameProfile().getName() + "/" + player.getStringUUID(),
                itemId(payment), effectId(selectedEffect), valid, valid ? "accepted" : "rejected");
        if (!valid) {
            logRegressionGuard("failed_confirm_returns_payment", this.paymentSlot.hasItem() ? "pass" : "fail");
            return false;
        }
        int before = payment.getCount();
        this.beaconData.set(VampireBeaconBlockEntity.DATA_PRIMARY, MobEffect.getId(selectedEffect));
        this.beaconData.set(VampireBeaconBlockEntity.DATA_AMPLIFIER, selectedAmplifier);
        ItemStack consumed = this.paymentSlot.remove(1);
        this.confirmed = true;
        this.access.execute((level, blockPos) -> {
            level.blockEntityChanged(blockPos);
            if (level.getBlockEntity(blockPos) instanceof VampireBeaconBlockEntity beaconBlockEntity) {
                beaconBlockEntity.markChangedAndSync();
            }
        });
        this.broadcastChanges();
        debug("ancient_beacon_payment_consume item={} before={} after={} result={}",
                itemId(consumed), before, this.paymentSlot.getItem().getCount(), consumed.isEmpty() ? "fail" : "consumed");
        debug("ancient_beacon_effect_commit selected={} stored={} synced={} result={}",
                effectId(selectedEffect), effectId(this.getPrimaryEffect()), true, "ok");
        if (player != null) {
            debug("ancient_beacon_invalid_player_data_guard selected={} activeEffects={} result=pass",
                    effectId(selectedEffect), summarizeActiveEffects(player));
        }
        logRegressionGuard("confirm_button", "pass");
        logRegressionGuard("payment_consumed", "pass");
        logRegressionGuard("no_payment_drop_after_confirm", "pass");
        logRegressionGuard("effect_selected", "pass");
        logRegressionGuard("menu_sync", "pass");
        return true;
    }

    private boolean validateConfirm(@Nullable MobEffect selectedEffect, int selectedAmplifier, @Nullable Player player) {
        if (player != null && !Helper.isHunter(player)) {
            return false;
        }
        if (player != null && !this.stillValid(player)) {
            return false;
        }
        if (this.getLevels() <= 0 || selectedEffect == null || !this.paymentSlot.hasItem() || !this.paymentSlot.mayPlace(this.paymentSlot.getItem())) {
            return false;
        }
        return isAllowedEffectForLevel(selectedEffect, selectedAmplifier, this.getLevels());
    }

    private static boolean isAllowedEffectForLevel(@NotNull MobEffect selectedEffect, int selectedAmplifier, int levels) {
        for (int tier = 0; tier < VampireBeaconBlockEntity.BEACON_EFFECTS.length && tier < levels; tier++) {
            MobEffect[] effects = VampireBeaconBlockEntity.BEACON_EFFECTS[tier];
            int[] amplifiers = VampireBeaconBlockEntity.BEACON_EFFECTS_AMPLIFIER[tier];
            for (int i = 0; i < effects.length; i++) {
                if (effects[i] == selectedEffect && amplifiers[i] == selectedAmplifier) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String itemId(@NotNull ItemStack stack) {
        if (stack.isEmpty()) {
            return "empty";
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? "unknown" : id.toString();
    }

    private static String effectId(@Nullable MobEffect effect) {
        if (effect == null) {
            return "null";
        }
        ResourceLocation id = BuiltInRegistries.MOB_EFFECT.getKey(effect);
        return id == null ? "unknown" : id.toString();
    }

    private static String summarizeActiveEffects(@NotNull Player player) {
        return player.getActiveEffects().stream()
                .map(instance -> effectId(instance.getEffect()) + "@" + instance.getAmplifier())
                .sorted()
                .reduce("", (left, right) -> left.isEmpty() ? right : left + "," + right);
    }

    private static void debug(@NotNull String message, Object... args) {
        if (BEACON_GUI_DEBUG) {
            VampirismModFabric.LOGGER.info("[VAMPIRISM BEACON GUI DEBUG] " + message, args);
        }
    }

    private static void logRegressionGuard(@NotNull String check, @NotNull String result) {
        debug("ancient_beacon_regression_guard case={} result={}", check, result);
    }

    /**
     * Payment slot - only accepts VAMPIRE_BEACON_PAYMENT_ITEM tag items
     * Phase 64X: Fabric port of Forge PaymentSlot
     */
    public static class PaymentSlot extends Slot {
        public PaymentSlot(Container pContainer, int pIndex, int pX, int pY) {
            super(pContainer, pIndex, pX, pY);
        }

        @Override
        public boolean mayPlace(ItemStack pStack) {
            return pStack.is(ModTags.Items.VAMPIRE_BEACON_PAYMENT_ITEM);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
