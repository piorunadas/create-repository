package pl.automobhunter;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class AutoMobHunterClient implements ClientModInitializer {
    public static final String MOD_ID = "automobhunter";

    @Override
    public void onInitializeClient() {
        License.load();
        ModConfig config = ModConfig.load();
        HunterController hunter = new HunterController(config);

        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        KeyMapping openKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "key.automobhunter.open", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.screen == null) {
                    client.setScreen(License.valid() ? new HunterScreen(config, hunter) : new LicenseScreen());
                }
            }
            if (License.valid()) {
                License.remember();
                hunter.tick(client);
            } else if (hunter.isRunning()) {
                hunter.stop("Licencja wygasła");
            }
        });

        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"),
                (graphics, delta) -> renderHud(graphics, hunter));
    }

    private static void renderHud(GuiGraphics g, HunterController hunter) {
        Minecraft mc = Minecraft.getInstance();
        if (!hunter.isRunning() || mc.screen != null) return;
        String status = "AutoMobHunter: " + hunter.status();
        String target = hunter.targetInfo();
        int width = Math.max(mc.font.width(status), mc.font.width(target)) + 12;
        g.fill(4, 4, 4 + width, target.isEmpty() ? 20 : 32, 0xB0101218);
        g.drawString(mc.font, status, 10, 8, ModConfig.accent);
        if (!target.isEmpty()) g.drawString(mc.font, target, 10, 20, 0xFFFFFFFF);
    }
}
