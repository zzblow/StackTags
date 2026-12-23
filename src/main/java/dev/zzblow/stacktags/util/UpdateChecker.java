package dev.zzblow.stacktags.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import dev.zzblow.stacktags.StackTagsPlugin;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.logging.Level;

/** Asks Modrinth for the newest StackTags version once on enable, off the main thread. */
public final class UpdateChecker {

    public static final String PERMISSION = "stacktags.update";
    private static final long NOTIFY_DELAY_TICKS = 60L;
    private static final String API = "https://api.modrinth.com/v2/project/stacktags/version";
    private static final String PAGE = "https://modrinth.com/plugin/stacktags";
    private static final String DEFAULT_MESSAGE =
            "<gray>A new version is out: <#FF3B3B><latest></#FF3B3B> (you run <current>). "
                    + "<click:open_url:'<url>'><#FF3B3B><u>Download</u></#FF3B3B></click>";

    private final StackTagsPlugin plugin;
    private final String current;
    private volatile String latest;

    public UpdateChecker(StackTagsPlugin plugin) {
        this.plugin = plugin;
        this.current = plugin.getPluginMeta().getVersion();
    }

    public void start() {
        Bukkit.getAsyncScheduler().runNow(plugin, task -> check());
    }

    private void check() {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(API))
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "zzblow/StackTags/" + current + " (" + PAGE + ")")
                    .build();
            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return;
            }
            // Modrinth lists versions newest first.
            JsonArray versions = JsonParser.parseString(response.body()).getAsJsonArray();
            if (versions.isEmpty()) {
                return;
            }
            String newest = versions.get(0).getAsJsonObject().get("version_number").getAsString();
            if (isNewer(newest, current)) {
                latest = newest;
                plugin.getLogger().warning("A new version is available: " + newest + " (you run " + current + "). " + PAGE);
            }
        } catch (Exception ex) {
            // Offline or Modrinth down: stay quiet, it is only a convenience.
            plugin.getLogger().log(Level.FINE, "Update check failed", ex);
        }
    }

    /**
     * Tells staff with the permission on join. Sent 3 seconds late on purpose: login plugins and
     * welcome messages often hide or clear chat right when a player joins.
     */
    public void notify(Player player) {
        if (latest == null) {
            return;
        }
        Schedulers.runLater(plugin, player, () -> send(player), NOTIFY_DELAY_TICKS);
    }

    private void send(Player player) {
        String newest = latest;
        if (newest == null || !player.isOnline() || !player.hasPermission(PERMISSION)) {
            return;
        }
        String raw = plugin.settings().messages.getOrDefault("update-available", DEFAULT_MESSAGE);
        player.sendMessage(MiniMessage.miniMessage().deserialize(plugin.settings().prefix + raw,
                Placeholder.unparsed("latest", newest),
                Placeholder.unparsed("current", current),
                Placeholder.unparsed("url", PAGE)));
    }

    /** Compares dotted numbers, ignoring a leading "v" and any suffix like "-beta". */
    static boolean isNewer(String candidate, String installed) {
        int[] a = parts(candidate);
        int[] b = parts(installed);
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? a[i] : 0;
            int y = i < b.length ? b[i] : 0;
            if (x != y) {
                return x > y;
            }
        }
        return false;
    }

    private static int[] parts(String version) {
        String clean = version.replaceFirst("^[vV]", "").split("[^0-9.]", 2)[0];
        String[] split = clean.split("\\.");
        int[] out = new int[split.length];
        for (int i = 0; i < split.length; i++) {
            out[i] = split[i].isEmpty() ? 0 : Integer.parseInt(split[i]);
        }
        return out;
    }
}
