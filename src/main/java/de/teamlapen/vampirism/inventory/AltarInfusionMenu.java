package de.teamlapen.vampirism.inventory;

import de.teamlapen.lib.lib.inventory.InventoryContainerMenu;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampireLeveling;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

/**
 * Menu for the Altar of Infusion.
 *
 * <p>Phase 12B port from Forge {@code AltarInfusionMenu}.
 * Forge extended {@code ItemCombinerMenu} (Forge-only class); here we extend
 * {@link InventoryContainerMenu} which is already in the Fabric lib.
 *
 * <p>Slots:
 * <ol>
 *   <li>slot 0 at (44,34) — Pure Blood (any tier)</li>
 *   <li>slot 1 at (80,34) — Human Heart</li>
 *   <li>slot 2 at (116,34) — Vampire Book</li>
 * </ol>
 *
 * <p>The next-level requirement is exposed to the screen for Forge-matching
 * ghost icons and missing-item tooltips.
 */
public class AltarInfusionMenu extends InventoryContainerMenu {

    private final ContainerLevelAccess access;
    private final Optional<VampireLeveling.AltarInfusionRequirements> lvlRequirement;

    // Network constructor — called by MenuType factory on the client side.
    public AltarInfusionMenu(int id, @NotNull Inventory playerInventory) {
        this(id, playerInventory, new SimpleContainer(3), ContainerLevelAccess.NULL);
    }

    // Server constructor — called from AltarInfusionBlock.use() and AltarInfusionBlockEntity.createMenu().
    public AltarInfusionMenu(int id, @NotNull Inventory playerInventory,
                             @NotNull Container inventory, ContainerLevelAccess access) {
        super(ModMenus.ALTAR_INFUSION, id, playerInventory, access, inventory,
                new SelectorInfo(stack -> isPureBlood(stack.getItem()), 44, 34),
                new SelectorInfo(stack -> stack.getItem() == ModItems.HUMAN_HEART, 80, 34),
                new SelectorInfo(stack -> stack.getItem() == ModItems.VAMPIRE_BOOK, 116, 34));
        this.access = access;
        addPlayerSlots(playerInventory);
        this.lvlRequirement = VampireLeveling.getInfusionRequirement(FactionPlayerHandler.getOpt(playerInventory.player)
                .map(handler -> handler.getCurrentLevel(VReference.VAMPIRE_FACTION))
                .orElse(0) + 1);
    }

    /** True for any tier of pure blood item (0–4). */
    private static boolean isPureBlood(net.minecraft.world.item.Item item) {
        return item == ModItems.PURE_BLOOD_0
                || item == ModItems.PURE_BLOOD_1
                || item == ModItems.PURE_BLOOD_2
                || item == ModItems.PURE_BLOOD_3
                || item == ModItems.PURE_BLOOD_4;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return this.access.evaluate((level, pos) -> level.getBlockState(pos).is(ModBlocks.ALTAR_INFUSION)
                && player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D, true);
    }

    public Optional<VampireLeveling.AltarInfusionRequirements> getRequirement() {
        return lvlRequirement;
    }
}
