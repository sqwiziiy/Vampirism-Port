package de.teamlapen.vampirism.client.gui.config;

import de.teamlapen.vampirism.config.ConfigEditSession;
import de.teamlapen.vampirism.config.ConfigEditorSchema;
import de.teamlapen.vampirism.config.ConfigEditorUnits;
import de.teamlapen.vampirism.config.ConfigSetting;
import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Optional Cloth Config implementation. Resolved by the guarded client hub only.
 * All controls edit a working copy; a single backend transaction occurs after Save & Exit.
 */
@Environment(EnvType.CLIENT)
public final class ClothConfigScreen {
    private static final String PREFIX = "gui.vampirism.config.";
    private static final Logger LOGGER = LoggerFactory.getLogger(ClothConfigScreen.class);
    private ClothConfigScreen() {}

    static Component tr(String key, Object... args) { return Component.translatable(PREFIX + key, args); }
    private static String scopeId(ConfigEditSession.Scope scope) { return scope.name().toLowerCase(Locale.ROOT); }
    static Component scopeName(ConfigEditSession.Scope scope) { return tr("scope." + scopeId(scope)); }
    private static Component categoryName(String group) {
        return Component.translatableWithFallback(PREFIX + "category." + group.replace(' ', '_'), group);
    }
    private static Component fieldName(ConfigSetting<?> setting) {
        var name = Component.translatableWithFallback(PREFIX + "setting." + setting.key() + ".name", setting.key());
        var unit = ConfigEditorUnits.forSetting(setting);
        if (unit == ConfigEditorUnits.Unit.NONE) return name;
        // The value remains in its exact historical raw units. Never multiply or convert a saved value.
        return name.append(" (").append(tr("unit." + unit.id())).append(")");
    }
    private static Component description(ConfigSetting<?> setting) {
        return Component.translatableWithFallback(PREFIX + "setting." + setting.key() + ".description", setting.description());
    }

    /** The hub checks Cloth availability first. No remote server request or game-setting packet. */
    public static Screen create(Screen parent, ConfigEditSession.Scope scope) {
        return new OpenScreen(parent, scope);
    }

    static List<ConfigSetting<?>> schema(ConfigEditSession.Scope scope) {
        return switch (scope) {
            case CLIENT -> ConfigEditorSchema.client();
            case COMMON -> ConfigEditorSchema.common();
            case TEMPLATE, WORLD -> ConfigEditorSchema.server();
        };
    }

    static Screen buildEditor(Screen parent, ConfigEditSession.Scope scope, ConfigEditSession session,
                              MinecraftServer worldServer) {
        List<ConfigSetting<?>> schema = schema(scope);
        SaveResultScreen gate = new SaveResultScreen(parent, scope, session, worldServer);
        ConfigBuilder builder = ConfigBuilder.create().setParentScreen(gate)
                .setTitle(tr("title", scopeName(scope))).setDoesConfirmSave(true).setAlwaysShowTabs(false);
        var entryBuilder = builder.entryBuilder();
        Component resetLabel = tr("reset_field");
        entryBuilder.setResetButtonKey(resetLabel);
        Map<String, AbstractConfigListEntry<?>> fields = new LinkedHashMap<>();
        Set<String> explicitRepairs = new LinkedHashSet<>();
        // Cloth 11.1's horizontal tab strip can clip or skip groups when translated
        // labels exceed the viewport. One category with native vertical, collapsible
        // sections has no horizontal navigation at all. The same entries remain alive
        // across expand/collapse, resize, search and confirmations.
        var category = builder.getOrCreateCategory(tr("all_sections"));
        category.addEntry(entryBuilder.startTextDescription(tr("notice." + scopeId(scope))
                .copy().withStyle(ChatFormatting.GRAY)).build());
        category.addEntry(entryBuilder.startTextDescription(tr("section_navigation")
                .copy().withStyle(ChatFormatting.GRAY)).build());
        for (var group : ConfigSections.from(schema)) {
            var title = categoryName(group.group());
            var section = entryBuilder.startSubCategory(title)
                    .setExpanded(false).setTooltip(title, tr("section_hint"));
            List<AbstractConfigListEntry<?>> members = new ArrayList<>();
            Set<String> badKeys = new LinkedHashSet<>();
            for (var setting : group.fields()) {
                boolean invalid = session.invalidValues().containsKey(setting.key());
                var field = createField(entryBuilder, setting, session.values().get(setting.key()), invalid);
                fields.put(setting.key(), field);
                members.add(field);
                if (invalid) badKeys.add(setting.key());
            }
            // Reset is a local draft operation only; includes explicit repair of a displayed
            // default whose on-disk value was invalid. All targets are identified before editing.
            var reset = new ResetCategoryEntry(title, members, resetLabel, badKeys, explicitRepairs);
            reset.appendSearchTags(List.of(title.getString(), group.group()));
            section.add(reset);
            for (int i = 0; i < members.size(); i++) {
                var field = members.get(i);
                var setting = group.fields().get(i);
                section.add(field);
                if (badKeys.contains(setting.key())) {
                    var repair = new ResetCategoryEntry(fieldName(setting), List.of(field), resetLabel,
                            Set.of(setting.key()), explicitRepairs, true);
                    repair.appendSearchTags(List.of(setting.key(), description(setting).getString()));
                    repair.appendSearchTags(List.of(title.getString(), group.group()));
                    section.add(repair);
                }
            }
            var groupEntry = section.build();
            groupEntry.appendSearchTags(List.of(title.getString(), group.group(), group.translationId()));
            category.addEntry(groupEntry);
        }
        builder.setSavingRunnable(() -> {
            try {
                Map<String, String> current = new LinkedHashMap<>();
                for (var binding : fields.entrySet()) {
                    if (binding.getValue().getConfigError().isPresent() ||
                            binding.getValue().getError().isPresent() || binding.getValue().getValue() == null)
                        throw new IllegalArgumentException("Invalid field: " + binding.getKey());
                    current.put(binding.getKey(), canonicalValue(binding.getValue().getValue()));
                }
                gate.requestSave(ConfigDraft.delta(schema, session.values(), current, explicitRepairs));
            } catch (RuntimeException invalid) {
                gate.requestInvalid();
            }
        });
        // Do not mark Cloth's own requiresRestart flag: its pop-up is shown before a save result
        // is known. The gate presents the actual restart/rejoin/template message after success.
        Screen editor = builder.build();
        gate.editor = editor;
        return editor;
    }

    static AbstractConfigListEntry<?> createField(ConfigEntryBuilder builder, ConfigSetting<?> setting,
                                                  String current, boolean invalid) {
        String value = setting.normalize(current);
        String defaultValue = setting.normalize(setting.formatDefault());
        Component name = fieldName(setting);
        List<Component> tooltip = new ArrayList<>();
        // Cloth may shorten a localized title in its narrow value row; the tooltip keeps
        // the complete title and raw unit reachable irrespective of the available width.
        tooltip.add(name.copy().withStyle(ChatFormatting.BOLD));
        tooltip.add(description(setting));
        var unit = ConfigEditorUnits.forSetting(setting);
        if (unit != ConfigEditorUnits.Unit.NONE) tooltip.add(tr("unit." + unit.id() + ".detail"));
        tooltip.add(tr("property", setting.key()).copy().withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(rangeText(setting).copy().withStyle(ChatFormatting.GRAY));
        Component defaultDisplay = switch (setting.kind()) {
            case ENUM -> new Choice(defaultValue).label();
            case BOOLEAN -> Component.translatable(Boolean.parseBoolean(defaultValue) ? "options.on" : "options.off");
            default -> unit == ConfigEditorUnits.Unit.NONE ? Component.literal(defaultValue)
                    : Component.literal(defaultValue).append(" ").append(tr("unit." + unit.id()));
        };
        tooltip.add(tr("default_value", defaultDisplay));
        if (invalid) tooltip.add(tr("invalid_stored").copy().withStyle(ChatFormatting.GOLD));
        Component[] info = tooltip.toArray(Component[]::new);

        AbstractConfigListEntry<?> field = switch (setting.kind()) {
            case BOOLEAN -> builder.startBooleanToggle(name, Boolean.parseBoolean(value))
                    .setDefaultValue(Boolean.parseBoolean(defaultValue)).setTooltip(info).build();
            case INTEGER -> {
                int min = (int)setting.min(), max = (int)setting.max();
                int actual = Integer.parseInt(value), initial = Integer.parseInt(defaultValue);
                if (max > min && (long)max - min <= 100L) {
                    yield builder.startIntSlider(name, actual, min, max).setDefaultValue(initial)
                            .setErrorSupplier(v -> invalidValue(setting, v)).setTooltip(info).build();
                }
                yield builder.startIntField(name, actual).setMin(min).setMax(max).setDefaultValue(initial)
                        .setErrorSupplier(v -> invalidValue(setting, v)).setTooltip(info).build();
            }
            case DECIMAL -> builder.startDoubleField(name, Double.parseDouble(value))
                    .setMin(setting.min()).setMax(setting.max())
                    .setDefaultValue(Double.parseDouble(defaultValue))
                    .setErrorSupplier(v -> invalidValue(setting, v)).setTooltip(info).build();
            case ENUM -> {
                List<Choice> choices = setting.choices().stream().map(Choice::new).toList();
                yield builder.startDropdownMenu(name, new Choice(value), raw -> {
                            if (raw == null) return null;
                            return choices.stream().filter(c -> c.id.equalsIgnoreCase(raw.trim())
                                    || c.label().getString().equalsIgnoreCase(raw.trim())).findFirst().orElse(null);
                        }, Choice::label)
                        .setSelections(choices).setSuggestionMode(false).setDefaultValue(new Choice(defaultValue))
                        .setErrorSupplier(v -> invalidValue(setting, v)).setTooltip(info).build();
            }
            case TEXT -> builder.startStrField(name, value).setDefaultValue(defaultValue)
                    .setErrorSupplier(v -> invalidValue(setting, v)).setTooltip(info).build();
        };
        // The pinned API limits text fields to 999999 characters and may sanitize pasted text.
        // Never open a draft that has already truncated or otherwise changed a valid stored value.
        if (field.getValue() == null || !value.equals(setting.normalize(canonicalValue(field.getValue()))))
            throw new IllegalArgumentException("Setting not representable without loss: " + setting.key());
        // Cloth's search can match the localized name, published property key and localized help.
        field.appendSearchTags(List.of(setting.key(), setting.group(), categoryName(setting.group()).getString(),
                setting.description(), description(setting).getString()));
        if (unit != ConfigEditorUnits.Unit.NONE) field.appendSearchTags(List.of(
                tr("unit." + unit.id()).getString(), tr("unit." + unit.id() + ".detail").getString()));
        return field;
    }

    private static Optional<Component> invalidValue(ConfigSetting<?> setting, Object value) {
        try {
            if (value == null) throw new IllegalArgumentException("missing");
            setting.normalize(canonicalValue(value));
            return Optional.empty();
        } catch (RuntimeException invalid) {
            return Optional.of(tr("invalid_value", rangeText(setting)));
        }
    }

    record Choice(String id) {
        Component label() { return Component.translatableWithFallback(PREFIX + "choice." + id, id); }
        @Override public String toString() { return label().getString(); }
    }

    static String canonicalValue(Object value) {
        return value instanceof Choice choice ? choice.id() : String.valueOf(value);
    }

    private static String displayBound(ConfigSetting<?> setting, double value) {
        return setting.kind() == ConfigSetting.Kind.INTEGER ? Integer.toString((int)value) : Double.toString(value);
    }

    private static Component rangeText(ConfigSetting<?> setting) {
        return switch (setting.kind()) {
            case BOOLEAN -> tr("boolean_hint");
            case INTEGER, DECIMAL -> {
                Component bounds = tr("bounds", displayBound(setting, setting.min()), displayBound(setting, setting.max()));
                var unit = ConfigEditorUnits.forSetting(setting);
                if (unit == ConfigEditorUnits.Unit.NONE) yield bounds;
                yield bounds.copy().append(" · ").append(tr("unit." + unit.id()));
            }
            case ENUM -> tr("choices", String.join(", ", setting.choices().stream()
                    .map(id -> new Choice(id).label().getString()).toList()));
            case TEXT -> setting.range().startsWith("nonempty") ? tr("damage_ids") : tr("resource_ids");
        };
    }

    /**
     * Uses the actual Cloth reset controls, preserving all other tabs and invalid draft fields.
     * children()/Button.onPress are public; no accessing private fields or synthesizing mouse clicks.
     * If a future API doesn't expose exactly one reset control per entry the whole reset is refused.
     */
    static List<Button> resetButtons(List<AbstractConfigListEntry<?>> fields, Component label) {
        List<Button> buttons = new ArrayList<>();
        for (var field : fields) {
            var matches = field.children().stream().filter(Button.class::isInstance)
                    .map(Button.class::cast).filter(b -> b.getMessage().equals(label)).toList();
            if (matches.size() != 1) throw new IllegalStateException("Cloth reset control unavailable");
            buttons.add(matches.get(0));
        }
        return buttons;
    }

    static final class ResetCategoryEntry extends AbstractConfigListEntry<Void> {
        private final Component category;
        private final List<AbstractConfigListEntry<?>> fields;
        private final Component resetLabel;
        private final Set<String> invalidKeys, repairs;
        private final Button button;
        private final boolean individual;

        ResetCategoryEntry(Component category, List<AbstractConfigListEntry<?>> fields, Component resetLabel,
                           Set<String> invalidKeys, Set<String> repairs) {
            this(category, fields, resetLabel, invalidKeys, repairs, false);
        }
        ResetCategoryEntry(Component category, List<AbstractConfigListEntry<?>> fields, Component resetLabel,
                           Set<String> invalidKeys, Set<String> repairs, boolean individual) {
            super(tr(individual ? "repair_field" : "reset_category"), false);
            this.category = category;
            this.fields = List.copyOf(fields);
            this.resetLabel = resetLabel;
            this.invalidKeys = Set.copyOf(invalidKeys);
            this.repairs = repairs;
            this.individual = individual;
            button = Button.builder(tr(individual ? "repair_field" : "reset_category"), ignored -> confirm())
                    .tooltip(Tooltip.create(category)).bounds(0, 0, 150, 20).build();
        }
        private void confirm() {
            Minecraft mc = Minecraft.getInstance();
            Screen editor = mc.screen;
            final List<Button> buttons;
            try { buttons = resetButtons(fields, resetLabel); }
            catch (RuntimeException incompatible) {
                mc.setScreen(new NoticeScreen(editor, tr("reset_unavailable")));
                return;
            }
            mc.setScreen(new ConfirmScreen(approved -> {
                if (approved) {
                    for (var b : buttons) b.onPress();
                    repairs.addAll(invalidKeys);
                }
                mc.setScreen(editor);
            }, tr(individual ? "repair_field" : "reset_category"),
                    tr(individual ? "confirm_repair" : "confirm_reset", category)));
        }
        @Override public Void getValue() { return null; }
        @Override public Optional<Void> getDefaultValue() { return Optional.empty(); }
        @Override public boolean isEdited() { return invalidKeys.stream().anyMatch(repairs::contains); }
        @Override public int getItemHeight() { return 24; }
        @Override public List<? extends GuiEventListener> children() { return List.of(button); }
        @Override public List<? extends NarratableEntry> narratables() { return List.of(button); }
        @Override public void render(GuiGraphics graphics, int index, int y, int x, int w, int h,
                                     int mouseX, int mouseY, boolean hovered, float delta) {
            button.setX(x + 2);
            button.setY(y + 1);
            button.setWidth(Math.max(1, Math.min(190, w - 4)));
            button.render(graphics, mouseX, mouseY, delta);
        }
    }

    private static boolean sameWorld(Minecraft client, MinecraftServer server) {
        return server != null && client.player != null && client.level != null && client.isLocalServer()
                && client.getSingleplayerServer() == server && server.isSingleplayerOwner(client.player.getGameProfile())
                && ConfigEditSession.canEditWorld(server);
    }

    @FunctionalInterface
    private interface Checked<T> { T run() throws Exception; }
    private interface Result<T> { void accept(T value, Exception error); }

    /**
     * World operations run on the integrated server's own thread. The UI never waits on that
     * thread while holding a client lock. All screen transitions stay on the client thread.
     */
    private static <T> void perform(Minecraft client, ConfigEditSession.Scope scope, MinecraftServer server,
                                    Checked<T> action, Result<T> completed) {
        Runnable work = () -> {
            T value = null;
            Exception failure = null;
            try { value = action.run(); }
            catch (Exception ex) { failure = ex; }
            T result = value;
            Exception error = failure;
            client.execute(() -> completed.accept(result, error));
        };
        if (scope == ConfigEditSession.Scope.WORLD) {
            if (!sameWorld(client, server)) {
                completed.accept(null, new IllegalStateException("World unavailable"));
                return;
            }
            try { server.execute(work); }
            catch (RuntimeException stopped) { completed.accept(null, stopped); }
        } else {
            // Small bounded local properties IO. No game/server holders are changed by the action.
            work.run();
        }
    }

    /** A simple loading/result screen with a bounded wrapped message and an accessible back button. */
    private static class NoticeScreen extends Screen {
        final Screen parent;
        Component detail;
        NoticeScreen(Screen parent, Component detail) {
            super(tr("dialog_title"));
            this.parent = parent;
            this.detail = detail;
        }
        @Override protected void init() {
            int w = Math.min(200, Math.max(1, width - 12));
            addRenderableWidget(Button.builder(Component.translatable("gui.back"),
                    ignored -> onClose()).bounds((width - w)/2, Math.max(0, height - 27), w, 20).build());
        }
        @Override public void onClose() { minecraft.setScreen(parent); }
        @Override public void render(GuiGraphics graphics, int x, int y, float delta) {
            renderBackground(graphics);
            graphics.drawCenteredString(font, getTitle(), width/2, 8, 0xffffff);
            graphics.drawWordWrap(font, detail, 8, 30, Math.max(1,width - 16), 0xffffff);
            super.render(graphics, x, y, delta);
        }
    }

    private static final class OpenScreen extends NoticeScreen {
        private final ConfigEditSession.Scope scope;
        private MinecraftServer server;
        private boolean started, failed;
        OpenScreen(Screen parent, ConfigEditSession.Scope scope) {
            super(parent, tr("loading"));
            this.scope = scope;
        }
        @Override public void tick() {
            if (started) {
                if (!failed && scope == ConfigEditSession.Scope.WORLD && !sameWorld(minecraft, server)) {
                    detail = tr("world_unavailable");
                    failed = true;
                }
                return;
            }
            started = true;
            if (scope == ConfigEditSession.Scope.WORLD) server = minecraft.getSingleplayerServer();
            perform(minecraft, scope, server, () -> ConfigEditSession.open(scope, server), (session, error) -> {
                if (minecraft.screen != this || failed) return; // Back while snapshot pending: no writes occurred.
                if (error == null) {
                    if (scope == ConfigEditSession.Scope.WORLD && !sameWorld(minecraft, server)) {
                        failed = true; detail = tr("world_unavailable");
                        return;
                    }
                    try {
                        minecraft.setScreen(buildEditor(parent, scope, session, server));
                        return;
                    } catch (RuntimeException | LinkageError incompatible) {
                        LOGGER.warn("Cannot construct optional Vampirism Cloth screen", incompatible);
                        detail = tr("open_error");
                    }
                } else {
                    LOGGER.warn("Cannot open Vampirism config scope {}", scope, error);
                    detail = tr(scope == ConfigEditSession.Scope.WORLD && !sameWorld(minecraft, server)
                            ? "world_unavailable" : "open_error");
                }
                failed = true;
            });
        }
    }

    /**
     * Cloth's void savingRunnable is followed by an unconditional parent transition. Use a
     * dedicated parent gate so a failed async transaction cannot masquerade as successful save,
     * and retain the same real Cloth editor if the user chooses Back to changes.
     */
    private static final class SaveResultScreen extends NoticeScreen {
        private final ConfigEditSession.Scope scope;
        private final ConfigEditSession session;
        private final MinecraftServer server;
        private Screen editor;
        private Map<String, String> pending;
        private boolean requested, invalid, started, failed, finished, unconfirmed;
        private long startedNanos;
        SaveResultScreen(Screen parent, ConfigEditSession.Scope scope, ConfigEditSession session, MinecraftServer server) {
            super(parent, tr("saving"));
            this.scope = scope; this.session = session; this.server = server;
        }
        void requestSave(Map<String, String> delta) {
            requested = true; invalid = false; pending = delta;
        }
        void requestInvalid() { requested = true; invalid = true; pending = null; }
        @Override protected void init() {
            if (finished) { super.init(); return; }
            if (unconfirmed) {
                int w = Math.min(200, Math.max(1,width - 12));
                addRenderableWidget(Button.builder(tr("return_unconfirmed"), ignored -> minecraft.setScreen(parent))
                        .bounds((width - w)/2, Math.max(0,height - 27), w, 20).build());
                return;
            }
            if (!failed) return; // Save in progress: do not offer cancellation of an accepted transaction.
            int w = Math.min(200, Math.max(1, width - 12));
            int x = (width - w)/2;
            addRenderableWidget(Button.builder(tr("back_to_changes"), ignored -> {
                requested = invalid = started = failed = finished = unconfirmed = false;
                pending = null;
                detail = tr("saving");
                minecraft.setScreen(editor);
            }).bounds(x, Math.max(0,height - 52), w, 20).build());
            addRenderableWidget(Button.builder(tr("discard_changes"), ignored ->
                    minecraft.setScreen(new ConfirmScreen(approved -> minecraft.setScreen(approved ? parent : this),
                            tr("discard_changes"), tr("confirm_discard"))))
                    .bounds(x, Math.max(0,height - 27), w, 20).build());
        }
        @Override public void tick() {
            if (started) {
                if (!finished && !failed && !unconfirmed && scope == ConfigEditSession.Scope.WORLD &&
                        (!sameWorld(minecraft, server) || System.nanoTime() - startedNanos >= TimeUnit.SECONDS.toNanos(30))) {
                    unconfirmed = true;
                    detail = tr("save_unconfirmed");
                    rebuildWidgets();
                }
                return;
            }
            started = true;
            startedNanos = System.nanoTime();
            if (!requested) { minecraft.setScreen(parent); return; } // Cloth cancel/discard, no transaction.
            if (invalid) { fail(tr("invalid_draft")); return; }
            if (pending.isEmpty()) { minecraft.setScreen(parent); return; }
            perform(minecraft, scope, server, () -> { session.save(pending); return Boolean.TRUE; },
                    (saved, error) -> {
                        if (minecraft.screen != this) {
                            if (error != null) LOGGER.warn("Vampirism config save did not complete", error);
                            return; // An external screen transition (e.g. world exit) owns the screen now.
                        }
                        unconfirmed = false;
                        if (error != null) {
                            LOGGER.warn("Cannot save Vampirism config scope {}", scope, error);
                            fail(tr(scope == ConfigEditSession.Scope.WORLD && !sameWorld(minecraft, server)
                                    ? "world_unavailable" : "save_error"));
                        } else {
                            finished = true;
                            detail = tr("saved." + scopeId(scope));
                            rebuildWidgets();
                        }
                    });
        }
        private void fail(Component message) {
            failed = true; detail = message; rebuildWidgets();
        }
        @Override public boolean shouldCloseOnEsc() { return finished; }
        @Override public void onClose() { if (finished) super.onClose(); }
    }
}
