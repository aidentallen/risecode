# Using risecode

[Home](../README.md) · [Feature guides](README.md) · [Release history](releases/README.md)

## Interface and shortcuts

**Right Shift** opens the interface from gameplay. The title screen also has an
interface button. Rebind the interface key in Minecraft Controls.
Right-click a module card to open its settings.

Click a numeric value to type an exact number or drag its slider. Valid edits
preview immediately; **Enter** commits and **Escape** restores the starting
value. Text fields support selection and **Ctrl+A/C/X/V**. Up/Down adjusts
numeric values; Shift uses a larger step.

Module settings include a keybind editor with **Hold**, **Toggle**, and **Reset**.
Toggle switches state once per press. Hold temporarily enables a disabled module
until release; a manually enabled module remains enabled. Escape cancels key
capture, and Delete/Backspace clears the binding. The interface key is reserved.
Temporary holds release when focus, menus, bindings, or profiles change.

## Appearance and HUD

Open **Appearance** for fonts, colors, gradients, blur, glow, layout, animation,
branding, and backgrounds. Presets and **Undo** let you try a palette without
rebuilding the rest of your setup. **Button Style** offers Subtle and Accent.
Per-page gears control menu and container styling and background overrides.
Choose **None** for a transparent backdrop; particles have separate controls.

Color controls support HSV, alpha, hex input, independent endpoints, and animated
paint modes. Animation channels control opening, navigation, hover, press,
toggles, expansion, scrolling, dragging, and HUD transitions. Global speed and
Reduced Motion apply across the interface.

Use the HUD editor to arrange and scale elements. Watermark and ArrayList are
separate modules. Minecraft's **F1** still hides the HUD. Appearance profiles
store visual preferences independently of module profiles.

The bottom-left settings popup contains profile/friend controls and client
settings such as sounds, command suggestions, Discord Activity, the menu key,
and GUI scale. In **Sounds**, choose **Click Sound**, then use **Preview Sound**.
Thock and Creamy give short keyboard feedback; Marble and Ceramic add resonant
impacts; Bubble and Rubber add rounded pops; Snap is crisp; Chime rings softly.
Click Volume and Click Pitch adjust every choice, and the master Sounds toggle
mutes interface feedback. Existing choices and local OGG imports remain available.
Discord Activity is opt-in and uses your public application ID.

Fonts, local overrides, and their licenses are described in
[font sources](../FONT_SOURCES.md).

## Maps, waypoints, and death history

**M** opens the world map while the **WorldMap** module is on, which is the
default; **B** adds a waypoint at your location. Both shortcuts can be changed in
Minecraft Controls. The map and waypoint manager work independently of the Minimap
and Waypoints overlay toggles.

Use Auto, Surface, or Cave mode, with manual altitude layers when needed. The
world map supports fullscreen and movable panel layouts, pan, zoom, and dimension
selection. The minimap uses the HUD editor for placement and scale, with circular
or square presentation.

A new waypoint is stored only when you press **Save**; Cancel and Escape leave
nothing behind. **Show reached** also decides whether reached death points appear
in the world. If `waypoints.json` cannot be read, it is renamed to
`waypoints.damaged-<time>.json` next to the original and a new list starts, so
the damaged file stays available for repair.

The waypoint manager and the waypoint key page work without a mouse: Tab and
Shift+Tab move between controls, Enter or Space presses one, and Page Up and Page
Down scroll. The map screens follow Font Scale as far as the window has room.

Terrain recording uses only information received by the client and defaults on
while connected. **Map settings** can turn it off. Exploration persists per
world/server and dimension under `config/riserecode/maps/`, separately from
module profiles. Death history records independently of terrain recording and
overlay switches, retaining reached destinations and the latest death per dimension.

## Resources

Open **Resources** to browse the Vanilla Tweaks catalog. The first visit starts
the Minecraft 26.2 cache download. **Tools → Pause / Resume**, **Stop**, and
**Cache all** control downloads independently of your selection; completed files
survive interruption. Wait for **Offline ready** before making new selections
offline. Refresh checks for a newer catalog; startup does not contact the provider
automatically.

Click cards to select or deselect them and right-click for previews, descriptions,
and compatibility notices. In **Selected**, drag rows or use Up/Down; the top
resource wins overlapping files. **Apply** activates the selection once, and
**Cancel** discards the draft. Server resource packs retain priority.

Downloads remain in your personal cache and retain Vanilla Tweaks attribution.
Resource-specific mod requirements and renderer notices still apply.

## Render and camera controls

**Ambience** provides configurable sky and water effects. Active Iris shader
packs retain control of their sky and water. The old Styles browser was replaced
by Resources in 0.14.0; ordinary Minecraft resource-pack controls remain available.

**NoRender** has independent environment-fog controls and **Chunk Fade**.
Turn off All Fog to choose individual environments. Iris keeps its shader-pack
fog path. **ChunkAnimations** animates newly loaded terrain, with direction,
distance, duration, and easing controls. It starts disabled. Collision remains
at the native position, and ordinary mesh rebuilds do not replay the animation.

**BlockAnimations** animates supported placed blocks. **Block Overlay** can
follow the moving shape, wait for it to settle, or remain fixed. Outlines support
smooth switching, corner gaps, pop animations, and an explicit see-through option.
**Hitboxes** offers Only When Looking and Always modes, with independent filters
and optional BlockOverlay style inheritance.

Enabling **Zoom** arms its Hold/Toggle binding. Mouse-wheel changes last for that
activation; releasing zoom restores the normal camera. Menus, focus loss, and
binding/profile changes release active zoom. FreeLook and FreeCam have their own
module controls. **Clutch** is the current name for the former NoFall module;
the [0.21.0 notes](releases/v0.21.0.md) describe its migration.

## Glass, scenery, and cosmetics

- [Glass](glass.md) — target switches, material presets, inheritance, and previews.
- [Living Panorama](living-panorama.md) — title-screen scenery, atmospheres,
  interaction, and ambient sound.
- [Cosmetics](cosmetics.md) — wardrobe, companions, effects, and PNG cape imports.
- [Legacy cape physics](legacy-cape-physics.md) — motion controls and modern poses.

## Performance

The **Performance** sidebar has Off, Conservative, Balanced, Strong, and Custom
modes with individual controls. Off preserves the selected effects. World
resolution is independent, with Bilinear or AMD FSR1 upscaling and sharpness
controls; 100% bypasses scaling. The HUD and interface remain at native resolution.
Compatibility fallbacks retain requested settings.

See [GUI rendering](gui-rendering.md), [performance evidence](remediation.md), and
the [0.25.0 notes](releases/v0.25.0.md) for behavior and measurement limits.

## Baritone and gameplay utilities

Install the separate official [Baritone API Fabric 1.19.0
JAR](https://github.com/cabaletta/baritone/releases/tag/v1.19.0) for Baritone
controls. Without it, the module reports that the dependency is unavailable.
Choose a destination, mine, follow, or command task and press Start.
Enabling the module alone starts nothing. Pause, Resume, and Stop control the
task; disable, disconnect, and profile changes cancel work. Saved tasks never
resume automatically.

AutoTool uses hotbar tools by default. **Inventory Tools** opts into synchronized
inventory swaps. FastBreak defaults to 1× progress with no inter-block delay.

### Combat, placement and view modules

These modules change what you do or what you see in ways many servers forbid.
They are off by default.

| Module | What it does |
| :--- | :--- |
| AimLock | Turns the view to a target inside **FOV** and **Range**. The FOV is the full width of the cone. When the target is gone, the view stays where it is. |
| AutoBow | Releases a bow you are drawing at the chosen power, or only when the shot would hit a selected target. **Aim Assist** also aims and leads the target; its FOV counts degrees to either side. |
| Criticals | Sends a tiny hop before a ground hit so that it is critical. It does nothing while you sprint, before the attack is charged, or against things that cannot take critical hits. |
| MaceAssist | Picks a target while you fall, aims, swaps to the mace and strikes. **Shield Combo** breaks a raised shield with an axe first. The wind charge launch has its own key and is unbound by default. |
| Reach | Extends the distance at which you can target and hit entities. The server still decides whether a hit counts. |
| Cage | Right click a player (or a mob, with **Mobs**) while holding obsidian to wall it in. It places at most **Blocks Per Tick**, waits for the server's answer before it retries a position, and skips positions something stands in. |
| AirPlace | Places blocks in mid air at **Distance** and shows an outline where the block would go. |
| FastPlace | Shortens the delay between placements while you hold right click. |
| LowFire | Moves the fire overlay down the screen while you burn. |
| Xray | Hides every block except the ones you pick and lights those fully. Water and lava follow the same list. It only shows ores the server has really sent; servers with anti-xray send false ones. |
| ArmorHud | Shows your armor and its durability. Move and scale it in the HUD editor. |

Trajectory previews show deterministic centerlines; random spread and future
entity movement can change the impact. BetterChat retains original signed
entries and annotates duplicate counts without discarding them.

## Local commands

Commands begin with `.` and are handled locally. Use `.help` for the full list.

```text
.toggle Sprint
.bind FreeCam F8 hold
.bind Sprint NONE
.friend add PlayerName
.profile save MySetup
.profile load MySetup
.hudedit
.b goto 100 64 200
```

## Configuration and upgrading

Configuration lives under `config/riserecode/` in your game directory. Module
profiles retain enabled states, settings, bindings, HUD layouts, and ordered
Resources selections. Appearance profiles retain visual preferences separately.
Explored map terrain stays outside profiles. Imported branding assets live under
`config/riserecode/branding/`; optional local font overrides use `fonts/`.

Replace the matching riserecode mod JAR when updating and restart Minecraft.
Keep your configuration and imported assets. Version-specific migrations and
compatibility notes are listed in the [release history](releases/README.md).

Client profiles offer **Delete client** with a confirmation screen. Cancel keeps
the file. Confirm deletes only the unchanged profile you reviewed and retains a
backup beside it; current live settings stay active. A profile modified while the
confirmation is open is preserved and deletion must be requested again.
