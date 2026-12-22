package pl.automobhunter;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class LicenseScreen extends Screen {
    private String message = "Wklej kod licencji (Ctrl+V)";

    public LicenseScreen() {
        super(Component.literal("AutoMobHunter - licencja"));
    }

    @Override
    protected void init() {
        EditBox box = new EditBox(font, width / 2 - 150, height / 2 - 10, 300, 20, Component.literal("Kod"));
        box.setMaxLength(400);
        addRenderableWidget(box);
        addRenderableWidget(Button.builder(Component.literal("Aktywuj"), b -> {
            if (License.activate(box.getValue())) onClose();
            else message = "Zły, wygasły lub zablokowany kod, inny nick albo brak sieci";
        }).bounds(width / 2 - 60, height / 2 + 18, 120, 20).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, height / 2 - 44, 0xFFFFFFFF);
        g.drawCenteredString(font, message, width / 2, height / 2 - 28, 0xFF5CE1A6);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
