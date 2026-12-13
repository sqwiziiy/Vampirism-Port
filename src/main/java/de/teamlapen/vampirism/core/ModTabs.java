package de.teamlapen.vampirism.core;

import de.teamlapen.lib.lib.util.ModDisplayItemGenerator;
import de.teamlapen.lib.lib.util.ModDisplayItemGenerator.CreativeTabItemProvider;
import de.teamlapen.vampirism.VampirismModFabric;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.NotNull;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class ModTabs {

    private static final String[] ITEMS_IN_VANILLA_TABS = {
            "blood_bucket", "impure_blood_bucket",
            "vampire_spawn_egg", "vampire_hunter_spawn_egg", "advanced_vampire_spawn_egg",
            "advanced_vampire_hunter_spawn_egg", "vampire_baron_spawn_egg", "hunter_trainer_spawn_egg"
    };

    public static CreativeModeTab VAMPIRISM_TAB;

    public static void register() {
        VAMPIRISM_TAB = Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                new ResourceLocation(VampirismModFabric.REGISTRY_NAMESPACE, "default"),
                FabricItemGroup.builder()
                        .title(Component.translatable("itemGroup.vampirism"))
                        .icon(() -> new ItemStack(ModItems.VAMPIRE_FANG))
                        .displayItems((parameters, output) ->
                                new ForgeOrderDisplayItems(defaultTabItems()).accept(parameters, output))
                        .build()
        );
    }

    private static Set<ItemLike> defaultTabItems() {
        Set<String> excluded = Set.of(ITEMS_IN_VANILLA_TABS);
        return BuiltInRegistries.ITEM.stream()
                .filter(item -> {
                    ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
                    return id != null
                            && VampirismModFabric.REGISTRY_NAMESPACE.equals(id.getNamespace())
                            && !excluded.contains(id.getPath());
                })
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static final class ForgeOrderDisplayItems extends ModDisplayItemGenerator {
        private ForgeOrderDisplayItems(Set<ItemLike> allItems) {
            super(allItems);
        }

        @Override
        public void accept(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
            OrderedUniqueOutput collected = new OrderedUniqueOutput();
            super.accept(parameters, collected);
            collected.flushTo(output);
        }

        @Override
        protected void addItemsToOutput() {
            InputStream stream = ModTabs.class.getResourceAsStream("/vampirism-creative-tab-order.txt");
            if (stream == null) {
                throw new IllegalStateException("Missing Forge-derived Vampirism creative tab order resource");
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isBlank() || line.startsWith("#")) {
                        continue;
                    }
                    String[] entry = line.split("\\|", 3);
                    if (entry.length != 3) {
                        throw new IllegalStateException("Invalid creative tab order entry: " + line);
                    }
                    addForgeEntry(entry[0], entry[1]);
                }
            } catch (IOException exception) {
                throw new IllegalStateException("Could not read Forge-derived creative tab order", exception);
            }
        }

        private void addForgeEntry(String kind, String fieldName) {
            ItemLike item = findItem(kind, fieldName);
            if (item == null) {
                VampirismModFabric.LOGGER.warn("Forge creative tab entry is not registered in Fabric: {} ({})", fieldName, kind);
                return;
            }
            if (kind.equals("addGen") || kind.equals("oil_loop")) {
                this.items.remove(item);
                if (item instanceof CreativeTabItemProvider provider) {
                    provider.generateCreativeTab(this.parameters, this.output);
                } else {
                    VampirismModFabric.LOGGER.error("Missing custom creative variants for Forge addGen item {}", fieldName);
                    this.output.accept(item);
                }
            } else {
                add(item);
            }
        }

        private static ItemLike findItem(String kind, String fieldName) {
            String normalizedName = switch (fieldName) {
                case "GARLIC_FINDER" -> "GARLIC_FINDER_ITEM";
                case "ARROW_CLIP" -> "TECH_CROSSBOW_AMMO_PACKAGE";
                default -> fieldName;
            };
            Class<?>[] owners = kind.equals("addBlock")
                    ? new Class<?>[]{ModBlocks.class}
                    : kind.equals("addItem") || kind.equals("oil_loop")
                    ? new Class<?>[]{ModItems.class}
                    : new Class<?>[]{ModItems.class, ModBlocks.class};
            for (Class<?> owner : owners) {
                try {
                    Field field = owner.getField(normalizedName);
                    Object value = field.get(null);
                    if (value instanceof ItemLike item) {
                        return item;
                    }
                } catch (NoSuchFieldException | IllegalAccessException exception) {
                    // Some Forge-only content owners have no Fabric registry field.
                }
            }
            return null;
        }

        private static final class OrderedUniqueOutput implements CreativeModeTab.Output {
            private final List<AcceptedStack> stacks = new ArrayList<>();

            @Override
            public void accept(ItemStack stack, CreativeModeTab.TabVisibility visibility) {
                if (stack.isEmpty()) {
                    VampirismModFabric.LOGGER.warn("Ignoring empty stack from the Forge-order creative tab provider");
                    return;
                }
                ItemStack displayStack = stack.copy();
                if (displayStack.getCount() != 1) {
                    VampirismModFabric.LOGGER.warn(
                            "Creative tab provider supplied {} x {}; normalizing its display stack to one",
                            displayStack.getCount(), BuiltInRegistries.ITEM.getKey(displayStack.getItem()));
                    displayStack.setCount(1);
                }
                for (int index = 0; index < stacks.size(); index++) {
                    AcceptedStack accepted = stacks.get(index);
                    if (ItemStack.isSameItemSameTags(accepted.stack, displayStack)) {
                        stacks.set(index, new AcceptedStack(
                                accepted.stack,
                                mergeVisibility(accepted.visibility, visibility)));
                        return;
                    }
                }
                stacks.add(new AcceptedStack(displayStack, visibility));
            }

            private void flushTo(CreativeModeTab.Output output) {
                for (AcceptedStack accepted : stacks) {
                    output.accept(accepted.stack, accepted.visibility);
                }
            }

            private static CreativeModeTab.TabVisibility mergeVisibility(
                    CreativeModeTab.TabVisibility first,
                    CreativeModeTab.TabVisibility second) {
                return first == second
                        ? first
                        : CreativeModeTab.TabVisibility.PARENT_AND_SEARCH_TABS;
            }

            private static final class AcceptedStack {
                private final ItemStack stack;
                private final CreativeModeTab.TabVisibility visibility;

                private AcceptedStack(ItemStack stack, CreativeModeTab.TabVisibility visibility) {
                    this.stack = stack;
                    this.visibility = visibility;
                }
            }
        }
    }

    private ModTabs() {
    }
}
