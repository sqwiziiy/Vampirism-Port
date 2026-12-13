package de.teamlapen.vampirism.inventory;

import de.teamlapen.lib.lib.inventory.InventoryContainerMenu;
import de.teamlapen.lib.lib.inventory.InventoryHelper;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModEffects;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.hunter.HunterTrainerEntity;
import de.teamlapen.vampirism.entity.player.hunter.HunterLeveling;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Hunter trainer menu for hunter levels 5-14.
 */
public class HunterTrainerMenu extends InventoryContainerMenu {

    private final @NotNull Player player;
    @Nullable
    private final HunterTrainerEntity entity;
    private @NotNull Optional<HunterLeveling.HunterTrainerRequirement> lvlRequirement;

    public HunterTrainerMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, null);
    }

    public HunterTrainerMenu(int id, @NotNull Inventory playerInventory, @Nullable HunterTrainerEntity trainer) {
        super(ModMenus.HUNTER_TRAINER, id, playerInventory,
                trainer == null ? ContainerLevelAccess.NULL : ContainerLevelAccess.create(trainer.level(), trainer.blockPosition()),
                new SimpleContainer(3),
                new SelectorInfo(stack -> stack.is(Items.IRON_INGOT), 27, 26),
                new SelectorInfo(stack -> stack.is(Items.GOLD_INGOT), 57, 26),
                new SelectorInfo(stack -> HunterTrainerIntelPolicy.accepts(
                        getRequiredIntel(playerInventory.player), stack.getItem()), 86, 26));
        this.player = playerInventory.player;
        this.entity = trainer;
        this.lvlRequirement = HunterLeveling.getTrainerRequirement(getHunterLevel() + 1);
        this.addPlayerSlots(playerInventory);
    }

    @Override
    protected boolean isSlotEnabled(int id) {
        return switch (id) {
            case 0 -> lvlRequirement.map(req -> req.ironQuantity() > 0).orElse(false);
            case 1 -> lvlRequirement.map(req -> req.goldQuantity() > 0).orElse(false);
            case 2 -> lvlRequirement.isPresent();
            default -> true;
        };
    }

    @Override
    public void slotsChanged(@NotNull net.minecraft.world.Container container) {
        super.slotsChanged(container);
        this.broadcastChanges();
    }

    public boolean canLevelup() {
        return this.lvlRequirement.map(req ->
                req.ironQuantity() <= this.inventory.countItem(Items.IRON_INGOT)
                        && req.goldQuantity() <= this.inventory.countItem(Items.GOLD_INGOT)
                        && this.inventory.countItem(req.tableRequirement().resultIntelItem().get()) >= 1
        ).orElse(false);
    }

    public @NotNull Optional<HunterLeveling.HunterTrainerRequirement> getRequirement() {
        return lvlRequirement;
    }

    public void onLevelupClicked() {
        if (!canLevelup()) {
            return;
        }
        this.lvlRequirement.ifPresent(req -> {
            FactionPlayerHandler.getOpt(this.player)
                    .ifPresent(handler -> handler.setFactionLevel(VReference.HUNTER_FACTION, req.targetLevel()));
            InventoryHelper.removeItems(this.inventory, req.ironQuantity(), req.goldQuantity(), 1);
            this.player.addEffect(new MobEffectInstance(ModEffects.SATURATION.get(), 400, 2));
            this.lvlRequirement = HunterLeveling.getTrainerRequirement(req.targetLevel() + 1);
            if (this.player instanceof ServerPlayer serverPlayer) {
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
        if (this.entity == null) {
            return player.level().isClientSide;
        }
        return new Vec3(player.getX(), player.getY(), player.getZ())
                .distanceToSqr(new Vec3(this.entity.getX(), this.entity.getY(), this.entity.getZ())) < 64;
    }

    private int getHunterLevel() {
        return getHunterLevel(player);
    }

    private static int getHunterLevel(Player player) {
        return FactionPlayerHandler.getOpt(player)
                .map(handler -> handler.getCurrentLevel(VReference.HUNTER_FACTION))
                .orElse(0);
    }

    private static Optional<Item> getRequiredIntel(Player player) {
        return HunterLeveling.getTrainerRequirement(getHunterLevel(player) + 1)
                .map(requirement -> requirement.tableRequirement().resultIntelItem().get());
    }
}
