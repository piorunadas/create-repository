package pl.automobhunter;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import java.util.*;
import java.util.function.*;

public class HunterScreen extends Screen {
    private static final int ROW = 18;
    private record MobEntry(String id, String name) {}

    private final ModConfig config;
    private final HunterController hunter;
    private final List<MobEntry> mobs = new ArrayList<>();
    private final List<Checkbox> boxes = new ArrayList<>();
    private String query = "";
    private int scroll;
    private int left, top, panelW, panelH, listW;

    public HunterScreen(ModConfig config, HunterController hunter) {
        super(Component.literal("AutoMobHunter"));
        this.config = config;
        this.hunter = hunter;
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            if (type.getCategory() != MobCategory.MISC || type == EntityType.SNOW_GOLEM || type == EntityType.IRON_GOLEM || type == EntityType.COPPER_GOLEM) {
                mobs.add(new MobEntry(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(),
                        type.getDescription().getString()));
            }
        }
        mobs.sort(Comparator.comparing(MobEntry::name));
    }

    @Override
    protected void init() {
        panelW = Math.min(420, width - 8);
        panelH = Math.min(230, height - 8);
        left = (width - panelW) / 2;
        top = (height - panelH) / 2;
        listW = panelW / 2 - 12;
        boxes.clear();

        EditBox search = new EditBox(font, left + 8, top + 22, listW, 16, Component.literal("Szukaj"));
        search.setHint(Component.literal("Szukaj..."));
        search.setValue(query);
        search.setResponder(text -> {
            query = text;
            scroll = 0;
            refreshList();
        });
        addRenderableWidget(search);

        int half = (listW - 4) / 2;
        button("Zaznacz wszystkie", left + 8, top + 42, half, () -> selectAll(true));
        button("Odznacz wszystkie", left + 12 + half, top + 42, half, () -> selectAll(false));

        int x = left + panelW / 2 + 4;
        int w = panelW / 2 - 12;
        addRenderableWidget(new Slider(x, top + 22, w, (config.searchRange - 8) / 56.0,
                v -> config.searchRange = 8 + (int) Math.round(v * 56),
                () -> "Zasięg: " + config.searchRange + " bloków"));
        addRenderableWidget(new Slider(x, top + 40, w, (config.attackDistance - 1.5) / 1.5,
                v -> config.attackDistance = Math.round((1.5 + v * 1.5) * 10) / 10.0,
                () -> "Dystans ataku: " + config.attackDistance));
        addRenderableWidget(new Slider(x, top + 58, w, config.heartThreshold / 10.0,
                v -> config.heartThreshold = (int) Math.round(v * 10),
                () -> "§c❤ §fJedz od: " + config.heartThreshold + " serc"));
        addRenderableWidget(new Slider(x, top + 76, w, config.hungerThreshold / 19.0,
                v -> config.hungerThreshold = (int) Math.round(v * 19),
                () -> "§6Głód §fod: " + config.hungerThreshold / 2.0 + " udek"));

        int bw = (w - 4) / 2;
        toggle("Polowanie", x, top + 96, bw, () -> config.huntingEnabled, v -> config.huntingEnabled = v);
        toggle("Zbieranie", x + bw + 4, top + 96, bw, () -> config.pickupItems, v -> config.pickupItems = v);
        toggle("Jedzenie", x, top + 116, bw, () -> config.autoEat, v -> config.autoEat = v);
        toggle("Stop zgon", x + bw + 4, top + 116, bw, () -> config.stopOnDeath, v -> config.stopOnDeath = v);

        toggle("Woda", x, top + 136, bw, () -> config.enterWater, v -> config.enterWater = v);
        toggle("Ścieżka", x + bw + 4, top + 136, bw, () -> config.showPath, v -> config.showPath = v);

        addRenderableWidget(Button.builder(Component.literal(ModConfig.COLOR_NAMES[config.guiColor]), btn -> {
            config.guiColor = (config.guiColor + 1) % ModConfig.COLORS.length;
            ModConfig.accent = ModConfig.COLORS[config.guiColor];
            btn.setMessage(Component.literal(ModConfig.COLOR_NAMES[config.guiColor]));
            config.save();
        }).bounds(left + 4, top + 2, 64, 14).build());

        addRenderableWidget(Button.builder(Component.literal("Shulker"), btn -> minecraft.setScreen(new StashScreen(config)))
                .bounds(left + 72, top + 2, 46, 14).build());

        addRenderableWidget(Button.builder(Component.literal("Czat"), btn -> minecraft.setScreen(new MessageScreen(config)))
                .bounds(left + panelW - 92, top + 2, 34, 14).build());

        button("§a▶ START", x, top + 158, bw, () -> {
            config.save();
            hunter.start();
        });
        button("§c■ STOP", x + bw + 4, top + 158, bw, () -> hunter.stop("Zatrzymany"));
        addRenderableWidget(Button.builder(Component.literal("§cWyloguj"), btn -> {
            hunter.stop("Wylogowano");
            License.logout();
            onClose();
        }).bounds(left + panelW - 56, top + 2, 52, 14).build());
        refreshList();
    }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run())
                .bounds(x, y, w, 18).build());
    }

    private void toggle(String label, int x, int y, int w, BooleanSupplier get, Consumer<Boolean> set) {
        addRenderableWidget(Button.builder(toggleText(label, get.getAsBoolean()), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(toggleText(label, get.getAsBoolean()));
            config.save();
        }).bounds(x, y, w, 18).build());
    }

    private static Component toggleText(String label, boolean on) {
        return Component.literal(label + ": " + (on ? "§aWŁ" : "§cWYŁ"));
    }

    private List<MobEntry> filtered() {
        String q = query.toLowerCase(Locale.ROOT);
        return mobs.stream()
                .filter(m -> m.name().toLowerCase(Locale.ROOT).contains(q) || m.id().contains(q))
                .toList();
    }

    private int visibleRows() {
        return Math.max(1, (panelH - 72) / ROW);
    }

    private void refreshList() {
        boxes.forEach(this::removeWidget);
        boxes.clear();
        List<MobEntry> list = filtered();
        scroll = Math.max(0, Math.min(scroll, list.size() - visibleRows()));
        for (int i = 0; i < visibleRows() && scroll + i < list.size(); i++) {
            MobEntry mob = list.get(scroll + i);
            Checkbox box = Checkbox.builder(Component.literal(mob.name()), font)
                    .pos(left + 8, top + 65 + i * ROW)
                    .selected(config.selectedMobs.contains(mob.id()))
                    .onValueChange((cb, value) -> {
                        if (value) config.selectedMobs.add(mob.id());
                        else config.selectedMobs.remove(mob.id());
                        config.save();
                    })
                    .build();
            boxes.add(addRenderableWidget(box));
        }
    }

    /** Przyciski dotyczą całej listy, niezależnie od wyszukiwania. */
    private void selectAll(boolean value) {
        config.selectedMobs.clear();
        if (value) mobs.forEach(m -> config.selectedMobs.add(m.id()));
        config.save();
        refreshList();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX < left + panelW / 2.0 && scrollY != 0) {
            scroll -= (int) Math.signum(scrollY) * 2;
            refreshList();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fill(0, 0, width, height, 0x80000000);
        g.fill(left - 1, top - 1, left + panelW + 1, top + panelH + 1, ModConfig.accent);
        g.fill(left, top, left + panelW, top + panelH, 0xF20F1218);
        g.fill(left, top, left + panelW, top + 17, 0xFF1F2430);
        g.fill(left, top + 17, left + panelW, top + 18, ModConfig.accent);
        g.fill(left + panelW / 2 + 2, top + 180, left + panelW - 6, top + panelH - 6, 0xFF1A1F2B);
        g.fill(left + panelW / 2 - 1, top + 22, left + panelW / 2, top + panelH - 6, 0xFF2C3240);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, top + 5, 0xFFFFFFFF);
        int x = left + panelW / 2 + 4;
        g.drawString(font, "Status: " + hunter.status(), x, top + 184, ModConfig.accent);
        g.drawString(font, hunter.targetInfo(), x, top + 196, 0xFFFFFFFF);
        g.drawString(font, "Wybrane: " + config.selectedMobs.size() + "/" + mobs.size(),
                x, top + 208, 0xFF9AA4B8);
    }

    @Override
    public void removed() {
        config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static class Slider extends AbstractSliderButton {
        private final DoubleConsumer setter;
        private final Supplier<String> label;

        Slider(int x, int y, int w, double value, DoubleConsumer setter, Supplier<String> label) {
            super(x, y, w, 18, Component.literal(label.get()), value);
            this.setter = setter;
            this.label = label;
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(label.get()));
        }

        @Override
        protected void applyValue() {
            setter.accept(value);
        }
    }
}
