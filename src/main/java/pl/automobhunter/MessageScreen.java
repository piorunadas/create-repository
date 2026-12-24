package pl.automobhunter;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class MessageScreen extends Screen {
    private final ModConfig config;

    public MessageScreen(ModConfig config) {
        super(Component.literal("Czat"));
        this.config = config;
    }

    @Override
    protected void init() {
        int x = width / 2 - 150, y = height / 2 - 50;
        EditBox box = new EditBox(font, x, y, 300, 20, Component.literal("Wiadomość"));
        box.setMaxLength(256);
        box.setValue(config.msgText);
        box.setResponder(text -> config.msgText = text);
        addRenderableWidget(box);
        addRenderableWidget(new AbstractSliderButton(x, y + 28, 300, 20, every(), (config.msgEvery - 30) / 570.0) {
            @Override
            protected void updateMessage() {
                setMessage(every());
            }

            @Override
            protected void applyValue() {
                config.msgEvery = 30 + (int) Math.round(value * 57) * 10;
            }
        });
        addRenderableWidget(Button.builder(state(), b -> {
            config.msgEnabled = !config.msgEnabled;
            b.setMessage(state());
        }).bounds(x, y + 56, 146, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Gotowe"), b -> onClose())
                .bounds(x + 154, y + 56, 146, 20).build());
    }

    private Component every() {
        return Component.literal("Co " + config.msgEvery + " s");
    }

    private Component state() {
        return Component.literal("Pisanie: " + (config.msgEnabled ? "§aWŁ" : "§7WYŁ"));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, "Wpisz wiadomość albo komendę", width / 2, height / 2 - 66, ModConfig.accent);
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
