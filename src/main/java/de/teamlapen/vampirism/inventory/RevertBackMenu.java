package de.teamlapen.vampirism.inventory;

import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.ModBlocks;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModMenus;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.blocks.MedChairBlock;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.util.FactionReversionPolicy;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/** Server-authorized confirmation for the Altar and Injection Chair faction reversion rituals. */
public final class RevertBackMenu extends AbstractContainerMenu {
    public static final int CONFIRM_BUTTON = 0;

    public enum Ritual {
        ALTAR,
        INJECTION_CHAIR
    }

    private final Ritual ritual;
    private final BlockPos blockPos;
    private final ResourceKey<Level> dimension;
    private final boolean shouldDie;
    private final InteractionHandContext handContext;
    private final ItemStack expectedInjection;

    /** Client constructor; all policy and ritual context are delivered by the server's open-menu packet. */
    public RevertBackMenu(int containerId, Inventory inventory, FriendlyByteBuf openingData) {
        this(containerId, inventory, openingData.readEnum(Ritual.class), openingData.readBlockPos(),
                inventory.player.level().dimension(), openingData.readBoolean(), null, ItemStack.EMPTY);
    }

    RevertBackMenu(int containerId, Inventory inventory, Ritual ritual, BlockPos blockPos, ResourceKey<Level> dimension,
                   boolean shouldDie, InteractionHandContext handContext, ItemStack expectedInjection) {
        super(ModMenus.REVERT_BACK, containerId);
        this.ritual = ritual;
        this.blockPos = blockPos.immutable();
        this.dimension = dimension;
        this.shouldDie = shouldDie;
        this.handContext = handContext;
        this.expectedInjection = expectedInjection.copy();
    }

    public static boolean openAltar(ServerPlayer player, BlockPos pos) {
        if (!isAltarValid(player, pos) || !canLeaveAs(player, Ritual.ALTAR)) return false;
        return open(player, Ritual.ALTAR, pos, null, ItemStack.EMPTY);
    }

    public static boolean openChair(ServerPlayer player, BlockPos clickedPos,
                                    net.minecraft.world.InteractionHand hand) {
        BlockPos bottom = chairBottom(player, clickedPos);
        if (bottom == null || !canLeaveAs(player, Ritual.INJECTION_CHAIR)) return false;
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(ModItems.INJECTION_SANGUINARE) || held.isEmpty()) return false;
        InteractionHandContext context = new InteractionHandContext(hand,
                hand == net.minecraft.world.InteractionHand.MAIN_HAND ? player.getInventory().selected : -1);
        return open(player, Ritual.INJECTION_CHAIR, bottom, context, held);
    }

    private static boolean open(ServerPlayer player, Ritual ritual, BlockPos pos,
                                InteractionHandContext handContext, ItemStack expectedInjection) {
        boolean shouldDie = FactionReversionPolicy.shouldDie(player.server.isHardcore(),
                VampirismConfig.SERVER.allowFactionResetWithoutDeath.get());
        return player.openMenu(new ExtendedScreenHandlerFactory() {
            @Override
            public void writeScreenOpeningData(ServerPlayer serverPlayer, FriendlyByteBuf buf) {
                buf.writeEnum(ritual);
                buf.writeBlockPos(pos);
                buf.writeBoolean(shouldDie);
            }

            @Override
            public @NotNull Component getDisplayName() {
                return Component.translatable("gui.vampirism.revertback.head");
            }

            @Override
            public AbstractContainerMenu createMenu(int id, @NotNull Inventory inventory, @NotNull Player menuPlayer) {
                return new RevertBackMenu(id, inventory, ritual, pos, player.level().dimension(), shouldDie, handContext, expectedInjection);
            }
        }).isPresent();
    }

    public boolean shouldDie() {
        return shouldDie;
    }

    public Ritual ritual() {
        return ritual;
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player player, int slotIndex) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return isContextValid(player, true);
    }

    @Override
    public boolean clickMenuButton(@NotNull Player player, int buttonId) {
        if (buttonId != CONFIRM_BUTTON || player.level().isClientSide || !(player instanceof ServerPlayer serverPlayer)) return false;
        if (serverPlayer.containerMenu != this || !isContextValid(serverPlayer, true)) {
            serverPlayer.closeContainer();
            return true;
        }

        boolean currentShouldDie = FactionReversionPolicy.shouldDie(serverPlayer.server.isHardcore(),
                VampirismConfig.SERVER.allowFactionResetWithoutDeath.get());
        if (currentShouldDie != shouldDie) {
            serverPlayer.closeContainer();
            if (ritual == Ritual.ALTAR) openAltar(serverPlayer, blockPos);
            else if (handContext != null) openChair(serverPlayer, blockPos, handContext.hand());
            return true;
        }

        FactionPlayerHandler handler = FactionPlayerHandler.getOpt(serverPlayer).orElse(null);
        if (handler == null || !handler.canLeaveFaction()) return false;
        boolean completed = handler.leaveFactionFromRitual(shouldDie, () -> {
            if (ritual == Ritual.INJECTION_CHAIR) {
                ItemStack stack = currentInjection(serverPlayer);
                if (!stack.isEmpty()) {
                    stack.shrink(1);
                    serverPlayer.getInventory().setChanged();
                }
            }
        });
        if (completed) serverPlayer.closeContainer();
        return completed;
    }

    private boolean isContextValid(Player player, boolean checkInjection) {
        if (!player.isAlive() || player.isSpectator() || !player.level().dimension().equals(dimension)) return false;
        if (player.distanceToSqr(blockPos.getX() + 0.5D, blockPos.getY() + 0.5D, blockPos.getZ() + 0.5D) >= 64.0D) return false;
        if (ritual == Ritual.ALTAR) {
            if (!isAltarValid(player, blockPos) || !canLeaveAs(player, Ritual.ALTAR)) return false;
        } else {
            if (chairBottom(player, blockPos) == null || !canLeaveAs(player, Ritual.INJECTION_CHAIR)) return false;
            if (checkInjection && !validInjection(player)) return false;
        }
        return true;
    }

    private boolean validInjection(Player player) {
        if (handContext == null) return false;
        if (handContext.hand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && player.getInventory().selected != handContext.selectedSlot()) return false;
        ItemStack current = currentInjection(player);
        return current.is(ModItems.INJECTION_SANGUINARE)
                && ItemStack.isSameItemSameTags(current, expectedInjection)
                && current.getCount() == expectedInjection.getCount();
    }

    private ItemStack currentInjection(Player player) {
        if (handContext == null) return ItemStack.EMPTY;
        return handContext.hand() == net.minecraft.world.InteractionHand.MAIN_HAND
                ? player.getInventory().getItem(handContext.selectedSlot())
                : player.getOffhandItem();
    }

    private static boolean canLeaveAs(Player player, Ritual ritual) {
        return FactionPlayerHandler.getOpt(player).map(handler -> {
            var faction = handler.getCurrentFaction();
            return ritual == Ritual.ALTAR
                    ? VReference.VAMPIRE_FACTION.equals(faction) && handler.canLeaveFaction()
                    : VReference.HUNTER_FACTION.equals(faction) && handler.canLeaveFaction();
        }).orElse(false);
    }

    private static boolean isAltarValid(Player player, BlockPos pos) {
        return player.level().getBlockState(pos).is(ModBlocks.ALTAR_CLEANSING);
    }

    private static BlockPos chairBottom(Player player, BlockPos clickedPos) {
        var clicked = player.level().getBlockState(clickedPos);
        if (!(clicked.getBlock() instanceof MedChairBlock)) return null;
        Direction facing = clicked.getValue(MedChairBlock.FACING);
        MedChairBlock.Part part = clicked.getValue(MedChairBlock.PART);
        BlockPos bottom = part == MedChairBlock.Part.BOTTOM ? clickedPos : clickedPos.relative(facing);
        BlockPos top = bottom.relative(facing.getOpposite());
        var bottomState = player.level().getBlockState(bottom);
        var topState = player.level().getBlockState(top);
        if (!(bottomState.getBlock() instanceof MedChairBlock)
                || !(topState.getBlock() instanceof MedChairBlock)
                || bottomState.getValue(MedChairBlock.PART) != MedChairBlock.Part.BOTTOM
                || topState.getValue(MedChairBlock.PART) != MedChairBlock.Part.TOP
                || bottomState.getValue(MedChairBlock.FACING) != topState.getValue(MedChairBlock.FACING)) return null;
        return bottom;
    }

    record InteractionHandContext(net.minecraft.world.InteractionHand hand, int selectedSlot) { }
}
