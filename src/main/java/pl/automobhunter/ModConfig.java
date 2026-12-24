package pl.automobhunter;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

public class ModConfig {
    private static final Logger LOG = LoggerFactory.getLogger("AutoMobHunter");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public Set<String> selectedMobs = new HashSet<>();
    public int searchRange = 24;
    public double attackDistance = 2.6;
    public boolean pickupItems = true;
    public boolean autoEat = true;
    public int hungerThreshold = 14;
    public boolean stopOnDeath = true;
    public boolean enterWater = false;
    public boolean showPath = true;
    public int guiColor = 0;
    public boolean msgEnabled = false;
    public String msgText = "";
    public int msgEvery = 120;
    public boolean stashEnabled = false;
    public int stashEvery = 5;
    public java.util.Set<String> stashItems = new java.util.LinkedHashSet<>();

    public static final int[] COLORS = {0xFF5CE1A6, 0xFF8B5CF6, 0xFF3B82F6, 0xFFEF4444, 0xFFF97316, 0xFFEC4899};
    public static final String[] COLOR_NAMES = {"Miętowy", "Fiolet", "Niebieski", "Czerwony", "Pomarańcz", "Róż"};
    public static int accent = COLORS[0];
    public int heartThreshold = 6;
    public boolean huntingEnabled = true;

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("automobhunter.json");
    }

    public static ModConfig load() {
        try {
            if (Files.exists(file())) {
                ModConfig c = GSON.fromJson(Files.readString(file()), ModConfig.class);
                if (c != null) {
                    if (c.selectedMobs == null) c.selectedMobs = new HashSet<>();
                    c.searchRange = Math.max(8, Math.min(64, c.searchRange));
                    c.attackDistance = Math.max(1.5, Math.min(3.0, c.attackDistance));
                    c.hungerThreshold = Math.max(0, Math.min(19, c.hungerThreshold));
                    c.heartThreshold = Math.max(0, Math.min(10, c.heartThreshold));
                    c.guiColor = Math.floorMod(c.guiColor, COLORS.length);
                    accent = COLORS[c.guiColor];
                    return c;
                }
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("Nie udalo sie wczytac konfiguracji", e);
        }
        return new ModConfig();
    }

    public void save() {
        try {
            Files.writeString(file(), GSON.toJson(this));
        } catch (IOException e) {
            LOG.warn("Nie udalo sie zapisac konfiguracji", e);
        }
    }
}
