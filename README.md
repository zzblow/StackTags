# StackTags

Multi-line nametags for your Minecraft server. Instead of the boring name floating above a player's head, you get a **stack**: name on top, live stats underneath — health, ping, rank, balance, kills, whatever you want — all updating by themselves.

<img width="821" height="941" alt="image" src="https://github.com/user-attachments/assets/fccc3a64-0ff9-4f1c-b529-6bdabdcc92a9" />

## What players see

```
  [VIP] Steve
  ❤ 20  ┃  32ms
```

First line pulls the rank straight from **LuckPerms**, so one setup covers every rank on your server. Second line flips between pages every few seconds (health + ping, then whatever stats you add).

## What you need

| | |
|---|---|
| Server | Paper 1.21.4 or newer (Folia works too) |
| Nice to have | PlaceholderAPI (for stats), PacketEvents (cleaner hiding) |

No PlaceholderAPI? The name line still works — you just can't add stat placeholders.

## Install (2 minutes)

1. Drop `StackTags-1.1.0.jar` into `plugins/`
2. Restart the server
3. Done — default tags appear above everyone. Edit `plugins/StackTags/config.yml` to change colors, lines, or stats, then `/stacktags reload`.

## Make it yours

Everything lives in `config.yml`, and every line is commented:

- **Change colors/text** — all MiniMessage (`<#FF3B3B>` style), edit and `/stacktags reload`
- **Add stats** — any `%placeholder%` from PlaceholderAPI works (`%vault_eco_balance%`, `%statistic_player_kills%`, ...)
- **Rotating pages** — add entries under `pages:`, set `page-interval` for timing
- **Rank-based tags** — copy the `default:` group, set a `permission:`, give it different lines per rank
- **Items/blocks in tags** — `type: item` with any material (crowns, stars, icons floating above heads)

Commands: `/stacktags reload | refresh [player] | hide [player] | show [player]`

## Things to know

- If you use **TAB** (or any scoreboard plugin), turn off *one* of the two nametag hiders — they fight otherwise. The config tells you which line.
- Tags hide when sneaking (dimmed, like vanilla), invisible, spectating, or vanished.
- Works with LuckPerms `&` color codes out of the box.

## For developers

<details>
<summary>Building from source / how it works (click to expand)</summary>

You need JDK 21 and Maven 3.9+:

```bash
mvn clean package
```

Jar lands in `target/`. Nothing is shaded — PlaceholderAPI and PacketEvents are `provided`, so the jar stays small.

**How it works:** text/item/block display entities ride each player as passengers (no teleport packets, no lag). Text resolves `{player}` → PlaceholderAPI → legacy colors → MiniMessage, and a packet is only sent when the text actually changed. Paper uses one shared tick task; Folia gets per-player region tasks. Entities are non-persistent and cleaned up on quit/death/teleport/disable.

```
src/main/java/dev/zzblow/stacktags/
  StackTagsPlugin.java          bootstrap, reload, wiring
  command/                      Paper command with tab completion
  config/                       PluginConfig, GroupConfig, LineConfig, AnimationConfig
  hook/                         PlaceholderResolver + PapiBridge (PAPI only)
  listener/                     join/quit/death/respawn/teleport/world/sneak/gamemode/potion
  tag/                          PlayerTag, TagManager, TagLine + Text/Item/Block lines
  task/                         GlobalTagTickTask (Paper), PlayerTagTickTask (Folia)
  util/                         Schedulers, ColorCycler, LegacyColors
  visibility/                   Bukkit and PacketEvents handlers
```

</details>
