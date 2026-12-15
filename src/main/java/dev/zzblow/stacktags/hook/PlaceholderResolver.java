package dev.zzblow.stacktags.hook;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

/** Resolves built-in {player} and, when PlaceholderAPI is installed, %placeholders%. */
public final class PlaceholderResolver {

    private final boolean papi;

    public PlaceholderResolver() {
        this.papi = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    public boolean hasPlaceholderApi() {
        return papi;
    }

    public String resolve(Player player, String text) {
        String s = text;
        if (s.indexOf('{') >= 0) {
            s = s.replace("{player}", player.getName());
        }
        if (papi && s.indexOf('%') >= 0) {
            s = PapiBridge.apply(player, s);
        }
        return s;
    }
}
