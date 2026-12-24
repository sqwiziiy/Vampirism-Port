package de.teamlapen.vampirism.gametest;

import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismRegistries;
import de.teamlapen.vampirism.api.entity.player.refinement.IRefinementSet;
import de.teamlapen.vampirism.api.items.IFactionLevelItem;
import de.teamlapen.vampirism.api.items.IRefinementItem;
import de.teamlapen.vampirism.core.ModItems;
import de.teamlapen.vampirism.core.ModRefinements;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.entity.DarkBloodProjectileEntity;
import de.teamlapen.vampirism.entity.player.actions.ActionHandler;
import de.teamlapen.vampirism.api.entity.player.vampire.IVampirePlayer;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.player.vampire.skills.VampireSkills;
import de.teamlapen.vampirism.entity.player.skills.SkillHandler;
import de.teamlapen.vampirism.entity.player.vampire.VampirePlayer;
import de.teamlapen.vampirism.entity.factions.FactionPlayerHandler;
import de.teamlapen.vampirism.items.RefinementItem;
import de.teamlapen.vampirism.items.RefinementItemColor;
import de.teamlapen.vampirism.items.VampirismVampireSwordItem;
import de.teamlapen.vampirism.util.RegUtil;
import dev.emi.trinkets.TrinketSlot;
import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.TooltipFlag;

import java.util.ArrayList;
import java.util.Map;
import java.util.stream.StreamSupport;

/** Focused source-parity tests for registered Vampirism refinements and their real owners. */
public final class RefinementParityGameTest {
    private static final ResourceLocation TEST_SET = new ResourceLocation("vampirism", "freeze_duration");

    /** A test-only peer assigns all three shared slots to armor stands. No player slots are injected. */
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void peerTrinketSlotsKeepTheirIconsAndSavedRings(GameTestHelper helper) {
        var stand = EntityType.ARMOR_STAND.create(helper.getLevel());
        var component = TrinketsApi.getTrinketComponent(stand).orElseThrow();
        var inventory = component.getInventory();
        for (String path : new String[]{"chest/necklace", "hand/ring", "legs/belt"}) {
            String[] parts = path.split("/");
            var slot = inventory.get(parts[0]).get(parts[1]);
            var icon = new ResourceLocation("trinkets", "textures/gui/slots/" + parts[1] + ".png");
            helper.assertTrue(icon.equals(slot.getSlotType().getIcon()), path + " should keep the native empty icon");
        }
        var rings = inventory.get("hand").get("ring");
        helper.assertTrue(rings.getContainerSize() == 2, "RC.4 second ring must remain addressable");
        var ref = new SlotReference(rings, 1);
        helper.assertTrue(TrinketSlot.canInsert(new ItemStack(Items.STICK), ref, stand), "peer-tagged items still fit");
        helper.assertTrue(!TrinketSlot.canInsert(new ItemStack(ModItems.RING), ref, stand),
                "the port should not advertise faction refinements as shared equipment by default");
        var legacy = createAccessory(helper, ModItems.RING, new ResourceLocation("vampirism", "armor1"));
        legacy.setHoverName(Component.literal("legacy RC.4 ring"));
        legacy.setDamageValue(37);
        rings.setItem(0, new ItemStack(Items.STICK));
        rings.setItem(1, legacy.copy());
        CompoundTag stored = new CompoundTag();
        component.writeToNbt(stored);
        var restored = TrinketsApi.getTrinketComponent(EntityType.ARMOR_STAND.create(helper.getLevel())).orElseThrow();
        restored.readFromNbt(stored);
        var restoredRings = restored.getInventory().get("hand").get("ring");
        helper.assertTrue(restoredRings.getItem(0).is(Items.STICK), "existing peer equipment must survive");
        helper.assertTrue(ItemStack.matches(legacy, restoredRings.getItem(1)), "the existing second stack, damage and NBT must survive");
        helper.assertTrue(TrinketsApi.getTrinket(ModItems.RING).canUnequip(restoredRings.getItem(1),
                new SlotReference(restoredRings, 1), restored.getEntity()), "a legacy unbound ring must remain removable");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredAccessoriesHaveForgeDurability(GameTestHelper helper) {
        for (Item item : new Item[]{ModItems.AMULET, ModItems.RING, ModItems.OBI_BELT}) {
            helper.assertTrue(item instanceof RefinementItem, "registered accessory must use the production RefinementItem");
            ItemStack fresh = new ItemStack(item);
            helper.assertTrue(fresh.getMaxDamage() == 500,
                    "new " + item + " must use Forge's 500-point durability; actual=" + fresh.getMaxDamage());
            helper.assertTrue(fresh.getMaxStackSize() == 1, "damageable refinement accessories must remain unstackable");
            helper.assertTrue(fresh.getDamageValue() == 0, "fresh accessories must start at zero damage");
        }
        System.out.println("[RF-DURABILITY] accessoryMaxDamage=amulet:" + new ItemStack(ModItems.AMULET).getMaxDamage()
                + ",ring:" + new ItemStack(ModItems.RING).getMaxDamage()
                + ",obi_belt:" + new ItemStack(ModItems.OBI_BELT).getMaxDamage());
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredVampireDeathDamagesEquippedRefinement(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        ItemStack accessory = createAccessory(helper, ModItems.AMULET, TEST_SET);
        accessory.setDamageValue(0);
        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(accessory),
                "the active Vampire SkillHandler must accept the registered accessory stack");
        ItemStack stored = vampire.getSkillHandler().getRefinementItems().get(IRefinementItem.AccessorySlotType.AMULET.getSlot());
        helper.assertTrue(stored.getItem() == ModItems.AMULET && stored.getDamageValue() == 0,
                "the tested damage must be applied to the authoritative stored stack");

        ServerLivingEntityEvents.AFTER_DEATH.invoker().afterDeath(owner, owner.damageSources().generic());

        int damage = stored.getDamageValue();
        int rarityWeight = RegUtil.getRefinementSet(TEST_SET).getRarity().weight;
        int minimum = 40 + (rarityWeight - 1) * 10;
        int maximum = minimum + 59;
        System.out.println("[RF-WEAR-PRE/POST] owner=" + owner.getUUID() + " set=" + TEST_SET
                + " maxDamage=" + stored.getMaxDamage() + " damage=" + damage
                + " count=" + stored.getCount() + " expectedRange=" + minimum + ".." + maximum);
        helper.assertTrue(stored.getCount() == 1 && damage >= minimum && damage <= maximum,
                "the registered AFTER_DEATH callback must apply exactly one Forge-formula wear roll to the live Vampire accessory; count="
                        + stored.getCount() + " damage=" + damage + " expected=" + minimum + ".." + maximum);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void registeredRefinementAndSetCensusIsComplete(GameTestHelper helper) {
        long refinements = StreamSupport.stream(VampirismRegistries.REFINEMENTS.get().spliterator(), false).count();
        long sets = StreamSupport.stream(VampirismRegistries.REFINEMENT_SETS.get().spliterator(), false).count();
        helper.assertTrue(refinements == 47, "registered refinement census must remain 47; actual=" + refinements);
        helper.assertTrue(sets == 77, "registered set census must remain 77; actual=" + sets);
        for (IRefinementSet set : VampirismRegistries.REFINEMENT_SETS.get()) {
            helper.assertTrue(set.getRarity().weight > 0, "set has positive Forge rarity weight: " + RegUtil.id(set));
            helper.assertTrue(set.getColor() >= 0 && set.getColor() <= 0xFFFFFF,
                    "set color is a 24-bit RGB value: " + RegUtil.id(set));
            helper.assertTrue(!set.getRefinements().isEmpty(), "registered set is not empty: " + RegUtil.id(set));
            for (var supplier : set.getRefinements()) {
                helper.assertTrue(supplier != null && supplier.get() != null,
                        "registered set references a live refinement: " + RegUtil.id(set));
            }
        }
        System.out.println("[RF-CENSUS] refinements=" + refinements + " sets=" + sets);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void hunterWeaponTooltipColorsFactionAndLevelRequirementsIndependently(GameTestHelper helper) {
        ItemStack axe = new ItemStack(ModItems.HUNTER_AXE_NORMAL);
        int green = ChatFormatting.DARK_GREEN.getColor();
        int red = ChatFormatting.DARK_RED.getColor();

        assertHunterAxeTooltipColors(helper, axe, VReference.HUNTER_FACTION, 3, green, red,
                "under-level Hunter keeps faction green and level red");
        assertHunterAxeTooltipColors(helper, axe, VReference.HUNTER_FACTION, 4, green, green,
                "level 4 satisfies the normal Hunter axe requirement");
        assertHunterAxeTooltipColors(helper, axe, VReference.HUNTER_FACTION, 5, green, green,
                "level above 4 satisfies the normal Hunter axe requirement");
        assertHunterAxeTooltipColors(helper, axe, VReference.VAMPIRE_FACTION, 12, red, green,
                "wrong faction is independent of a satisfied Hunter level requirement");
        assertHunterAxeTooltipColors(helper, axe, VReference.VAMPIRE_FACTION, 3, red, red,
                "wrong faction and under-level state fail their own requirement lines");
        assertHunterAxeTooltipColors(helper, axe, null, 0, red, red,
                "no faction does not satisfy either requirement");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void hunterAxeServerAttackEnforcesFactionAndLevelBoundaries(GameTestHelper helper) {
        assertHunterAxeAttack(helper, VReference.HUNTER_FACTION, 3, false, "below level 4");
        assertHunterAxeAttack(helper, VReference.HUNTER_FACTION, 4, true, "at level 4");
        assertHunterAxeAttack(helper, VReference.HUNTER_FACTION, 5, true, "above level 4");
        assertHunterAxeAttack(helper, VReference.VAMPIRE_FACTION, 12, false, "wrong faction");
        assertHunterAxeAttack(helper, null, 0, false, "no faction");
        helper.succeed();
    }

    private static void assertHunterAxeTooltipColors(GameTestHelper helper, ItemStack axe,
                                                       de.teamlapen.vampirism.api.entity.factions.IPlayableFaction<?> faction,
                                                       int level, int expectedFactionColor, int expectedLevelColor,
                                                       String context) {
        ServerPlayer player = makeTooltipPlayer(helper, faction, level);
        ArrayList<Component> tooltip = new ArrayList<>();
        ((IFactionLevelItem<?>) ModItems.HUNTER_AXE_NORMAL).addFactionToolTips(
                axe, helper.getLevel(), tooltip, TooltipFlag.Default.NORMAL, player);
        helper.assertTrue(tooltip.size() >= 4, context + ": faction and level lines must both be present; lines=" + tooltip.size());
        int factionColor = tooltip.get(2).getStyle().getColor().getValue();
        int levelColor = tooltip.get(3).getStyle().getColor().getValue();
        helper.assertTrue(factionColor == expectedFactionColor,
                context + ": faction-line color expected=#" + Integer.toHexString(expectedFactionColor)
                        + " actual=#" + Integer.toHexString(factionColor));
        helper.assertTrue(levelColor == expectedLevelColor,
                context + ": level-line color expected=#" + Integer.toHexString(expectedLevelColor)
                        + " actual=#" + Integer.toHexString(levelColor));
    }

    private static void assertHunterAxeAttack(GameTestHelper helper,
                                               de.teamlapen.vampirism.api.entity.factions.IPlayableFaction<?> faction,
                                               int level, boolean shouldDamage, String context) {
        ServerPlayer player = makeTooltipPlayer(helper, faction, level);
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        Zombie target = EntityType.ZOMBIE.create(helper.getLevel());
        helper.assertTrue(target != null, context + ": registered Zombie entity must be creatable");
        target.moveTo(origin.getX() + 2.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D, 0.0F, 0.0F);
        helper.assertTrue(helper.getLevel().addFreshEntity(target), context + ": target must enter the test level");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.HUNTER_AXE_NORMAL));
        player.setOnGround(true);
        float before = target.getHealth();
        player.attack(target);
        float after = target.getHealth();
        helper.assertTrue(shouldDamage ? after < before : after == before,
                "authoritative Player.attack must " + (shouldDamage ? "allow" : "reject") + " normal Hunter axe "
                        + context + "; health=" + before + "->" + after);
    }

    private static ServerPlayer makeTooltipPlayer(GameTestHelper helper,
                                                    de.teamlapen.vampirism.api.entity.factions.IPlayableFaction<?> faction,
                                                    int level) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        player.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        player.getAbilities().instabuild = false;
        if (faction != null) {
            helper.assertTrue(FactionPlayerHandler.getOpt(player).orElseThrow().setFactionAndLevel(faction, level),
                    "test player must receive requested faction/level state");
        }
        return player;
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void refinementTintUsesRegisteredSetColorForAllAccessories(GameTestHelper helper) {
        Map<ResourceLocation, Integer> samples = Map.of(
                new ResourceLocation("vampirism", "freeze_duration"), 0x0bdfed,
                new ResourceLocation("vampirism", "regeneration"), 0xedbf0b,
                new ResourceLocation("vampirism", "teleport_distance"), 0x068755);
        Item[] items = {ModItems.AMULET, ModItems.RING, ModItems.OBI_BELT};
        for (Item item : items) {
            helper.assertTrue(!item.isValidRepairItem(new ItemStack(item), new ItemStack(net.minecraft.world.item.Items.IRON_INGOT)),
                    "Forge setNoRepair material behavior remains disabled for " + item);
            for (Map.Entry<ResourceLocation, Integer> sample : samples.entrySet()) {
                ItemStack stack = createAccessory(helper, item, sample.getKey());
                helper.assertTrue(RefinementItemColor.getColor(stack, 1) == sample.getValue(),
                        "layer 1 resolves the registered set color for " + item + " / " + sample.getKey());
                helper.assertTrue(RefinementItemColor.getColor(stack, 0) == 0xFFFFFF,
                        "layer 0 remains untinted for " + item);
            }
        }
        ItemStack unconfigured = new ItemStack(ModItems.AMULET);
        helper.assertTrue(RefinementItemColor.getColor(unconfigured, 1) == 0xFFFFFF,
                "default creative/search stack uses Forge white fallback");
        ItemStack unknown = new ItemStack(ModItems.RING);
        unknown.getOrCreateTag().putString("refinement_set", "vampirism:unregistered_refinement_set");
        helper.assertTrue(RefinementItemColor.getColor(unknown, 1) == 0xFFFFFF,
                "unknown set falls back to white");
        ItemStack malformed = new ItemStack(ModItems.OBI_BELT);
        malformed.getOrCreateTag().putString("refinement_set", "not a valid id");
        helper.assertTrue(RefinementItemColor.getColor(malformed, 1) == 0xFFFFFF,
                "malformed legacy set falls back to white");
        helper.assertTrue(RefinementItemColor.getColor(new ItemStack(net.minecraft.world.item.Items.STICK), 1) == 0xFFFFFF,
                "unrelated item remains white");
        helper.assertTrue(RefinementItemColor.getColor(unconfigured, 7) == 0xFFFFFF,
                "unknown tint index remains white");
        System.out.println("[RF-TINT] items=amulet,ring,obi_belt sets=freeze_duration,regeneration,teleport_distance providerLogic=verified");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void vampireDeathWearHonorsUnbreakingAndPreservesStackNbt(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        ItemStack accessory = createAccessory(helper, ModItems.AMULET, TEST_SET);
        EnchantmentHelper.setEnchantments(Map.of(Enchantments.UNBREAKING, 1), accessory);
        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(accessory), "registered Vampire accessory equips");
        ItemStack stored = vampire.getSkillHandler().getRefinementItems().get(IRefinementItem.AccessorySlotType.AMULET.getSlot());
        ServerLivingEntityEvents.AFTER_DEATH.invoker().afterDeath(owner, owner.damageSources().generic());
        int weight = RegUtil.getRefinementSet(TEST_SET).getRarity().weight;
        int baseMin = 40 + (weight - 1) * 10;
        int min = (int) (baseMin * 0.8f);
        int max = (int) ((baseMin + 59) * 0.8f);
        helper.assertTrue(stored.getDamageValue() >= min && stored.getDamageValue() <= max,
                "Unbreaking I uses the ported Forge wear reduction range; actual=" + stored.getDamageValue()
                        + " expected=" + min + ".." + max);

        stored.setHoverName(Component.literal("Persistent charm"));
        stored.getOrCreateTag().putString("fixture_extension", "preserve-me");
        SkillHandler<?> skillHandler = (SkillHandler<?>) vampire.getSkillHandler();
        CompoundTag saved = new CompoundTag();
        skillHandler.saveToNbt(saved);
        skillHandler.loadFromNbt(saved.copy());
        ItemStack reloaded = vampire.getSkillHandler().getRefinementItems().get(IRefinementItem.AccessorySlotType.AMULET.getSlot());
        helper.assertTrue(reloaded.getDamageValue() == stored.getDamageValue(), "component serialization preserves damage");
        helper.assertTrue(TEST_SET.toString().equals(reloaded.getTag().getString("refinement_set")), "component serialization preserves set ID");
        helper.assertTrue(EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, reloaded) == 1,
                "component serialization preserves Unbreaking");
        helper.assertTrue(reloaded.getHoverName().getString().equals("Persistent charm"), "component serialization preserves custom name");
        helper.assertTrue("preserve-me".equals(reloaded.getTag().getString("fixture_extension")), "component serialization preserves extension NBT");
        System.out.println("[RF-NBT] damage=" + reloaded.getDamageValue() + " set=" + reloaded.getTag().getString("refinement_set")
                + " unbreaking=1 name=" + reloaded.getHoverName().getString() + " extension=preserve-me");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void brokenVampireRefinementClearsItsActiveBonus(GameTestHelper helper) {
        ServerPlayer owner = createVampireOwner(helper);
        VampirePlayer vampire = (VampirePlayer) VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        ItemStack accessory = createAccessory(helper, ModItems.AMULET,
                new ResourceLocation("vampirism", "armor1"));
        accessory.setDamageValue(450);
        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(accessory), "armor refinement equips before break");
        double armorBefore = owner.getAttribute(Attributes.ARMOR).getValue();
        helper.assertTrue(vampire.getSkillHandler().isRefinementEquipped(ModRefinements.ARMOR1.get()),
                "equipped refinement is active before wear");

        ServerLivingEntityEvents.AFTER_DEATH.invoker().afterDeath(owner, owner.damageSources().generic());

        ItemStack broken = vampire.getSkillHandler().getRefinementItems().get(IRefinementItem.AccessorySlotType.AMULET.getSlot());
        double armorAfter = owner.getAttribute(Attributes.ARMOR).getValue();
        System.out.println("[RF-BREAK] itemEmpty=" + broken.isEmpty() + " active="
                + vampire.getSkillHandler().isRefinementEquipped(ModRefinements.ARMOR1.get())
                + " armorBefore=" + armorBefore + " armorAfter=" + armorAfter);
        helper.assertTrue(broken.isEmpty(), "wear past 500 durability breaks the stored item");
        helper.assertTrue(!vampire.getSkillHandler().isRefinementEquipped(ModRefinements.ARMOR1.get()),
                "broken item must not remain in the active refinement set");
        helper.assertTrue(Math.abs(armorAfter - armorBefore + 0.3) < 0.0001,
                "breaking refinement removes its 0.3 armor modifier");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void teleportRefinementExtendsRangeAndShortensCooldown(GameTestHelper helper) {
        int previousDistance = VampirismConfig.BALANCE.vaTeleportMaxDistance.get().intValue();
        int previousCooldown = VampirismConfig.BALANCE.vaTeleportCooldown.get();
        try {
            VampirismConfig.BALANCE.vaTeleportMaxDistance.set(5.0);
            VampirismConfig.BALANCE.vaTeleportCooldown.set(7);

            BlockPos source = helper.absolutePos(new BlockPos(2, 1, 2));
            ServerLevel level = helper.getLevel();
            level.setBlock(source.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(source.offset(0, 1, 7), Blocks.STONE.defaultBlockState(), 3);
            ServerPlayer owner = createVampireOwner(helper);
            owner.setPos(source.getX() + 0.5D, source.getY(), source.getZ() + 0.5D);
            owner.setYRot(0.0F);
            owner.setXRot(0.0F);
            owner.yRotO = 0.0F;
            owner.xRotO = 0.0F;
            owner.xo = owner.getX();
            owner.yo = owner.getY();
            owner.zo = owner.getZ();
            IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
            var action = (de.teamlapen.vampirism.entity.player.vampire.actions.TeleportVampireAction) VampireActions.TELEPORT;
            ItemStack accessory = createAccessory(helper, ModItems.AMULET,
                    new ResourceLocation("vampirism", "teleport_distance"));
            helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(accessory),
                    "Teleport Distance accessory must equip through the registered skill handler");

            int cooldown = action.getCooldown(vampire);
            Vec3 before = owner.position();
            boolean activated = action.activate(vampire, new ActionHandler.ActivationContext());
            Vec3 after = owner.position();
            System.out.println("[RF-TELEPORT] baseRange=5 refinedRange=7 cooldown=" + cooldown
                    + " activated=" + activated + " before=" + before + " after=" + after);
            helper.assertTrue(cooldown == 70,
                    "Forge halves the configured 7-second teleport cooldown to 70 ticks; actual=" + cooldown);
            helper.assertTrue(activated && after.distanceTo(before) > 6.0D,
                    "the equipped set must extend the actual action ray from 5 to 7 blocks");
            helper.succeed();
        } finally {
            VampirismConfig.BALANCE.vaTeleportMaxDistance.set((double) previousDistance);
            VampirismConfig.BALANCE.vaTeleportCooldown.set(previousCooldown);
        }
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void darkBloodRefinementsAffectRegisteredProjectiles(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(2, 1, 2));
        ServerPlayer owner = createVampireOwner(helper);
        owner.setPos(source.getX() + 0.5D, source.getY(), source.getZ() + 0.5D);
        owner.setYRot(0.0F);
        owner.setXRot(0.0F);
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(createAccessory(helper, ModItems.AMULET,
                        new ResourceLocation("vampirism", "dark_blood_projectile_damage"))),
                "damage set equips on an amulet through production storage");
        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(createAccessory(helper, ModItems.RING,
                        new ResourceLocation("vampirism", "dark_blood_projectile"))),
                "penetration/multi-shot ring set equips in its Forge-restricted slot");
        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(createAccessory(helper, ModItems.OBI_BELT,
                        new ResourceLocation("vampirism", "dark_blood_projectile_speed"))),
                "speed set equips on the belt through production storage");

        vampire.getActionHandler().unlockActions(java.util.List.of(VampireActions.DARK_BLOOD_PROJECTILE));
        var activation = vampire.getActionHandler().toggleAction(VampireActions.DARK_BLOOD_PROJECTILE,
                new ActionHandler.ActivationContext());
        AABB area = new AABB(source).inflate(5.0D);
        var projectiles = level.getEntitiesOfClass(DarkBloodProjectileEntity.class, area,
                projectile -> projectile.getOwner() == owner);
        System.out.println("[RF-DARK-BLOOD] result=" + activation + " count=" + projectiles.size()
                + " expected=3 damage=9 indirect=4.5 speed=1.4 penetration=true");
        helper.assertTrue(activation == de.teamlapen.vampirism.api.entity.player.actions.IAction.PERM.ALLOWED,
                "registered action handler must invoke the Vampire projectile action");
        helper.assertTrue(projectiles.size() == 3,
                "multi-shot must create the primary and two side projectiles; actual=" + projectiles.size());
        for (DarkBloodProjectileEntity projectile : projectiles) {
            CompoundTag saved = projectile.saveWithoutId(new CompoundTag());
            helper.assertTrue(Math.abs(saved.getFloat("direct_damage") - 9.0F) < 0.001F
                            && Math.abs(saved.getFloat("indirect_damage") - 4.5F) < 0.001F,
                    "damage refinement scales Forge base 6/3 damage by 1.5; actual=" + saved);
            helper.assertTrue(Math.abs(saved.getFloat("motion_factor") - 1.4F) < 0.001F,
                    "speed refinement uses Forge motion factor 1.4; actual=" + saved.getFloat("motion_factor"));
            helper.assertTrue(saved.getBoolean("gothrough"),
                    "penetration refinement sets the actual projectile pass-through state");
        }
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void darkBloodAoeRefinementUsesConfiguredCooldownAndRadius(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(new BlockPos(2, 1, 2));
        ServerPlayer owner = createVampireOwner(helper);
        owner.setPos(source.getX() + 0.5D, source.getY(), source.getZ() + 0.5D);
        owner.setYRot(0.0F);
        owner.setXRot(0.0F);
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(createAccessory(helper, ModItems.RING,
                        new ResourceLocation("vampirism", "dark_blood_projectile_aoe"))),
                "AOE set equips on its ring-restricted slot");

        LivingEntity target = EntityType.ZOMBIE.create(level);
        target.moveTo(owner.getX(), owner.getY(), owner.getZ() + 2.0D, 0.0F, 0.0F);
        helper.assertTrue(level.addFreshEntity(target), "AOE target enters the actual GameTest level");
        LivingEntity outside = EntityType.ZOMBIE.create(level);
        outside.moveTo(owner.getX(), owner.getY(), owner.getZ() + 6.0D, 0.0F, 0.0F);
        helper.assertTrue(level.addFreshEntity(outside), "outside-radius control enters the actual GameTest level");
        float targetBefore = target.getHealth();
        float outsideBefore = outside.getHealth();

        vampire.getActionHandler().unlockActions(java.util.List.of(VampireActions.DARK_BLOOD_PROJECTILE));
        var activation = vampire.getActionHandler().toggleAction(VampireActions.DARK_BLOOD_PROJECTILE,
                new ActionHandler.ActivationContext());
        int expectedCooldown = (int) (VampirismConfig.BALANCE.vaDarkBloodProjectileCooldown.get()
                * 20 * 2.0D);
        System.out.println("[RF-DARK-BLOOD-AOE] result=" + activation + " target=" + targetBefore + "->"
                + target.getHealth() + " outside=" + outsideBefore + "->" + outside.getHealth()
                + " cooldown=" + expectedCooldown);
        helper.assertTrue(activation == de.teamlapen.vampirism.api.entity.player.actions.IAction.PERM.ALLOWED,
                "registered action handler must activate AOE mode");
        helper.assertTrue(target.getHealth() < targetBefore && outside.getHealth() == outsideBefore,
                "the configured squared radius 16 damages a target inside four blocks and preserves the outside control");
        helper.assertTrue(VampireActions.DARK_BLOOD_PROJECTILE.getCooldown(vampire) == expectedCooldown,
                "AOE refinement applies its Forge cooldown multiplier; actual="
                        + VampireActions.DARK_BLOOD_PROJECTILE.getCooldown(vampire) + " expected=" + expectedCooldown);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 120)
    public void swordFinisherRefinementRaisesExecutionThreshold(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = createVampireOwner(helper);
        IVampirePlayer vampire = VampirismComponentKeys.VAMPIRE_PLAYER.get(owner);
        vampire.getSkillHandler().enableSkill(VampireSkills.SWORD_FINISHER);
        var sword = (VampirismVampireSwordItem) ModItems.HEART_SEEKER_NORMAL;
        ItemStack weapon = new ItemStack(sword);
        LivingEntity baseTarget = EntityType.ZOMBIE.create(level);
        baseTarget.moveTo(owner.getX() + 3.0D, owner.getY(), owner.getZ(), 0.0F, 0.0F);
        helper.assertTrue(level.addFreshEntity(baseTarget), "base-threshold negative control enters the world");
        baseTarget.setHealth(7.0F);
        sword.hurtEnemy(weapon, baseTarget, owner);
        float baseAfter = baseTarget.getHealth();

        helper.assertTrue(vampire.getSkillHandler().equipRefinementItem(createAccessory(helper, ModItems.AMULET,
                        new ResourceLocation("vampirism", "sword_finisher"))),
                "Sword Finisher set equips on the registered amulet slot");
        LivingEntity refinedTarget = EntityType.ZOMBIE.create(level);
        refinedTarget.moveTo(owner.getX() + 5.0D, owner.getY(), owner.getZ(), 0.0F, 0.0F);
        helper.assertTrue(level.addFreshEntity(refinedTarget), "refined-threshold target enters the world");
        // 6.25/20 is above the base 25% threshold but within the refined 31.25% threshold.
        refinedTarget.setHealth(6.25F);
        sword.hurtEnemy(weapon, refinedTarget, owner);
        System.out.println("[RF-SWORD-FINISHER] maxHealth=20 baseTargetHealth=7 refinedTargetHealth=6.25 baseAfter=" + baseAfter
                + " refinedAfter=" + refinedTarget.getHealth() + " threshold=0.25->0.3125");
        helper.assertTrue(baseAfter == 7.0F,
                "without the set, 7/20 health is above the Forge 25% finish threshold");
        helper.assertTrue(!refinedTarget.isAlive() || refinedTarget.getHealth() <= 0.0F,
                "the registered set raises the finisher threshold to 31.25% and kills the 6.25/20 target");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void craftingRepairRecipeRejectsRefinementItems(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        CraftingMenu menu = new CraftingMenu(0, owner.getInventory());
        TransientCraftingContainer grid = new TransientCraftingContainer(menu, 2, 2);
        ItemStack first = damagedAccessory(helper, ModItems.AMULET, 300);
        ItemStack second = damagedAccessory(helper, ModItems.AMULET, 350);
        grid.setItem(0, first);
        grid.setItem(1, second);

        RepairItemRecipe recipe = new RepairItemRecipe(new ResourceLocation("vampirism", "refinement_repair_probe"),
                CraftingBookCategory.MISC);
        boolean matches = recipe.matches(grid, helper.getLevel());
        ItemStack assembled = recipe.assemble(grid, helper.getLevel().registryAccess());
        System.out.println("[RF-REPAIR-CRAFT] matches=" + matches + " assembled=" + assembled
                + " inputDamage=" + first.getDamageValue() + "," + second.getDamageValue());
        helper.assertTrue(!matches && assembled.isEmpty(),
                "Forge Item.Properties.setNoRepair makes RepairItemRecipe reject refinement stacks");

        TransientCraftingContainer vanillaGrid = new TransientCraftingContainer(menu, 2, 2);
        ItemStack vanillaFirst = new ItemStack(Items.IRON_SWORD);
        ItemStack vanillaSecond = new ItemStack(Items.IRON_SWORD);
        vanillaFirst.setDamageValue(300);
        vanillaSecond.setDamageValue(350);
        vanillaGrid.setItem(0, vanillaFirst);
        vanillaGrid.setItem(1, vanillaSecond);
        helper.assertTrue(recipe.matches(vanillaGrid, helper.getLevel())
                        && !recipe.assemble(vanillaGrid, helper.getLevel().registryAccess()).isEmpty(),
                "the bounded no-repair adapter must preserve vanilla iron-sword repair crafting");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void grindstoneDoesNotRepairRefinementItems(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        GrindstoneMenu menu = new GrindstoneMenu(0, owner.getInventory(), ContainerLevelAccess.NULL);
        ItemStack first = damagedAccessory(helper, ModItems.RING, 300);
        ItemStack second = damagedAccessory(helper, ModItems.RING, 350);
        menu.getSlot(0).set(first);
        menu.getSlot(1).set(second);
        menu.slotsChanged(menu.getSlot(0).container);

        ItemStack result = menu.getSlot(2).getItem().copy();
        GrindstoneMenu vanillaMenu = new GrindstoneMenu(1, owner.getInventory(), ContainerLevelAccess.NULL);
        ItemStack swordFirst = new ItemStack(Items.IRON_SWORD);
        ItemStack swordSecond = new ItemStack(Items.IRON_SWORD);
        // Keep both control stacks inside an iron sword's 250-point durability range.
        swordFirst.setDamageValue(100);
        swordSecond.setDamageValue(150);
        vanillaMenu.getSlot(0).set(swordFirst);
        vanillaMenu.getSlot(1).set(swordSecond);
        vanillaMenu.slotsChanged(vanillaMenu.getSlot(0).container);
        ItemStack vanillaResult = vanillaMenu.getSlot(2).getItem().copy();

        GrindstoneMenu stripMenu = new GrindstoneMenu(2, owner.getInventory(), ContainerLevelAccess.NULL);
        ItemStack enchanted = damagedAccessory(helper, ModItems.RING, 100);
        EnchantmentHelper.setEnchantments(Map.of(Enchantments.UNBREAKING, 1), enchanted);
        stripMenu.getSlot(0).set(enchanted);
        stripMenu.slotsChanged(stripMenu.getSlot(0).container);
        ItemStack stripped = stripMenu.getSlot(2).getItem().copy();
        System.out.println("[RF-REPAIR-GRINDSTONE] result=" + result + " damage="
                + (result.isEmpty() ? -1 : result.getDamageValue()) + " vanillaResult=" + vanillaResult
                + " stripResult=" + stripped + " stripDamage=" + (stripped.isEmpty() ? -1 : stripped.getDamageValue()));
        helper.assertTrue(result.isEmpty(),
                "Forge setNoRepair prevents the grindstone's two-item durability repair result");
        helper.assertTrue(!vanillaResult.isEmpty() && vanillaResult.getDamageValue() < 100,
                "the no-repair gate must preserve ordinary vanilla grindstone repair");
        helper.assertTrue(!stripped.isEmpty()
                        && EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, stripped) == 0
                        && stripped.getDamageValue() == 100,
                "the Forge no-repair property blocks repair without disabling single-item enchantment stripping");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void refinementEnchantingContractLimitsAnvilBooksToUnbreaking(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        owner.getAbilities().instabuild = false;
        ItemStack refinement = damagedAccessory(helper, ModItems.AMULET, 100);
        ItemStack mendingBook = EnchantedBookItem.createForEnchantment(
                new EnchantmentInstance(Enchantments.MENDING, 1));
        ItemStack unbreakingBook = EnchantedBookItem.createForEnchantment(
                new EnchantmentInstance(Enchantments.UNBREAKING, 1));

        AnvilMenu mendingMenu = new AnvilMenu(0, owner.getInventory(), ContainerLevelAccess.NULL);
        mendingMenu.getSlot(0).set(refinement.copy());
        mendingMenu.getSlot(1).set(mendingBook.copy());
        System.out.println("[RF-ENCHANT-ANVIL-INPUT] target=" + mendingMenu.getSlot(0).getItem()
                + " targetRefinement=" + (mendingMenu.getSlot(0).getItem().getItem() instanceof RefinementItem)
                + " targetMendingCanEnchant=" + Enchantments.MENDING.canEnchant(mendingMenu.getSlot(0).getItem())
                + " book=" + mendingMenu.getSlot(1).getItem()
                + " bookMending=" + EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MENDING,
                mendingMenu.getSlot(1).getItem()));
        mendingMenu.createResult();
        ItemStack mendingResult = mendingMenu.getSlot(2).getItem().copy();

        AnvilMenu unbreakingMenu = new AnvilMenu(1, owner.getInventory(), ContainerLevelAccess.NULL);
        unbreakingMenu.getSlot(0).set(refinement.copy());
        unbreakingMenu.getSlot(1).set(unbreakingBook.copy());
        unbreakingMenu.createResult();
        ItemStack unbreakingResult = unbreakingMenu.getSlot(2).getItem().copy();

        owner.getAbilities().instabuild = true;
        AnvilMenu creativeMendingMenu = new AnvilMenu(2, owner.getInventory(), ContainerLevelAccess.NULL);
        creativeMendingMenu.getSlot(0).set(refinement.copy());
        creativeMendingMenu.getSlot(1).set(mendingBook.copy());
        creativeMendingMenu.createResult();
        ItemStack creativeMendingResult = creativeMendingMenu.getSlot(2).getItem().copy();

        EnchantmentMenuProbe tableProbe = probeEnchantingTable(owner, helper);
        int mendingLevel = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MENDING, mendingResult);
        int unbreakingLevel = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, unbreakingResult);
        int creativeMendingLevel = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.MENDING, creativeMendingResult);
        System.out.println("[RF-ENCHANT] unbreakingCanEnchant=" + Enchantments.UNBREAKING.canEnchant(refinement)
                + " mendingCanEnchant=" + Enchantments.MENDING.canEnchant(refinement)
                + " mendingAnvil=" + mendingResult + " unbreakingAnvil=" + unbreakingResult
                + " survivalMendingLevel=" + mendingLevel + " resultUnbreakingLevel=" + unbreakingLevel
                + " creativeMending=" + creativeMendingResult + " creativeMendingLevel=" + creativeMendingLevel
                + " itemEnchantability=" + ModItems.AMULET.getEnchantmentValue()
                + " tableCosts=" + tableProbe.costs());

        helper.assertTrue(Enchantments.UNBREAKING.canEnchant(refinement),
                "Forge canApplyAtEnchantingTable explicitly permits Unbreaking");
        helper.assertTrue(!Enchantments.MENDING.canEnchant(refinement),
                "Forge's RefinementItem policy does not permit Mending on its enchantment path");
        helper.assertTrue(mendingResult.isEmpty(),
                "the survival anvil rejects Mending under Forge's canApplyAtEnchantingTable compatibility path");
        helper.assertTrue(!unbreakingResult.isEmpty() && unbreakingLevel == 1,
                "Forge anvil compatibility accepts Unbreaking books for refinements");
        helper.assertTrue(!creativeMendingResult.isEmpty() && creativeMendingLevel == 1,
                "Forge preserves vanilla creative anvil bypass for Mending books");
        helper.assertTrue(ModItems.AMULET.getEnchantmentValue() == 0
                        && tableProbe.costs().stream().allMatch(cost -> cost == 0),
                "the registered production item has zero enchantability, so the real table menu offers no enchantment");
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, timeoutTicks = 100)
    public void anvilRepairPathsRemainForgeSpecific(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        AnvilMenu materialRepair = new AnvilMenu(0, owner.getInventory(), ContainerLevelAccess.NULL);
        materialRepair.getSlot(0).set(damagedAccessory(helper, ModItems.OBI_BELT, 300));
        materialRepair.getSlot(1).set(new ItemStack(Items.IRON_INGOT));
        materialRepair.createResult();
        ItemStack materialResult = materialRepair.getSlot(2).getItem().copy();

        AnvilMenu sameItemRepair = new AnvilMenu(1, owner.getInventory(), ContainerLevelAccess.NULL);
        sameItemRepair.getSlot(0).set(damagedAccessory(helper, ModItems.OBI_BELT, 300));
        sameItemRepair.getSlot(1).set(damagedAccessory(helper, ModItems.OBI_BELT, 350));
        sameItemRepair.createResult();
        ItemStack sameItemResult = sameItemRepair.getSlot(2).getItem().copy();

        System.out.println("[RF-REPAIR-ANVIL] materialResult=" + materialResult + " sameItemResult="
                + sameItemResult + " sameItemDamage=" + (sameItemResult.isEmpty() ? -1 : sameItemResult.getDamageValue()));
        helper.assertTrue(materialResult.isEmpty(),
                "the Forge RefinementItem repair material predicate rejects anvil material repair");
        helper.assertTrue(!sameItemResult.isEmpty() && sameItemResult.getDamageValue() < 300,
                "pinned Forge AnvilMenu has no isRepairable gate on vanilla same-item combining; preserve that path");
        helper.succeed();
    }

    private static ItemStack damagedAccessory(GameTestHelper helper, Item item, int damage) {
        ItemStack stack = createAccessory(helper, item, TEST_SET);
        stack.setDamageValue(damage);
        return stack;
    }

    private static EnchantmentMenuProbe probeEnchantingTable(ServerPlayer owner, GameTestHelper helper) {
        net.minecraft.world.inventory.EnchantmentMenu menu = new net.minecraft.world.inventory.EnchantmentMenu(
                2, owner.getInventory(), ContainerLevelAccess.NULL);
        menu.getSlot(0).set(new ItemStack(ModItems.AMULET));
        menu.getSlot(1).set(new ItemStack(Items.LAPIS_LAZULI, 3));
        menu.slotsChanged(menu.getSlot(0).container);
        return new EnchantmentMenuProbe(java.util.Arrays.stream(menu.costs).boxed().toList());
    }

    private record EnchantmentMenuProbe(java.util.List<Integer> costs) {}

    private static ServerPlayer createVampireOwner(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(FactionPlayerHandler.getOpt(owner).orElseThrow()
                        .setFactionAndLevel(VReference.VAMPIRE_FACTION, 1),
                "fixture owner must join the registered Vampire faction");
        return owner;
    }

    private static ItemStack createAccessory(GameTestHelper helper, Item item, ResourceLocation setId) {
        ItemStack accessory = new ItemStack(item);
        IRefinementItem refinementItem = (IRefinementItem) item;
        IRefinementSet set = RegUtil.getRefinementSet(setId);
        helper.assertTrue(set != null && refinementItem.applyRefinementSet(accessory, set),
                "registered set " + setId + " must apply to " + item);
        return accessory;
    }
}
