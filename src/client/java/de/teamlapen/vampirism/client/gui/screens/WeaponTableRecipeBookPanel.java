package de.teamlapen.vampirism.client.gui.screens;

import de.teamlapen.vampirism.api.entity.player.hunter.IHunterPlayer;
import de.teamlapen.vampirism.api.entity.player.skills.ISkill;
import de.teamlapen.vampirism.api.items.IWeaponTableRecipe;
import de.teamlapen.vampirism.core.VampirismComponentKeys;
import de.teamlapen.vampirism.inventory.WeaponTableMenu;
import de.teamlapen.vampirism.inventory.WeaponTableRecipeBookPolicy;
import net.minecraft.client.ClientRecipeBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.RecipeBookCategories;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StateSwitchingButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeBookPage;
import net.minecraft.client.gui.screens.recipebook.RecipeBookTabButton;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.client.searchtree.SearchRegistry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundRecipeBookChangeSettingsPacket;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

/** Client-only Weapon Table browser backed by vanilla recipe buttons and placement packets. */
public final class WeaponTableRecipeBookPanel extends RecipeBookComponent {

    private static final int BOOK_WIDTH = 147;
    private static final int BOOK_HEIGHT = 166;
    private static final int WIDE_OFFSET = 86;
    private static final int MAX_SEARCH_LENGTH = 50;

    private final RecipeBookPage page = new RecipeBookPage();
    private final StackedContents stackedContents = new StackedContents();
    private WeaponTableMenu weaponMenu;
    private ClientRecipeBook clientBook;
    private EditBox searchBox;
    private StateSwitchingButton filterButton;
    private RecipeBookTabButton tabButton;
    private Minecraft client;
    private int screenWidth;
    private int screenHeight;
    private boolean widthTooNarrow;
    private boolean visible;

    public void initialize(@NotNull Minecraft client, @NotNull WeaponTableMenu menu, int width, int height, boolean narrow) {
        String previousSearch = this.searchBox == null ? "" : this.searchBox.getValue();
        this.client = client;
        this.minecraft = client;
        this.menu = menu;
        this.weaponMenu = menu;
        this.clientBook = client.player.getRecipeBook();
        this.screenWidth = width;
        this.screenHeight = height;
        this.widthTooNarrow = narrow;
        this.visible = this.clientBook.isOpen(menu.getRecipeBookType());

        this.searchBox = new EditBox(client.font, panelX(), panelY() + 14, 79, 12,
                Component.translatable("itemGroup.search"));
        this.searchBox.setMaxLength(MAX_SEARCH_LENGTH);
        this.searchBox.setTextColor(0xFFFFFF);
        this.searchBox.setHint(Component.translatable("gui.recipebook.search_hint"));
        this.searchBox.setValue(previousSearch);
        this.searchBox.setResponder(value -> rebuildCollections(false));

        initializePage();

        this.filterButton = new StateSwitchingButton(panelX() + 110, panelY() + 12, 26, 16,
                this.clientBook.isFiltering(menu));
        this.filterButton.initTextureValues(152, 41, 28, 18, RECIPE_BOOK_LOCATION);
        this.filterButton.setTooltip(Tooltip.create(Component.translatable(filterTooltipKey())));

        this.tabButton = new RecipeBookTabButton(RecipeBookCategories.UNKNOWN);
        this.tabButton.setPosition(panelX() - 30, panelY() + 3);
        this.tabButton.setStateTriggered(true);
        this.tabButton.visible = true;

        refreshCollections(true);
    }

    public int updateScreenPosition(int width, int imageWidth) {
        this.screenWidth = width;
        return this.visible && !this.widthTooNarrow
                ? 177 + (width - imageWidth - 200) / 2
                : (width - imageWidth) / 2;
    }

    public boolean isVisible() {
        return this.visible;
    }

    public boolean isNarrow() {
        return this.widthTooNarrow;
    }

    public int panelX() {
        return (this.screenWidth - BOOK_WIDTH) / 2 - (this.visible && !this.widthTooNarrow ? WIDE_OFFSET : 0);
    }

    public int panelY() {
        return (this.screenHeight - BOOK_HEIGHT) / 2;
    }

    public void toggleVisibility() {
        setVisible(!this.visible);
    }

    public void setVisible(boolean visible) {
        if (visible == this.visible) {
            return;
        }
        this.visible = visible;
        this.clientBook.setBookSetting(this.weaponMenu.getRecipeBookType(), visible,
                this.clientBook.isFiltering(this.weaponMenu.getRecipeBookType()));
        this.searchBox.setFocused(false);
        if (!visible) {
            this.page.setInvisible();
        } else {
            initializePage();
            refreshCollections(true);
        }
        sendSettings();
    }

    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTicks) {
        if (!this.visible) {
            return;
        }
        int x = panelX();
        int y = panelY();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 100.0F);
        graphics.blit(RECIPE_BOOK_LOCATION, x, y, 1, 1, BOOK_WIDTH, BOOK_HEIGHT);
        this.searchBox.setX(x + 26);
        this.searchBox.setY(y + 14);
        this.searchBox.render(graphics, mouseX, mouseY, partialTicks);
        this.tabButton.setPosition(x - 30, y + 3);
        this.tabButton.render(graphics, mouseX, mouseY, partialTicks);
        this.filterButton.setX(x + 110);
        this.filterButton.setY(y + 12);
        this.filterButton.render(graphics, mouseX, mouseY, partialTicks);
        this.page.render(graphics, x, y, mouseX, mouseY, partialTicks);
        graphics.pose().popPose();
    }

    public void renderPanelTooltip(@NotNull GuiGraphics graphics, int leftPos, int topPos, int mouseX, int mouseY) {
        if (!this.visible) {
            return;
        }
        this.page.renderTooltip(graphics, mouseX, mouseY);
        for (int i = 0; i < this.ghostRecipe.size(); i++) {
            var ingredient = this.ghostRecipe.get(i);
            int x = leftPos + ingredient.getX();
            int y = topPos + ingredient.getY();
            if (mouseX >= x && mouseY >= y && mouseX < x + 16 && mouseY < y + 16) {
                ItemStack stack = ingredient.getItem();
                if (!stack.isEmpty()) {
                    graphics.renderComponentTooltip(this.client.font,
                            Screen.getTooltipFromItem(this.client, stack), mouseX, mouseY);
                }
            }
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.visible) {
            return false;
        }
        int x = panelX();
        int y = panelY();
        if (this.page.mouseClicked(mouseX, mouseY, button, x, y, BOOK_WIDTH, BOOK_HEIGHT)) {
            Recipe<?> recipe = this.page.getLastClickedRecipe();
            RecipeCollection collection = this.page.getLastClickedRecipeCollection();
            if (recipe != null && collection != null && WeaponTableRecipeBookPolicy.isWeaponTableRecipe(recipe)) {
                this.ghostRecipe.clear();
                this.client.gameMode.handlePlaceRecipe(this.weaponMenu.containerId, recipe, Screen.hasShiftDown());
                if (this.widthTooNarrow) {
                    setVisible(false);
                }
            }
            return true;
        }
        if (this.searchBox.mouseClicked(mouseX, mouseY, button)) {
            this.searchBox.setFocused(true);
            return true;
        }
        this.searchBox.setFocused(false);
        if (this.filterButton.mouseClicked(mouseX, mouseY, button)) {
            boolean filtering = !this.clientBook.isFiltering(this.weaponMenu);
            this.clientBook.setFiltering(this.weaponMenu.getRecipeBookType(), filtering);
            this.clientBook.setBookSetting(this.weaponMenu.getRecipeBookType(), this.visible, filtering);
            this.filterButton.setStateTriggered(filtering);
            this.filterButton.setTooltip(Tooltip.create(Component.translatable(filterTooltipKey())));
            sendSettings();
            refreshCollections(false);
            return true;
        }
        if (this.tabButton.mouseClicked(mouseX, mouseY, button)) {
            this.tabButton.setStateTriggered(true);
            return true;
        }
        return contains(mouseX, mouseY);
    }

    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!this.visible) {
            return false;
        }
        if (keyCode == 256 && this.widthTooNarrow) {
            setVisible(false);
            return true;
        }
        if (this.searchBox.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        if (this.searchBox.isFocused() && keyCode != 256) {
            return true;
        }
        if (this.client.options.keyChat.matches(keyCode, scanCode)) {
            this.searchBox.setFocused(true);
            return true;
        }
        return false;
    }

    public boolean charTyped(char codePoint, int modifiers) {
        if (!this.visible || !this.searchBox.isFocused()) {
            return false;
        }
        boolean changed = this.searchBox.charTyped(codePoint, modifiers);
        if (changed) {
            rebuildCollections(false);
        }
        return changed;
    }

    public void tick() {
        if (this.visible) {
            this.searchBox.tick();
            refreshCollections(false);
        }
    }

    public void slotClicked(@Nullable Slot slot) {
        if (slot != null && slot.index < this.weaponMenu.getSize()) {
            this.ghostRecipe.clear();
        }
        if (this.visible) {
            refreshCollections(false);
        }
    }

    public void recipesUpdated() {
        refreshCollections(true);
    }

    public boolean hasClickedOutside(double mouseX, double mouseY, int leftPos, int topPos,
                                     int imageWidth, int imageHeight, int mouseButton) {
        if (!this.visible) {
            return true;
        }
        boolean outsideMenu = mouseX < leftPos || mouseY < topPos
                || mouseX >= leftPos + imageWidth || mouseY >= topPos + imageHeight;
        return outsideMenu && !contains(mouseX, mouseY)
                && !this.tabButton.isHoveredOrFocused();
    }

    public boolean contains(double mouseX, double mouseY) {
        int x = panelX();
        int y = panelY();
        return mouseX >= x - 30 && mouseY >= y
                && mouseX < x + BOOK_WIDTH && mouseY < y + BOOK_HEIGHT;
    }

    @Override
    public void setFocused(boolean focused) {
        if (this.searchBox != null) {
            this.searchBox.setFocused(focused);
        }
    }

    @Override
    public boolean isFocused() {
        return this.searchBox != null && this.searchBox.isFocused();
    }

    @Override
    public void setupGhostRecipe(@NotNull Recipe<?> recipe, @NotNull List<Slot> slots) {
        if (!WeaponTableRecipeBookPolicy.isWeaponTableRecipe(recipe)
                || slots.size() < WeaponTableRecipeBookPolicy.MENU_SIZE) {
            this.ghostRecipe.clear();
            return;
        }
        this.ghostRecipe.clear();
        this.ghostRecipe.setRecipe(recipe);
        ItemStack output = recipe.getResultItem(this.client.level.registryAccess());
        this.ghostRecipe.addIngredient(Ingredient.of(output), slots.get(WeaponTableRecipeBookPolicy.RESULT_SLOT).x,
                slots.get(WeaponTableRecipeBookPolicy.RESULT_SLOT).y);
        this.placeRecipe(WeaponTableRecipeBookPolicy.GRID_WIDTH, WeaponTableRecipeBookPolicy.GRID_HEIGHT,
                WeaponTableRecipeBookPolicy.RESULT_SLOT, recipe, recipe.getIngredients().iterator(), 0);
    }

    @Override
    public void addItemToSlot(java.util.Iterator<Ingredient> ingredients, int slotIndex, int x, int y, int occupied) {
        Ingredient ingredient = ingredients.next();
        if (!ingredient.isEmpty() && slotIndex >= 0 && slotIndex < this.weaponMenu.slots.size()) {
            Slot slot = this.weaponMenu.slots.get(slotIndex);
            this.ghostRecipe.addIngredient(ingredient, slot.x, slot.y);
        }
    }

    private void refreshCollections(boolean forceFirstPage) {
        if (this.client == null || this.client.player == null || this.client.level == null || this.weaponMenu == null) {
            return;
        }
        this.stackedContents.clear();
        this.client.player.getInventory().fillStackedContents(this.stackedContents);
        this.weaponMenu.fillCraftSlotsStackedContents(this.stackedContents);

        RegistryAccess registryAccess = this.client.level.registryAccess();
        Map<String, List<Recipe<?>>> grouped = new LinkedHashMap<>();
        List<Recipe<?>> recipes = new ArrayList<>(this.client.level.getRecipeManager().getRecipes());
        recipes.sort(Comparator.comparing(recipe -> recipe.getId().toString()));
        boolean hunter = WeaponTableRecipeBookPolicy.isHunterFactionPlayer(this.client.player);
        for (Recipe<?> recipe : recipes) {
            boolean correctType = WeaponTableRecipeBookPolicy.isWeaponTableRecipe(recipe);
            boolean skillsEnabled = correctType && hasRequiredSkills((IWeaponTableRecipe) recipe);
            if (!WeaponTableRecipeBookPolicy.shouldShowRecipe(this.clientBook.contains(recipe), correctType,
                    hunter, skillsEnabled) || recipe.isSpecial() || recipe.isIncomplete()
                    || !recipe.canCraftInDimensions(WeaponTableRecipeBookPolicy.GRID_WIDTH,
                    WeaponTableRecipeBookPolicy.GRID_HEIGHT)) {
                continue;
            }
            String group = recipe.getGroup();
            String key = group.isEmpty() ? "recipe:" + recipe.getId() : "group:" + group;
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(recipe);
        }

        List<RecipeCollection> collections = new ArrayList<>();
        String query = this.searchBox == null ? "" : this.searchBox.getValue().toLowerCase(Locale.ROOT);
        Set<net.minecraft.resources.ResourceLocation> matchingRecipeIds = new HashSet<>();
        if (!query.isEmpty()) {
            this.client.getSearchTree(SearchRegistry.RECIPE_COLLECTIONS).search(query).forEach(collection ->
                    collection.getRecipes().forEach(recipe -> matchingRecipeIds.add(recipe.getId())));
        }
        for (List<Recipe<?>> group : grouped.values()) {
            RecipeCollection collection = new RecipeCollection(registryAccess, group);
            collection.updateKnownRecipes(this.clientBook);
            collection.canCraft(this.stackedContents, this.weaponMenu.getGridWidth(),
                    this.weaponMenu.getGridHeight(), this.clientBook);
            if (!collection.hasKnownRecipes() || !collection.hasFitting()) {
                continue;
            }
            if (!query.isEmpty() && !matchesSearch(collection, matchingRecipeIds)) {
                continue;
            }
            if (this.clientBook.isFiltering(this.weaponMenu) && !collection.hasCraftable()) {
                continue;
            }
            collections.add(collection);
        }
        this.page.updateCollections(collections, forceFirstPage);
        this.tabButton.visible = !collections.isEmpty();
        if (!collections.isEmpty()) {
            this.tabButton.updateVisibility(this.clientBook);
            this.tabButton.visible = true;
        }
    }

    private void initializePage() {
        this.page.init(this.client, panelX(), panelY());
        this.page.addListener(this);
    }

    private boolean matchesSearch(RecipeCollection collection, Set<net.minecraft.resources.ResourceLocation> matchingRecipeIds) {
        return collection.getRecipes().stream().anyMatch(recipe -> matchingRecipeIds.contains(recipe.getId()));
    }

    private static boolean hasRequiredSkills(IWeaponTableRecipe recipe) {
        return VampirismComponentKeys.HUNTER_PLAYER.maybeGet(Minecraft.getInstance().player)
                .map(player -> skillsEnabled(player, recipe.getRequiredSkills()))
                .orElse(false);
    }

    private static boolean skillsEnabled(IHunterPlayer player, ISkill<IHunterPlayer>[] requiredSkills) {
        for (ISkill<IHunterPlayer> skill : requiredSkills) {
            if (!player.getSkillHandler().isSkillEnabled(skill)) {
                return false;
            }
        }
        return true;
    }

    private void rebuildCollections(boolean forceFirstPage) {
        refreshCollections(forceFirstPage);
    }

    private String filterTooltipKey() {
        return this.clientBook != null && this.clientBook.isFiltering(this.weaponMenu)
                ? "gui.recipebook.toggleRecipes.craftable"
                : "gui.recipebook.toggleRecipes.all";
    }

    private void sendSettings() {
        if (this.client.getConnection() != null) {
            this.client.getConnection().send(new ServerboundRecipeBookChangeSettingsPacket(
                    this.weaponMenu.getRecipeBookType(), this.visible,
                    this.clientBook.isFiltering(this.weaponMenu.getRecipeBookType())));
        }
    }
}
