package net.minecraft.world.entity.animal;

import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.entity.IExtendedCreatureVampirism;
import de.teamlapen.vampirism.api.entity.convertible.IConvertedCreature;
import de.teamlapen.vampirism.api.entity.convertible.ICurableConvertedCreature;
import de.teamlapen.vampirism.core.ModAttributes;
import de.teamlapen.vampirism.core.ModEntities;
import de.teamlapen.vampirism.entity.converted.ConvertedCreatureEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedDonkeyEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedFoxEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedGoatEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedHorseEntity;
import de.teamlapen.vampirism.entity.converted.ConvertedMuleEntity;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Donkey;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Mule;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Production conversion, vanilla family state, and registered-type reload coverage. */
public final class ConvertedAnimalVariantsGameTest {
    private static final UUID FOX_TRUSTED_ONE = UUID.fromString("62008e48-630a-4f3a-a2c2-29a2919714ef");
    private static final UUID FOX_TRUSTED_TWO = UUID.fromString("0861b1fd-b14c-43c7-b34d-09a20e29b7a3");
    private static final List<net.minecraft.world.item.Item> CARGO_ITEMS = List.of(
            Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.IRON_INGOT, Items.COPPER_INGOT,
            Items.REDSTONE, Items.LAPIS_LAZULI, Items.COAL, Items.QUARTZ, Items.AMETHYST_SHARD,
            Items.ARROW, Items.FEATHER, Items.BOOK, Items.APPLE, Items.BREAD);

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_registry", timeoutTicks = 120)
    public void registeredForgeVariantIdsHaveLivingAttributes(GameTestHelper helper) {
        assertRegistered(helper, ModEntities.CONVERTED_HORSE, "converted_horse", ConvertedHorseEntity.class);
        assertRegistered(helper, ModEntities.CONVERTED_DONKEY, "converted_donkey", ConvertedDonkeyEntity.class);
        assertRegistered(helper, ModEntities.CONVERTED_MULE, "converted_mule", ConvertedMuleEntity.class);
        assertRegistered(helper, ModEntities.CONVERTED_FOX, "converted_fox", ConvertedFoxEntity.class);
        assertRegistered(helper, ModEntities.CONVERTED_GOAT, "converted_goat", ConvertedGoatEntity.class);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_horse", timeoutTicks = 180)
    public void horseConversionPreservesTameVariantAgeSaddleArmorAndSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        Horse source = addSource(helper, level, EntityType.HORSE, pos(helper, 2, 1, 2));
        source.setVariant(net.minecraft.world.entity.animal.horse.Variant.BLACK);
        source.setTamed(true);
        Player owner = helper.makeMockSurvivalPlayer();
        UUID ownerId = owner.getUUID();
        source.setOwnerUUID(ownerId);
        owner.setPos(source.position());
        equipThroughInteraction(helper, source, owner, Items.SADDLE, 400 + AbstractHorse.INV_SLOT_SADDLE);
        equipThroughInteraction(helper, source, owner, Items.DIAMOND_HORSE_ARMOR, 400 + AbstractHorse.INV_SLOT_ARMOR);
        // Vanilla refuses saddle/armor insertion while young; preserve an already equipped adult's later age state.
        source.setAge(-12000);

        PathfinderMob replacement = convert(helper, source, ModEntities.CONVERTED_HORSE);
        helper.assertTrue(replacement instanceof ConvertedHorseEntity, "Horse must become its dedicated Horse subclass");
        ConvertedHorseEntity horse = (ConvertedHorseEntity) replacement;
        assertHorseState(helper, horse, true, ownerId);
        assertConversionHealthAndBlood(helper, horse);
        horse.setAge(0);
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        InteractionResult rideResult = horse.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(rideResult.consumesAction() && horse.getControllingPassenger() == owner,
                "tamed converted Horse must retain vanilla owner mounting behavior");
        owner.stopRiding();
        owner.remove(Entity.RemovalReason.DISCARDED);
        horse.setAge(-12000);
        assertReload(helper, level, horse, ConvertedHorseEntity.class,
                loaded -> assertHorseState(helper, loaded, false, ownerId));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_donkey", timeoutTicks = 180)
    public void donkeyConversionPreservesTameChestInventoryAndSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        Donkey source = addSource(helper, level, EntityType.DONKEY, pos(helper, 2, 1, 2));
        source.setTamed(true);
        Player owner = helper.makeMockSurvivalPlayer();
        UUID ownerId = owner.getUUID();
        source.setOwnerUUID(ownerId);
        owner.setPos(source.position());
        equipThroughInteraction(helper, source, owner, Items.SADDLE, 400 + AbstractHorse.INV_SLOT_SADDLE);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST));
        InteractionResult chestResult = source.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(chestResult.consumesAction() && source.hasChest(),
                "the registered Donkey must equip and initialize its cargo chest through vanilla interaction");
        fillChestedInventory(helper, source);
        owner.remove(Entity.RemovalReason.DISCARDED);
        source.setAge(-12000);

        PathfinderMob replacement = convert(helper, source, ModEntities.CONVERTED_DONKEY);
        helper.assertTrue(replacement instanceof ConvertedDonkeyEntity, "Donkey must become its dedicated Donkey subclass");
        ConvertedDonkeyEntity donkey = (ConvertedDonkeyEntity) replacement;
        assertChestedHorseState(helper, donkey, true, ownerId);
        assertConversionHealthAndBlood(helper, donkey);
        assertReload(helper, level, donkey, ConvertedDonkeyEntity.class,
                loaded -> assertChestedHorseState(helper, loaded, false, ownerId));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_mule", timeoutTicks = 180)
    public void muleConversionPreservesTameChestInventoryAndSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        Mule source = addSource(helper, level, EntityType.MULE, pos(helper, 2, 1, 2));
        source.setTamed(true);
        Player owner = helper.makeMockSurvivalPlayer();
        UUID ownerId = owner.getUUID();
        source.setOwnerUUID(ownerId);
        owner.setPos(source.position());
        equipThroughInteraction(helper, source, owner, Items.SADDLE, 400 + AbstractHorse.INV_SLOT_SADDLE);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST));
        InteractionResult chestResult = source.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(chestResult.consumesAction() && source.hasChest(),
                "the registered Mule must equip and initialize its cargo chest through vanilla interaction");
        fillChestedInventory(helper, source);
        source.setAge(-12000);

        PathfinderMob replacement = convert(helper, source, ModEntities.CONVERTED_MULE);
        helper.assertTrue(replacement instanceof ConvertedMuleEntity, "Mule must become its dedicated Mule subclass");
        ConvertedMuleEntity mule = (ConvertedMuleEntity) replacement;
        assertChestedHorseState(helper, mule, true, ownerId);
        assertConversionHealthAndBlood(helper, mule);
        mule.setAge(0);
        Horse mate = EntityType.HORSE.create(level);
        helper.assertTrue(mate != null, "Mule breeding negative control must create a Horse mate");
        if (mate != null) {
            mule.setInLove(owner);
            mate.setInLove(owner);
            helper.assertTrue(!mule.canMate(mate), "converted Mule must retain vanilla Mule non-breeding restriction");
            mate.discard();
        }
        owner.remove(Entity.RemovalReason.DISCARDED);
        mule.setAge(-12000);
        assertReload(helper, level, mule, ConvertedMuleEntity.class,
                loaded -> assertChestedHorseState(helper, loaded, false, ownerId));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_fox", timeoutTicks = 180)
    public void foxConversionPreservesVariantTrustHeldItemAndSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        Fox source = addSource(helper, level, EntityType.FOX, pos(helper, 2, 1, 2));
        source.setVariant(Fox.Type.SNOW);
        source.addTrustedUUID(FOX_TRUSTED_ONE);
        source.addTrustedUUID(FOX_TRUSTED_TWO);
        source.setSitting(true);
        source.setIsCrouching(true);
        source.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.EMERALD, 3));

        PathfinderMob replacement = convert(helper, source, ModEntities.CONVERTED_FOX);
        helper.assertTrue(replacement instanceof ConvertedFoxEntity, "Fox must become its dedicated Fox subclass");
        ConvertedFoxEntity fox = (ConvertedFoxEntity) replacement;
        assertFoxState(helper, fox, true);
        assertConversionHealthAndBlood(helper, fox);
        assertReload(helper, level, fox, ConvertedFoxEntity.class,
                loaded -> assertFoxState(helper, loaded, false));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_goat", timeoutTicks = 180)
    public void goatConversionPreservesScreamingHornsAgeAndSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        Goat source = addSource(helper, level, EntityType.GOAT, pos(helper, 2, 1, 2));
        source.setAge(-12000);
        source.setScreamingGoat(true);
        source.addHorns();

        PathfinderMob replacement = convert(helper, source, ModEntities.CONVERTED_GOAT);
        helper.assertTrue(replacement instanceof ConvertedGoatEntity, "Goat must become its dedicated Goat subclass");
        ConvertedGoatEntity goat = (ConvertedGoatEntity) replacement;
        assertGoatState(helper, goat, true);
        assertConversionHealthAndBlood(helper, goat);
        assertReload(helper, level, goat, ConvertedGoatEntity.class,
                loaded -> assertGoatState(helper, loaded, false));
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_goat_milk", timeoutTicks = 120)
    public void adultConvertedGoatRetainsVanillaMilkingAndHornBehavior(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        Goat source = addSource(helper, level, EntityType.GOAT, pos(helper, 2, 1, 2));
        source.setAge(0);
        source.setScreamingGoat(true);
        source.addHorns();
        ConvertedGoatEntity goat = (ConvertedGoatEntity) convert(helper, source, ModEntities.CONVERTED_GOAT);
        helper.assertTrue(!goat.isBaby() && goat.isScreamingGoat()
                        && goat.hasLeftHorn() && goat.hasRightHorn(),
                "adult converted Goat must retain its age, screaming variant and horns");

        Player milker = helper.makeMockSurvivalPlayer();
        milker.setPos(goat.position());
        milker.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        InteractionResult milkResult = goat.mobInteract(milker, InteractionHand.MAIN_HAND);
        helper.assertTrue(milkResult.consumesAction()
                        && milker.getItemInHand(InteractionHand.MAIN_HAND).is(Items.MILK_BUCKET),
                "adult converted Goat must retain vanilla milk-bucket interaction");
        helper.assertTrue(goat.hasLeftHorn() && goat.hasRightHorn(),
                "vanilla milking must not remove Goat horns");
        milker.remove(Entity.RemovalReason.DISCARDED);
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_negative", timeoutTicks = 120)
    public void ineligibleCreatureAndRepeatedConversionDoNotCreateDuplicates(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        PathfinderMob zombie = addSource(helper, level, EntityType.ZOMBIE, pos(helper, 2, 1, 2));
        helper.assertTrue(level.addFreshEntity(zombie), "negative-control Zombie must be in the live server level");
        UUID zombieId = zombie.getUUID();
        IExtendedCreatureVampirism zombieData = VampirismAPI.getExtendedCreatureVampirism(zombie).orElse(null);
        helper.assertTrue(zombieData != null && !zombieData.canBecomeVampire(),
                "Zombie negative control must have a production extension component but be ineligible");
        helper.assertTrue(zombieData.makeVampire() == null && zombie.isAlive() && level.getEntity(zombieId) == zombie,
                "ineligible conversion must not remove or replace its source");

        Horse horse = addSource(helper, level, EntityType.HORSE, pos(helper, 5, 1, 2));
        PathfinderMob replacement = convert(helper, horse, ModEntities.CONVERTED_HORSE);
        UUID replacementId = replacement.getUUID();
        helper.assertTrue(VampirismAPI.getExtendedCreatureVampirism(horse).orElseThrow().makeVampire() == null,
                "replaying conversion on the removed source must be rejected");
        helper.assertTrue(level.getEntity(replacementId) == replacement && !replacement.isRemoved()
                        && level.getEntitiesOfClass(ConvertedHorseEntity.class, replacement.getBoundingBox().inflate(2)).size() == 1,
                "a repeated conversion must leave exactly one active dedicated Horse and no duplicate");
        replacement.discard();
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_legacy", timeoutTicks = 180)
    public void legacyGenericRecordsForFiveAnimalSourcesRemainReadable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        List<EntityType<? extends PathfinderMob>> originalTypes = List.of(
                EntityType.HORSE, EntityType.DONKEY, EntityType.MULE, EntityType.FOX, EntityType.GOAT);
        List<ConvertedCreatureEntity<?>> loadedRecords = new ArrayList<>();
        for (int i = 0; i < originalTypes.size(); i++) {
            PathfinderMob old = originalTypes.get(i).create(level);
            helper.assertTrue(old != null, "legacy source fixture must create " + originalTypes.get(i));
            old.setPos(pos(helper, 2 + i * 2, 1, 2).getX(), pos(helper, 2 + i * 2, 1, 2).getY(),
                    pos(helper, 2 + i * 2, 1, 2).getZ());
            ConvertedCreatureEntity<?> legacy = ModEntities.CONVERTED_CREATURE.create(level);
            helper.assertTrue(legacy != null, "old vampirism:converted_creature registry ID must still create");
            setLegacySource(legacy, old);
            legacy.setPos(old.position());
            helper.assertTrue(level.addFreshEntity(legacy), "generic legacy converted record must enter the test level");
            CompoundTag saved = new CompoundTag();
            helper.assertTrue(legacy.save(saved), "generic legacy converted record must serialize with its old entity");
            legacy.discard();
            Entity decoded = EntityType.loadEntityRecursive(saved, level, entity -> entity);
            helper.assertTrue(decoded instanceof ConvertedCreatureEntity<?>,
                    "old generic record must decode through its original registry ID, source=" + originalTypes.get(i));
            ConvertedCreatureEntity<?> reloaded = (ConvertedCreatureEntity<?>) decoded;
            helper.assertTrue(level.addFreshEntity(reloaded), "decoded legacy generic record must rejoin the level");
            loadedRecords.add(reloaded);
        }

        helper.runAfterDelay(3, () -> {
            for (int i = 0; i < loadedRecords.size(); i++) {
                ConvertedCreatureEntity<?> record = loadedRecords.get(i);
                helper.assertTrue(record.getType() == ModEntities.CONVERTED_CREATURE,
                        "legacy source remains generic without automatic migration, source=" + originalTypes.get(i));
                PathfinderMob old = record.getOldCreature().orElse(null);
                helper.assertTrue(old != null && old.getType() == originalTypes.get(i),
                        "legacy entity_old data must reconstruct the original vanilla type, expected="
                                + originalTypes.get(i) + " actual=" + (old == null ? "empty" : old.getType()));
                record.discard();
            }
            helper.succeed();
        });
    }

    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE, batch = "converted_animal_cure", timeoutTicks = 180)
    public void dedicatedAnimalVariantsCureBackToVanillaTypesThroughServerAi(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareFloor(helper, level);
        List<EntityType<? extends PathfinderMob>> sourceTypes = List.of(
                EntityType.HORSE, EntityType.DONKEY, EntityType.MULE, EntityType.FOX, EntityType.GOAT);
        List<EntityType<? extends PathfinderMob>> convertedTypes = List.of(
                ModEntities.CONVERTED_HORSE, ModEntities.CONVERTED_DONKEY, ModEntities.CONVERTED_MULE,
                ModEntities.CONVERTED_FOX, ModEntities.CONVERTED_GOAT);
        List<CureExpectation> expectations = new ArrayList<>();

        for (int i = 0; i < sourceTypes.size(); i++) {
            EntityType<? extends PathfinderMob> sourceType = sourceTypes.get(i);
            BlockPos location = pos(helper, 2 + i * 2, 1, 2);
            PathfinderMob source = sourceType.create(level);
            helper.assertTrue(source != null, "cure source must construct for " + sourceType);
            if (source == null) {
                continue;
            }
            source.setPos(location.getX() + 0.5D, location.getY(), location.getZ() + 0.5D);
            source.setNoAi(true);
            UUID oldSourceId = source.getUUID();
            helper.assertTrue(level.addFreshEntity(source), "cure source must join the live server level");
            IExtendedCreatureVampirism sourceData = VampirismAPI.getExtendedCreatureVampirism(source).orElse(null);
            helper.assertTrue(sourceData != null && sourceData.canBecomeVampire(),
                    "cure source must enter through the registered production converter: " + sourceType);
            if (sourceData == null) {
                continue;
            }
            IConvertedCreature<?> converted = sourceData.makeVampire();
            helper.assertTrue(converted != null && converted.getRepresentingEntity().getType() == convertedTypes.get(i),
                    "cure setup must use the dedicated conversion type for " + sourceType);
            if (converted == null || !(converted.getRepresentingEntity() instanceof PathfinderMob mob)
                    || !(mob instanceof ICurableConvertedCreature<?> curable)) {
                continue;
            }
            UUID convertedId = mob.getUUID();
            curable.startConverting(null, 1, mob);
            expectations.add(new CureExpectation(sourceType, oldSourceId, convertedId, location));
        }

        helper.runAfterDelay(6, () -> {
            for (CureExpectation expected : expectations) {
                helper.assertTrue(level.getEntity(expected.convertedId()) == null,
                        "conversion timer must replace the dedicated entity exactly once: " + expected.convertedId());
                List<PathfinderMob> restored = level.getEntitiesOfClass(PathfinderMob.class,
                        new AABB(expected.location()).inflate(3.0D), entity -> entity.getType() == expected.sourceType());
                helper.assertTrue(restored.size() == 1,
                        "cure must restore one vanilla entity of the original type " + expected.sourceType()
                                + "; count=" + restored.size());
                if (restored.size() == 1) {
                    PathfinderMob vanilla = restored.get(0);
                    helper.assertTrue(!vanilla.getUUID().equals(expected.oldSourceId())
                                    && vanilla.isNoAi() && vanilla.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION),
                            "cure must create one fresh vanilla incarnation with copied state and Forge-equivalent confusion");
                    IExtendedCreatureVampirism curedBlood = VampirismAPI.getExtendedCreatureVampirism(vanilla).orElse(null);
                    helper.assertTrue(curedBlood != null && curedBlood.getBlood() == 1,
                            "the existing cure callback must assign its defined one-point blood state");
                }
            }
            helper.succeed();
        });
    }

    private static void assertRegistered(GameTestHelper helper, EntityType<?> type, String path,
                                         Class<? extends PathfinderMob> expectedClass) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        helper.assertTrue(id.equals("vampirism:" + path), "dedicated registry ID mismatch: expected "
                + "vampirism:" + path + " but got " + id);
        helper.assertTrue(type.getCategory() == net.minecraft.world.entity.MobCategory.CREATURE,
                id + " must use Forge's CREATURE category in the current Fabric category model");
        Entity entity = type.create(helper.getLevel());
        helper.assertTrue(entity instanceof PathfinderMob && expectedClass.isInstance(entity),
                id + " must create the specialized entity class, not a generic placeholder");
        if (entity instanceof PathfinderMob mob) {
            helper.assertTrue(mob.getAttribute(Attributes.MAX_HEALTH) != null
                            && mob.getAttribute(Attributes.ATTACK_DAMAGE) != null
                            && mob.getAttribute(ModAttributes.SUNDAMAGE) != null,
                    id + " must register its living, combat, and Vampirism sun-damage attributes");
            mob.discard();
        }
    }

    private static PathfinderMob convert(GameTestHelper helper, PathfinderMob source, EntityType<?> expectedType) {
        ServerLevel level = (ServerLevel) source.level();
        UUID oldId = source.getUUID();
        double x = source.getX();
        double y = source.getY();
        double z = source.getZ();
        helper.assertTrue(level.addFreshEntity(source), "source " + source.getType() + " must enter the live server level");
        IExtendedCreatureVampirism sourceData = VampirismAPI.getExtendedCreatureVampirism(source).orElse(null);
        helper.assertTrue(sourceData != null && sourceData.canBecomeVampire(),
                "registered source type must be eligible through its production component: " + source.getType());
        IConvertedCreature<?> converted = sourceData.makeVampire();
        helper.assertTrue(converted != null, "actual makeVampire() path must return a replacement for " + source.getType());
        PathfinderMob replacement = (PathfinderMob) converted.getRepresentingEntity();
        helper.assertTrue(replacement.getType() == expectedType,
                "production source mapping must choose " + BuiltInRegistries.ENTITY_TYPE.getKey(expectedType)
                        + " instead of " + BuiltInRegistries.ENTITY_TYPE.getKey(replacement.getType()));
        helper.assertTrue(source.isRemoved() && level.getEntity(oldId) == null,
                "source UUID must be absent only after successful replacement admission");
        helper.assertTrue(!replacement.getUUID().equals(oldId) && level.getEntity(replacement.getUUID()) == replacement,
                "the dedicated replacement must have one registered, fresh UUID incarnation");
        helper.assertTrue(Math.abs(replacement.getX() - x) < 0.001D
                        && Math.abs(replacement.getY() - y) < 0.001D
                        && Math.abs(replacement.getZ() - z) < 0.001D,
                "the replacement must retain the source position");
        helper.assertTrue(replacement.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),
                "Forge SpecialConvertingHandler adds temporary Weakness after conversion");
        return replacement;
    }

    private static void assertHorseState(GameTestHelper helper, Horse horse, boolean exactAge, UUID ownerId) {
        helper.assertTrue(horse.getVariant() == net.minecraft.world.entity.animal.horse.Variant.BLACK,
                "Horse vanilla coat variant must survive conversion");
        helper.assertTrue(horse.isTamed() && ownerId.equals(horse.getOwnerUUID()),
                "Horse tame and owner UUID must survive conversion");
        helper.assertTrue(horse.getSlot(400 + AbstractHorse.INV_SLOT_SADDLE).get().is(Items.SADDLE)
                        && horse.getArmor().is(Items.DIAMOND_HORSE_ARMOR),
                "Horse saddle and armor stacks must survive conversion without duplication or loss");
        helper.assertTrue(exactAge ? horse.getAge() == -12000 : horse.isBaby(),
                "Horse child age state must survive conversion and registered reload");
    }

    private static void assertChestedHorseState(GameTestHelper helper, AbstractHorse horse, boolean exactAge, UUID ownerId) {
        helper.assertTrue(horse instanceof net.minecraft.world.entity.animal.horse.AbstractChestedHorse,
                "Donkey and Mule must retain their native chested-horse superclass");
        net.minecraft.world.entity.animal.horse.AbstractChestedHorse chested =
                (net.minecraft.world.entity.animal.horse.AbstractChestedHorse) horse;
        helper.assertTrue(chested.hasChest(), "chest flag must remain enabled");
        helper.assertTrue(horse.isTamed() && ownerId.equals(horse.getOwnerUUID())
                        && horse.getSlot(400 + AbstractHorse.INV_SLOT_SADDLE).get().is(Items.SADDLE),
                "tame owner and saddle must remain on the chested horse");
        for (int i = 0; i < CARGO_ITEMS.size(); i++) {
            ItemStack cargo = horse.getSlot(AbstractHorse.INVENTORY_SLOT_OFFSET + i).get();
            helper.assertTrue(cargo.getItem() == CARGO_ITEMS.get(i) && cargo.getCount() == i + 1,
                    "chest inventory slot " + i + " must retain exact item/count; got=" + cargo);
        }
        helper.assertTrue(exactAge ? horse.getAge() == -12000 : horse.isBaby(),
                "chested horse child age state must survive conversion and registered reload");
    }

    private static void assertFoxState(GameTestHelper helper, Fox fox, boolean exactPose) {
        helper.assertTrue(fox.getVariant() == Fox.Type.SNOW, "Fox biome variant must survive conversion");
        List<UUID> trusted = fox.getTrustedUUIDs();
        helper.assertTrue(trusted.contains(FOX_TRUSTED_ONE) && trusted.contains(FOX_TRUSTED_TWO),
                "both trusted player UUIDs must survive conversion and vanilla entity persistence");
        helper.assertTrue(fox.getItemBySlot(EquipmentSlot.MAINHAND).getCount() == 3
                        && fox.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.EMERALD),
                "Fox held item and count must survive conversion");
        if (exactPose) {
            helper.assertTrue(fox.isSitting() && fox.isCrouching(),
                    "Fox sitting/crouching state must be copied at the conversion boundary");
        }
    }

    private static void assertGoatState(GameTestHelper helper, Goat goat, boolean exactAge) {
        helper.assertTrue(goat.isScreamingGoat(), "screaming Goat variant must survive conversion");
        helper.assertTrue(goat.hasLeftHorn() && goat.hasRightHorn(),
                "both Goat horn flags must survive conversion; left=" + goat.hasLeftHorn()
                        + " right=" + goat.hasRightHorn() + " age=" + goat.getAge());
        helper.assertTrue(exactAge ? goat.getAge() == -12000 : goat.isBaby(),
                "Goat child age state must survive conversion and registered reload");
    }

    private static void assertConversionHealthAndBlood(GameTestHelper helper, PathfinderMob converted) {
        float max = converted.getMaxHealth();
        float expected = Mth.clamp(max * (2.0F / 3.0F), 1.0F, Math.max(1.0F, max));
        helper.assertTrue(Math.abs(converted.getHealth() - expected) < 0.01F,
                "Forge special conversion health must be two thirds of max: actual=" + converted.getHealth()
                        + " max=" + max + " expected=" + expected);
        IExtendedCreatureVampirism blood = VampirismAPI.getExtendedCreatureVampirism(converted).orElse(null);
        helper.assertTrue(blood != null && blood.getMaxBlood() > 0 && blood.getBlood() == blood.getMaxBlood(),
                "converted animal component must retain its registered full blood capacity");
    }

    private static <T extends PathfinderMob> void assertReload(GameTestHelper helper, ServerLevel level, T converted,
                                                                Class<T> expectedClass,
                                                                java.util.function.Consumer<T> checkState) {
        assertReload(helper, level, converted, expectedClass, checkState, checkState);
    }

    private static <T extends PathfinderMob> void assertReload(GameTestHelper helper, ServerLevel level, T converted,
                                                                Class<T> expectedClass,
                                                                java.util.function.Consumer<T> checkState,
                                                                java.util.function.Consumer<T> afterTicks) {
        CompoundTag saved = new CompoundTag();
        helper.assertTrue(converted.save(saved), "dedicated converted entity must save through Entity.save");
        UUID convertedId = converted.getUUID();
        converted.discard();
        Entity decoded = EntityType.loadEntityRecursive(saved, level, entity -> entity);
        helper.assertTrue(expectedClass.isInstance(decoded), "registered EntityType reconstruction must preserve class");
        T reloaded = expectedClass.cast(decoded);
        helper.assertTrue(reloaded.getType() == converted.getType(), "registered type ID must remain unchanged after reload");
        checkState.accept(reloaded);
        helper.assertTrue(level.addFreshEntity(reloaded), "registered entity reconstruction must join the server level");
        helper.runAfterDelay(3, () -> {
            helper.assertTrue(reloaded.isAlive() && level.getEntity(convertedId) == reloaded,
                    "reloaded entity must tick as exactly one registered incarnation with its persisted UUID");
            afterTicks.accept(reloaded);
            reloaded.discard();
            helper.succeed();
        });
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void setLegacySource(ConvertedCreatureEntity<?> generic, PathfinderMob old) {
        ((ConvertedCreatureEntity) generic).setEntityCreature(old);
    }

    private record CureExpectation(EntityType<? extends PathfinderMob> sourceType, UUID oldSourceId,
                                  UUID convertedId, BlockPos location) {
    }

    private static void fillChestedInventory(GameTestHelper helper, AbstractHorse horse) {
        for (int i = 0; i < CARGO_ITEMS.size(); i++) {
            helper.assertTrue(horse.getSlot(AbstractHorse.INVENTORY_SLOT_OFFSET + i)
                            .set(new ItemStack(CARGO_ITEMS.get(i), i + 1)),
                    "source chested horse must accept distinct stack for cargo slot " + i);
        }
    }

    private static void equipThroughInteraction(GameTestHelper helper, AbstractHorse horse, Player owner,
                                                net.minecraft.world.item.Item item, int slot) {
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        InteractionResult result = horse.mobInteract(owner, InteractionHand.MAIN_HAND);
        helper.assertTrue(result.consumesAction() && horse.getSlot(slot).get().is(item),
                "vanilla owner interaction must equip " + item + " on " + horse.getType());
    }

    private static <T extends PathfinderMob> T addSource(GameTestHelper helper, ServerLevel level,
                                                          EntityType<T> type, BlockPos pos) {
        T source = type.create(level);
        helper.assertTrue(source != null, "registered source entity must construct: " + type);
        source.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        return source;
    }

    private static void prepareFloor(GameTestHelper helper, ServerLevel level) {
        BlockPos floor = helper.absolutePos(BlockPos.ZERO);
        for (int x = 0; x <= 14; x++) {
            for (int z = 0; z <= 6; z++) {
                level.setBlock(floor.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
                level.setBlock(floor.offset(x, 4, z), Blocks.STONE.defaultBlockState(), 3);
            }
        }
    }

    private static BlockPos pos(GameTestHelper helper, int x, int y, int z) {
        return helper.absolutePos(new BlockPos(x, y, z));
    }

}
