package dev.zzblow.stacktags.command;

import dev.zzblow.stacktags.StackTagsPlugin;
import dev.zzblow.stacktags.config.PluginConfig;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/** /stacktags reload | refresh [player] | hide [player] | show [player] */
public final class StackTagsCommand implements BasicCommand {

    public static final String PERM_BASE = "stacktags.command";
    public static final String PERM_RELOAD = "stacktags.command.reload";
    public static final String PERM_REFRESH = "stacktags.command.refresh";
    public static final String PERM_HIDE = "stacktags.command.hide";
    public static final String PERM_HIDE_OTHERS = "stacktags.command.hide.others";

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final List<String> SUBCOMMANDS = List.of("reload", "refresh", "hide", "show");

    private final StackTagsPlugin plugin;

    public StackTagsCommand(StackTagsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        if (!sender.hasPermission(PERM_BASE)) {
            send(sender, "no-permission");
            return;
        }
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> reload(sender);
            case "refresh" -> refresh(sender, args);
            case "hide" -> toggle(sender, args, true);
            case "show" -> toggle(sender, args, false);
            default -> help(sender);
        }
    }

    private void reload(CommandSender sender) {
        if (!sender.hasPermission(PERM_RELOAD)) {
            send(sender, "no-permission");
            return;
        }
        int count = plugin.reload();
        send(sender, "reloaded", Placeholder.unparsed("count", Integer.toString(count)));
    }

    private void refresh(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERM_REFRESH)) {
            send(sender, "no-permission");
            return;
        }
        if (args.length < 2) {
            int count = plugin.tags().rebuildAll();
            send(sender, "refreshed-all", Placeholder.unparsed("count", Integer.toString(count)));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            send(sender, "player-not-found", Placeholder.unparsed("name", args[1]));
            return;
        }
        plugin.tags().rebuild(target);
        send(sender, "refreshed-player", Placeholder.unparsed("player", target.getName()));
    }

    private void toggle(CommandSender sender, String[] args, boolean hide) {
        Player target;
        if (args.length >= 2) {
            if (!sender.hasPermission(PERM_HIDE_OTHERS)) {
                send(sender, "no-permission");
                return;
            }
            target = Bukkit.getPlayerExact(args[1]);
            if (target == null) {
                send(sender, "player-not-found", Placeholder.unparsed("name", args[1]));
                return;
            }
        } else {
            if (!(sender instanceof Player self)) {
                send(sender, "players-only");
                return;
            }
            if (!sender.hasPermission(PERM_HIDE)) {
                send(sender, "no-permission");
                return;
            }
            target = self;
        }
        plugin.tags().setHidden(target, hide);
        send(sender, hide ? "hidden" : "shown", Placeholder.unparsed("player", target.getName()));
    }

    private void help(CommandSender sender) {
        PluginConfig cfg = plugin.settings();
        for (String line : cfg.help) {
            sender.sendMessage(MM.deserialize(cfg.prefix + line));
        }
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        if (!sender.hasPermission(PERM_BASE)) {
            return List.of();
        }
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>(4);
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix) && sender.hasPermission(permissionFor(sub))) {
                    out.add(sub);
                }
            }
            return out;
        }
        if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            boolean allowed = switch (sub) {
                case "refresh" -> sender.hasPermission(PERM_REFRESH);
                case "hide", "show" -> sender.hasPermission(PERM_HIDE_OTHERS);
                default -> false;
            };
            if (!allowed) {
                return List.of();
            }
            String prefix = args[1].toLowerCase(Locale.ROOT);
            List<String> out = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                    out.add(p.getName());
                }
            }
            return out;
        }
        return List.of();
    }

    private static String permissionFor(String sub) {
        return switch (sub) {
            case "reload" -> PERM_RELOAD;
            case "refresh" -> PERM_REFRESH;
            default -> PERM_HIDE;
        };
    }

    private void send(CommandSender sender, String key, TagResolver... resolvers) {
        PluginConfig cfg = plugin.settings();
        String raw = cfg.messages.getOrDefault(key, key);
        sender.sendMessage(MM.deserialize(cfg.prefix + raw, resolvers));
    }
}
