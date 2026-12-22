package pl.automobhunter;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

/** Kod = base64url("nick|koniec_w_sekundach") + "." + base64url(podpis). */
public final class License {
    private static final String PUBLIC_KEY = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE4G4Uo3KydKF/1SYozykMJD/FgvlgvF2anxHF5Wof24YQ9V2n4Z3Iwj8XKyVmAWGoQLqZYSJ/39ts+a31yZoIgQ==";
    private static String nick = "";
    private static long expires;
    private static long lastSeen;

    private static final String BLOCK_URL =
            "https://raw.githubusercontent.com/piorunadas/blokady/main/blocked.txt";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private static volatile List<String> blocked;
    private static volatile long fetched;
    private static long lastTry;
    private static boolean tried;

    private static void refresh() {
        long t = System.nanoTime();
        long wait = Duration.ofSeconds(blocked == null ? 30 : 300).toNanos();
        if (tried && t - lastTry < wait) return;
        tried = true;
        lastTry = t;
        HttpRequest request = HttpRequest.newBuilder(URI.create(BLOCK_URL))
                .timeout(Duration.ofSeconds(10)).build();
        HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
            if (response.statusCode() != 200) return;
            blocked = response.body().lines().map(String::trim).filter(l -> !l.isEmpty()).toList();
            fetched = System.nanoTime();
        });
    }

    /** Bez świeżej listy (maks. 15 minut) mod nie działa. */
    private static boolean allowed() {
        refresh();
        List<String> list = blocked;
        if (list == null || System.nanoTime() - fetched > Duration.ofMinutes(15).toNanos()) return false;
        String id = nick + "|" + expires;
        return list.stream().noneMatch(l -> l.equalsIgnoreCase(nick) || l.equalsIgnoreCase(id));
    }

    private License() {}

    private static Path file(String name) {
        return FabricLoader.getInstance().getConfigDir().resolve(name);
    }

    public static void load() {
        refresh();
        try {
            if (Files.exists(file("automobhunter-time.txt"))) {
                lastSeen = Long.parseLong(Files.readString(file("automobhunter-time.txt")).trim());
            }
            if (Files.exists(file("automobhunter-license.txt"))) {
                accept(Files.readString(file("automobhunter-license.txt")));
            }
        } catch (Exception ignored) {
            // uszkodzony plik = brak licencji
        }
    }

    /** Sprawdza podpis i zapisuje kod, jeśli jest dobry. */
    public static boolean activate(String code) {
        if (!accept(code) || !valid()) return false;
        try {
            Files.writeString(file("automobhunter-license.txt"), code.trim());
            Files.writeString(file("automobhunter-time.txt"), Long.toString(Math.max(lastSeen, now())));
        } catch (Exception ignored) {
            // kod działa do zamknięcia gry
        }
        return true;
    }

    private static boolean accept(String code) {
        try {
            String[] parts = code.trim().split("\\.");
            byte[] data = Base64.getUrlDecoder().decode(parts[0]);
            PublicKey key = KeyFactory.getInstance("EC")
                    .generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC_KEY)));
            Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
            signature.initVerify(key);
            signature.update(data);
            if (!signature.verify(Base64.getUrlDecoder().decode(parts[1]))) return false;
            String[] fields = new String(data, StandardCharsets.UTF_8).split("\\|");
            nick = fields[0];
            expires = Long.parseLong(fields[1]);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static long now() {
        return System.currentTimeMillis() / 1000;
    }

    public static boolean valid() {
        long now = now();
        // cofnięty zegar o ponad godzinę = blokada
        return now < expires && now > lastSeen - 3600
                && nick.equalsIgnoreCase(Minecraft.getInstance().getUser().getName())
                && allowed();
    }

    /** Co minutę zapamiętuje czas, żeby cofanie zegara nie przedłużało kodu. */
    public static void remember() {
        long now = now();
        if (now - lastSeen < 60) return;
        lastSeen = now;
        try {
            Files.writeString(file("automobhunter-time.txt"), Long.toString(now));
        } catch (Exception ignored) {
            // spróbujemy za minutę
        }
    }
}
