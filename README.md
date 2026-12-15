# StackTags

Multi-line stacked nametags for Paper 1.21.4+ (and Folia). The vanilla nametag is replaced by a stack of
text, item and block display entities that ride the player as passengers, so they move with the player
on the client with no teleport packets and no lag.

- Lines come from permission-based **groups** with priority.
- **PlaceholderAPI** support. Each line refreshes on its own interval, and a packet is sent only when the text actually changed.
- Per-line scale, background, shadow, see-through, billboard, offset, view range and opacity.
- Hidden while sneaking (dimmed like vanilla, or removed), invisible, in spectator or dead. Viewers beyond the view range don't render it.
- Players never see their own tag (configurable).
- Optional, cheap animations: bobbing, pulsing scale, item/block rotation, rainbow/gradient text.
- `/stacktags reload | refresh [player] | hide [player] | show [player]` with tab completion.

## Requirements

| | |
|---|---|
| Server | Paper 1.21.4 or newer, or Folia |
| Java | 21 |
| Optional | PlaceholderAPI, PacketEvents 2.x |

## Building

You need **JDK 21** and **Maven 3.9+**.

```bash
# check the tools
java -version     # must say 21
mvn -version

# build
cd StackTags
mvn clean package
```

The plugin jar is written to `target/StackTags-1.0.0.jar`. Put it in your server's `plugins/` folder and restart.

On Windows you can run the same commands in PowerShell, or import the folder in IntelliJ IDEA as a Maven
project and run the `package` lifecycle goal from the Maven tool window.

Nothing is shaded. PlaceholderAPI and PacketEvents are `provided` dependencies used only when those plugins
are installed, so the jar is small and never adds a second copy of a packet library to the server.

## Commands and permissions

| Command | Permission | Default |
|---|---|---|
| `/stacktags` (alias `/st`) | `stacktags.command` | op |
| `/stacktags reload` | `stacktags.command.reload` | op |
| `/stacktags refresh [player]` | `stacktags.command.refresh` | op |
| `/stacktags hide` / `show` (yourself) | `stacktags.command.hide` | op |
| `/stacktags hide` / `show <player>` | `stacktags.command.hide.others` | op |

`hide` and `show` hide or show a player's tag for everyone. That state lasts until restart.

Group permissions you add yourself, beyond the two declared above, default to **op**, like any undeclared
permission. Give them through your permissions plugin.

## How it works

### Lines and layout
Lines in `config.yml` are listed **top to bottom**. Each line takes up `height` blocks. The bottom line sits
`base-offset` blocks above the head. Positions are applied as a display **transformation translation**, so
every entity rides the same passenger seat and only its rendered position differs. Because a sneaking player
is shorter, the tag drops with them, just like vanilla.

### Text updates
Text is resolved as `{player}` → PlaceholderAPI → legacy `&` codes → MiniMessage. With `refresh: N`, the
line re-resolves every N ticks and compares the result with the last string. Unchanged text costs one string
comparison and sends no packet.

### Animations
All motion goes through display **interpolation**. Every `period` ticks the line gets a new target
transformation with `interpolation-duration = period`, and the client smooths the movement. Bob and pulse
alternate between two states, and rotation advances by `rotate-step` degrees. Nothing is teleported per tick.

Rainbow and gradient text frames are **precomputed** whenever the text changes. Each colour step just swaps a
reference to a prebuilt component. Colour-cycled lines use the plain text of the line plus `decorations`,
because per-character colours replace any colours in the source text.

### Scheduling
- **Paper:** one shared repeating task (`GlobalTagTickTask`) ticks every tag with an index loop. Nothing is
  allocated in an idle tick.
- **Folia:** a global task can't touch entities in other regions, so each player gets an entity-scheduler
  task (`PlayerTagTickTask`) that follows them between regions.

State (sneak, invisibility, gamemode, still mounted) is polled every `state-check-interval` ticks, and the
relevant events trigger an immediate check. Groups are re-checked every `group-check-interval` ticks, so
LuckPerms rank changes show up without a refresh.

### Visibility
Global hiding (sneak `HIDE`, invisible, spectator, dead, `/stacktags hide`) **removes** the entities. Distance
uses the display's own `view-range`, which the client enforces for free. That leaves one per-viewer rule:
the owner must not see their own tag.

- `BUKKIT`: `Player#hideEntity` is called for the owner before the entity enters the world, so the owner is
  never sent the spawn packet.
- `PACKETEVENTS`: tag entity IDs are kept in a map, and `SPAWN_ENTITY` packets addressed to the owner are
  cancelled. PacketEvents is a soft dependency; without it, StackTags falls back to Bukkit.

### Cleanup
Entities are `persistent = false`, so they are never saved into the world. They are removed on quit, death,
teleport, world change and plugin disable. On Paper, any leftover entity carrying the `stacktags` scoreboard
tag is also cleared at startup (for example after `/reload`).

On teleport the stack is removed *before* the player moves and rebuilt `respawn-delay` ticks later.
Passengers on a teleporting entity can be ejected or block the teleport, so the stack is never on the player
while they teleport.

## Things to know

- **Vanilla nametag hiding** uses a team on the **main scoreboard**. If another plugin (TAB, a sidebar or
  prefix plugin) puts players on their own scoreboard, or in its own team on the main scoreboard, that
  plugin's team settings win. Set its nametag visibility to *never* and turn `hide-vanilla-nametag` off here.
- **Folia** doesn't support the main scoreboard, so the team can't be created there. StackTags logs a warning
  and keeps working; hide vanilla nametags with another plugin.
- Use `billboard: vertical` on text lines if you want the stack perfectly straight when viewed from above or
  below. `center` faces the camera fully but leans slightly.
- Changing `visibility-mode` needs a restart. Everything else applies with `/stacktags reload`.
- As with any Folia support: test it on your setup before going live.

## Project layout

```
src/main/java/dev/zzblow/stacktags/
  StackTagsPlugin.java          bootstrap, reload, wiring
  command/StackTagsCommand.java Paper BasicCommand with tab completion
  config/                       PluginConfig, GroupConfig, LineConfig, AnimationConfig
  hook/                         PlaceholderResolver + PapiBridge (loaded only with PAPI)
  listener/PlayerTagListener    join/quit/death/respawn/teleport/world/sneak/gamemode/potion
  tag/                          PlayerTag, TagManager, TagLine + Text/Item/Block lines, VanillaNametagHider
  task/                         GlobalTagTickTask (Paper), PlayerTagTickTask (Folia)
  util/                         Schedulers, ColorCycler, LegacyColors
  visibility/                   Bukkit and PacketEvents handlers
src/main/resources/
  paper-plugin.yml, config.yml
```
