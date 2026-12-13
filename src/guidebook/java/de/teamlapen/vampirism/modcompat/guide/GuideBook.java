package de.teamlapen.vampirism.modcompat.guide;

import de.maxanier.guideapi.api.IGuideBook;
import de.maxanier.guideapi.api.IPage;
import de.maxanier.guideapi.api.IRecipeRenderer;
import de.maxanier.guideapi.api.impl.Book;
import de.maxanier.guideapi.api.impl.BookBinder;
import de.maxanier.guideapi.api.impl.abstraction.CategoryAbstract;
import de.maxanier.guideapi.api.impl.abstraction.EntryAbstract;
import de.maxanier.guideapi.api.util.BookHelper;
import de.maxanier.guideapi.api.util.PageHelper;
import de.maxanier.guideapi.category.CategoryItemStack;
import de.maxanier.guideapi.entry.EntryItemStack;
import de.maxanier.guideapi.page.*;
import de.teamlapen.lib.VampLib;
import de.teamlapen.lib.util.Color;
import de.teamlapen.vampirism.REFERENCE;
import de.teamlapen.vampirism.api.VReference;
import de.teamlapen.vampirism.api.VampirismAPI;
import de.teamlapen.vampirism.api.items.ExtendedPotionMix;
import de.teamlapen.vampirism.blocks.AltarPillarBlock;
import de.teamlapen.vampirism.config.VampirismConfig;
import de.teamlapen.vampirism.core.*;
import de.teamlapen.vampirism.entity.hunter.BasicHunterEntity;
import de.teamlapen.vampirism.entity.player.hunter.HunterLeveling;
import de.teamlapen.vampirism.entity.player.hunter.actions.HunterActions;
import de.teamlapen.vampirism.entity.player.hunter.skills.HunterSkills;
import de.teamlapen.vampirism.entity.player.vampire.VampireLeveling;
import de.teamlapen.vampirism.entity.player.vampire.actions.VampireActions;
import de.teamlapen.vampirism.entity.vampire.VampireBaronEntity;
import de.teamlapen.vampirism.items.BloodBottleItem;
import de.teamlapen.vampirism.modcompat.guide.pages.PagePotionTableMix;
import de.teamlapen.vampirism.modcompat.guide.pages.PageTable;
import de.teamlapen.vampirism.modcompat.guide.pages.PageTaskItemStack;
import de.teamlapen.vampirism.modcompat.guide.recipes.AlchemicalCauldronRecipeRenderer;
import de.teamlapen.vampirism.modcompat.guide.recipes.ShapedWeaponTableRecipeRenderer;
import de.teamlapen.vampirism.modcompat.guide.recipes.ShapelessWeaponTableRecipeRenderer;
import de.teamlapen.vampirism.recipes.AlchemicalCauldronRecipe;
import de.teamlapen.vampirism.recipes.ShapedWeaponTableRecipe;
import de.teamlapen.vampirism.recipes.ShapelessWeaponTableRecipe;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.util.*;

@de.maxanier.guideapi.api.GuideBook
public class GuideBook implements IGuideBook {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final String IMAGE_BASE = "vampirismguide:textures/images/";
    @SuppressWarnings("FieldCanBeLocal")
    private static Book guideBook;

    static void buildCategories(@NotNull List<CategoryAbstract> categories) {
        LOGGER.debug("Building content");
        long start = System.currentTimeMillis();
        BookHelper helper = new BookHelper.Builder(REFERENCE.MODID).setBaseKey("guide.vampirism").setLocalizer(GuideBook::translateComponent).setRecipeRendererSupplier(GuideBook::getRenderer).build();
        categories.add(new CategoryItemStack(buildOverview(helper), translateComponent("guide.vampirism.overview.title"), new ItemStack(ModItems.VAMPIRE_FANG)));
        categories.add(new CategoryItemStack(buildVampire(helper), translateComponent("guide.vampirism.vampire.title"), BloodBottleItem.getStackWithDamage(BloodBottleItem.AMOUNT)));
        categories.add(new CategoryItemStack(buildHunter(helper), translateComponent("guide.vampirism.hunter.title"), new ItemStack(ModItems.HUMAN_HEART)));
        categories.add(new CategoryItemStack(buildCreatures(helper), translateComponent("guide.vampirism.entity.title"), new ItemStack(Items.ZOMBIE_HEAD)));
        categories.add(new CategoryItemStack(buildWorld(helper), translateComponent("guide.vampirism.world.title"), new ItemStack(ModBlocks.CURSED_EARTH)));
        categories.add(new CategoryItemStack(buildItems(helper), translateComponent("guide.vampirism.items.title"), new ItemStack(Items.APPLE)));
        categories.add(new CategoryItemStack(buildBlocks(helper), translateComponent("guide.vampirism.blocks.title"), new ItemStack(ModBlocks.DARK_STONE_BRICKS)));
        categories.add(new CategoryItemStack(buildChangelog(helper), translateComponent("guide.vampirism.changelog.title"), new ItemStack(Items.WRITABLE_BOOK)));
        VampirismGuideBookCategoriesEvent.EVENT.invoker().onBuild(categories);
        helper.registerLinkablePages(categories);
        LOGGER.debug("Built content in {} ms", System.currentTimeMillis() - start);
    }

    @Nullable
    private static IRecipeRenderer getRenderer(Recipe<?> recipe) {
        IRecipeRenderer recipeRenderer = PageIRecipe.getRenderer(recipe);
        if (recipeRenderer != null) return recipeRenderer;
        if (recipe instanceof ShapedWeaponTableRecipe) {
            return new ShapedWeaponTableRecipeRenderer((ShapedWeaponTableRecipe) recipe);
        } else if (recipe instanceof ShapelessWeaponTableRecipe) {
            return new ShapelessWeaponTableRecipeRenderer((ShapelessWeaponTableRecipe) recipe);
        } else if (recipe instanceof AlchemicalCauldronRecipe) {
            return new AlchemicalCauldronRecipeRenderer((AlchemicalCauldronRecipe) recipe);
        }
        LOGGER.warn("Did not find renderer for recipe {}", recipe);
        return null;
    }


    @SuppressWarnings("CollectionAddAllCanBeReplacedWithConstructor")
    private static @NotNull Map<ResourceLocation, EntryAbstract> buildOverview(@NotNull BookHelper helper) {
        Map<ResourceLocation, EntryAbstract> entries = new LinkedHashMap<>();
        String base = "guide.vampirism.overview.";

        List<IPage> introPages = new ArrayList<>();
        introPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "intro.text")));
        entries.put(new ResourceLocation(base + "intro"), new EntryText(introPages, translateComponent(base + "intro")));

        List<IPage> gettingStartedPages = new ArrayList<>();
        IPage p = new PageText(translateComponent(base + "getting_started.text"));
        p = new PageHolderWithLinks(helper, p).addLink("guide.vampirism.vampire.getting_started").addLink("guide.vampirism.hunter.getting_started");
        gettingStartedPages.add(p);
        entries.put(new ResourceLocation(base + "getting_started"), new EntryText(gettingStartedPages, translateComponent(base + "getting_started")));

        List<IPage> configPages = new ArrayList<>();
        configPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "config.text")));
        configPages.addAll(PageHelper.pagesForLongText(FormattedText.composite(translateComponent(base + "config.general.text"), translateComponent(base + "config.general.examples"))));
        configPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "config.balance.text")));
        entries.put(new ResourceLocation(base + "config"), new EntryText(configPages, translateComponent(base + "config")));

        List<IPage> troublePages = new ArrayList<>();
        troublePages.addAll(PageHelper.pagesForLongText(translateComponent(base + "trouble.text")));
        helper.addLinks(troublePages, new PageHolderWithLinks.URLLink(translateComponent(base + "trouble.link"), URI.create("https://github.com/sqwiziiy/Vampirism-Port/issues")));
        entries.put(new ResourceLocation(base + "trouble"), new EntryText(troublePages, translateComponent(base + "trouble")));

        List<IPage> devPages = new ArrayList<>();
        PageHolderWithLinks.URLLink helpLink = new PageHolderWithLinks.URLLink(translateComponent(base + "dev.link"), URI.create("https://github.com/sqwiziiy/Vampirism-Port"));
        devPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "dev.text")), helpLink));
        entries.put(new ResourceLocation(base + "dev"), new EntryText(devPages, translateComponent(base + "dev")));

        List<IPage> supportPages = new ArrayList<>();
        supportPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "support.text")));
        helper.addLinks(supportPages,
                new PageHolderWithLinks.URLLink(translateComponent(base + "support.link.issues"), URI.create("https://github.com/sqwiziiy/Vampirism-Port/issues")),
                new PageHolderWithLinks.URLLink(translateComponent(base + "support.link.repository"), URI.create("https://github.com/sqwiziiy/Vampirism-Port")));
        entries.put(new ResourceLocation(base + "support"), new EntryText(supportPages, translateComponent(base + "support")));

        List<IPage> creditsPages = new ArrayList<>();
        String lang = VampLib.proxy.getActiveLanguage();
        MutableComponent credits = translateComponent(base + "credits.developers")
                .append(Component.literal("\nMaxanier\nCheaterpaul\nMentality (sqwiziiy)\n"))
                .append(translateComponent(base + "credits.port_contribution"))
                .append(translateComponent(base + "credits.thanks"))
                .append(Component.literal("\nMistadon\nwildbill22\n1LiterZinalco\nAlis\ndimensionpainter\nS_olace\nPiklach\n"))
                .append(translateComponent(base + "credits.translators_heading"))
                .append(Component.literal("§b"))
                .append(Component.literal(lang))
                .append(Component.literal("§r\n"))
                .append(Component.translatable("text.vampirism.translators"));
        creditsPages.addAll(helper.addLinks(PageHelper.pagesForLongText(credits),
                new PageHolderWithLinks.URLLink(translateComponent(base + "credits.original_link"), URI.create("https://github.com/TeamLapen/Vampirism"))));
        entries.put(new ResourceLocation(base + "credits"), new EntryText(creditsPages, translateComponent(base + "credits")));
        return entries;
    }

    private static Component loc(@NotNull Block b) {
        return Component.translatable(b.getDescriptionId());
    }

    private static Component loc(@NotNull Item i) {
        return Component.translatable(i.getDescriptionId());
    }

    @SuppressWarnings("CollectionAddAllCanBeReplacedWithConstructor")
    private static @NotNull Map<ResourceLocation, EntryAbstract> buildVampire(@NotNull BookHelper helper) {
        Map<ResourceLocation, EntryAbstract> entries = new LinkedHashMap<>();
        String base = "guide.vampirism.vampire.";

        List<IPage> gettingStarted = new ArrayList<>();
        gettingStarted.addAll(PageHelper.pagesForLongText(translateComponent(base + "getting_started.become")));
        gettingStarted.addAll(PageHelper.pagesForLongText(translateComponent(base + "getting_started.as_vampire")));
        gettingStarted.addAll(PageHelper.pagesForLongText(translateComponent(base + "getting_started.zombie")));
        gettingStarted.addAll(PageHelper.pagesForLongText(translateComponent(base + "getting_started.blood", Component.translatable("guide.vampirism.controls.suck_key"))));
        gettingStarted.addAll(PageHelper.pagesForLongText(translateComponent(base + "getting_started.infecting", VampireActions.INFECT.getName())));
        gettingStarted.addAll(PageHelper.pagesForLongText(FormattedText.composite(translateComponent(base + "getting_started.level"), translateComponent(base + "getting_started.level2"))));

        entries.put(new ResourceLocation(base + "getting_started"), new EntryText(gettingStarted, translateComponent(base + "getting_started")));

        List<IPage> bloodPages = new ArrayList<>();
        bloodPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "blood.text", loc(ModItems.BLOOD_BOTTLE), loc(Items.GLASS_BOTTLE))));
        bloodPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "blood.storage", loc(ModBlocks.BLOOD_CONTAINER))), new ResourceLocation("guide.vampirism.blocks.blood_container")));
        bloodPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "blood.biteable_creatures")),
                new PageHolderWithLinks.URLLink(translateComponent(base + "blood.biteable_creatures.link"), URI.create("https://github.com/TeamLapen/Vampirism/wiki/Biteable-Creatures"))));
        entries.put(new ResourceLocation(base + "blood"), new EntryText(bloodPages, translateComponent(base + "blood")));

        List<IPage> levelingPages = new ArrayList<>();
        levelingPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "leveling.intro")));
        MutableComponent altarOfInspiration = Component.literal("§l").append(loc(ModBlocks.ALTAR_INSPIRATION))
                .append(Component.literal("§r\n§o"))
                .append(translateComponent(base + "leveling.inspiration.reach"))
                .append(Component.literal("§r\n"))
                .append(translateComponent(base + "leveling.inspiration.text"))
                .append(Component.literal("\n"))
                .append(translateComponent(base + "leveling.inspiration.requirements",
                        Arrays.stream(VampireLeveling.getInspirationRequirements()).map(VampireLeveling.AltarInspirationRequirement::bloodAmount).toArray()));
        levelingPages.addAll(helper.addLinks(PageHelper.pagesForLongText(altarOfInspiration), new ResourceLocation("guide.vampirism.blocks.altar_inspiration")));

        MutableComponent altarOfInfusion = Component.literal("§l").append(loc(ModBlocks.ALTAR_INFUSION))
                .append(Component.literal("§r\n§o"))
                .append(translateComponent(base + "leveling.infusion.reach"))
                .append(Component.literal("§r\n"))
                .append(translateComponent(base + "leveling.infusion.intro", loc(ModBlocks.ALTAR_INFUSION), loc(ModBlocks.ALTAR_PILLAR), loc(ModBlocks.ALTAR_TIP)));
        levelingPages.addAll(helper.addLinks(PageHelper.pagesForLongText(altarOfInfusion), new ResourceLocation("guide.vampirism.blocks.altar_infusion")));
        List<FormattedText> blocks = new ArrayList<>();
        for (AltarPillarBlock.EnumPillarType t : AltarPillarBlock.EnumPillarType.values()) {
            if (t == AltarPillarBlock.EnumPillarType.NONE) continue;
            blocks.add(Component.translatable(t.fillerBlock.getDescriptionId()));
            blocks.add(Component.literal("(" + t.getValue() + "),"));
        }
        levelingPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "leveling.infusion.structure", FormattedText.composite(blocks))));
        FormattedText items = FormattedText.composite(loc(ModItems.HUMAN_HEART), Component.literal(", "), loc(ModItems.PURE_BLOOD_0), Component.literal(", "), loc(ModItems.VAMPIRE_BOOK));
        levelingPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "leveling.infusion.items", items)), new ResourceLocation("guide.vampirism.items.human_heart"), new ResourceLocation("guide.vampirism.items.pure_blood_0"), new ResourceLocation("guide.vampirism.items.vampire_book")));
        PageTable.Builder requirementsBuilder = new PageTable.Builder(5);
        requirementsBuilder.addUnlocLine("text.vampirism.level_short", base + "leveling.infusion.req.structure_points", ModItems.PURE_BLOOD_0.getDescriptionId(), base + "leveling.infusion.req.heart", base + "leveling.infusion.req.book");
        requirementsBuilder.addLine("5", VampireLeveling.getInfusionRequirement(5).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "0", "5", "1");
        requirementsBuilder.addLine("6", VampireLeveling.getInfusionRequirement(6).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "1 Purity(1)", "5", "1");
        requirementsBuilder.addLine("7", VampireLeveling.getInfusionRequirement(7).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "1 Purity(1)", "10", "1");
        requirementsBuilder.addLine("8", VampireLeveling.getInfusionRequirement(8).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "1 Purity(2)", "10", "1");
        requirementsBuilder.addLine("9", VampireLeveling.getInfusionRequirement(9).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "1 Purity(2)", "10", "1");
        requirementsBuilder.addLine("10", VampireLeveling.getInfusionRequirement(10).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "1 Purity(3)", "15", "1");
        requirementsBuilder.addLine("11", VampireLeveling.getInfusionRequirement(11).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "1 Purity(3)", "15", "1");
        requirementsBuilder.addLine("12", VampireLeveling.getInfusionRequirement(12).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "1 Purity(4)", "20", "1");
        requirementsBuilder.addLine("13", VampireLeveling.getInfusionRequirement(13).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "2 Purity(4)", "20", "1");
        requirementsBuilder.addLine("14", VampireLeveling.getInfusionRequirement(14).map(VampireLeveling.AltarInfusionRequirements::getRequiredStructurePoints).get(), "2 Purity(5)", "25", "1");
        requirementsBuilder.setHeadline(translateComponent(base + "leveling.infusion.req"));
        PageHolderWithLinks requirementTable = new PageHolderWithLinks(helper, requirementsBuilder.build());
        requirementTable.addLink(new ResourceLocation("guide.vampirism.items.human_heart"));
        requirementTable.addLink(new ResourceLocation("guide.vampirism.items.vampire_book"));
        requirementTable.addLink(new ResourceLocation("guide.vampirism.items.pure_blood_0"));
        levelingPages.add(requirementTable);

        levelingPages.add(new PageTextImage(translateComponent(base + "leveling.infusion.image1"), new ResourceLocation(IMAGE_BASE + "infusion1.png"), false));
        levelingPages.add(new PageTextImage(translateComponent(base + "leveling.infusion.image2"), new ResourceLocation(IMAGE_BASE + "infusion2.png"), false));
        levelingPages.add(new PageTextImage(translateComponent(base + "leveling.infusion.image3"), new ResourceLocation(IMAGE_BASE + "infusion3.png"), false));
        levelingPages.add(new PageTextImage(translateComponent(base + "leveling.infusion.image4"), new ResourceLocation(IMAGE_BASE + "infusion4.png"), false));
        levelingPages.add(new PageTextImage(translateComponent(base + "leveling.infusion.image5"), new ResourceLocation(IMAGE_BASE + "infusion5.png"), false));

        entries.put(new ResourceLocation(base + "leveling"), new EntryText(levelingPages, translateComponent(base + "leveling")));


        List<IPage> skillPages = new ArrayList<>();
        skillPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "skills.text")), new ResourceLocation(base + "vampirism_menu")));
        skillPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "skills.actions", Component.translatable("guide.vampirism.controls.action_key"))));
        skillPages.addAll(PageHelper.pagesForLongText(translateComponent("guide.vampirism.skills.bind_action")));
        skillPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "skills.actions2")));
        skillPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "skills.refinements")), new ResourceLocation("guide.vampirism.items.accessories")));

        entries.put(new ResourceLocation(base + "skills"), new EntryText(skillPages, translateComponent(base + "skills")));

        List<IPage> armorPages = new ArrayList<>(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "armor.text")), new ResourceLocation("guide.vampirism.items.accessories")));
        entries.put(new ResourceLocation(base + "armor"), new EntryText(armorPages, translateComponent(base + "armor")));
        List<IPage> dbnoPages = new ArrayList<>(PageHelper.pagesForLongText(translateComponent(base + "dbno.text", ModEffects.NEONATAL.get().getDisplayName())));
        entries.put(new ResourceLocation(base + "dbno"), new EntryText(dbnoPages, translateComponent(base + "dbno")));

        List<IPage> lordPages = new ArrayList<>();
        lordPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "lord.text", ModEntities.TASK_MASTER_VAMPIRE.getDescription(), VReference.VAMPIRE_FACTION.getLordTitle(1, false), VReference.VAMPIRE_FACTION.getLordTitle(1, true), VReference.VAMPIRE_FACTION.getLordTitle(VReference.VAMPIRE_FACTION.getHighestLordLevel(), false), VReference.VAMPIRE_FACTION.getLordTitle(VReference.VAMPIRE_FACTION.getHighestLordLevel(), true))), new ResourceLocation("guide.vampirism.entity.taskmaster")));
        PageTable.Builder lordTitleBuilder = new PageTable.Builder(3).setHeadline(translateComponent(base + "lord.titles"));
        lordTitleBuilder.addUnlocLine("text.vampirism.level", "text.vampirism.title", "text.vampirism.title");
        lordTitleBuilder.addLine(1, VReference.VAMPIRE_FACTION.getLordTitle(1, false), VReference.VAMPIRE_FACTION.getLordTitle(1, true));
        lordTitleBuilder.addLine(2, VReference.VAMPIRE_FACTION.getLordTitle(2, false), VReference.VAMPIRE_FACTION.getLordTitle(2, true));
        lordTitleBuilder.addLine(3, VReference.VAMPIRE_FACTION.getLordTitle(3, false), VReference.VAMPIRE_FACTION.getLordTitle(3, true));
        lordTitleBuilder.addLine(4, VReference.VAMPIRE_FACTION.getLordTitle(4, false), VReference.VAMPIRE_FACTION.getLordTitle(4, true));
        lordTitleBuilder.addLine(5, VReference.VAMPIRE_FACTION.getLordTitle(5, false), VReference.VAMPIRE_FACTION.getLordTitle(5, true));
        lordPages.add(lordTitleBuilder.build());
        lordPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "lord.minion", loc(ModItems.VAMPIRE_MINION_BINDING), loc(ModItems.VAMPIRE_MINION_UPGRADE_SIMPLE), loc(ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED), loc(ModItems.VAMPIRE_MINION_UPGRADE_SPECIAL))), new ResourceLocation("guide.vampirism.items.vampire_minion_binding")));
        lordPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent("guide.vampirism.common.minion_control", Component.translatable("guide.vampirism.controls.minion_key"), Component.translatable("text.vampirism.minion.call_single"), Component.translatable("text.vampirism.minion.respawn")))));
        entries.put(new ResourceLocation(base + "lord"), new EntryText(lordPages, Component.translatable(base + "lord")));


        List<IPage> vampirismMenu = new ArrayList<>(PageHelper.pagesForLongText(translateComponent("guide.vampirism.overview.vampirism_menu.text", Component.translatable("guide.vampirism.integration.open_from_inventory")).append(translateComponent("guide.vampirism.overview.vampirism_menu.text_vampire", translateComponent("guide.vampirism.items.accessories"))))); //Lang key shared with vampires
        entries.put(new ResourceLocation(base + "vampirism_menu"), new EntryText(vampirismMenu, translateComponent("guide.vampirism.overview.vampirism_menu")));


        List<IPage> unvampirePages = new ArrayList<>();
        unvampirePages.addAll(PageHelper.pagesForLongText(translateComponent(base + "unvampire.text", loc(ModBlocks.ALTAR_CLEANSING))));
        entries.put(new ResourceLocation(base + "unvampire"), new EntryText(unvampirePages, translateComponent(base + "unvampire")));

        return entries;
    }

    @SuppressWarnings("CollectionAddAllCanBeReplacedWithConstructor")
    private static @NotNull Map<ResourceLocation, EntryAbstract> buildHunter(@NotNull BookHelper helper) {
        Map<ResourceLocation, EntryAbstract> entries = new LinkedHashMap<>();
        String base = "guide.vampirism.hunter.";

        List<IPage> gettingStarted = new ArrayList<>();
        Component become = translateComponent(base + "getting_started.become", translateComponent(ModEntities.HUNTER_TRAINER.getDescriptionId()), loc(ModItems.INJECTION_GARLIC));
        gettingStarted.addAll(helper.addLinks(PageHelper.pagesForLongText(become), new ResourceLocation("guide.vampirism.items.injection_empty")));
        gettingStarted.add(new PageImage(new ResourceLocation(IMAGE_BASE + "hunter_trainer.png")));
        gettingStarted.addAll(PageHelper.pagesForLongText(translateComponent(base + "getting_started.as_hunter")));
        entries.put(new ResourceLocation(base + "getting_started"), new EntryText(gettingStarted, translateComponent(base + "getting_started")));

        List<IPage> levelingPages = new ArrayList<>();
        levelingPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "leveling.intro")));
        MutableComponent train1 = Component.literal("§l").append(translateComponent(base + "leveling.to_reach", "2-4"))
                .append(Component.literal("§r\n"))
                .append(translateComponent(base + "leveling.train1.text", HunterLeveling.getBasicHunterRequirements().stream().map(HunterLeveling.BasicHunterRequirement::vampireBloodAmount).toArray()));
        levelingPages.addAll(helper.addLinks(PageHelper.pagesForLongText(train1), new ResourceLocation("guide.vampirism.items.stake"), new ResourceLocation("guide.vampirism.items.vampire_blood_bottle")));

        MutableComponent train2 = Component.literal("§l").append(translateComponent(base + "leveling.to_reach", "5+"))
                .append(Component.literal("§r\n"))
                .append(translateComponent(base + "leveling.train2.text", loc(ModBlocks.HUNTER_TABLE), loc(ModBlocks.WEAPON_TABLE), loc(ModBlocks.POTION_TABLE), loc(ModBlocks.ALCHEMICAL_CAULDRON)));
        levelingPages.addAll(helper.addLinks(PageHelper.pagesForLongText(train2), new ResourceLocation("guide.vampirism.blocks.hunter_table"), new ResourceLocation("guide.vampirism.blocks.weapon_table"), new ResourceLocation("guide.vampirism.blocks.alchemical_cauldron"), new ResourceLocation("guide.vampirism.blocks.potion_table")));
        PageTable.Builder builder = new PageTable.Builder(4);
        builder.addLine(Component.translatable("text.vampirism.level"), Component.translatable(base + "leveling.train2.fang"), loc(ModItems.PURE_BLOOD_0), loc(ModItems.VAMPIRE_BOOK));
        HunterLeveling.getTrainerRequirements().forEach(requirement -> {
            var tableReq = requirement.tableRequirement();
            String pure = "";
            if (tableReq.pureBloodLevel() > 0) {
                pure = tableReq.pureBloodQuantity() + " Purity(" + (tableReq.pureBloodLevel() + 1) + ")";
            }
            builder.addLine(tableReq.vampireFangQuantity(), tableReq.pureBloodQuantity(), pure, tableReq.vampireBookQuantity());
        });

        builder.setHeadline(translateComponent(base + "leveling.train2.req"));
        PageHolderWithLinks requirementsTable = new PageHolderWithLinks(helper, builder.build());
        requirementsTable.addLink(new ResourceLocation("guide.vampirism.items.vampire_fang"));
        requirementsTable.addLink(new ResourceLocation("guide.vampirism.items.pure_blood_0"));
        requirementsTable.addLink(new ResourceLocation("guide.vampirism.items.vampire_book"));
        levelingPages.add(requirementsTable);

        entries.put(new ResourceLocation(base + "leveling"), new EntryText(levelingPages, translateComponent(base + "leveling")));

        List<IPage> skillPages = new ArrayList<>();
        skillPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "skills.intro")), new ResourceLocation(base + "vampirism_menu")));
        MutableComponent disguise = Component.literal("§l").append(HunterActions.DISGUISE_HUNTER.getName()).append(Component.literal("§r\n"))
                .append(translateComponent(base + "skills.disguise.text", Component.translatable("guide.vampirism.controls.action_key")));
        skillPages.addAll(PageHelper.pagesForLongText(disguise));
        MutableComponent weaponTable = Component.literal("§l").append(loc(ModBlocks.WEAPON_TABLE)).append(Component.literal("§r\n"))
                .append(translateComponent(base + "skills.weapon_table.text"));
        skillPages.addAll(helper.addLinks(PageHelper.pagesForLongText(weaponTable), new ResourceLocation("guide.vampirism.blocks.weapon_table")));
        MutableComponent potionTable = Component.literal("§l").append(loc(ModBlocks.POTION_TABLE)).append(Component.literal("§r\n"))
                .append(translateComponent(base + "skills.potion_table.text"));
        List<IPage> potionTablePages = new ArrayList<>(PageHelper.pagesForLongText(potionTable));
        potionTablePages.addAll(Arrays.asList(generatePotionMixes()));
        skillPages.addAll(helper.addLinks(potionTablePages, new ResourceLocation("guide.vampirism.blocks.potion_table")));
        entries.put(new ResourceLocation(base + "skills"), new EntryText(skillPages, Component.translatable(base + "skills")));

        List<IPage> vampSlayerPages = new ArrayList<>();
        vampSlayerPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "vamp_slayer.intro")));
        MutableComponent garlic = Component.literal("§l").append(loc(ModItems.ITEM_GARLIC)).append(Component.literal("§r\n"))
                .append(translateComponent(base + "vamp_slayer.garlic")).append(Component.literal("\n"))
                .append(translateComponent(base + "vamp_slayer.garlic2")).append(Component.literal("\n"))
                .append(translateComponent(base + "vamp_slayer.garlic.diffuser"));
        vampSlayerPages.addAll(helper.addLinks(PageHelper.pagesForLongText(garlic), new ResourceLocation("guide.vampirism.blocks.garlic_diffuser")));
        MutableComponent holyWater = Component.literal("§l").append(loc(ModItems.HOLY_WATER_BOTTLE_NORMAL)).append(Component.literal("§r\n"))
                .append(translateComponent(base + "vamp_slayer.holy_water"));
        vampSlayerPages.addAll(helper.addLinks(PageHelper.pagesForLongText(holyWater), new ResourceLocation("guide.vampirism.items.holy_water_bottle")));
        MutableComponent fire = Component.literal("§l").append(loc(Blocks.FIRE)).append(Component.literal("§r\n"))
                .append(translateComponent(base + "vamp_slayer.fire"));
        vampSlayerPages.addAll(helper.addLinks(PageHelper.pagesForLongText(fire), new ResourceLocation("guide.vampirism.items.item_alchemical_fire"), new ResourceLocation("guide.vampirism.items.crossbow_arrow_normal")));
        entries.put(new ResourceLocation(base + "vamp_slayer"), new EntryText(vampSlayerPages, translateComponent(base + "vamp_slayer")));

        List<IPage> lordPages = new ArrayList<>();
        lordPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "lord.text", ModEntities.TASK_MASTER_HUNTER.getDescription(), VReference.HUNTER_FACTION.getLordTitle(1, false), VReference.HUNTER_FACTION.getLordTitle(VReference.HUNTER_FACTION.getHighestLordLevel(), false))), new ResourceLocation("guide.vampirism.entity.taskmaster")));
        PageTable.Builder lordTitleBuilder = new PageTable.Builder(2);
        lordTitleBuilder.setHeadline(translateComponent(base + "lord.titles"));
        lordTitleBuilder.addUnlocLine("text.vampirism.level", "text.vampirism.title");
        lordTitleBuilder.addLine(1, VReference.HUNTER_FACTION.getLordTitle(1, false));
        lordTitleBuilder.addLine(2, VReference.HUNTER_FACTION.getLordTitle(2, false));
        lordTitleBuilder.addLine(3, VReference.HUNTER_FACTION.getLordTitle(3, false));
        lordTitleBuilder.addLine(4, VReference.HUNTER_FACTION.getLordTitle(4, false));
        lordTitleBuilder.addLine(5, VReference.HUNTER_FACTION.getLordTitle(5, false));
        lordPages.add(lordTitleBuilder.build());
        lordPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "lord.minion", loc(ModItems.HUNTER_MINION_EQUIPMENT), loc(ModItems.HUNTER_MINION_UPGRADE_SIMPLE), loc(ModItems.HUNTER_MINION_UPGRADE_ENHANCED), loc(ModItems.HUNTER_MINION_UPGRADE_SPECIAL))), new ResourceLocation("guide.vampirism.items.hunter_minion_equipment")));
        lordPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent("guide.vampirism.common.minion_control", Component.translatable("guide.vampirism.controls.minion_key"), Component.translatable("text.vampirism.minion.call_single"), Component.translatable("text.vampirism.minion.respawn")))));
        entries.put(new ResourceLocation(base + "lord"), new EntryText(lordPages, Component.translatable(base + "lord")));

        List<IPage> vampirismMenu = new ArrayList<>(PageHelper.pagesForLongText(translateComponent("guide.vampirism.overview.vampirism_menu.text", Component.translatable("guide.vampirism.integration.open_from_inventory")))); //Lang key shared with vampires
        entries.put(new ResourceLocation(base + "vampirism_menu"), new EntryText(vampirismMenu, translateComponent("guide.vampirism.overview.vampirism_menu")));

        List<IPage> unHunterPages = new ArrayList<>();
        unHunterPages.addAll(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "unhunter.text", loc(ModItems.INJECTION_SANGUINARE), loc(ModBlocks.MED_CHAIR))), new ResourceLocation("guide.vampirism.items.injection_empty"), new ResourceLocation("guide.vampirism.blocks.item_med_chair")));
        entries.put(new ResourceLocation(base + "unhunter"), new EntryText(unHunterPages, translateComponent(base + "unhunter")));

        return entries;
    }

    private static @NotNull Map<ResourceLocation, EntryAbstract> buildCreatures(@NotNull BookHelper helper) {
        Map<ResourceLocation, EntryAbstract> entries = new LinkedHashMap<>();
        String base = "guide.vampirism.entity.";

        ArrayList<IPage> generalPages = new ArrayList<>(PageHelper.pagesForLongText(FormattedText.composite(translateComponent(base + "general.text"), translateComponent(base + "general.text2"))));
        entries.put(new ResourceLocation(base + "general"), new EntryText(generalPages, translateComponent(base + "general")));

        ArrayList<IPage> hunterPages = new ArrayList<>();
        hunterPages.add(new PageEntity((world) -> {
            BasicHunterEntity entity = ModEntities.HUNTER.create(world);
            entity.setEntityLevel(1);
            return entity;
        }));
        hunterPages.add(new PageEntity((world) -> {
            BasicHunterEntity entity = ModEntities.HUNTER.create(world);
            entity.setEntityLevel(0);
            return entity;
        }));
        hunterPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "hunter.text", loc(ModItems.HUMAN_HEART))));
        entries.put(new ResourceLocation(base + "hunter"), new EntryText(hunterPages, ModEntities.HUNTER.getDescription()));

        ArrayList<IPage> vampirePages = new ArrayList<>();
        vampirePages.add(new PageEntity(ModEntities.VAMPIRE));
        vampirePages.addAll(PageHelper.pagesForLongText(translateComponent(base + "vampire.text", loc(ModItems.VAMPIRE_FANG), loc(ModItems.VAMPIRE_BLOOD_BOTTLE), loc(ModItems.STAKE))));
        entries.put(new ResourceLocation(base + "vampire"), new EntryText(vampirePages, ModEntities.VAMPIRE.getDescription()));

        ArrayList<IPage> advancedHunterPages = new ArrayList<>();
        advancedHunterPages.add(new PageEntity(ModEntities.ADVANCED_HUNTER));
        advancedHunterPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "advanced_hunter.text")));
        entries.put(new ResourceLocation(base + "advanced_hunter"), new EntryText(advancedHunterPages, ModEntities.ADVANCED_HUNTER.getDescription()));

        ArrayList<IPage> advancedVampirePages = new ArrayList<>();
        advancedVampirePages.add(new PageEntity(ModEntities.ADVANCED_VAMPIRE));
        advancedVampirePages.addAll(PageHelper.pagesForLongText(translateComponent(base + "advanced_vampire.text", loc(ModItems.BLOOD_BOTTLE), loc(ModItems.VAMPIRE_BLOOD_BOTTLE))));
        entries.put(new ResourceLocation(base + "advanced_vampire"), new EntryText(advancedVampirePages, ModEntities.ADVANCED_VAMPIRE.getDescription()));

        ArrayList<IPage> vampireBaronPages = new ArrayList<>();
        vampireBaronPages.add(new PageEntity(ModEntities.VAMPIRE_BARON));
        vampireBaronPages.add(new PageEntity((world) -> {
            VampireBaronEntity baron = ModEntities.VAMPIRE_BARON.create(world);
            baron.setLady(true);
            return baron;
        }, ModEntities.VAMPIRE_BARON.getDescription()));
        vampireBaronPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "vampire_baron.text", loc(ModItems.PURE_BLOOD_0))));
        helper.addLinks(vampireBaronPages, new ResourceLocation("guide.vampirism.world.vampire_forest"));
        entries.put(new ResourceLocation(base + "vampire_baron"), new EntryText(vampireBaronPages, ModEntities.VAMPIRE_BARON.getDescription()));

        ArrayList<IPage> hunterTrainerPages = new ArrayList<>();
        hunterTrainerPages.add(new PageEntity(ModEntities.HUNTER_TRAINER));
        hunterTrainerPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "hunter_trainer.text")));
        entries.put(new ResourceLocation(base + "hunter_trainer"), new EntryText(hunterTrainerPages, ModEntities.HUNTER_TRAINER.getDescription()));

        ArrayList<IPage> taskMasterPages = new ArrayList<>();
        taskMasterPages.add(new PageEntity(ModEntities.TASK_MASTER_VAMPIRE));
        taskMasterPages.add(new PageEntity(ModEntities.TASK_MASTER_HUNTER));
        taskMasterPages.addAll(PageHelper.pagesForLongText(translateComponent(base + "taskmaster.text")));
        taskMasterPages.add(new PageImage(new ResourceLocation(IMAGE_BASE + "taskscreen.png")));
        entries.put(new ResourceLocation(base + "taskmaster"), new EntryText(taskMasterPages, Component.translatable(base + "taskmaster")));


        return entries;
    }

    private static @NotNull Map<ResourceLocation, EntryAbstract> buildWorld(@NotNull BookHelper helper) {
        Map<ResourceLocation, EntryAbstract> entries = new LinkedHashMap<>();
        String base = "guide.vampirism.world.";

        List<IPage> vampireForestPages = new ArrayList<>(PageHelper.pagesForLongText(translateComponent(base + "vampire_forest.text")));
        entries.put(new ResourceLocation(base + "vampire_forest"), new EntryText(vampireForestPages, translateComponent(base + "vampire_forest")));

        List<IPage> villagePages = new ArrayList<>(helper.addLinks(PageHelper.pagesForLongText(translateComponent(base + "villages.text").append("\n").append(translateComponent(base + "villages.raids"))), new ResourceLocation("guide.vampirism.blocks.totem_base"), new ResourceLocation("guide.vampirism.blocks.totem_top_crafted")));
        entries.put(new ResourceLocation(base + "villages"), new EntryText(villagePages, translateComponent(base + "villages")));


        return entries;
    }

    private static @NotNull Map<ResourceLocation, EntryAbstract> buildItems(@NotNull BookHelper helper) {
        Map<ResourceLocation, EntryAbstract> entries = new LinkedHashMap<>();
        String base = "guide.vampirism.items.";
        //General
        helper.info(ModItems.VAMPIRE_FANG).build(entries);
        helper.info(ModItems.HUMAN_HEART).build(entries);
        helper.info(ModItems.PURE_BLOOD_0, ModItems.PURE_BLOOD_1, ModItems.PURE_BLOOD_2, ModItems.PURE_BLOOD_3, ModItems.PURE_BLOOD_4).setFormats(translateComponent(ModEntities.VAMPIRE_BARON.getDescriptionId())).build(entries);
        helper.info(ModItems.VAMPIRE_BLOOD_BOTTLE).setFormats(
                translateComponent(ModEntities.VAMPIRE.getDescriptionId()),
                translateComponent(ModEntities.ADVANCED_VAMPIRE.getDescriptionId()),
                loc(ModItems.STAKE)).build(entries);
        helper.info(ModItems.VAMPIRE_BOOK).build(entries);
        helper.info(ModItems.OBLIVION_POTION).customPages(new PageTaskItemStack(ModTasks.OBLIVION_POTION)).build(entries);

        //Vampire
        helper.info(false, BloodBottleItem.getStackWithDamage(BloodBottleItem.AMOUNT)).build(entries);
        helper.info(ModItems.BLOOD_INFUSED_IRON_INGOT).recipes("vampire/blood_infused_iron_ingot", "vampire/blood_infused_enhanced_iron_ingot").build(entries);
        helper.info(ModItems.HEART_SEEKER_NORMAL, ModItems.HEART_SEEKER_ENHANCED, ModItems.HEART_SEEKER_ULTIMATE).recipes("vampire/heart_seeker_normal", "vampire/heart_seeker_enhanced").build(entries);
        helper.info(ModItems.HEART_STRIKER_NORMAL, ModItems.HEART_STRIKER_ENHANCED, ModItems.HEART_STRIKER_ULTIMATE).recipes("vampire/heart_striker_normal", "vampire/heart_striker_enhanced").build(entries);
        helper.info(ModItems.FEEDING_ADAPTER).customPages(new PageTaskItemStack(ModTasks.FEEDING_ADAPTER)).build(entries);
        helper.info(ModItems.VAMPIRE_MINION_BINDING, ModItems.VAMPIRE_MINION_UPGRADE_SIMPLE, ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED, ModItems.VAMPIRE_MINION_UPGRADE_SPECIAL).setFormats(loc(ModItems.VAMPIRE_MINION_BINDING), loc(ModItems.VAMPIRE_MINION_UPGRADE_SIMPLE), ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.VAMPIRE_MINION_UPGRADE_SIMPLE).getMinLevel() + 1, ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.VAMPIRE_MINION_UPGRADE_SIMPLE).getMaxLevel() + 1, loc(ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED), ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED).getMinLevel() + 1, ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.VAMPIRE_MINION_UPGRADE_ENHANCED).getMaxLevel() + 1, loc(ModItems.VAMPIRE_MINION_UPGRADE_SPECIAL), ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.VAMPIRE_MINION_UPGRADE_SPECIAL).getMinLevel() + 1, ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.VAMPIRE_MINION_UPGRADE_SPECIAL).getMaxLevel() + 1, Component.translatable(ModEntities.TASK_MASTER_VAMPIRE.getDescriptionId())).setLinks(new ResourceLocation("guide.vampirism.entity.taskmaster"), new ResourceLocation("guide.vampirism.vampire.lord")).build(entries);
        helper.info(ModItems.GARLIC_FINDER).setLinks(new ResourceLocation("guide.vampirism.blocks.garlic_diffuser")).recipes("vampire/garlic_finder").build(entries);
        helper.info(ModItems.VAMPIRE_CLOTHING_CROWN, ModItems.VAMPIRE_CLOTHING_HAT, ModItems.VAMPIRE_CLOTHING_LEGS, ModItems.VAMPIRE_CLOTHING_BOOTS, ModItems.VAMPIRE_CLOAK_RED_BLACK, ModItems.VAMPIRE_CLOAK_BLACK_RED, ModItems.VAMPIRE_CLOAK_BLACK_BLUE, ModItems.VAMPIRE_CLOAK_RED_BLACK, ModItems.VAMPIRE_CLOAK_BLACK_WHITE, ModItems.VAMPIRE_CLOAK_WHITE_BLACK).useCustomEntryName().setKeyName("vampire_clothing").recipes("vampire/vampire_clothing_legs", "vampire/vampire_clothing_boots", "vampire/vampire_clothing_hat", "vampire/vampire_clothing_crown", "vampire/vampire_cloak_black_red", "vampire/vampire_cloak_black_blue", "vampire/vampire_cloak_black_white", "vampire/vampire_cloak_red_black", "vampire/vampire_cloak_white_black").build(entries);
        helper.info(ModItems.AMULET, ModItems.RING, ModItems.OBI_BELT).setLinks(new ResourceLocation("guide.vampirism.vampire.vampirism_menu")).useCustomEntryName().setKeyName("accessories").build(entries);

        //Hunter
        helper.info(ModItems.INJECTION_EMPTY, ModItems.INJECTION_GARLIC, ModItems.INJECTION_SANGUINARE).recipes("general/injection_0", "general/injection_1", "general/injection_2").build(entries);
        helper.info(ModItems.HUNTER_INTEL_0).setLinks(new ResourceLocation("guide.vampirism.blocks.hunter_table")).setFormats(loc(ModBlocks.HUNTER_TABLE)).build(entries);
        helper.info(ModItems.ITEM_GARLIC).build(entries);
        helper.info(ModItems.PURIFIED_GARLIC).setFormats(loc(ModBlocks.GARLIC_DIFFUSER_NORMAL)).setLinks(new ResourceLocation("guide.vampirism.blocks.garlic_diffuser")).recipes("alchemical_cauldron/purified_garlic").build(entries);
        helper.info(ModItems.PITCHFORK).recipes("weapontable/pitchfork").build(entries);
        helper.info(ModItems.STAKE).setFormats(((int) (VampirismConfig.BALANCE.hsInstantKill1MaxHealth.get() * 100)) + "%").recipes("hunter/stake").build(entries);
        helper.info(ModItems.BASIC_CROSSBOW, ModItems.ENHANCED_CROSSBOW, ModItems.BASIC_DOUBLE_CROSSBOW, ModItems.ENHANCED_DOUBLE_CROSSBOW, ModItems.BASIC_TECH_CROSSBOW, ModItems.ENHANCED_TECH_CROSSBOW).setFormats(loc(ModItems.CROSSBOW_ARROW_NORMAL), loc(ModItems.TECH_CROSSBOW_AMMO_PACKAGE)).setLinks(new ResourceLocation("guide.vampirism.items.crossbow_arrow_normal")).recipes("weapontable/basic_crossbow", "weapontable/enhanced_crossbow", "weapontable/basic_double_crossbow", "weapontable/enhanced_double_crossbow", "weapontable/basic_tech_crossbow", "weapontable/enhanced_tech_crossbow", "weapontable/tech_crossbow_ammo_package").useCustomEntryName().setKeyName("crossbows").build(entries);
        helper.info(ModItems.CROSSBOW_ARROW_NORMAL, ModItems.CROSSBOW_ARROW_SPITFIRE, ModItems.CROSSBOW_ARROW_VAMPIRE_KILLER).recipes("hunter/crossbow_arrow_normal", "weapontable/crossbow_arrow_spitfire", "weapontable/crossbow_arrow_vampire_killer").build(entries);
        helper.info(ModItems.HOLY_WATER_BOTTLE_NORMAL, ModItems.HOLY_WATER_BOTTLE_ENHANCED, ModItems.HOLY_WATER_BOTTLE_ULTIMATE).setLinks(new ResourceLocation("guide.vampirism.hunter.vamp_slayer"), new ResourceLocation("guide.vampirism.items.pure_salt")).setFormats(loc(ModItems.PURE_SALT_WATER), loc(ModItems.PURE_SALT_WATER), loc(ModItems.PURE_SALT)).brewingItems(ModItems.PURE_SALT_WATER, ModItems.HOLY_WATER_SPLASH_BOTTLE_NORMAL).setKeyName("holy_water_bottle").build(entries);
        helper.info(ModItems.PURE_SALT).setLinks(new ResourceLocation("guide.vampirism.items.holy_water_bottle")).setFormats(loc(ModItems.PURE_SALT), loc(ModItems.PURE_SALT), loc(ModBlocks.ALCHEMICAL_CAULDRON)).recipes("alchemical_cauldron/pure_salt").build(entries);
        helper.info(ModItems.ITEM_ALCHEMICAL_FIRE).setLinks(new ResourceLocation("guide.vampirism.items.crossbow_arrow_normal")).recipes("alchemical_cauldron/alchemical_fire_4", "alchemical_cauldron/alchemical_fire_5", "alchemical_cauldron/alchemical_fire_6").build(entries);
        helper.info(ModItems.ARMOR_OF_SWIFTNESS_CHEST_NORMAL, ModItems.ARMOR_OF_SWIFTNESS_CHEST_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_CHEST_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_LEGS_NORMAL, ModItems.ARMOR_OF_SWIFTNESS_LEGS_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_LEGS_ULTIMATE, ModItems.ARMOR_OF_SWIFTNESS_HEAD_NORMAL, ModItems.ARMOR_OF_SWIFTNESS_HEAD_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_HEAD_ULTIMATE, ModItems.ARMOR_OF_SWIFTNESS_FEET_NORMAL, ModItems.ARMOR_OF_SWIFTNESS_FEET_ENHANCED, ModItems.ARMOR_OF_SWIFTNESS_FEET_ULTIMATE).setKeyName("armor_of_swiftness").recipes("weapontable/armor_of_swiftness_chest_normal", "weapontable/armor_of_swiftness_legs_normal", "weapontable/armor_of_swiftness_head_normal", "weapontable/armor_of_swiftness_feet_normal", "weapontable/armor_of_swiftness_chest_enhanced", "weapontable/armor_of_swiftness_legs_enhanced", "weapontable/armor_of_swiftness_head_enhanced", "weapontable/armor_of_swiftness_feet_enhanced").build(entries);
        helper.info(ModItems.HUNTER_COAT_CHEST_NORMAL, ModItems.HUNTER_COAT_CHEST_ENHANCED, ModItems.HUNTER_COAT_CHEST_ENHANCED, ModItems.HUNTER_COAT_LEGS_NORMAL, ModItems.HUNTER_COAT_LEGS_ENHANCED, ModItems.HUNTER_COAT_LEGS_ULTIMATE, ModItems.HUNTER_COAT_HEAD_NORMAL, ModItems.HUNTER_COAT_HEAD_ENHANCED, ModItems.HUNTER_COAT_HEAD_ULTIMATE, ModItems.HUNTER_COAT_FEET_NORMAL, ModItems.HUNTER_COAT_FEET_ENHANCED, ModItems.HUNTER_COAT_FEET_ULTIMATE).setKeyName("hunter_coat").recipes("weapontable/hunter_coat_chest_normal", "weapontable/hunter_coat_legs_normal", "weapontable/hunter_coat_head_normal", "weapontable/hunter_coat_feet_normal", "weapontable/hunter_coat_chest_enhanced", "weapontable/hunter_coat_legs_enhanced", "weapontable/hunter_coat_head_enhanced", "weapontable/hunter_coat_feet_enhanced").build(entries);
        helper.info(ModItems.HUNTER_AXE_NORMAL, ModItems.HUNTER_AXE_ENHANCED, ModItems.HUNTER_AXE_ULTIMATE).setKeyName("hunter_axe").recipes("weapontable/hunter_axe_normal", "weapontable/hunter_axe_enhanced").build(entries);
        helper.info(ModItems.HUNTER_MINION_EQUIPMENT, ModItems.HUNTER_MINION_UPGRADE_SIMPLE, ModItems.HUNTER_MINION_UPGRADE_ENHANCED, ModItems.HUNTER_MINION_UPGRADE_SPECIAL).setFormats(loc(ModItems.HUNTER_MINION_EQUIPMENT), loc(ModItems.HUNTER_MINION_UPGRADE_SIMPLE), ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.HUNTER_MINION_UPGRADE_SIMPLE).getMinLevel() + 1, ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.HUNTER_MINION_UPGRADE_SIMPLE).getMaxLevel() + 1, loc(ModItems.HUNTER_MINION_UPGRADE_ENHANCED), ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.HUNTER_MINION_UPGRADE_ENHANCED).getMinLevel() + 1, ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.HUNTER_MINION_UPGRADE_ENHANCED).getMaxLevel() + 1, loc(ModItems.HUNTER_MINION_UPGRADE_SPECIAL), ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.HUNTER_MINION_UPGRADE_SPECIAL).getMinLevel() + 1, ((de.teamlapen.vampirism.items.MinionUpgradeItem) ModItems.HUNTER_MINION_UPGRADE_SPECIAL).getMaxLevel() + 1, Component.translatable(ModEntities.TASK_MASTER_HUNTER.getDescriptionId())).setLinks(new ResourceLocation("guide.vampirism.entity.taskmaster"), new ResourceLocation("guide.vampirism.hunter.lord")).build(entries);
        helper.info(ModItems.CRUCIFIX_NORMAL, ModItems.CRUCIFIX_ENHANCED, ModItems.CRUCIFIX_ULTIMATE).setKeyName("crucifix").recipes("hunter/crucifix","weapontable/crucifix_enhanced", "weapontable/crucifix_ultimate").build(entries);
        return entries;
    }

    private static @NotNull Map<ResourceLocation, EntryAbstract> buildBlocks(@NotNull BookHelper helper) {
        Map<ResourceLocation, EntryAbstract> entries = new LinkedHashMap<>();
        String base = "guide.vampirism.blocks.";
        //General
        // The Forge-only castle recipe IDs are not registered by the Fabric port.
        helper.info(ModBlocks.DARK_STONE_BRICKS).setKeyName("castle_block_dark_brick").build(entries);
        helper.info(ModBlocks.VAMPIRE_ORCHID).build(entries);
        //Vampire
        helper.info(ModBlocks.BLOOD_CONTAINER).recipes("vampire/blood_container").build(entries);
        helper.info(ModBlocks.ALTAR_INSPIRATION).setLinks(new ResourceLocation("guide.vampirism.vampire.leveling")).recipes("vampire/altar_inspiration").build(entries);
        helper.info(ModBlocks.ALTAR_INFUSION).setLinks(new ResourceLocation("guide.vampirism.vampire.leveling")).recipes("vampire/altar_infusion", "vampire/altar_pillar", "vampire/altar_tip").build(entries);
        helper.info(ModBlocks.COFFIN_RED).setKeyName("blocks.coffin").useCustomEntryName().recipes("vampire/coffin_red").build(entries);
        helper.info(ModBlocks.ALTAR_CLEANSING).build(entries);
        //Hunter
        helper.info(true, new ItemStack(ModBlocks.MED_CHAIR)).setKeyName("item_med_chair").setFormats(loc(ModItems.INJECTION_GARLIC), loc(ModItems.INJECTION_SANGUINARE)).recipes("hunter/item_med_chair").build(entries);
        helper.info(ModBlocks.HUNTER_TABLE).setFormats(loc(ModItems.HUNTER_INTEL_0)).setLinks(new ResourceLocation("guide.vampirism.hunter.leveling"), new ResourceLocation("guide.vampirism.items.hunter_intel_0")).recipes("hunter/hunter_table").build(entries);
        helper.info(ModBlocks.WEAPON_TABLE).recipes("hunter/weapon_table").build(entries);
        helper.info(ModBlocks.ALCHEMICAL_CAULDRON).recipes("hunter/alchemical_cauldron").build(entries);
        int cn = VampirismConfig.BALANCE.hsGarlicDiffuserNormalDist.get() * 2 + 1;
        int ce = VampirismConfig.BALANCE.hsGarlicDiffuserEnhancedDist.get() * 2 + 1;
        helper.info(ModBlocks.GARLIC_DIFFUSER_NORMAL, ModBlocks.GARLIC_DIFFUSER_WEAK, ModBlocks.GARLIC_DIFFUSER_WEAK).setFormats(cn, cn, ce, ce, loc(ModItems.PURIFIED_GARLIC)).useCustomEntryName().setKeyName("garlic_diffuser").setLinks(new ResourceLocation("guide.vampirism.items.item_garlic"), new ResourceLocation("guide.vampirism.items.purified_garlic"), new ResourceLocation("guide.vampirism.items.holy_water_bottle")).recipes("hunter/garlic_diffuser_normal", "hunter/garlic_diffuser_improved", "alchemical_cauldron/garlic_diffuser_core", "alchemical_cauldron/garlic_diffuser_core_improved").build(entries);
        helper.info(ModBlocks.BLOOD_PEDESTAL).recipes("vampire/blood_pedestal").build(entries);
        helper.info(ModBlocks.BLOOD_GRINDER).recipes("general/blood_grinder").setFormats(loc(ModItems.HUMAN_HEART), loc(Items.BEEF), loc(ModBlocks.BLOOD_SIEVE)).build(entries);
        helper.info(ModBlocks.BLOOD_SIEVE).recipes("general/blood_sieve").setFormats(Component.translatable("item.vampirism.impure_blood_bucket"), loc(ModBlocks.BLOOD_GRINDER)).setLinks(new ResourceLocation("guide.vampirism.blocks.blood_grinder")).build(entries);
        helper.info(ModBlocks.TOTEM_TOP_CRAFTED, ModBlocks.TOTEM_TOP).setLinks(new ResourceLocation("guide.vampirism.blocks.totem_base"), new ResourceLocation("guide.vampirism.world.villages")).build(entries);
        helper.info(ModBlocks.TOTEM_BASE).recipes("general/totem_base").setLinks(new ResourceLocation("guide.vampirism.blocks.totem_top_crafted"), new ResourceLocation("guide.vampirism.world.villages")).build(entries);
        helper.info(ModBlocks.POTION_TABLE).recipes("hunter/potion_table").customPages(generatePotionMixes()).build(entries);
        ItemStack activatedOil = ((de.teamlapen.vampirism.items.OilBottleItem) ModItems.OIL_BOTTLE).withOil(ModOils.VAMPIRE_BLOOD.get());
        helper.info(ModBlocks.ALCHEMY_TABLE).recipes("alchemy_table").setFormats(ModItems.OIL_BOTTLE.getName(activatedOil)).build(entries);

        List<IPage> decorativeBlocks = new ArrayList<>(PageHelper.pagesForLongText(translateComponent(base + "decorative.text"), ModItems.ITEM_CANDELABRA));
        decorativeBlocks.add(helper.getRecipePage(new ResourceLocation(REFERENCE.MODID, "vampire/candelabra")));
        decorativeBlocks.add(helper.getRecipePage(new ResourceLocation(REFERENCE.MODID, "vampire/chandelier")));
        decorativeBlocks.add(helper.getRecipePage(new ResourceLocation(REFERENCE.MODID, "hunter/cross")));
        decorativeBlocks.add(helper.getRecipePage(new ResourceLocation(REFERENCE.MODID, "general/tombstone1")));
        decorativeBlocks.add(helper.getRecipePage(new ResourceLocation(REFERENCE.MODID, "general/tombstone2")));
        decorativeBlocks.add(helper.getRecipePage(new ResourceLocation(REFERENCE.MODID, "general/tombstone3")));
        decorativeBlocks.add(helper.getRecipePage(new ResourceLocation(REFERENCE.MODID, "general/grave_cage")));

        entries.put(new ResourceLocation(base + "decorative"), new EntryItemStack(decorativeBlocks, Component.translatable(base + "decorative.title"), new ItemStack(ModItems.ITEM_CANDELABRA)));
        return entries;
    }

    public static @NotNull Map<ResourceLocation, EntryAbstract> buildChangelog(BookHelper helper) {
        Map<ResourceLocation, EntryAbstract> entries = new LinkedHashMap<>();
        String base = "guide.vampirism.changelog.";
        entries.put(new ResourceLocation(base + "port"), buildChangelogPort());
        return entries;
    }

    public static @NotNull EntryAbstract buildChangelogPort() {
        String base = "guide.vampirism.changelog.port.";
        List<IPage> pages = new ArrayList<>(PageHelper.pagesForLongText(translateComponent(base + "overview.text")));
        pages.addAll(PageHelper.pagesForLongText(translateComponent(base + "features.text")));
        return new EntryItemStack(pages, translateComponent(base + "title"), new ItemStack(Items.WRITABLE_BOOK));
    }

    public static @NotNull EntryAbstract buildChangelog1_8() {
        String base = "guide.vampirism.changelog.";
        String base1_8 = base + "v1_8.";

        //Vampirism 1.8
        List<IPage> v1_8 = new ArrayList<>(PageHelper.pagesForLongText(translateComponent(base1_8 + "overview.text")));
        //vampirism menu
        List<IPage> vampirism_menu = PageHelper.pagesForLongText(translateComponent(base1_8 + "vampirism_menu.text", Component.translatable("guide.vampirism.changelog.v1_8.menu_old_key")));
        vampirism_menu.add(new PageTextImage(translateComponent(base1_8 + "vampirism_menu.image"), new ResourceLocation(IMAGE_BASE + "vampirism_menu.png"), false));
        v1_8.addAll(vampirism_menu);
        //vampire accessories
        List<IPage> accessories = PageHelper.pagesForLongText(translateComponent(base1_8 + "accessories.text"));
        accessories.add(new PageTextImage(translateComponent(base1_8 + "accessories.image"), new ResourceLocation(IMAGE_BASE + "vampire_accessories.png"), false));
        v1_8.addAll(accessories);
        //vampire armor
        List<IPage> armor = PageHelper.pagesForLongText(translateComponent(base1_8 + "vampire_armor.text"));
        v1_8.addAll(armor);
        //vampire immortality
        List<IPage> immortality = PageHelper.pagesForLongText(translateComponent(base1_8 + "vampire_immortality.text"));
        v1_8.addAll(immortality);
        //task changes
        List<IPage> task_changes = PageHelper.pagesForLongText(translateComponent(base1_8 + "tasks.text"));
        v1_8.addAll(task_changes);
        //raids
        List<IPage> raids = PageHelper.pagesForLongText(translateComponent(base1_8 + "raids.text"));
        v1_8.addAll(raids);
        //skills
        List<IPage> skills = PageHelper.pagesForLongText(translateComponent(base1_8 + "skills.text"));
        skills.add(new PageTextImage(translateComponent(base1_8 + "skills.vista.image"), new ResourceLocation(REFERENCE.MODID, "textures/skills/vampire_forest_fog.png"), false));
        skills.add(new PageTextImage(translateComponent(base1_8 + "skills.neonatal.image"), new ResourceLocation(REFERENCE.MODID, "textures/skills/neonatal_decrease.png"), false));
        skills.add(new PageTextImage(translateComponent(base1_8 + "skills.dbno.image"), new ResourceLocation(REFERENCE.MODID, "textures/skills/dbno_duration.png"), false));
        skills.add(new PageTextImage(translateComponent(base1_8 + "skills.hissing.image"), new ResourceLocation(REFERENCE.MODID, "textures/actions/hissing.png"), false));
        v1_8.addAll(skills);
        //balancing
        List<IPage> balancing = PageHelper.pagesForLongText(translateComponent(base1_8 + "balancing.text"));
        v1_8.addAll(balancing);
        //misc
        List<IPage> misc = PageHelper.pagesForLongText(translateComponent(base1_8 + "misc.text"));
        v1_8.addAll(misc);
        return new EntryItemStack(v1_8, Component.literal("Vampirism 1.8"), new ItemStack(Items.WRITABLE_BOOK));
    }

    public static EntryAbstract buildChangelog1_9() {
        String base = "guide.vampirism.changelog.";
        String base1_9 = base + "v1_9.";

        //Vampirism 1.9
        List<IPage> v1_9 = new ArrayList<>(PageHelper.pagesForLongText(translateComponent(base1_9 + "overview.text")));

        //general
        List<IPage> general = PageHelper.pagesForLongText(translateComponent(base1_9 + "general.text"));
        v1_9.addAll(general);

        //weapon oils
        List<IPage> oils = PageHelper.pagesForLongText(translateComponent(base1_9 + "oils.text"));
        v1_9.addAll(oils);

        //lord skills
        List<IPage> skills = PageHelper.pagesForLongText(translateComponent(base1_9 + "skills.text"));
        v1_9.addAll(skills);

        //item blessing
        List<IPage> blessing = PageHelper.pagesForLongText(translateComponent(base1_9 + "blessing.text"));
        v1_9.addAll(blessing);

        //crucifix
        List<IPage> crucifix = PageHelper.pagesForLongText(translateComponent(base1_9 + "crucifix.text"));
        v1_9.addAll(crucifix);

        //vampire infection
        List<IPage> infection = PageHelper.pagesForLongText(translateComponent(base1_9 + "infection.text"));
        v1_9.addAll(infection);

        //crossbows
        List<IPage> crossbows = PageHelper.pagesForLongText(translateComponent(base1_9 + "crossbows.text"));
        v1_9.addAll(crossbows);

        //curing creatures
        List<IPage> curing = PageHelper.pagesForLongText(translateComponent(base1_9 + "curing.text"));
        v1_9.addAll(curing);

        return new EntryItemStack(v1_9, Component.literal("Vampirism 1.9"), new ItemStack(Items.WRITABLE_BOOK));
    }

    private static IPage @NotNull [] generatePotionMixes() {
        IPage[] pages = new IPage[6];
        pages[0] = new PagePotionTableMix(HunterSkills.DURABLE_BREWING.getName(), VampirismAPI.extendedBrewingRecipeRegistry().getPotionMixes().stream().filter(mix -> mix.durable && !mix.concentrated && !mix.efficient).toArray(ExtendedPotionMix[]::new));
        pages[1] = new PagePotionTableMix(HunterSkills.CONCENTRATED_BREWING.getName(), VampirismAPI.extendedBrewingRecipeRegistry().getPotionMixes().stream().filter(mix -> mix.concentrated && !mix.durable && !mix.efficient).toArray(ExtendedPotionMix[]::new));
        pages[2] = new PagePotionTableMix(HunterSkills.DURABLE_BREWING.getName().copy().append("\n").append(HunterSkills.EFFICIENT_BREWING.getName()), VampirismAPI.extendedBrewingRecipeRegistry().getPotionMixes().stream().filter(mix -> mix.durable && !mix.concentrated && mix.efficient).toArray(ExtendedPotionMix[]::new));
        pages[3] = new PagePotionTableMix(HunterSkills.CONCENTRATED_BREWING.getName().copy().append("\n").append(HunterSkills.EFFICIENT_BREWING.getName()), VampirismAPI.extendedBrewingRecipeRegistry().getPotionMixes().stream().filter(mix -> mix.concentrated && !mix.durable && mix.efficient).toArray(ExtendedPotionMix[]::new));
        pages[4] = new PagePotionTableMix(HunterSkills.MASTER_BREWER.getName(), VampirismAPI.extendedBrewingRecipeRegistry().getPotionMixes().stream().filter(mix -> mix.master && !mix.durable && !mix.concentrated && !mix.efficient).toArray(ExtendedPotionMix[]::new));
        pages[5] = new PagePotionTableMix(HunterSkills.MASTER_BREWER.getName().copy().append("\n").append(HunterSkills.EFFICIENT_BREWING.getName()), VampirismAPI.extendedBrewingRecipeRegistry().getPotionMixes().stream().filter(mix -> mix.master && !mix.durable && !mix.concentrated && mix.efficient).toArray(ExtendedPotionMix[]::new));
        return pages;
    }

    public static @NotNull MutableComponent translateComponent(String key, Object... format) {
        return Component.translatable(key, format);
    }

    public static @NotNull String translate(String key, Object... format) {
        return Component.translatable(key, format).getString().replace("\\n", "\n");
    }


    @Nullable
    @Override
    public Book buildBook() {
        BookBinder binder = new BookBinder(new ResourceLocation("vampirism", "guidebook"));
        binder.setGuideTitleKey("guide.vampirism.title");
        binder.setItemNameKey("guide.vampirism");
        binder.setHeaderKey("guide.vampirism.welcome");
        binder.setAuthor(Component.literal("Maxanier"));
        binder.setColor(Color.WHITE.getRGB());
        binder.setSpawnWithBook();
        binder.setContentProvider(GuideBook::buildCategories);
        return guideBook = binder.build();
    }

    @Nullable
    @Override
    public ResourceLocation getModel() {
        // Use the normal item model at guideapi_vp:vampirism-guidebook directly.
        // This avoids relying on the optional provider-model redirection path.
        return null;
    }
}
