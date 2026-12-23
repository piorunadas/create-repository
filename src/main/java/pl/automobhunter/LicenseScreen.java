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
        addRenderableWidget(Button.builder(Component.literal("§aZaloguj"), b -> {
            if (License.activate(box.getValue())) onClose();
            else message = "Zły, wygasły lub zablokowany kod, inny nick albo brak sieci";
        }).bounds(width / 2 - 60, height / 2 + 18, 120, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int x = width / 2, y = height / 2;
        g.fill(0, 0, width, height, 0x80000000);
        g.fill(x - 161, y - 57, x + 161, y + 49, ModConfig.accent);
        g.fill(x - 160, y - 56, x + 160, y + 48, 0xF20F1218);
        g.fill(x - 160, y - 56, x + 160, y - 36, 0xFF1F2430);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredString(font, title, width / 2, height / 2 - 44, 0xFFFFFFFF);
        g.drawCenteredString(font, message, width / 2, height / 2 - 28, ModConfig.accent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
