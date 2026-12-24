package pl.automobhunter;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.*;

public class StashScreen extends Screen {
    private final ModConfig config;

    public StashScreen(ModConfig config) {
        super(Component.literal("Shulker"));
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 154, y = height / 2 - 90;
        addRenderableWidget(Button.builder(state(), b -> {
            config.stashEnabled = !config.stashEnabled;
            b.setMessage(state());
        }).bounds(x, y + 20, 150, 20).build());
        addRenderableWidget(new AbstractSliderButton(x + 158, y + 20, 150, 20, every(), (config.stashEvery - 1) / 49.0) {
            @Override
            protected void updateMessage() {
                setMessage(every());
            }

            @Override
            protected void applyValue() {
                config.stashEvery = 1 + (int) Math.round(value * 49);
            }
        });
        // zaznaczone wcześniej + wszystko, co jest teraz w ekwipunku
        Map<String, Component> items = new LinkedHashMap<>();
        for (String id : config.stashItems) items.put(id, Component.literal(id.replace("minecraft:", "")));
        for (int i = 0; i < 36 && minecraft.player != null; i++) {
            ItemStack s = minecraft.player.getInventory().getItem(i);
            String id = BuiltInRegistries.ITEM.getKey(s.getItem()).toString();
            if (!s.isEmpty() && !id.endsWith("shulker_box")) items.put(id, s.getItem().getName(s));
        }
        int n = 0;
        for (var entry : items.entrySet()) {
            if (n >= 14) break;
            String id = entry.getKey();
            Component name = entry.getValue();
            addRenderableWidget(Button.builder(label(id, name), b -> {
                if (!config.stashItems.remove(id)) config.stashItems.add(id);
                b.setMessage(label(id, name));
            }).bounds(x + (n % 2) * 158, y + 58 + (n / 2) * 18, 150, 16).build());
            n++;
        }
        addRenderableWidget(Button.builder(Component.literal("Gotowe"), b -> onClose())
                .bounds(width / 2 - 40, y + 188, 80, 20).build());
    }

    private Component label(String id, Component name) {
        return Component.literal(config.stashItems.contains(id) ? "§a✔ " : "§7").append(name);
    }

    private Component state() {
        return Component.literal("Pakowanie: " + (config.stashEnabled ? "§aWŁ" : "§7WYŁ"));
    }

    private Component every() {
        return Component.literal("Co " + config.stashEvery + " zabitych");
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, "§lShulker", width / 2, height / 2 - 84, ModConfig.accent);
        g.drawCenteredString(font, "Zaznacz, co wkładać", width / 2, height / 2 - 44, 0xFFAAAAAA);
    }

    @Override
    public void removed() {
        config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
