package de.teamlapen.vampirism.inventory;

import de.teamlapen.lib.lib.inventory.InventoryContainerMenu;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import de.teamlapen.vampirism.entity.player.hunter.HunterLeveling;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Basic hunter training menu for hunter levels 2-4.
 */
public class HunterBasicMenu extends InventoryContainerMenu {

    private static final SelectorInfo[] SELECTOR_INFOS = {
            new SelectorInfo(ModItems.VAMPIRE_BLOOD_BOTTLE, 27, 32)
    };

    private final @NotNull Player player;
    @Nullable
    private final BasicHunterEntity entity;

    public HunterBasicMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, null);
    }

    public HunterBasicMenu(int id, @NotNull Inventory playerInventory, @Nullable BasicHunterEntity hunter) {
        super(ModMenus.HUNTER_BASIC, id, playerInventory,
                hunter == null ? ContainerLevelAccess.NULL : ContainerLevelAccess.create(hunter.level(), hunter.blockPosition()),
                new SimpleContainer(SELECTOR_INFOS.length), SELECTOR_INFOS);
        this.player = playerInventory.player;
        this.entity = hunter;
        this.addPlayerSlots(playerInventory);
    }

    /**
     * @return missing vampire blood bottles, or -1 if the player is at the wrong level.
     */
    public int getMissingCount() {
        int targetLevel = getHunterLevel() + 1;
        ItemStack blood = inventory.getItem(0);
        return HunterLeveling.getBasicHunterRequirement(targetLevel)
                .map(req -> blood.isEmpty() || blood.getItem() != ModItems.VAMPIRE_BLOOD_BOTTLE
                        ? req.vampireBloodAmount()
                        : Math.max(0, req.vampireBloodAmount() - blood.getCount()))
                .orElse(-1);
    }

    public boolean canLevelUp() {
        return getMissingCount() == 0;
    }

    public void onLevelUpClicked() {
        if (!canLevelUp()) {
            return;
        }
        int target = getHunterLevel() + 1;
        HunterLeveling.getBasicHunterRequirement(target).ifPresent(req -> {
            inventory.removeItem(0, req.vampireBloodAmount());
            FactionPlayerHandler.getOpt(player)
                    .ifPresent(handler -> handler.setFactionLevel(VReference.HUNTER_FACTION, target));
            player.displayClientMessage(Component.translatable("container.vampirism.basic_hunter.levelup"), false);
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.closeContainer();
            }
        });
    }

    @Override
    public void removed(@NotNull Player player) {
        super.removed(player);
        if (!player.level().isClientSide) {
            this.clearContainer(player, inventory);
        }
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        if (entity == null) {
            return player.level().isClientSide;
        }
        return new Vec3(player.getX(), player.getY(), player.getZ())
                .distanceTo(new Vec3(entity.getX(), entity.getY(), entity.getZ())) < 5;
    }

    private int getHunterLevel() {
        return FactionPlayerHandler.getOpt(player)
                .map(handler -> handler.getCurrentLevel(VReference.HUNTER_FACTION))
                .orElse(0);
    }
}
