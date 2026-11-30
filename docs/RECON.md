# RECON: reference client 2.3.3, parts to port into Recte

This document describes the reference client (version 2.3.3, Fabric, built for MC 26.3, with a sister build for MC 1.21.11) closely enough that the main menu, loading screen, click GUI, framework and the Cosmetics/Visuals modules can be rebuilt without opening the decompiled code. Its developer gave permission for the port. Nothing here is meant to be copied verbatim; shaders and algorithms are described so they can be re-implemented.

## 0. Conventions

### 0.1 Aliases

| Alias | Meaning |
|---|---|
| `REF` | the 26.3 reference root (the `26.3/` folder of the deobfuscated package) |
| `REF121` | the 1.21.11 reference root (the `1.21.11/` folder of the same package) |
| `SRC/` | REF's main package directory, `source/com/<client>/` |
| `SRC0/` | REF's short updater package directory, `source/com/<short>/` |
| `SRC121/` | REF121's main package directory, `source/com/<client>/` |
| `RES/` | REF's asset namespace directory, `src/main/resources/assets/<ns>/` |
| `RES2/` | REF's second asset namespace directory (end-crystal pop sounds) |
| `NS` / `NS2` | the namespace ids of `RES/` and `RES2/` (the folder names) |
| `MIXCFG` | REF's client mixin config, `src/main/resources/[ref]loader-client.mixins.json` (package `SRC/mixin/`) |
| `MIXCFG2` | REF's second mixin config, `src/main/resources/[ref]loader-spawner.mixins.json` (package `SRC/mixin/spawner/`, has a config plugin) |
| "the reference client" | the original mod. In quoted strings its name is written `[ref]` |

Class references are written `26.3 name / 1.21.11 name`, e.g. "`kk` / `sd`" means `SRC/kk.java` and `SRC121/sd.java`. The two builds were obfuscated separately, so the same short name means different classes in each tree (26.3 `sd` is the world-effect draw context, 1.21.11 `sd` is the click GUI layout); tables always say which tree a name belongs to. Classes outside the main package are given with their sub-path (`module/Module`, `loader/pv`, `mixin/TitleScreenMixin`). Classes that kept real names (`module/Module`, `module/Category`, mixins) are the same in both trees.

### 0.2 How the reference was read, and what to trust

- Both trees are Vineflower output of an obfuscated jar: single-letter class/field/method names, opaque predicates (`int var1 = Category.o; if (var1 == 0) {...}`, `var10000` juggling) and encrypted string literals. Read through the predicates: the flag fields are never set, so `if (!flag)` bodies always run and `if (flag)` bodies never do.
- **The 26.3 tree is not pristine.** An earlier build effort rewrote about 1,160 of its 1,444 files: string literals it could decode were inlined, every class static initializer that built a string table was replaced by `static { /* Obfuscated string initialization removed. */ }`, decoder methods were stubbed to `return ""`, and a few bodies were "fixed" in ways that changed them (example: the Mode setting's `setValue` in `module/i` now calls itself). Consequence: in 26.3, enum display names, `Set.of(...)` name lists, KeyMapping registration, font role tables and every string that was still behind `a(int,int)`/`b(int,int)` are gone. Use 26.3 for Mojang names and 26.3 API shapes only.
- **The 1.21.11 tree is pristine**, and its remaining string tables decode statically (a per-class XOR chunk table built in `<clinit>`, then a second per-call rolling XOR keyed by the two int arguments; no runtime state). Every string, constant and enum label quoted in this document was taken from the fully decoded 1.21.11 build unless marked "26.3". Feature logic is the same in both builds; only mappings differ.
- Intermediary names used in REF121 that appear in this document: `class_310` Minecraft, `class_332` GuiGraphics, `class_437` Screen, `class_442` TitleScreen, `class_408` ChatScreen, `class_433` PauseScreen, `class_465` AbstractContainerScreen, `class_481` CreativeModeInventoryScreen, `class_342` EditBox, `class_327` Font, `class_2561` Component, `class_2583` Style, `class_11719.class_11721` FontDescription.Resource, `class_2960` ResourceLocation (Mojang 26.3 name: `Identifier`), `class_304` KeyMapping, `class_307` InputConstants.Type, `class_11900` KeyMapping.Category, `class_3419` SoundSource, `class_1109` SimpleSoundInstance, `class_10799` RenderPipelines, `class_290` DefaultVertexFormat, `class_276` RenderTarget, `class_1041` Window, `class_746` LocalPlayer, `class_742` AbstractClientPlayer, `class_309` KeyboardHandler, `class_11908` KeyEvent, `class_11905` CharacterEvent, `class_11909` MouseButtonEvent, `class_241` Vec2, `class_3264` PackType. Method names: `method_25394` render, `method_25420` renderBackground, `method_25426` init, `method_25419` onClose, `method_25393` tick, `method_25432` removed, `method_25402` mouseClicked, `method_25406` mouseReleased, `method_25403` mouseDragged, `method_25401` mouseScrolled, `method_25404` keyPressed, `method_25400` charTyped, `method_1507` setScreen, `method_51448` pose(), `method_44379`/`method_44380` enableScissor/disableScissor, `method_25293` blit (pipeline, texture, x, y, u, v, w, h, regionW, regionH, texW, texH, color), `method_51439` drawString(Font, Component, x, y, color, shadow), `method_1436` KeyMapping.consumeClick.
- Colors are written as hex ARGB (`0xAARRGGBB`). Sizes are GUI pixels in the click GUI's own coordinate space (see 2.1.1 for its scale). Durations are milliseconds.

### 0.3 What the client is, in one paragraph

A Fabric mod (mod id is the NS name, entrypoints `auth/ThinBootstrap`, `loader/PrismPilot`, `loader/TimeChangerThinPilot`, plus a Simple Voice Chat plugin) that signs in to its vendor's service and streams "feature" classes at runtime (`SRC/loader/features/q0..qb/`, captured copies merged into both trees). About 195 modules live locally in `SRC/module/` and the main package; some of them delegate their real work to streamed feature classes. It ships its own click GUI, title screen, loading overlay, HUD editor, notification toasts, config profiles, a "Legit mode" that hides everything outside a curated visual set, and a large cosmetics catalogue. Account management, updater, telemetry, license/auth, feature streaming and the vendor's shared-config service are out of scope for the port; they are mentioned only where the ported parts touch them.

## 1. Class map

### 1.1 Module base, categories, registry, runtime

| 26.3 / 1.21.11 | Purpose |
|---|---|
| `module/Module` (both) | Abstract module. Fields: name, description, `Category`, keybind (int, see 1.4), `enabled`, `pendingEnable`, `heldByBind`, optional keybind-mode setting, ordered settings list. |
| `module/Category` (both) | Enum with `displayName`: COMBAT "Combat", MOVEMENT "Movement", RENDER "Render", VISUALS "Visuals", PLAYER "Player". There is no COSMETICS category; the GUI regroups modules into tabs (3.1). |
| `module/m` / `module/b` | Module manager base: `List<Module>`. `register(m)` throws `IllegalArgumentException("Duplicate module <name>")` on a case-insensitive name clash; `getAll()`, `byCategory(c)`, `enabledModules()`, `byName(name)` (case-insensitive), `byClass(Class)` (first `isInstance` match). |
| `module/t.R(Consumer<Module>, Runnable)` / `module/p.n(...)` | The registry: instantiates every module in a fixed order (Combat block, Movement block, Render/Visuals block, then the Runnable, then Player/Misc/bots/casino). Order does not drive GUI order (the GUI sorts, 2.1.5). |
| `loader/pv` / `loader/ib` | The runtime singleton; extends the manager. Constructor: registers a hidden module (the "Prism" feature toggle, `pv$g` / `ib$i`, category RENDER), runs the registry, opens the config store (1.3), applies the Legit-mode flag, starts account/updater/Discord/feature-loader services (all out of scope), registers a resource reloader `NS:loader-ui`, the ClickUI KeyMapping, and Fabric events `ClientTickEvents.END_CLIENT_TICK` (tick handler), `ScreenEvents.AFTER_INIT` (log on click GUI close), `ClientLifecycleEvents.CLIENT_STOPPING` (save, call `suspendForDisconnect()` on every module, shut services). `register(m)` override calls `m.offerHoldKeybind()` for every module that lands in the Combat tab. |
| `module/n` / `module/t` | Static hook bridge called by mixins: `x(LocalPlayer)` from `LocalPlayer.tick` HEAD (only for `Minecraft.player`) runs the phased module tick; `H(key)` from `KeyboardHandler.keyPress` HEAD on action PRESS; `s(button)` for mouse presses; `Y(module)` "may this module run" (license gate and Legit-mode gate). |
| `module/ot` / `module/n` | Legit-mode gate: a volatile flag (persisted as `legitMode`) and a `Set<Class<? extends Module>>` of the 63 modules allowed in Legit mode (list in 3.1). `isBlocked(m)` = flag on and class not in the set. Also decides on which screens the Legit-mode switch key still counts (no screen, chat whose input is only slashes, the click GUI unless a field is focused, pause screen, containers except creative). |
| `module/Module` inner enum (`Module.q` / `Module.a`) | Tick phase: four values named INTENT, SIMULATION, CAMERA, CONSTRAINT (labels decoded; constant order not recoverable). The runtime ticks all runtime-active modules phase by phase in declaration order; visual modules keep the default. |
| `module/j` (1.21.11) | "Network impact" enum RENDER_ONLY, SERVER_STATE_MODIFYING, VANILLA_INPUT returned by `getNetworkImpacts()` (default empty). Declared RENDER_ONLY: Emotes, Idle Emote, Yart, Particle Remover, Custom Chat, Custom FOV, Zoom, Crystal View, TNT Timer, Trajectories, Holes ESP, BlockESP and the fake-player/fake-UI modules. |

`Module` behavior, in plain words (`Module` in both trees):

- `Module(name, description, category, defaultKey)`; every module in 2.3.3 passes `defaultKey = -1` (unbound).
- `toggle()`: `enabled ? disable() : enable()`.
- `enable()`: if already enabled, nothing. Sets `enabled = pendingEnable = true`, calls `activatePending()`, logs "Enabled {}".
- `activatePending()`: only when `enabled && pendingEnable`, the module is operational (gate above), the player is in a world, and the player is alive or `canActivateWhileDead()`. Then `pendingEnable = false` and `onEnable()`. If `onEnable()` throws, the module is disabled again (`onDisable()` called, error logged "Enable failed: <name>"). The reference client also passes a bit mask through a native/licensing check before activation; the port drops it.
- `disable()`: clears `heldByBind`; if enabled, sets `enabled = false`, calls `onDisable()` unless activation was still pending, clears `pendingEnable`, logs "Disabled {}". Exceptions from `onDisable()` are logged ("Disable failed: <name>") and swallowed.
- `suspendForDisconnect()`: a hold-bound module is simply disabled; an active one gets `onDisable()` and `pendingEnable = true`, so it re-activates on the next tick in a world. Called on disconnect, on Legit-mode entry for blocked modules and on shutdown.
- Hooks: `onEnable()`, `onDisable()`, `onTick()` (no-ops), `canActivateWhileDead()` false, `allowsScreenInteractions()` false, `allowsDetachedCamera()` false, `getTickPhase()`, `getStatus()` "" (shown as a "Status" row by some inspectors), `getNetworkImpacts()`.
- Settings: `addSetting(s)` appends and returns `s` (fields are initialised as `this.x = addSetting(new ...)`), `getSettings()`, `hasSettings()`.
- Names: `getName()` (stable id, used as JSON key and for favorites), `getDisplayName()` (defaults to name; a few modules override, e.g. World Menu shows "3D Click UI"), `getSearchAliases()` (extra search terms), `getDescription()`, `getCategory()`.
- Keys: `getKeyBind()`, `setKeyBind(k)` (ends a hold if the key changed). `offerHoldKeybind()` adds a Mode setting "Keybind Mode" (default "Toggle", options Toggle, Hold; description "Toggle switches the module with each press; Hold keeps it on only while the key is held"). `holdsKeybind()`, `activateHeldBind()` (enables and marks `heldByBind` when the bound key is physically down), `validateHeldBind()` every tick ends the hold with a logged reason: "Keybind Mode changed", "no live player", "screen opened", "window lost focus", "key released" (the reference also has "authorization unavailable").
- State: `isEnabled()`, `setEnabled(b)`, `isEnabledPreference()` (= enabled and not held: what gets saved), `isOperational()`, `isRuntimeActive()` (= operational and not pending: what render hooks test).

### 1.2 Settings

All settings extend one generic base. Names below are 26.3 / 1.21.11.

| Class | Type | Constructor | Notes |
|---|---|---|---|
| `module/p<T>` / `module/k<T>` | base | `(name, description, defaultValue)` | Fields: id/name, description, value, default, change listener, visibility supplier, display-name override. `setValue(v)` stores then calls the listener (`h(Consumer)` / `w(Consumer)`). `N(BooleanSupplier)` / `e(BooleanSupplier)` sets visibility (hidden rows are skipped in the GUI and in setting shortcuts). `R(String)` / `h(String)` overrides the shown name; the JSON key is always the original name. `K()` / `O()` resets to default. Abstract `getValueAsString()`. |
| `module/q` / `module/u` | Boolean | `(name, desc, boolean)` | `L()` / `E()` flips. String "ON"/"OFF". |
| `module/z` / `module/a` | Number (double) | `(name, desc, default, min, max, step)` | Set: rejects null/NaN/infinite ("Non-finite number"), clamps to [min, max], snaps to `min + round((v - min)/step)*step`, rounds to 3 decimals. String: `"%.1f"` when step < 1, else the integer. Options: a unit suffix (`"%.1f<suffix>"`), "amount" formatting (`C()` / `T()`): `1234567` shows as "1.23M" with suffixes K, M, B, T and parses "2.5k", "1,000", "$3M" back; a range pair (two settings sharing min/max/step, linked with `P(other)`; string "a - b", drawn as one slider with two knobs). `a()` normalised 0..1, `B(t)` sets from 0..1. |
| `module/i` / `module/s` | Mode (String) | `(name, desc, default, String... options)` | `setValue` rejects unknown options ("Unknown mode: <v>"). `b()`/`h()` next/previous (wraps). Overridable hooks used by rich pickers: `getVisibleModes()`, `getModeLabel(v)`, `getModeIcon(v)` (an ItemStack), `drawModeIcon(...)`, `previewSize()` + `drawPreview(...)` (thumbnail rows, e.g. emotes, hats), `isSearchable()` (adds a search box to the dropdown), `m(query)` filters by all query words against "label value" lowercase with `_` as space, exact label matches first. `G(List)` replaces the option list (keeps the current value). |
| `module/f` / `module/y` | Color (int ARGB) | `(name, desc, int)` | String `"#%08X"`. Edited by an HSVA popup (2.1.8). |
| `module/h` / `module/l` | Key (int) | `(name, desc, int)` | Valid -1..348 ("Invalid key code" otherwise). String: key name, "Unbound" below 0. Used for per-module extra keys (Emotes "Wheel Key" default 66 `B`, Zoom "Zoom Key" 67 `C`, Sword Models "Inspect Key" 71 `G`, Yart "Hit Key" 72 `H`) and for the module keybind row. While listening the row shows "Press or click..." (U+2026 ellipsis) (mouse buttons accepted); `v()` / `B()` turns click capture off and the prompt becomes "Press key...". |
| `module/vp` / `module/q` | Text (String) | `(name, desc, default)` | Plain text up to 128 chars, no ISO control chars, no unpaired surrogates ("Expected plain text of at most 128 characters", "Incomplete text character"). `z(placeholder)` sets the placeholder (default "Menu title"), `u(Predicate, message)` adds a rejection rule. |

Modules sometimes subclass Mode for pickers with icons or previews (e.g. the Emotes slot picker). Some settings are created outside modules for GUI pages (Settings page, HUD editor) using the same classes.

### 1.3 Config

| 26.3 / 1.21.11 | Purpose |
|---|---|
| `bm` / `on` | Profile store. Root `<gameDir>/config/[ref]-loader/` (`-staging` suffix if a staging marker resource exists); on start it imports settings left by older builds in `config/[ref]-client/`. That second folder (`config/<NS>/`) stays in use for feature files: menu backgrounds, skins, the cape cache, `maparts.json`, `waypoints.json` (the excluded appearance profile is `config/[ref]-appearance.json`). Files: `profiles/<name>.json` (one per profile, default profile "Default"), `active-profile.txt` (active profile name), `menu.json` (interface preferences). Unreadable files are kept and renamed (`menu.invalid-<millis>.json`); a broken profile is preserved and a recovery profile selected. A one-time importer reads an older `time-changer.properties` into the TimeChanger module. |
| `bq` / `gb` | Module codec, record `(enabled, keybind, Map<setting, value>, archive)`. `snapshot(m)` writes `{"enabled": isEnabledPreference(), "keybind": int, "settings": {<setting name>: value}}`; values are Gson trees of the raw value (bool, double, string, int). `decode(m, json)` validates (keybind must be an integer -1..348, "Invalid module keybind"), maps settings by name, logs and keeps unknown keys ("Unknown setting {}.{} ignored; its value is kept for future saves"), and keeps prior values for invalid ones. `apply(m)` disables, sets key and values, re-enables, and rolls everything back if any step throws. `preserveUnchanged(old, new, defaults)` writes only what changed so unknown/future keys survive. Shared profiles are capped at 128 KiB and refuse field names that look like credentials (license key, tokens, password, authorization, hwid) or `__proto__`/`constructor`/`prototype`. |
| `m1` / `nt` | GUI state stored inside each profile under `"ui"`: last tab, click GUI view, accent colors, HUD element positions and styles, HUD editor panel. Defaults: tab "RENDER" (maps to the Visuals tab), view `{"page":"Modules","module":"","query":"","moduleScroll":0,"settingScroll":0}`, HUD editor panel at (1.0, 0.05) normalised, snapping on, grid off. Obsolete page names are remapped ("Restored obsolete destination {} as {}"). |
| `kz` / `yz` | Interface preferences (`menu.json`): every click GUI look-and-feel option, menu options, favorites, recents, HUD locks, cosmetic preset journals, setting shortcut bindings. Keys and defaults below. |

Profile JSON shape (`profiles/Default.json`, values illustrative):

```json
{
  "schema": 2,
  "modules": {
    "Capes": { "enabled": true, "keybind": -1, "settings": { "Cape": "MineCon 2016" } },
    "Zoom":  { "enabled": false, "keybind": -1, "settings": { "Zoom Key": 67, "Smooth": true } }
  },
  "ui": {
    "category": "RENDER",
    "clickGui": { "page": "Modules", "module": "Capes", "query": "", "moduleScroll": 0, "settingScroll": 0 },
    "accent": -1381654,
    "secondary": -6250336,
    "hud": { "<element id>": [0.02, 0.10] },
    "hudStyles": { "<element id>": { "scale": 1.0, "hidden": false, "dock": "left" } },
    "hudEditor": { "x": 1.0, "y": 0.05, "collapsed": false, "snapping": true, "grid": false }
  }
}
```

`menu.json` keys (defaults; ranges are validated on load, bad values fall back to the default):

| Key | Default | Meaning |
|---|---|---|
| `clickGuiLight` | false | light theme |
| `clickGuiGradient` | false | animate accent between primary and secondary |
| `clickGuiAnimation` | "Fade" | open effect: Fade, Tilt, Slide, Pop, Zoom, CRT |
| `clickGuiCloseAnimation` | "Reverse" | close effect: Reverse, Shatter, Crumble, Slice, Implode, CRT |
| `clickGuiDuration` | 280 | open/close duration ms, 100..1000 |
| `clickGuiOpacity` | 0.88 | window opacity 0..1 (older default 0.67 is migrated, `clickGuiGlassRevision` 1) |
| `clickGuiScale` | 0.8 | GUI scale factor 0.5..2.0 |
| `clickGuiBackdrop` | "None" | Aurora, Nebula, Waves, Gradient, Dim, None (older default Aurora migrated to None, `clickGuiBackdropRevision` 2) |
| `clickGuiDim` | 0.42 | backdrop darkness 0..0.9 |
| `clickGuiBlur` | 2 | 0..4 |
| `clickGuiBlurArea` | "Window" | Window, Everywhere |
| `clickGuiCardStyle` | "Filled" | Filled, Outline, Flat |
| `clickGuiEnabledStyle` | "Glow" | Glow, Tint, Text, None |
| `clickGuiSwitchStyle` | "Pill" | Pill, Square, Minimal |
| `clickGuiSliderStyle` | "Pill" | Pill, Minimal, Classic |
| `clickGuiRounding` | 1.0 | 0..2 (multiplies every radius) |
| `clickGuiAccentGlow` | true | breathing glow around the window |
| `clickGuiRipple` | true | click ripple on module cards |
| `clickGuiHoverLift` | true | cards rise under the pointer |
| `motion` | true | false = reduced motion everywhere |
| `customMenu` | true | custom title screen and menu backgrounds |
| `cinematicMenu` | true | ASCII launch screen |
| `menuQuality` | HIGH | HIGH, MEDIUM, LOW, STATIC |
| `menuSeason`, `menuTime` | (WINTER/AUTUMN/SPRING/SUMMER), 0.33 | unused by the shipped menu |
| `background` | "nebula" | menu atmosphere id (dead path) |
| `softParticles` | true | menu floating logos and sparks |
| `effectsQuality` | Medium | shared effects/blur quality: Off, Low, Medium, High, Ultra (Low drops one blur pass, Off disables blur and bloom) |
| `skySource` | "World" | World or Shader (which module owns the sky) |
| `legitMode`, `legitModeKey` | false, 47 (`/`) | Legit mode and its triple-press switch key (32..348) |
| `favorites`, `moduleFavorites`, `moduleFavoritesOpen` | [], [], false | favorite modules (max 1000 names), open Favorites tab on start |
| `recent` | {} | name -> last-used millis |
| `hudLocks` | [] | locked HUD element ids (`[a-z][a-z0-9_-]{0,63}`, max 128) |
| `israelMode`, `[ref]Preset` (legacy key `moonMode`) | journals | state of the two cosmetic preset buttons (2.1.7, 6.4) |
| `settingBinds` | {} | per-setting shortcut keys |
| `discordPresence`, `updateAutoCheck`, `updateSkippedRelease`, `updateSeenReceipt` | | out of scope |

When it loads and saves: the store loads in the runtime constructor (mod init, before the first screen). The active profile is applied to every module with `gb.apply`; `ui` is applied to the GUI state. Interface preferences (`menu.json`) use a dirty flag: Settings-page controls and GUI actions mark it, and the runtime's end-of-tick handler writes the file when it is set (failure logs "Loader interface preferences could not be saved"). Closing the click GUI remembers the view and queues a save (log "ClickGUI closed; atomic preference save queued without blocking input"). The active profile (`profiles/<name>.json`) is written on client stop ("Could not save module preferences" on failure), on explicit Configs-page actions (Update, Save as new config, Duplicate, Rename), when Legit mode toggles and by a few modules after they change their own state. Every write goes to a temp file in the same folder and is moved over the target with `ATOMIC_MOVE` + `REPLACE_EXISTING` (error "Atomic loader profile replacement is unavailable" if the file system cannot). The port can keep it simpler: save the active profile on GUI close and on shutdown, atomically.

### 1.4 Keybind handling

- Key codes are one int space: 1..8 are mouse buttons (button index + 1: 1 left, 2 right, 3 middle, 4..8 "Mouse 4".."Mouse 8"), 32..348 are GLFW key codes, -1 is unbound (`ub` in 1.21.11 encodes, names and polls them with `glfwGetMouseButton`/`glfwGetKey`). Names: "Left Mouse", "Right Mouse", "Middle Mouse", "Mouse N", the key's localized name, "Unbound".
- ClickUI key: a real `KeyMapping` "key.[ref]-client.open_gui" ("Open ClickUI"), category `NS:main` (lang "key.category.[ref]-client.main" = "[ref] Client"), default GLFW 344 (Right Shift). Rebinding inside the GUI ("ClickUI keybind": keys, middle or side mouse buttons; Escape/Delete clears; right click restores Right Shift) writes the KeyMapping and logs "ClickUI shortcut changed to {}". On a key press (keyPress HEAD) matching the ClickUI key with no screen open, a flag is set and the next client tick opens the GUI (`setScreen(new <click GUI>(null))`), only with a player, no overlay, no screen.
- Module keys: on press (keyboard via `KeyboardHandler.keyPress` HEAD, action 1; mouse via the mouse handler) the code goes into an edge detector (one for modules, one for setting shortcuts, sized 349). Every tick the runtime feeds each module's key state (`isDown(window, key)`) and collects new presses; if a player exists, is alive, no screen or overlay is open and the window is focused, each pressed module is toggled (or `activateHeldBind()` in Hold mode) and a toast "Enabled"/"Disabled" with the module's display name is shown. Setting shortcuts toggle a Boolean or cycle a Mode and show the new value for 2000 ms.
- Legit-mode switch: pressing the configured key (default `/`) three times quickly in game toggles Legit mode ("Press the switch key three times quickly to leave Legit mode."). Not needed in the port.
- Unused lang keys (`open_editor`, `fly`, `speed`, `esp`, `fullbright`, `nofall`, `freecam`, `xray`, `tracers`, `freelook`, category "[ref] HUD Editor") are leftovers; only `open_gui` is registered.

### 1.5 Event and hook dispatch

There is no general event bus. Work reaches modules four ways:

1. Fabric events registered by the runtime (end of client tick, screen init/remove, client stopping, resource reload) and by individual features (`WorldRenderEvents.START_MAIN`, `HudElementRegistry.addLast(...)`).
2. The phased module tick: `LocalPlayer.tick` HEAD -> bridge -> for each phase, `onTick()` of every runtime-active module in that phase. A throwing module is disabled ("Tick failed. Disabling <name>").
3. Mixins call static helpers that look up a module singleton (most modules keep `static X instance` and a static accessor) and test `isRuntimeActive()` before changing vanilla behavior. This is the main pattern for visual modules.
4. Capability interfaces collected at start-up: 26.3 `ah` ("world effect": `effectName()`, `tick(Minecraft)`, `prepare(partialTick, CameraRenderState)`, `render(context, boolean)`, `glowing()`, `soft()`, `clear()`, `reload()`) implemented by Astral Weapon Trails, Crystal View, Celestial Weather and others, driven by the host 26.3 `l` (ticks and renders all registered effects, each wrapped in a named error guard). The world section (forked drafts) lists which modules use it.

For the port's `common/` event bus, the needed events are: client tick (start/end), module tick by phase, world render (after entities / before translucent / end of level), HUD render, screen init/open/close, key press, mouse press, resource reload, world join/leave, and shutdown.

### 1.6 HUD, overlays and notifications

| 26.3 / 1.21.11 | Purpose |
|---|---|
| `t` / `oz` | Notification toasts, registered as a Fabric HUD element `NS:notificationmanager` (`HudElementRegistry.addLast`). `toggled(name, on)` posts "Enabled"/"Disabled" plus the module's display name for 2000 ms; `post(title, text, kind, ms)` with kinds ON, OFF, NONE (and DANGER). Each toast: width `min(260, 52 + textWidth + 14)`, height 30, corner radius 10, fill `0xDC0A0A0C`; a state glyph at the left, a `chevron-right` icon (20 px at x+30, y+5, `0xFFAAAAAA` at 58% alpha); text from x+52 at 12 px: the title in white, then the name in the accent color. Enter 330 ms BACK_OUT, exit 280 ms SINE_OUT, re-stacking 240 ms QUAD_OUT with an 8 px slide. Position follows the movable HUD element "notifications" in the HUD editor. |
| HUD module (`xj` / `_0`) and HUD editor screen (`u7` in 1.21.11) | The "Editor" sidebar entry opens the HUD editor screen (only in a world, else the help line shows "Join a world to edit the HUD."). Elements are positioned normalised and saved in `ui.hud`/`ui.hudStyles`. Editor options: "Snap" ("Snap to viewport edges and center while dragging"), "8px Grid" ("Optional grid; Alt bypasses grid and snapping"), per element "Visible", "X", "Y" (GUI px), "Scale" (0.5..2.5, step 0.05), buttons "All HUD overlays", "Center crosshair", "Reset placement". The HUD module itself is covered with the world modules. |

### 1.7 Render utilities

| 26.3 / 1.21.11 | Purpose |
|---|---|
| `bo` / `zc` | Signed-distance rounded shapes. Custom `RenderPipeline`s on shader `NS:gui/rounded` (vsh+fsh) with defines `[ref]_UI_GLOW`, `[ref]_UI_RIM`, `[ref]_UI_RIM_WIDTH n`, `[ref]_UI_SWEEP`, `[ref]_UI_RIPPLE`, `[ref]_UI_SIZED`; pipeline names `gui_rounded`, `gui_rounded_rim`, `gui_rounded_ring` (2 px rim), `gui_rounded_glow`, `gui_rounded_sweep`, `gui_rounded_ripple`, each with a `_sized` twin. Shapes are submitted as custom GUI element render states (`guiRenderState.submitGuiElement(new p(pose, x, y, w, h, radius, colorTop, colorBottom, ...))`) with the current scissor. API: `N(g, x, y, w, h, r, color)` fill; `S(g, x, y, w, h, r, top, bottom)` vertical gradient fill; `r(...)` horizontal gradient (the vertical one drawn rotated -90 degrees); `d(g, x, y, w, h, r, top, bottom)` 1 px rim; `T(...)` rim with its own bounds; `d(g, x, y, w, h, r, spread, inner, outer)` outside glow/shadow; `L(...)` animated contour light; `S(..., r1, r2, r3, r4, color)` per-corner radius. Radius is clamped to half the short side; integer rects with radius 0 fall back to plain fills; if the shader is unavailable everything falls back to 9-slice textures (`RES/textures/gui/glass/fill.png`, `rim.png`, 128x128, slices u {0, 48, 80} widths {48, 32, 48}). |
| `RES/shaders/gui/rounded.fsh` | Per-fragment: `q = abs(p) - halfSize + 1; d = min(max(q.x, q.y), 0) + length(max(q, 0)) - 1` in corner-radius units (one pipeline for every size), coverage `clamp(0.5 - d/fwidth(d))`. GLOW: outside-only `exp(-4.8 t^2)` falloff across the padding (never darkens what is under a translucent surface). RIM: subtract the coverage inset by the rim width in pixels. SWEEP: a light travels clockwise along the contour (tail 0.32 lap, head 0.012 lap, stroke 1.5 px, outer haze 0.55, inner 0.2; the head whitens by 35%). RIPPLE: multiply by a circle mask (centre and radius per vertex). Vertex: UV0 = local position in radius units, `Position.z` = coverage padding, Color, plus int UV1/UV2 for SIZED (exact size in 1/64), RIPPLE (centre, radius) and SWEEP (position on contour in 1/32768 lap, glow). |
| `hm` / `qz` | Panel and control painter built on the shapes, using theme colors (1.8.1). `s(...)` glass panel: optional backdrop blur (in a world, blur enabled), soft shadow, fill (`yZ`, or the surface `y` at the opacity preference in a world without blur), accent wash on the top half when the accent is saturated. `w(...)` rim (top `K` blended toward accent, bottom `yr`). `t(...)` = panel + rim (sidebar). `u(...)` breathing accent glow (14 px spread, alpha `(0.12 + 0.05*pulse)*saturation`, pulse `0.5 + 0.5 sin(1.6 t)`). `Q/e(...)` window shadow: two feathered layers 30 px (`E*0.25` to `E`) and 6 px (`E*0.45` to `E*0.7`); fallback 4 stacked translucent rects offset 5 px down. `x(...)` inset card for the inspector. `H/J(...)` text field box with focus ring. `X/a(...)` switch (2.1.8). `O(...)` 2 px scrollbar: thumb length `max(18, view^2/content)`, color `y6@40%` (`0x80777777` without theme). `v(...)` keyboard focus ring. `y(...)` popup surface with shadow. |
| `qo` / `ss` | Integer primitives: fill, gradient fill, 1 px hairline with faded ends (`B`), filled circle (`D`), textured rect, point-in-rect test. |
| `bk` / `m` | Post-processing: GUI backdrop blur and the shared "Bloom". Blur is dual-filter (Kawase) down/up sampling (`RES/shaders/post/blur_down.fsh`: centre*4 + 4 diagonal taps, /8, half size; `blur_up.fsh`: 4 axis taps + 4 diagonal taps x2, /12, double size). Level 1..4 -> 3, 4, 5, 5 passes with offsets x1.0, 1.25, 1.5, 2.25, fewer when the target gets under 8 px. Panels queue rounded regions (up to 32 per frame, per-corner radii, opacity) and `blur_panel.fsh` composites the blurred scene into each region with a 1 px antialiased SDF edge. "Everywhere" blurs the whole frame. Bloom defaults: intensity 0.55 (0..2), radius 1.0 (0.5..3). |
| `mb` / `ug` | Render-preference facade (blur on/quality, custom fonts on, glow on, motion, caret blink) and animation helper `J(value, target, ms)`. |
| `gb` / `yc` | Color math: `B(c, a)` set alpha, `D(c, k)` multiply alpha, `s(a, b, t)` per-channel lerp including alpha, `h(h, s, v)` HSB. |
| `b0` / `ua` | Card palette record `(background, title, subtitle, accent, light)` and WCAG helpers: `luminance` (sRGB), `contrast(a, b)`, `controlInk(c)` (white or `0xFF191919`, whichever contrasts more), `readableAccent(accent, bg)` (lighten toward the primary text color in 20 steps until contrast >= 3.0). `at(enabled, hover, accent)`: background `lerp(B, yn, hover)`. |
| `mk` / `n3` | Theme: palette fields, radii, scoped application (1.8.1). |
| `g5` / `ze` | Thread-local alpha stack: `v(a)` multiplies the current alpha for a scope (try-with-resources), `g(color)` applies it. Every primitive goes through it. |
| `ri` / `n8` | Font facade with roles (1.8.2). |
| `zs` (1.21.11) | Own TTF rasterizer used when custom fonts are on, so click GUI text is rasterized at the on-screen pixel size (log "Inter UI/HUD and ClickUI faces registered at native pixel sizes per role; ClickUI text is rasterized at the on-screen pixel size, other text by Minecraft"). |
| `sk` / `q5` | Animated double: `x(target, ms)` retargets from the current value with CUBIC_OUT, `i(target, ms, easing)`, `a()` current value, `e(v)` jump. Easings: LINEAR, QUAD_IN, QUAD_OUT, QUAD_IN_OUT, CUBIC_IN, CUBIC_OUT (default), CUBIC_IN_OUT, EXPO_OUT (`1 - 2^(-10t)`), SINE_OUT, BACK_OUT (`1 + 2.70158(t-1)^3 + 1.70158(t-1)^2`). |
| `bf` / `zh` | GUI sounds: `SimpleSoundInstance(NS:gui.<name>, SoundSource.MASTER, volume, pitch 1.0, relative)`, gated by a "GUI sounds" preference, slider sound throttled to one per 40 ms. Events (sounds.json name -> file `RES/sounds/gui/[ref]/`): OPEN `open-gui` 0.8, CLOSE `close-gui` 0.8, CLICK `buttonclick` 0.8, SLIDER `slider` 0.8, TYPING `searchtyping` 0.7, CATEGORY `switchcategory` 0.8, OFF `switch-left` 0.8, ON `switch-right` 0.8, SETTINGS_OPEN `settings-open` 0.8, SETTINGS_CLOSE `settings-close` 0.8. |
| `p9` / `y` | Icon drawing: `RES/textures/gui/icons/<name>.png`, 96x96 white Lucide glyphs (ISC), blur+clamp, tinted. |

### 1.8 Theme and fonts

#### 1.8.1 Theme (`mk` / `n3`)

The theme is a set of static color and radius fields swapped in for the duration of a GUI frame by `n3.a(light, opacity, gradient, look)` (returns an AutoCloseable that restores the previous values). Accent `p` (primary) defaults to `0xFFEAEAEA`, secondary `X` to `0xFFA0A0A0`; both are user colors stored in the profile `ui`. With "Animation gradient" on, the accent at screen x is `lerp(primary, secondary, 0.5 + 0.5*sin(millis/800 + x*0.008))`. The dark palette tints its base greys by the accent's chroma: `tint(base, k)` adds `(accentChannel - accentLuma)*k` per channel (luma 0.2126/0.7152/0.0722), so a neutral accent leaves them grey. Values below are with the default accent and opacity 0.88:

| Field | Role | Dark | Light |
|---|---|---|---|
| `yZ` | window fill (opacity applied) | `0xE0111115` | `0xE0F6F6F8` |
| `y` | opaque surface | `0xFF111115` | `0xFFFFFFFF` |
| `S` | deep surface (opacity applied) | `0xE008080B` | `0xE0EDEDF0` |
| `v` | deepest surface, switch track base | `0xFF08080B` | `0xFFE9E9ED` |
| `B` | card | `0xFF101013` | `0xFFFFFFFF` |
| `yn` | card hover | `0xFF141417` | `0xFFF1F1F4` |
| `o` | control well | `0xFE111114` | `0xFFFFFFFF` |
| `yY` | raised tile | `0xFF16161A` | `0xFFFFFFFF` |
| `y0` | elevated / selected | `0xFF1C1C20` | `0xFFEFEFF3` |
| `yx` | translucent surface | `0x3F111115` | `0xFFF2F2F5` |
| `d` | strong border / slider track | `0xFF242429` | `0xFFDCDCE2` |
| `K` | rim, top | `0x17FFFFFF` | `0x17000000` |
| `yr` | rim, bottom / hairlines | `0x0AFFFFFF` | `0x1F000000` |
| `P` | primary text | `0xFFF5F5F7` | `0xFF17171A` |
| `y6` | secondary text | `0xFF8E8E98` | `0xFF5E5E68` |
| `y2` | muted text | `0xFF62626B` | `0xFF8A8A94` |
| `t` | placeholder / icon grey | `0xFF96969F` | `0xFF9999A0` |
| `s` | shadow tint | `0x5708080B` (alpha `0.45*(0.5+0.3*opacity)`) | `0xC2ECECEF` |
| `E` | drop shadow | `0x73000000` | `0x2A1C1C24` |

Dark-mode derivations (so other accents work): `v = tint(0xFF080808, 0.09)` (from `-16250869`), `y = yZ = tint(0xFF111115-ish base -15658731, 0.11)`, `d = tint(-14408663, 0.2)`, `B = lerp(y, lerp(v, P, 0.035), 0.62)`, `yn = lerp(y, lerp(v, P, 0.06), 0.62)`, `o = lerp(v, P, 0.04)`, `yY = lerp(y, P, 0.025)`, `y0 = lerp(y, P, 0.05)`, `S = v`, `yx = y@25%`, `s = v@45%`; then `yZ`, `S` alpha times opacity, `s` alpha times `0.5 + 0.3*opacity`.

Radii (`rounding` multiplier, default 1.0): `A` 4, `D` 6, `l` 10, `q` 9, `k` 18 (window, sidebar), `m` 10.

Fixed extra colors: favorite gold `0xFFF0C986`, error/notice pink `0xFFFF9EAD` (help-line errors, highlighted labels), success green `0xFF87DDB0`. Accent swatches offered in Settings: `0xFF18181B`, `0xFFEF4444`, `0xFFF97316`, `0xFFEAB308`, `0xFF22C55E`, `0xFF06B6D4`, `0xFF3B82F6`, `0xFFA855F7`, `0xFFEC4899`; "Reset palette" restores `0xFFEAEAEA` / `0xFFA0A0A0`.

#### 1.8.2 Fonts (`ri` / `n8`)

Text is drawn with the vanilla font renderer using `Style.withFont(FontDescription.Resource(NS:<id>))`, where `<id>` is the lowercase enum name, except MINECRAFT which uses the default style. Font JSONs in `RES/font/` are vanilla `ttf` providers followed by a `reference` to `minecraft:default` for missing glyphs:

| Font id | File | Size | Oversample | Shift |
|---|---|---|---|---|
| `click_title` | semibold.ttf (Inter SemiBold) | 13 | 4 | 0, 3 |
| `click_brand` | semibold.ttf | 11 | 4 | 0, 2.5 |
| `click_module` | semibold.ttf | 8.5 | 4 | 0, 0.5 |
| `click_semibold` | semibold.ttf | 8 | 4 | 0, 0.5 |
| `click_navigation` | medium.ttf (Inter Medium) | 8 | 4 | 0, 0.5 |
| `click_medium` | medium.ttf | 8 | 4 | 0, 0.5 |
| `click_regular` | regular.ttf (Inter Regular) | 8 | 4 | 0, 0.5 |
| `click_body` | regular.ttf | 7 | 2 | 0, 0 |
| `click_section` | semibold.ttf | 7 | 2 | 0, 0 |
| `click_help` | regular.ttf | 6.5 | 2 | 0, -0.5 |
| `click_eyebrow` | semibold.ttf | 6 | 2 | 0, -1 |
| `regular` / `medium` / `semibold` | Inter | 11 | 4 | 0, 1 |
| `hud` | hud.ttf (Inter Medium) | 11 | 4 | 0, 1 |
| `clock` | semibold.ttf | 11 | 12 | 0, 1 |
| `world_semibold` | semibold.ttf | 32 | 2 | 0, 0 (in-world text) |
| `rank` | bitmap `RES/textures/font/rank_media.png` for U+1F4F9 | ascent 7, height 8 | | |

The enum (`ri.j` / `n8.e`) holds REGULAR, MEDIUM, SEMIBOLD, HUD, HUD_SF_PRO (no JSON shipped), CLOCK, MINECRAFT and the eleven CLICK_* faces. Roles (`ri.r` / `n8.u`) pair a fallback base face and scale (used when custom fonts are off: the vanilla-metrics face scaled) with the custom face (used when on):

| Role | Custom face | Fallback | Used for |
|---|---|---|---|
| BRAND | `click_brand` | semibold x1.2 | sidebar product name |
| TITLE | `click_title` | semibold x1.15 | page titles ("Configs", "GUI Settings", module name in the inspector) |
| MODULE | `click_module` | medium x1.0 | module card names |
| NAVIGATION | `click_navigation` | medium x0.9 | sidebar items, centred section labels |
| SECTION | `click_section` | medium x0.9 | group headers |
| BODY | `click_body` | regular x1.0 | descriptions, card second line |
| HELP | `click_help` | regular x0.85 | help line, small captions, "Version", "Profile" |
| EYEBROW | `click_eyebrow` | semibold x0.8 | tiny caps labels |

Plain calls without a role use REGULAR, mapped to `click_regular` while custom fonts are on. Ellipsizing (`F(text, maxWidth, role)`) trims by code points and appends an ellipsis (U+2026); a font-table rebuild bumps a generation counter. Outlined text (`H(..., outlineColor, radius, face)`) draws 8 copies at 45 degree steps, then the text. The role-to-face pairing above was recovered from usage plus the decoded enum labels; Vineflower dropped the enum constant names, so treat the custom-face column as reliable and the fallback column as approximate.

### 1.9 Click GUI classes

| 26.3 / 1.21.11 | Purpose |
|---|---|
| `p1` / `uq` | The click GUI screen (title "[ref] client"). Owns the sidebar items, header buttons, search field, module cards, favorites stars, section headers, inspector, the active page and all animators. Static exit renderer used after close (2.1.9). |
| `pa` / `uf` | Base screen for the client's own screens (popup support, shared input routing). |
| `ga` / `gf` | Host interface passed to pages: `client()`, `screen()`, `viewportWidth/Height()`, `openHudEditor()`, `closeSelection()`, `rememberView()`, `focusChanged(w)`, `embeds(page)`. |
| `kk` / `sd` | Layout record (2.1.2). |
| `au` / `xo` | GUI-space scale record `(width, height, scale)` (2.1.1). |
| `q4` / `zp` | Tab enum (3.1). |
| `q1` / `q4` | Open-effect transforms (2.1.9). |
| `br` / `g1` | Close effects: snapshot of the window, sidebar and inspector rects, broken into pieces and animated (2.1.9). |
| `ra` / `zq` | 240 ms popup progress shared with menu sub-screens; used when the GUI opens from the title screen. |
| `ab` / `ys` | Widget base: `x, y, width, height (default 24), visible, active, hovered, pressed`; `render(g, mx, my)`, `click(x, y, button)`, `drag`, `release`, `key(code)`, `character(cp)`, `captureMouse`, `blur()`. |
| `am` / `yx` | Generic row/button widget: sidebar items, account row, header preset buttons, inspector buttons, close button and module cards (style flags select the variant). |
| `aj` / `yf` | Favorite star next to each module card. |
| `a0` / `yq` | Section header (centred caps with hairlines, or left-aligned group title). |
| `a_` / `yu` | Text field: search boxes, number/text editing, dropdown search. |
| `p0` / `ue` | Module inspector page (settings of the selected module). |
| `ac` / `yj` | Setting row for every setting type, including dropdown and color popups (2.1.8). |
| `pc` / `q0` | Settings page ("Interface", "HUD", "Account", "Updates"). |
| `pp` / `uw` | Configs page ("My Configs", "Discover"). |
| `pz` / `uu` | Base for pages embedded in the window (scrolling, groups, help text, buttons, keyboard focus list). |
| `kv` / `qv` | Account skin supplier (vanilla `SkinManager` lookup of the game profile) and the avatar drawer used by the sidebar account row; the main menu's account preview uses the same class (1.10). |
| `mz` / `xi` | Client facade (preferences, module list, Legit-mode, profile name, account info). |
| `kw` / `ox` | Module presentation hooks: setting groups per module, custom pages, wide pages, section names, which modules are "client tools", "companions" or server-specific. |

### 1.10 Main menu classes

| 26.3 | 1.21.11 | Role |
|---|---|---|
| `SRC/mixin/TitleScreenMixin` | same name | Vanilla `TitleScreen.init` TAIL. Sets the "title reached" flag (`SRC/kg.u` / `SRC121/sq.E`) that later hides reload overlays. If the custom menu preference is off, adds a vanilla `Button` "[ref] client" at (4, 4), 90x20, that opens the click GUI. If it is on, it defers (`minecraft.execute`) a `setScreen(new <custom menu>())` while the current screen is still the `TitleScreen`. The reference client also gates both branches on its license check (`SRC/auth/v.I()` / `SRC121/q.U()`) and otherwise opens its sign-in screen (`SRC/auth/o` / `SRC121/y`): drop both. |
| `SRC/c.java` | `SRC121/z5.java` | The custom main menu screen. Title component "[ref] Client". Implements the atmosphere interface (`SRC/qd` / `SRC121/_r`, defaults only). `shouldCloseOnEsc` false, `isPauseScreen` false. |
| `SRC/hb.java` | `SRC121/qu.java` | Layout record `(width, height, rowHeight, menuWidth, menuY, logoSize, wordmarkWidth)`; `calculate`, `navigation(i)`, `logo()`, `title()`, `account()`, `brandScale()`, `lockupGap()`. Formulas below. |
| `SRC/ke.java` | `SRC121/_9.java` | Menu label button (extends vanilla `Button`). Style enum `ke.a` / `_9.s` with PRIMARY, SECONDARY, QUIET, SESSION. Text-only "bordered label" with underline, magnetic offset, pointer glow, goo effect. |
| `SRC/gt.java` | `SRC121/u1.java` | "Menu label goo": a per-label signed distance field plus the `NS:gui/goo` shader, drawn under the hovered label. Falls back to a per-letter soft glow. |
| `SRC/m9.java` | `SRC121/zv.java` | Entrance state machine and all pose curves (logo, wordmark, button stagger, sparks, reveal factor). Phases WAITING, REVEAL, RETURN, ACTIVE. In 2.3.3 the menu is effectively always ACTIVE (see "Unreachable cinematic reveal"). Factory `m9.i` / `zv.u` holds a static "already played this session" flag. |
| `SRC/bj.java` | `SRC121/u3.java` | ASCII launch screen controller: clock, enter/exit state, draws the 960x600 ASCII canvas and the black backdrop. |
| `SRC/s5.java` | `SRC121/oc.java` | ASCII intro choreography: logo point cloud from a 180x180 bitmask, rotating z-buffered ASCII render (176x112 cells), sparkles, tagline, prompt, spiral exit. `oc.s` and the per-glyph drawer callback `oc.w`. |
| `SRC/n.java` | `SRC121/se.java` | Standard menu backdrop: base fill, Menu Background module hook, two monochrome "side waves" (custom GUI element render state `n.g` / `se.l`), 18 floating logos. Also resolves the logo texture (`logo-hd.png` if present, else `logo.png`) and registers it with mipmaps through `SRC/gc` / `SRC121/x6`. |
| `SRC/p2.java` | `SRC121/gv.java` | Side-wave and floating-logo math (band width, wave edge, grey ramp, slot positions, hash). |
| `SRC/re.java` | `SRC121/zy.java` | Seconds accumulator (adds `min(0.1 s, dt)` per frame, ignores gaps over 500 ms) used by the waves. |
| `SRC/rn.java` | `SRC121/s1.java` | Atmosphere renderer. Dispatch: if the current screen is not the atmosphere picker, draw the standard backdrop (`n.w` / `se.P`) plus an optional dim fill; otherwise draw the selected atmosphere (nebula shader or wallpaper) with a 260 ms cross-fade. |
| `SRC/px.java` | `SRC121/q1.java` | "Menu atmosphere" picker screen. Never constructed anywhere in 2.3.3 (dead code), so the nebula shader and the two wallpapers are never shown in practice. |
| `SRC/hz.java` | `SRC121/_2.java` | Atmosphere enum: NEBULA (`nebula`, label "[ref] Nebula", shader), GOLDEN (`golden-hour`, "Golden Hour", `textures/menu/golden-hour.png`), MIDNIGHT (`midnight`, "Midnight", `textures/menu/midnight.png`). Wallpapers must be exactly 1672x941. |
| `SRC/mixin/MenuBackgroundMixin` | same | Redirects `Screen.renderWithTooltipAndSubtitles` (26.3 `extractRenderStateWithTooltipAndSubtitles`) call to `renderBackground` (26.3 `extractBackground`). Cancels vanilla `renderMenuBackgroundTexture` (26.3 `extractMenuBackgroundTexture`) out of world. |
| `SRC/mixin/MenuListBackgroundMixin` | same | `AbstractSelectionList.renderListBackground` and `renderListSeparators` (26.3 `extractListBackground`, `extractListSeparators`) HEAD, cancellable: flat fills out of world. |
| `SRC/mixin/GuiContainerAnimationMixin` (popup part) | same | Mixin on `Screen` implementing the popup interface; wraps `renderWithTooltipAndSubtitles` to apply the popup transform. The same mixin also does container open animations (GUI Animation module, not covered here). |
| `SRC/hw.java` | `SRC121/q7.java` | Popup interface on every `Screen`: `[ref]OpenMenuPopup()`, `[ref]MenuPopup()`, `[ref]DrawingMenuPopup()`; static `T(screen)` returns the current transform (REST in world), `S()` = motion allowed. |
| `SRC/ra.java` | `SRC121/zq.java` | Popup progress, 240 ms. |
| `SRC/k0.java` (`k0.h`) | `SRC121/n.java` (`n.j`) | Popup transform record `(scale, offsetY)` with `matrix(cx, cy)`, `localX/Y`, `screenX/Y`. |
| `SRC/mixin/MenuPopupWidgetMixin` | same | `AbstractWidget.render` (26.3 `extractRenderState`): `@ModifyArgs` on `containsPointInScissor(II)Z` maps the point through the popup transform so widgets are not culled while popping. |
| `SRC/qv.java` | `SRC121/zr.java` | "Account preview": the signed-in player's skin model standing right of the menu, with cosmetics, pointer tracking, walk-on, pick up / throw / knock down, floor glow, name label. |
| `SRC/p4.java` | `SRC121/g4.java` | Account preview stage controller and layout (`V(layout, extraHeight)`), stages HIDDEN, WALKING, TURNING, IDLE, HELD, THROWN, DOWN, RISING, STEADYING, RUNNING, SETTLING. |
| `SRC/mn.java` | `SRC121/qg.java` | 2D toy physics for the held/thrown model (fixed 240 Hz step, about 30 tuning constants). |
| `SRC/kv.java` | `SRC121/qv.java` | Skin supplier for the preview: vanilla `SkinManager` lookup of `Minecraft.getGameProfile()`, logs when the account changes. |
| `SRC/ky.java` | `SRC121/f.java` | Cosmetics drawn onto the preview (cosmetics section owns this). |
| `SRC/s.java` | `SRC121/y4.java` | Custom player model subclass that supports roll/shift transforms for the preview. |
| `SRC/mixin/MenuCosmeticsSkinMixin` | same | `GuiSkinRenderer.renderToTexture`: HEAD applies the custom model transform; after the batch flush (1.21.11) or TAIL (26.3) draws cosmetics on the preview. |
| `SRC/ad.java` | `SRC121/nk.java` | Microsoft account switcher dropdown behind the "Switch Microsoft account" button. EXCLUDE (account manager). |
| `SRC/update/UpdateLayout` | same | Update notice ("View update" / "Later"). EXCLUDE (updater). |
| `SRC/mixin/OptionsDefaultsMixin` | same | `Options.<init>`: `@ModifyArg` on the `guiScale` `OptionInstance` constructor, index 4 (default value), returns 2 instead of 0 (auto). Affects every fresh install's layout. |

Preferences that drive the menu (JSON keys in the client preferences file, see the parent config section): `customMenu` (bool, default true; the only one exposed in the UI: Settings > "Main menu" section, "Client title screen outside worlds.", toggle "Custom main menu" - "Use the client title screen and menu backgrounds instead of vanilla"), `cinematicMenu` (bool, default true; ASCII launch screen), `motion` (bool, default true), `menuQuality` (HIGH 160 / MEDIUM 100 / LOW 48 / STATIC 0, default HIGH), `softParticles` (bool, default true; floating logos and entrance sparks), `background` (atmosphere id, default `nebula`), plus unused-by-menu `menuSeason` (WINTER/AUTUMN/SPRING/SUMMER) and `menuTime` (0.33; Morning < 0.25 < Midday < 0.5 < Sunset < 0.75 < Night).

"Motion allowed" everywhere in the menu means: `motion` is true, `menuQuality` is not STATIC, and vanilla's panorama scroll speed option is above 0. With motion off the menu uses "reduced motion": instant hovers, no waves movement, ASCII final frame without build-up.

### 1.11 Loading screen classes

| 26.3 | 1.21.11 | Role |
|---|---|---|
| `SRC/mixin/SplashOverlayMixin` | same | Mixin on `LoadingOverlay` (1.21.11 `class_425`). Injections: `registerTextures` TAIL (static, 1.21.11 `method_18819`); `<init>` RETURN; `isReadyToFadeOut` HEAD cancellable (1.21.11 `method_74218`); `tick` TAIL (1.21.11 `method_74217`); `extractRenderState` HEAD cancellable (1.21.11 `render`, `method_25394`). Shadows `minecraft`, `fadeIn`, `fadeOutStart`. |
| `SRC/bz.java` | `SRC121/_b.java` | Singleton intro timeline: start time, resources-ready time, all curves, phase enum (STARTUP, LOADING, BRAND_FADE, BACKGROUND_REVEAL, MENU_ACTIVE). Inner clock `bz.c` / `_b.m` that pauses during stalls. |
| `SRC/a.java` | `SRC121/zl.java` | Renderer `E(graphics, now, motion)`. |
| `SRC/b4.java` | `SRC121/od.java` | Layout `Z(w, h)` returning logo, title and glow rects; atlas constants. |
| `SRC/g_.java` | `SRC121/xy.java` | Startup textures read straight from the mod jar (`getResourceAsStream("/assets/NS/...")`, since the resource manager is not ready), metadata blur=true, clamp=true, with mipmaps. `D` (26.3 `U`) = `NS:textures/gui/logo-hd.png`, `N` (26.3 `m`) = `NS:textures/gui/startup-brand.png`. Released when the intro ends. |
| `SRC/gc.java` | `SRC121/x6.java` | Base class for mipmapped textures (used by the logo in menus too). |
| `SRC/kg.java` | `SRC121/sq.java` | Static flag "title screen reached". |

### 1.12 World-pass and module implementation classes

Per-module classes (module wrapper, streamed implementation "F:", mixins) are listed in each module's subsection in 3.3 to 3.5. The shared world-render pieces those modules sit on:

| Role | 26.3 | 1.21.11 | Used here for |
|---|---|---|---|
| World render orchestrator ("VisualRuntime") | `r2` | `s` | Registers the world-effect hooks: 26.3 Fabric `LevelRenderEvents` (AfterOpaqueTerrain, BeforeTranslucentTerrain, BeforeBlockOutline, EndMain) + `LevelExtractionEvents.AfterBlockOutlineExtraction`; 1.21.11 Fabric `WorldRenderEvents` (BEFORE_ENTITIES, BEFORE_TRANSLUCENT, BEFORE_BLOCK_OUTLINE, AFTER_BLOCK_OUTLINE_EXTRACTION, END_EXTRACTION, END_MAIN) and `ClientTickEvents` START/END. Also receives `attack` callbacks from `AttackVisualMixin`. |
| World effect interface | `ah` | `qc` | `effectName()`, `tick(Minecraft)`, `prepare(partialTick, frameState)`, `render(ctx, glowPass)`, `glowing()`, `soft()`, `clear()`, `reload()`. Every module that implements it is collected by the dispatcher (`sp` in 1.21.11) and ticked/prepared/rendered each frame. |
| World FX draw context | `sd` | `y1` | Batched world-space sprites (`sprites_<blend>`, `soft_sprites_<blend>` RenderTypes, fragment shader `NS:particle/sprite`, sheets under `RES/textures/particles/`), ribbons, solid/blended geometry (`geometry_<blend>`, `geometry_solid`), depth test LEQUAL. |
| Shared post/bloom/blur | `bk` | `m` | "Bloom" settings submit a glow mask; composite before the GUI (`VisualFrameMixin` injector before `GuiRenderer.render()`). |
| Distance-fog pass + projection capture | `bn` | `_p` | Fog module; captures the world projection matrix (`VisualFrameMixin` `@ModifyArg` on `ProjectionMatrixBuffer.getBuffer`). |
| Stream-proof / world layer hub | `h4` | `zi` | `h4.S()` = Stream Proof "Hide Everything" active: every sky/fog/color hook below returns early. Not needed in the port (Stream Proof is out of scope); drop those checks. |
| Theme palette | `mk` | `n3` | "Theme Colors"/"Theme Color" toggles and the default trail/hit colors (`n3.p`, `n3.X`). |
| HUD element layout | (lost) | `_d` | Crosshair-anchored HUD pieces (`_d.G("crosshair")`), HUD editor positions. |
| Animated value | (lost) | `q5` | GUI Animation, Click Pulse timing. |

Frame hooks every post effect relies on (`VisualFrameMixin`, target `GameRenderer`; 1.21.11 `class_757`):
- `render` HEAD (1.21.11 `method_3192`): begin-frame bookkeeping, CustomSky/Sky Shader frame start.
- `extract` HEAD (26.3 only; render-state extraction step): partial tick capture.
- `renderLevel` `@ModifyArg` on `ProjectionMatrixBuffer.getBuffer(Matrix4f)` (1.21.11 `method_3188` -> `class_11286.method_71123`): captures the world projection.
- Before `GuiRenderer.render()` (1.21.11 `class_11228.method_70890`): Motion Blur, WorldColor and the bloom composite run here, i.e. after the world and hand, before the GUI.
- 26.3 `render3dHud` / 1.21.11 `renderLevel` at `CommandEncoder.clearDepthTexture`: "before hand" point.
- 1.21.11 also has `@ModifyExpressionValue` on both `getFov(Camera,float,boolean)` calls (world FOV and hand FOV, ordinal 0/1) feeding the matrix capture `oe`; and `VisualFrameCaptureMixin` (`LevelRenderer.renderLevel`, `class_761.method_22710` HEAD) captures camera, projection, model-view and fog color.

## 2. Visual specs

### 2.1 Click GUI

Screen class `p1` / `uq`. Everything below uses the GUI's own unit space (2.1.1). Colors refer to the theme fields of 1.8.1 (`P`, `y6`, `B`, ...), "accent" means the accent at that x (1.8.1), "hover" etc. are animated 0..1 values.

#### 2.1.1 Opening, closing, unit space

- Opens with the ClickUI key (default Right Shift) in game, from the main menu's "Client" button, or the vanilla title screen's "[ref] client" button. `setScreen(new p1(parent))`; first `init` plays OPEN (`gui.open`, volume 0.8).
- Closes with Escape (the focused widget receives the key first, then `onClose` runs). The "ClickUI keybind" setting text says the same key also closes it; the handler for that was not located, so treat a second press of the key as "close" in the port. `onClose` plays CLOSE, starts the close animation, keeps rendering the closing window over the game after the screen is gone (2.1.9), then returns to the parent screen. If the parent is the title screen and "Custom main menu" is off, it returns to the vanilla title screen ("Custom main menu disabled; returning to the vanilla title screen").
- Background: in a world the vanilla screen background (blur and darkening) is skipped; only the deferred subtitles are drawn, and the GUI's own backdrop/blur (2.1.3) applies. Out of world the shared menu backdrop (2.2) is used.
- Unit space (`au` / `xo`): the GUI ignores the player's GUI-scale option. With framebuffer size `Wp x Hp`, let `s2 = Window.calculateScale(2, false)` (the scale GUI scale 2 would use, smaller on tiny windows) and `k` = the Scale preference (default 0.8):
  - `k == 1`: unit = `s2`.
  - otherwise: `fit = max(s2, min(Wp/640, Hp/360))`, unit = `min(s2*k, fit)`.
  - Then "pairing": if the resulting width `ceil(Wp/unit)` is under 766 but `Wp/766 >= 1.5` and `Wp/766 < unit`, use exactly 766 units of width (unit = `Wp/766`) so the side-by-side layout fits.
  - Width/height in units = `ceil(Wp/unit)`, `ceil(Hp/unit)`; drawing uses `pose.scale(unit / currentGuiScale)`, and mouse coordinates are mapped back through the inverse of the full GUI matrix (unit scale times the open-effect matrix).
  Example: 1920x1080 window, `s2` = 2: unit = 1.6, 1200 x 675 units.

#### 2.1.2 Layout (`kk` / `sd`)

`calculateModules(W, H, p)` with `W, H` in units and `p` = inspector progress 0..1 (animated, 270 ms CUBIC_OUT when a module is selected or deselected):

```
SB = 134                       // sidebar 124 + gap 10
wide = W >= 766
total = wide ? min(SB + 566, W - 16 - 12 - 224) : min(SB + 476, W - 16)
total = max(SB + 1, total)
h     = max(1, min(408, H - 16))
insp  = wide ? 224 : 0
xc    = max(8, (W - total) / 2)                  // centred
xi    = max(8, (W - total - 12 - insp) / 2)      // centred together with the inspector
x0    = wide ? round(xc + (xi - xc) * clamp(2p, 0, 1)) : xc
top   = (H - h) / 2
left  = x0 + SB          width = total - SB     // the main window
contentX  = left + 12    right = left + width - 10
bodyTop   = top + 50     bottom = top + h - 44
inspectorX = wide ? xi + total + 12 : contentX
```

So in wide mode the window slides left by `xc - xi` as the inspector (a separate 224-wide glass panel at `inspectorX`, same top and height, inner body `top + 12 .. top + h - 10`) opens. Narrow mode (`W < 766`, no inspector panel) draws the inspector inside the window in place of the module list while a module is selected.

Other anchors: sidebar `x = left - 134 .. left - 10` (124 wide), same top/height; logo `y = top + 14`; navigation `top + 54 .. accountY - 12`; account row `accountY = top + h - 36` (24 avatar); preset buttons at `y = bottom + 6`, height 20, `presetLeft = left + 8`, width `min(108, (right - presetLeft - 80)/2)`, the second 8 units right of the first; "Profile: <name>" at `(secondPreset.right + 12, bottom + 12)`, width to `right - 4`; help line at `(left + 12, bottom + 31)`, width `width - 24`.

Module grid: columns = 2 if `cardRight - contentX >= 340` else 1 (cardRight = listRight - 10; listRight = right, or `inspectorX - 10 + round(min(72, (right - contentX)/8) * (1 - p))` when the inspector shares the window); card width `(cardRight - contentX - (cols - 1)*8)/cols`; card height 28, row pitch 34, column gap 8; the list starts 3 units below `bodyTop` and slides in from 12 units left (`contentX - round(12*(1 - t))`) with the tab-switch fade `t`. Scroll offset is clamped to the content and animated 150 ms CUBIC_OUT; the list is scissored to `(contentX - 6, bodyTop - 4) .. (listRight, bottom)`. Scrollbar 2 units wide at `listRight - 3`.

"Catalog" layout (`calculateCatalog`, used by modules with picture catalogues such as hats, emotes, capes): the window widens over the inspector area and the list folds to one column of cards, the inspector being drawn inside the window right of it; switching logs "Module list folded to one column".

#### 2.1.3 Backdrop, blur and window chrome

Back to front each frame:

1. Blur strength = Blur preference (0..4). In a world with blur area "Everywhere", the whole frame is blurred; with "Window", each glass panel queues its own rounded blur region (1.7, `bk`/`m`). Blur only applies in a world.
2. Backdrop (full screen, alpha times open progress): Style "None" draws nothing; "Dim" fills black at `Dim` alpha; "Gradient" draws a vertical gradient from black@Dim (top) to `lerp(black@Dim, accent@50%, 0.35)` (bottom); "Aurora", "Nebula", "Waves" draw an animated shader backdrop (26.3 `x` drawer, `RES/shaders/gui/aurora.fsh` family) tinted by primary/secondary accent, light flag, motion flag and Dim; if the shader is unavailable they fall back to the Dim fill.
3. Window (`left, top, width, h`, radius `k` = 18): optional accent glow (Accent glow on and the accent is saturated: 14-unit spread, alpha `(0.12 + 0.05*pulse)*saturation`, pulse `0.5 + 0.5*sin(1.6*seconds)`); shadow (30-unit feather `E@25%`..`E`, plus 6-unit `E@45%`..`E@70%`); fill `yZ`, except in a world without blur where it is the surface `y` at the opacity preference (identical in the dark theme); top-half accent wash `accent@(7%*saturation)` fading to 0 down to mid-height; rim 1 px: top `lerp(K, accent@50%, 0.65*(0.4 + 0.6*saturation))`, bottom `yr`.
4. Sidebar panel, same recipe with radius 18 (drawn last, over everything else in the window).
5. Inspector panel in wide mode: same glass recipe, alpha times inspector progress. In narrow mode an inset card behind the settings: fill `lerp(B, s, 0.35)` at 4.5% overlay, radius `m` = 10.
6. CRT open/close only: a white flash over window and sidebar at alpha `(1 - L(p))*0.85` (2.1.9).

The default look (no accent saturation, backdrop None, blur 2, opacity 0.88): a near-black translucent glass window `0xE0111115` with a hairline white rim at 9% (top) to 4% (bottom), soft black shadow, blurred world behind it.

#### 2.1.4 Sidebar

Panel 124 x h at `(left - 134, top)`.

- Logo: the brand texture (`RES/textures/gui/logo.png`, 64x64 white hexagram outline; replace with the port's logo) at `(sideX + 14, top + 14)`, 20x20, white (or `0xFF2A2A30` on a light surface).
- Product name "[ref] Client" (port: its own name) in BRAND at `(sideX + 42, top + 12)`, color `P`, ellipsized to `124 - 10 - 42` units. Below it "Version <x.y.z>" in HELP at `(sideX + 42, top + 26)`, color `y2`.
- Hairline (`yr`, faded ends) at `y = top + 45`, from `sideX + 10`, width 104.
- Navigation list, clipped to `[top + 52, accountY - 10]`, scrollable (2-unit scrollbar at `sideX + 120` when items overflow): one item per visible tab (3.1) in tab order, then a 10-unit gap with a hairline, then "Editor" (icon `panels-top-left`, opens the HUD editor), "Configs" (icon `folder`), "Settings" (icon `settings`). Item pitch `clamp((navBottom - navTop - 10)/count, 22, 28)`, item box `(sideX + 8, y + (pitch - hItem)/2, 108, hItem)` with `hItem = min(24, pitch - 2)`. Tab icons: Favorites `star`, Combat `swords`, Movement `footprints`, Player `user`, Visuals `eye`, Cosmetics `paintbrush`, Base Finding `search`, Misc `list`, DonutSmp `donutsmp`. In Legit mode only Favorites, Visuals, Cosmetics and Misc show.
- Item look: icon (12-14 units, `y6`, `P` when selected) at the left (+8), label in NAVIGATION at +27, color `lerp(y6, P, hover)` or `P` when selected; long labels scroll horizontally. Hover: fill `P@6.5%*hover`, radius 6. Selected: a pill of radius `D` (6) filled `lerp(B, yn, hover)` plus a white overlay of `5.5% + 3.5%*hover`, with the 1 px rim `K`. Selection eases 180 ms, hover 160 ms, press flash 100 ms (`P@7%`).
- Account row at `(sideX + 8, accountY - 4, 108, 32)`: 24x24 player head of the signed-in profile (falls back to the default skin), status dot (radius 3 over a 4-unit ring in the surface color) at the avatar's bottom-right, name in the 8-unit medium face at `(avatar.right + 8, accountY + 1)` color `P`, status text in HELP at `accountY + 13` color `y6`. Opens Settings > Account. For the port: keep the avatar and name, drop the status and the Account page.

#### 2.1.5 Header, module list, cards

- Header (Modules page only): search field at `(contentX, top + 12)`, width `right - contentX` (or to the list edge in catalog mode), height 26, placeholder "Search modules...", icon `search`, max 256 chars. Typing filters immediately; Tab/Shift+Tab move keyboard focus through all controls, Tab in the search field accepts the autocomplete suggestion.
- Filtering and order (`zp.A`): modules of the current tab (or all modules matching the query when searching; query scoring by name, display name, aliases and description), sorted by section (only without a query), then favorites first, then display name case-insensitive, then name. When the tab has sections (module presentation hook), a centred section header (`a0`/`yq` "x" style: uppercase NAVIGATION text in `y2`, centred, hairlines `K` from 4 units in to 8 units off the text, height 26) starts each section on a new grid row. While searching, each card's second line shows its tab name.
- Empty states (8 units in, 12 below `bodyTop`, `y6`): Favorites with no query "Star a module to add it here."; any search with no result "No matches".
- Card (`am`/`yx` in card mode), 28 high, radius `D` = 6 (scaled by Rounding):
  - Base by Cards style: Filled = card fill `lerp(B, yn, hover)`; Outline = the same at 75% alpha plus rim; Flat = only a hover wash `P@3.5%*hover`, no rim. Non-flat cards get a 1 px rim: top `d@85%` (Outline) or `d@(55% + 25%*hover)` (Filled), bottom `d@55%`, both blended toward the accent by `0.8*on`. (The card widget did not decompile; this recipe was read from its bytecode, so treat fine values as approximate.)
  - Enabled (on = enabled animation 0..1, 180 ms): Glow style = drop shadow (5-unit feather `E@25%*on` .. `E@60%*on`), 9-unit accent glow `accent@14%*on`, accent rim glow (`accent@28%*on` top, `@18%*on` bottom) and a travelling contour light (sweep pipeline) in the accent; Tint style = a horizontal accent wash over the left 70% of the card (`accent@22%*on`, Outline cards `@15%`) fading to 0; Text style = the title tinted toward the accent (`lerp(title, accent, 0.75*on + 0.25*hover*on)`); None = only the switch shows state. The accent used on cards is made readable against the card (contrast >= 3:1, 1.7 `b0`/`ua`).
  - Hover lift (preference): the card translates up slightly while hovered.
  - Ripple (preference): a click starts a 650 ms ripple: a circle from the pointer, radius eased CUBIC_OUT, clipped to the card, white-ish fill fading `0.22*(1 - t)`.
  - Text: name in MODULE at `(x + 12, y + 2)` color `P` (accent-tinted in Text style); second line (tab name while searching) in BODY at `(x + 12, y + 16)` color `y6`. Text is ellipsized before the switch.
  - Switch at `(x + w - 32, y + 7)` (2.1.8) toggles the module (sound ON `gui.on` / OFF `gui.off`, a toast is not shown for GUI toggles). Clicking elsewhere on the card selects the module and opens the inspector (sound SETTINGS_OPEN when the selection changes); clicking the selected card again keeps it selected.
  - Favorite star (`aj`/`yf`): an 18x18 hit box at `(x + 5, y + 5)` that moves with the card's hover lift; a 10x10 `star` icon centred in it, colored `lerp(y2, P, 0.7*hover)`, with a round hover wash `P@(6%*hover + 6%*press)`; when favorited a `star-filled` icon in the readable accent fades in over 160 ms. Help text "Add to favorites" / "Remove from favorites". Clicking toggles the module in `moduleFavorites` and re-sorts the list after 160 ms. (The bytecode puts the card title at x + 12, which would overlap the star's right half; verify against the running client, the title may be indented further.)
  - Keyboard focus ring (Tab navigation): a 1-unit outline 1 unit outside the card (`readableAccent@85%` in glass style).
- Tab switch: plays CATEGORY (`gui.category`), clears query, selection and scroll, cross-fades the list 220 ms (alpha `0.35 + 0.65*t` while fading in), and remembers the tab (`ui.category`).

#### 2.1.6 Inspector (module settings)

Class `p0` / `ue`, shown when a module is selected (Modules page). Close button with the `x` icon (22x22 at `inspector.right - 30, bodyTop + 1`; sound SETTINGS_CLOSE; selection clears once the 270 ms slide-out finishes).

Content, top to bottom, in a scrolling list (rows separated by 0-4 units, groups by 10):

1. Title: the module's display name in TITLE, color `P`, at the top of the panel (shared page header), then a 26-high state row: "Enabled"/"Disabled" in HELP colored `lerp(y6, accent, on)` with the module's switch at the right edge (`x + w - 28`), toggling plays ON/OFF.
2. Description (BODY, `y6`, wrapped).
3. Optional status rows ("Status": module-specific text, "Off" when not active) and module-specific blocks (pictures, previews, buttons such as "Refresh images", "Open backgrounds folder", "Apply skin", "Refresh skins", "Open skins folder" with help "Add a 64x64 or 64x32 PNG to the skins folder, then refresh.", "Preview sound", hat catalogue "Click a hat to wear it. You can wear several at once.").
4. Settings, in groups supplied by the module presentation hook (group title in SECTION, `lerp(y6, P, 0.35)`, 10 units in), only visible settings.
5. Section "Keybind": a Key row named "Keybind" (HUD uses "Toggle HUD") with help "Press a key or mouse button. For left or right click, click this field again. Escape/Delete clears the binding", plus the "Keybind Mode" row when the module offers Hold.
6. Button "Reset module settings" (resets every setting to default, rebuilds).

Opening/closing slides the panel 270 ms; the inspector remembers its scroll per module view.

#### 2.1.7 Footer

- Two preset toggle buttons at the bottom-left of the window (y `bottom + 6`, height 20): "Israel mode" and "[ref] Preset". They apply or restore a bundle of cosmetic module settings through a restore journal. Help texts: "Temporary cosmetic preset. Off restores your previous choices." and "Purple cosmetic preset. Off restores your previous choices; your theme stays saved." Errors: "<name> could not be changed. Click to retry; see the client log." For the port: drop "Israel mode" (6.4); the second is the brand preset and can become a "Recte preset" or be dropped.
- "Profile: <active profile>" (HELP, `y6`).
- Help line (HELP): the hovered control's description or the current page's help, else the preset tooltips; errors in `0xFFFF9EAD`.

#### 2.1.8 Controls

Setting row `ac` / `yj`. Height 26 (38 for wide number rows, `previewSize + 6` for mode rows with thumbnails, 24 for boolean "chips"). Row hover wash `P@2.8%*hover` radius `D + 1`, hover 150 ms. Label at `(x + 4 [+ preview + 8], y + 7)` in the regular 8-unit face, color `P`; the description goes to the help line. Control column: width `cw = min(148, w/2 - 4)` at `cx = x + w - cw - 4`.

- Boolean: switch at `(x + w - 28, y + 6)`, 24x13. Toggle animates 180 ms; sounds ON/OFF.
  - Pill (default): track 24x13 radius 6.5, color `lerp(off, accent, t)` (off = `lerp(v, P, 0.12)`, light theme `lerp(0xFFD3D3D8, P, 0.12)`); on: 5-unit accent glow `@35%*t` and a horizontal inner sheen from transparent to secondary@55%*t; off: rim `K`/`yr` fading with `1 - t`. Knob 9x9 radius 4.5 at `x + 2 + 11t`, stretched by `3.15*(1 - |2t - 1|)` mid-travel, color `lerp(offKnob, onKnob, t)` (offKnob light `0xFFFFFFFF`, dark `0xFFC9C9D0`; onKnob white if it contrasts >= 2.2 with the accent, else `0xFF19191C`), with a 3-unit shadow `0x48000000`/`0x5A000000` and, on light themes, a rim `0x1C000000`/`0x2A000000`.
  - Square: track 24x13 radius 2.5 (glow `@30%*t`), knob 9x9 radius 1.5 at `x + 2 + 11t`.
  - Minimal: track 22x5 radius 2.5 at `(x + 1, y + 4)` colored `lerp(off, accent@55%, t)`; knob a circle of radius 5.5 travelling 11 units, color `lerp(light ? white : 0xFFE4E4E8, accent, t)`, inner dot radius 2.3 `lerp(y@60%, white, t)`.
  - Fallback (no shader style): 22x12 radius 6 glass track `lerp(light ? 0xFF747A82 : 0xFF3A3A3F, accent, t)`, 8x8 knob at `x + 3 + round(10t)`.
  - Boolean chips (`yj.f`): a full-width 24-high pill row (radius `h/2`) that is the toggle itself: fill `lerp(lerp(o, yn, hover) + 5.5..8.5% white, accent, t)`, rim `lerp(d, accent, t)`, 5-unit accent glow `@22%*t`, label at `x + 8` in the control-ink color of the fill.
- Number: value box `(x + w - 4 - bw, y + 3, bw, 20)` with `bw = 44` (wide rows `clamp(textWidth(max) + 10, 44, 96)`), value right-aligned 6 units in, `y6` -> `P` on hover; click to type (caret `_`, Enter commits, invalid input restores). Slider: narrow rows put the track in the control column left of the box (`x = cx`, `y = y + 13`, width `cw - bw - 14`); wide rows (ranges, amount-formatted values) put it under the label (`x = x + 6`, `y = y + 31`, width `w - 12`). Drag or click on the track sets `B(t)` (snapped to the step); SLIDER sound throttled to 40 ms; value animates 160 ms.
  - Pill (default): track height `6 + hover`, full radius, fill `P@10%`, rim `d@50%`; filled part from 0 (or the low knob) to the value with a horizontal gradient `lerp(accent, secondary, 0.6)` -> accent, top-half sheen `0x38FFFFFF` -> 0, 5-unit glow `accent@35%*hover`; knob(s) `h - 2.5` diameter at the ends.
  - Minimal: track `2.5 + hover` high, `P@16%`, solid accent fill, knob `6 + 2*hover`.
  - Classic: track 4 high, `P@14%`, gradient fill plus glow `@40%*hover`, knob `7 + 2*hover`.
  - Fallback: 2-unit track `d`, accent fill, round knob.
- Mode: a box in the control column (`cx, y + 3, cw, 20`) showing the current label (and icon/preview when the mode has them); click opens a dropdown under the row: `cw` wide, height `(searchable ? 24 : 0) + min(8, n) * itemH` (`itemH` 20, 30 with icons), slides 4 units down over 160 ms, list scrolls with a 2-unit scrollbar; the search field "Search options..." (max 96 chars) filters with the word match rules of 1.2; the mouse wheel scrolls the open list; selecting plays CLICK.
- Color: the box shows `#AARRGGBB` text (`y6`) and a 14x12 swatch radius 3 at `(x + w - 23, y + 6)` with a rim; click opens an 80-unit-high popup the row's width with four horizontal gradient sliders labelled H, S, V, A at 18-unit pitch (bar from x + 20, width `w - 28`): hue rainbow, saturation and value at the current hue, alpha checker-to-color; dragging edits that channel (HSB via `java.awt.Color`).
- Key: button `(x + w - 24 - 4 - kw, y + 3, kw, 20)` with `kw = max(cw - 24, min(cw, 72))` showing the key name; click to listen ("Press or click..." (U+2026 ellipsis), or "Press key..." for keyboard-only bindings); the next key binds it, clicking the field again with the left or right button binds that button, Escape/Delete clears; a 20x20 clear button sits at `(x + w - 24, y + 2)`.
- Text: an embedded text field in the control column, 20 high, max 128 chars, placeholder from the setting.
- Buttons (`am` in button mode, e.g. "Reset module settings", "Reset palette"): 24 high pills with the nav-item fill and rim recipe; flagged variants use the pink `0xFFFF9EAD` (exact recipe not recovered; the widget did not decompile).
- Text field (`a_` / `yu`): box radius `min(8, h/2)` in glass style (else `D`), focus ring eased 180 ms; icon 12x12 at `(x + 9, centre)` tinted `lerp(y2, P, 0.6*focus)`; text inset 26 with an icon, 6 without; placeholder `y2`; caret 1x9 `P`, blinking; selection highlight; optional right-aligned hint in HELP `y6`.
- Scrollbars: 2 units wide, thumb `max(18, view*view/content)` long, `y6@40%`, radius 1.

#### 2.1.9 Animations and timings

| What | Duration | Curve |
|---|---|---|
| Open / close (Speed preference) | 280 (100..1000) | CUBIC_OUT |
| Inspector open/close, window shift | 270 | CUBIC_OUT |
| Tab switch fade/slide | 220 | CUBIC_OUT |
| List scroll | 150 | CUBIC_OUT |
| Row hover | 150-160 | CUBIC_OUT |
| Switch, selection, focus ring | 180 | CUBIC_OUT |
| Slider value, dropdown open, favorite star | 160 | CUBIC_OUT |
| Press flash | 100 | CUBIC_OUT |
| Card ripple | 650 | CUBIC_OUT on radius |
| First-open popup (from the title screen) | 240 | BACK_OUT, scale `0.965 + 0.035e`, y `+7(1 - e)` |
| Close effects other than Reverse | Speed x 2 (CRT x 1.6) | per effect |

Open effects (`q1` / `q4`, matrix about the window centre, `p` = open progress):
- Fade (default): scale `0.5 + 0.5p`, alpha `p`.
- Tilt: rotate `-22 deg * (1 - p)`, scale y by `cos(12 deg * (1 - p))`, scale `0.5 + 0.5p`.
- Slide: no matrix; the whole layout is offset down by `round(8*(1 - p))`; alpha `p`.
- Pop: translate y `13*(1 - p)`, scale `0.9 + 0.1*BACK_OUT(p)`.
- Zoom: scale `0.55 + 0.45p`.
- CRT: scale x `max(0.003, CUBIC_OUT(min(1, p/0.4)))`, scale y `0.01 + 0.99*CUBIC_OUT(max(0, (p - 0.35)/0.65))`, alpha `min(1, 4p)`, white flash `(1 - that y factor)*0.85`.

Close effects (`br` / `g1`):
- Reverse (default, and always when reduced motion is on): the open effect played backwards.
- Shatter, Crumble, Slice, Implode, CRT: on close the window, sidebar and (if open) inspector rectangles (with radius `k`) are captured into a snapshot texture (pipeline `gui_exit_snapshot`, shader `NS:gui/snapshot`), then drawn as pieces over the game after the screen is gone. Slice: 7 horizontal strips sliding out alternately left/right, strip `i` delayed `0.06*i`. Crumble: a grid of tiles `max(18, min(w, h)/9)` units, falling with a delay that grows toward the bottom (`0.42*(1 - (row + 0.5)/rows) + 0.12*rand`). Implode: tiles of `min(w, h)/6` with random delays `0.22*rand` pulled toward the centre. Shatter: irregular shards. Each piece gets a random direction, spin and fade; smoothstep easing per piece. Falls back to Reverse if the snapshot pipeline is unavailable ("Close effect unavailable; ClickGUI plays its reverse motion until resource reload").
- The exit renderer is called from a mixin at the end of the HUD render (26.3 `Gui.extractRenderState` RETURN; see 5.1) and stops when finished or when the screen, world or window size changes ("Close effect {} finished / stopped by a screen, world or window size change").

#### 2.1.10 Sounds and input

Sounds (1.7 `bf`/`zh`): OPEN on first init, CLOSE on close, CATEGORY on tab change, ON/OFF on toggles, SETTINGS_OPEN/SETTINGS_CLOSE on inspector, CLICK on buttons and dropdown picks, SLIDER while dragging (40 ms throttle), TYPING on search input. All `SoundSource.MASTER`, pitch 1, volumes 0.8 (typing 0.7), only when "GUI sounds" is on.

Input: left click selects/activates (card body opens the inspector, the switch toggles), scroll scrolls the list under the pointer (sidebar, module list, inspector, dropdown), dragging moves sliders; Tab / Shift+Tab cycles keyboard focus over every visible control (the inspector's controls join the cycle once it is more than 20% open; Tab inside the search field first accepts its suggestion), Enter/Space activates the focused control, Escape closes the GUI. While the GUI is open game keys are not processed (it is a normal screen; World Menu is the exception).

#### 2.1.11 Pages

- Modules (default page): tabs, cards, inspector as above.
- Settings (`pc` / `q0`), sidebar "Settings": sub-pages "Interface" (title "GUI Settings"), "HUD", "Account", "Updates". Interface groups (title + one-line description, then rows):
  - "Main color" ("Choose the main GUI theme."): Dark / Light choice.
  - "Accent color" ("Accent colors of the GUI."): swatch row (1.8.1 swatches), Color "Primary" ("Primary theme color"), Color "Secondary" ("Secondary theme color"), Boolean "Animation gradient" ("Animate the GUI accent between primary and secondary"), button "Reset palette".
  - "Animation" ("GUI open/close animations."): Mode "Open" ("How the GUI appears"; Fade, Tilt, Slide, Pop, Zoom, CRT), Mode "Close" ("How the GUI leaves. Reverse plays the opening backwards; the others break the window apart. Reduced motion always uses Reverse"; Reverse, Shatter, Crumble, Slice, Implode, CRT), Number "Speed" ("Opening and closing duration in milliseconds. Breaking effects take about twice as long"; 280, 100..1000, step 10).
  - "Transparent" ("Make your GUI transparent."): Number "Opacity" ("Window and navigation opacity"; 88, 0..100, step 1).
  - "Backdrop" ("Shown behind the GUI."): Mode "Style" ("What the GUI draws behind its window. Dim darkens the world without light"; Aurora, Nebula, Waves, Gradient, Dim, None; default None), Number "Dim" ("How much the backdrop darkens the world, in percent. Not used with None"; 42, 0..90), Number "Blur" ("Blur behind the glass while in a world: 0 is none, 2 the usual strength, 4 the heaviest. Needs Blur quality on in the Performance module"; 2, 0..4, step 1), Mode "Blur area" ("Blur only behind the window, or the whole world while the GUI is open"; Window, Everywhere).
  - "Style" ("Look of cards, controls and effects."): Mode "Cards" ("Module cards: Filled, an Outline only, or Flat without a contour"), Mode "Enabled cards" ("How an enabled module stands out: a Glow with an accent wash, only the Tint, an accent Text title, or None"), Mode "Switches" ("Pill, Square or Minimal switches"), Mode "Sliders" ("Pill, Minimal or Classic sliders"), Number "Rounding" ("Corner rounding of the window, cards and controls, in percent. 0 gives square corners"; 100, 0..200, step 5), Boolean "Accent glow" ("A soft accent glow breathing around the window"), Boolean "Ripple" ("A ripple spreads from the pointer when you click a module card"), Boolean "Hover lift" ("Module cards rise a little under the pointer").
  - "Bloom" ("Shared world glow."): Number "Intensity" ("Glow strength"; 0.55, 0..2, step 0.05), Number "Radius" ("Halo spread"; 1.0, 0.5..3, step 0.1).
  - "ClickUI" ("Shortcut and size of the client interface."): Key "ClickUI keybind" (default 344; "Open or close ClickUI with a key or a middle or side mouse button. Escape/Delete clears the binding; right click restores Right Shift."), Number "Scale" ("ClickUI size in percent. Larger sizes are limited by the window size."; 80, 50..200, step 5), button "Reset scale" (back to 80).
  - "Main menu" ("Client title screen outside worlds."): Boolean "Custom main menu" ("Use the client title screen and menu backgrounds instead of vanilla").
  - "Legit mode" ("Press the switch key three times quickly to leave Legit mode."): Key "Switch key" (47), Boolean "Legit mode". Not needed in the port.
  - Also on Interface: "Discord" group, Boolean "Discord activity" ("Show [ref] Client, your version and server on Discord. Needs the Discord desktop app"): out of scope.
  - HUD sub-page: "Open HUD editor", "Placement" / "Placement guides" groups with the HUD editor options of 1.6, per-element "Appearance".
  - Account and Updates sub-pages: out of scope.
- Configs (`pp` / `uw`), sidebar "Configs": "My Configs" lists local profiles (Active badge; actions Load, Update, Save, Save as new config, Duplicate, Rename, Delete with Confirm/Cancel, Reset config, More; text field "Config name"; "No configs found"; "Saved <name>"). "Discover" (shared configs, share codes, "Import config", "Fetch preview", "Copy share code", "Refresh shared", experimental storage) talks to the vendor's service: out of scope; the port can offer import/export of a profile JSON file instead.
- Editor: opens the HUD editor screen (in a world only).

#### 2.1.12 Strings shown by the click GUI shell

"[ref] Client" (sidebar), "Version <ver>", "Search modules...", "Star a module to add it here.", "No matches", "Account", "Editor", "Configs", "Settings", "GUI Settings", "Israel mode", "[ref] Preset", "Profile: <name>", "Join a world to edit the HUD.", "Keybind", "Keybind Mode", "Toggle", "Hold", "Reset module settings", "Status", "Off", "Search options...", "Unbound", "Left Mouse", "Right Mouse", "Middle Mouse", "Mouse N", "ON", "OFF", tab names (3.1), toast "Enabled"/"Disabled".

#### 2.1.13 Assets used by the click GUI

`RES/font/click_*.json` and the Inter TTFs, `RES/textures/gui/icons/*.png` (Lucide), `RES/textures/gui/logo.png` (brand: replace), `RES/textures/gui/glass/fill.png` + `rim.png` (fallback 9-slice), `RES/shaders/gui/rounded.vsh/.fsh`, `RES/shaders/gui/snapshot.vsh/.fsh`, `RES/shaders/gui/aurora.fsh` (backdrops), `RES/shaders/post/blur_down/up/panel.fsh` + `fullscreen.vsh`, `RES/sounds/gui/[ref]/*.ogg` + `RES/sounds.json` entries `gui.*`.

### 2.2 Main menu

All sizes are GUI pixels; the reference client forces GUI scale 2 by default (OptionsDefaultsMixin). Colors are ARGB hex.

#### When it shows
- Out of world, when `customMenu` is on: vanilla `TitleScreen` is replaced on the next tick by the custom menu. Returning from sub-screens re-creates it (the sub-screens are constructed with the menu as parent).
- When `customMenu` is off: vanilla title screen plus a top-left button "[ref] client" (4, 4, 90x20) opening the click GUI.
- The same backdrop is used by every out-of-world screen while `customMenu` is on (options, world list, server list, ...), by the client's own screens (except the click GUI) even when it is off, and by the terrain `LevelLoadingScreen` (log "Terrain loading uses the shared custom menu background"). Not for `ChatScreen`. When a world is loaded the vanilla background is kept.

#### Backdrop layers (standard backdrop, `n.w` / `se.P`), back to front
1. Full-screen fill `lerp(FF000000, FF090909, reveal)`. `reveal` = the menu's entrance factor (always 1 in practice; see unreachable reveal), 1 for other screens.
2. Menu Background module wallpaper and dim, if enabled (see its subsection). If it drew and its "Side Waves" setting is off, layer 3 is skipped.
3. Two side waves, left and right, each a band `band = max(0, min(0.34*w, (w - menuWidth)/2 - 18))` wide from its screen edge. Drawn as one custom GUI element per side (pipeline GUI = position+color quads, no texture, scissored to the band). Geometry: 6 layers (`layer` 0..5) x 96 vertical segments; for a vertical position `t` in [0,1] the wave edge is at `x = band * (0.7 + 0.15*sin(4.5t + 0.075*T + ph) + 0.08*sin(8.2t - 0.045*T + 0.6*ph + 0.19*layer)) * (1 - 0.133*layer)` from the edge (mirrored for the right side), `ph` = 1.8 on the right, 0 on the left, `T` = wave time in seconds. Between the screen edge and the wave edge there are 4 sub-bands at fractions `[0, 0.67, 0.9, 0.975, 1.0]`, each corner colored with grey level `g = round(base + (peak - base)*k)` where `lit = 0.5 + 0.5*cos(3.8t + (right ? 1.5 : -0.6))`, `base = 8 + 0.65*layer + 2*lit`, `peak = 17 + 2.4*layer + lit*(9 + 0.6*layer)`, and `k` interpolates `[0, 0.08, 0.5, 1.0, 0.35]` over those fractions (so the fold is darkest at the screen edge, brightest just inside the crest). Color `FF000000 | g*0x010101` (greys 8 to about 35). A 1 physical pixel feather quad (`1/guiScale` GUI px) beyond the edge fades the edge color to alpha 0. Layer 0 is drawn first. While `reveal` < 1 each band is shifted off-screen by `(1 - reveal)*band` (left one to the left, right one to the right). Wave time advances by real seconds times vanilla's panorama scroll speed (0..1), only while motion is allowed; log "Lit monochrome side waves ready; 18 logo slots, shaded folds, Minecraft panorama speed controls motion".
4. 18 floating logos (only if `softParticles`): slot `i` (odd = right band) has `depth = 0.25 + h(i,3)*0.75`, `size = 8 + 15*depth`, `half = 0.72*size`; hidden if `band < 2*half + 6`. Vertical phase `p = frac((floor(i/2) + h(i,7)*0.45)/9 + T*(0.008 + 0.009*depth))`, `y = -half + p*(height + 2*half)` (drifts downward and wraps). `x = clamp(band*(0.12 + h(i,11)*0.68) + sin(0.13T + 1.7i)*band*0.035, half + 2, band - half - 2)` from the band's edge (mirrored on the right). Edge fade `clamp(12p)*clamp(12(1-p))`. Rotation `h(i,19)*2*pi + T*s*(0.1 + h(i,17)*0.12)`, `s` = -1 if `i % 3 == 0` else 1. Alpha `(0.09 + 0.17*depth)*fade*reveal`, white tint. Drawn as the logo texture (64x64 UV space) at `round(size)`. Hash `h(i, k)`: `v = (i+1)*1103515245 + k*12345; v = (v ^ (v >>> 16)) * 73244475; return (v & 0xFFFFFF)/16777216` (64-bit longs).
5. Optional dim fill `880A0C10` when the screen asks for a dimmed atmosphere (`isInGameUi()` for plain screens).

Vanilla list backgrounds and menu-region textures (out of world, `customMenu` on) are replaced by flat fills: list body and `renderMenuBackgroundTexture` regions use theme color `mk.xv` / `n3.v`; the two list separators (1 px above the list top and at the list bottom) use `mk.j` / `n3.d` (theme section has the values; they follow the click GUI opacity/light settings).

#### Layout (`hb` / `qu`)
Height-dependent metrics (h = screen height):

| metric | h < 220 | h < 240 | h < 300 | h < 360 | else |
|---|---|---|---|---|---|
| rowHeight (= utilityHeight) | 18 | 20 | 22 | 28 | 28 |
| logoSize | 16 | 22 | 22 | 30 | 38 |
| gap | 2 | 4 | 4 | 4 | 4 |
| groupGap | 5 | 8 | 8 | 12 | 12 |
| quitGap | 4 | 8 | 8 | 12 | 12 |
| quitHeight | 14 | 18 | 18 | 18 | 18 |
| brandGap | 8 | 12 | 12 | 24 | 24 |
| brandScale | 1.0 | 1.25 | 1.25 | 1.75 | 1.75 |

- `wordmarkWidth = ceil(textWidth("[ref] Client", wordmark font) * 1.375)` (fallback constant 57).
- `total = logoSize + brandGap + 3*rowHeight + 2*gap + groupGap + 2*utilityHeight + gap + quitGap + quitHeight`; `top = max(34, (h - total)/2 - 4)`; `menuY = top + logoSize + brandGap`; `menuWidth = min(208, w - 40)`; `x0 = (w - menuWidth)/2`.
- Rows 0..2 (PRIMARY): `(x0, menuY + i*(rowHeight + gap), menuWidth, rowHeight)`.
- Rows 3..4 (SECONDARY): `u0 = menuY + 3*rowHeight + 2*gap + groupGap`; `(x0, u0 + (i-3)*(utilityHeight + gap), menuWidth, utilityHeight)`.
- Row 5 (QUIET): `(w/2 - 50, u0 + 2*utilityHeight + gap + quitGap, 100, quitHeight)`.
- Lockup: `wm = ceil(wordmarkWidth*brandScale)`, `lockupGap = round(0.26*logoSize)`; logo rect `((w - logoSize - lockupGap - wm)/2, menuY - brandGap - logoSize, logoSize, logoSize)`; title rect `(logo.x + logoSize + lockupGap, logo.y + (logoSize - ceil(9*brandScale))/2, wm, ceil(9*brandScale))`.
- Account button rect (excluded feature): `(12, 10, min(140, (w-32)/2), 22)`, or the preview's name rect when the preview is visible.

#### Lockup (logo + wordmark), ACTIVE state
- Logo: centered on the logo rect, drawn from the logo texture as a 64x64 quad scaled to `logoSize/64`. First 16 black copies (`FF000000`) offset by 1.1 px around a circle (`angle = i*pi/8`) form an outline, then the logo tinted `FFF2F2F2`.
- Wordmark "[ref] Client" at the title rect: scale `brandScale*1.375`, baseline y `title.y + title.h/2 - 4.6*scale`, color `FFE6E6E6`, 0.45 px black outline (the font helper's outlined text). Font style `n8.e.i` (26.3 `ri` constant set in the stripped static block; probably the 8 px Inter ClickUI medium or semibold face, the parent's font section resolves the enum).
- Hovering the lockup rectangle (union of logo and title rects) shows the pointing-hand cursor when the ASCII screen can be replayed (menu ACTIVE, `cinematicMenu` on, ASCII finished). Left click replays the ASCII launch screen (plays the vanilla button click, closes the account dropdown, clears focus; log "Logo clicked; replaying the ASCII launch screen (animated | reduced motion)").

#### Buttons (`ke` / `_9`)

| index | label | style | action |
|---|---|---|---|
| 0 | `menu.singleplayer` (Singleplayer) | PRIMARY | `SelectWorldScreen(menu)` |
| 1 | `menu.multiplayer` (Multiplayer) | PRIMARY | `JoinMultiplayerScreen(menu)` |
| 2 | `menu.online` (Minecraft Realms) | PRIMARY | `RealmsMainScreen(menu)` |
| 3 | "Minecraft Settings" | SECONDARY | `OptionsScreen(menu, options)` |
| 4 | "Client" | SECONDARY | click GUI screen with the menu as parent (the click GUI runs its own popup) |
| 5 | `menu.quit` (Quit Game) | QUIET | `minecraft.stop()` |
| - | "Switch Microsoft account: <name>" | SESSION | account dropdown: EXCLUDE; a port can show the name as a plain label |

Every sub-screen except the click GUI is opened through the popup (below); log "Opening {} with the shared 240 ms popup".

Label layout: `scale = min(hoverScale(style), (h - 4)/9) * 1.375` where hoverScale is PRIMARY 1.2, SECONDARY 1.12, QUIET and SESSION 1.05 (this is the base size, not a hover zoom); text is trimmed with an ellipsis to `(w - 40)/scale`; `textW = width(text)*scale`; `left = x + (w - textW)/2`; `top = y + h/2 - 4.6*scale`. Font style `n8.e.s` / `ri.j.W` (an 8 px Inter ClickUI face; see font section).

Colors: base PRIMARY `FFDEDEDE`, SECONDARY `FFAAAAAA`, QUIET `FF9C9C9C`, SESSION `FFC8C8C8`; text color = `lerp(base, FFF5F5F5, hover)`; outline black with the same alpha, 0.55 px.

Hover value: animated 0 to 1 over 140 ms (linear `q5` value) when motion is allowed, instant otherwise; forced to 1 when the button has keyboard focus and the last input was the keyboard.

Underline: when hover > 0, a 1 px line centered at `x + w/2 + magneticX`, at `y = min(top + 10.2*scale, y + h - 1)`, width `textW*hover` (grows from the center). Color: `FFF5F5F5` when keyboard-focused, else `FFD0D0D0` with alpha `0.65*hover`.

Magnetic offset (motion allowed, mouse inside the window, last input not keyboard): proximity `p = smoothstep(1 - d/56)` where `d` = distance from the pointer to the text box (`top` to `top + 11*scale`); direction from the box center to the pointer, magnitude `3*p*min(1, dist/24)`; offset x = dir.x*mag, y = dir.y*mag*0.6; smoothed exponentially with time constant 90 ms (`1 - exp(-dt/90)`); snaps to 0 under 0.01.

Pointer glow / goo state (per button): pointer position follows the mouse with tau 45 ms; "nearness" `M` follows `p` (56 px falloff) with tau 110 ms; "droplet strength" `k` follows `clamp((otherDist - 3)/(4.6*boxH/11), 0, p)` with tau 110 ms, where `otherDist` is the pointer distance to the nearest other button (the screen picks the nearest button each frame and passes the runner-up distance), so only the nearest label grows a droplet.

Goo effect (`gt` / `u1`, shader `NS:gui/goo.vsh` + `NS:gui/goo.fsh`): for each label a distance field of the text is rasterized at 5 texels per GUI unit with 50 texel padding, Euclidean distance transform, encoded as 16 bits in R and G (range -2 to 14 units), cached per (font, text), 24 entries, rebuilt on resource reload. A quad over the label is drawn with a custom vertex format: UV0 = field texel, Color = accent, UV1 = droplet center in quarter texels, UV2.x = droplet strength in 1/32767, UV2.y = nearness (low byte) and keyboard focus in 1/127 (high bits), Position.z = clock in seconds. The shader swells the letters near the pointer (swell 2.8 units, reach 36), unions them with a droplet (radius 4.6 units times strength, merge 5) and a strand (up to 20 units), adds noise wobble (0.32 units), and shades it as a glossy liquid lit from the upper left in the theme accent color (`mk`/`n3.p`); alpha about 0.84 to 0.97 plus a 1.3-unit halo. The text itself is drawn on top afterwards. If the pipeline fails (log "Menu label goo pipeline unavailable; labels keep the soft glow until resource reload"), the fallback draws each character again as a 2.6 px soft glow in the accent color with alpha `max(0.8*hover, proximityToThatChar)` (56 px falloff per character center).

#### ASCII launch screen (`bj`/`u3` + `s5`/`oc`)
Shown the first time the menu opens in a session when `cinematicMenu` is on (later opens go straight to the active menu; the "played" flag is static). While it plays, only the ASCII screen is drawn (the menu under it is already in its final layout). Its clock runs only while no loading overlay is up and the window is focused.

Canvas: virtual 960x600, scaled by `min(w/960, h/600)` and centered; full-screen black underneath. Glyphs come from `NS:textures/gui/ascii-intro/glyphs.png` (384x480, 16 columns x 12 rows of 24x40 cells, printable ASCII 32..126 in DejaVu Sans Mono; rows 0-5 are the variant used for the logo and sparkles, rows 6-11 (v + 240) the variant used for text). A glyph call `(char, cx, cy, w, h, argb, textVariant)` draws the 24x40 cell scaled to `w x h` centered on `(cx, cy)`.

Logo point cloud (built once): from a 180x180 bitmask of the logo silhouette (inline in the class's static block as 180 strings of '0'/'1'; the port should regenerate it from its own logo), every set pixel `(x, y)` gives points at `X = (x - 89.5)*1.78`, `Y = (y - 89.5)*1.78`: a front point at z = +10 with normal `(nx, ny, 1)` normalized (`nx = m(x-2,y) - m(x+2,y)`, `ny = m(x,y-2) - m(x,y+2)`), a back point at z = -10 with normal (0, 0, -1), and for edge pixels (any 4-neighbour empty) wall points at z = -8, -4, 0, 4, 8 with normal `(nx, ny, 0)/max(1, hypot(nx, ny))`. Up to 26000 points.

Per frame, with `T` = seconds since start (reduced motion: fixed T = 5.5):
- `a = smootherstep((T - 0.15)/2.75)`; `c = 1 - smootherstep((T - 1.9)/1.9)` (chaos, fades out 1.9 s to 3.8 s).
- zoom `s = 0.012 + 0.988a + 0.19*sin(pi*a)`; yaw `4.9*(1 - smootherstep((T - 0.22)/3.52))`; pitch `c*(0.4 + 0.17*sin(1.4T))`; roll `c*(-0.72 + 0.28*sin(0.9T))`; fade `F = smoothstep((T - 0.1)/0.65) * opacity`.
- Each point: polar `(ang, r)` of (X, Y); `w = 3*ang + 0.85T`; radius `r*(1 + 0.18c*cos w)`, angle `ang + c*0.5*r/160`; `z += c*(65*sin w + 24*cos(r/48 - 0.8T))`; scale by `s`; rotate yaw (about Y), pitch (about X), roll (about Z); perspective `680/(680 - z)`; cell `col = floor(x/2.72 + 88)`, `row = floor(y/4.5 + 56)` in 176x112; nearest z wins. Shade: normal perturbed by `c*0.45*(cos ang*sin w, sin ang*sin w, 0)`, rotated by yaw and pitch, `0.27 + 0.66*max(0, n . normalize(-0.34, -0.48, 0.81))`, plus a diagonal light sweep `0.23*(1 - smoothstep(|x + 0.35y - (T - 3.45)*460|/42)) * smoothstep((T - 3)/0.35) * (1 - smoothstep((T - 4.1)/0.3))`; capped at 1. Once T >= 4.45 the cell buffer is kept and reused (static frame).
- Each filled cell: char from ramp `.:-=+*#%@` at index `round(clamp((shade - 0.15)/0.84)*8)`; position `(480 + (col + 0.5 - 88)*2.72, 236 + (row + 0.5 - 56)*4.5)`, size 3.2096 x 4.86; color `tone(F, 0.56 + 0.44*shade, c*(0.32 + 0.4*(1 - depth)))` with `depth = clamp((z + 190)/380)`. `tone(alpha, lum, cool)` = ARGB `(alpha*255, 255*lum*(1 - 0.22cool), 255*lum*(1 - 0.14cool), 255*lum)` (slightly blue while chaotic, neutral white when settled).
- Sparkles while T < 3.3 (motion only): 96 chars, `'+'` if `i % 4 == 0` else `'.'`, at angle `i*2.3999632297 + 0.21T`, radius `(38 + 1.8i)*smoothstep((T - 0.3)/1.4)`, position `(480 + cos*rad, 236 + sin*rad*0.8)`, size 2.9 x 4.8, color `tone(0.19*opacity*smoothstep((T - 0.35)/0.7)*(1 - smoothstep((T - 2.1)/1.1)), 0.67, 0.45)`.
- Tagline (text variant): the reference string is "no limit to the [ref]" (20 chars; the port must supply its own). Char `i` appears with `k = smoothstep((T - 3.78 - 0.024i)/0.6)`, at `(480 + (i - (n-1)/2)*9.1, 438 + 6*(1 - k))`, size 11.4 x 19.0, color `tone(opacity*k, 0.93, 0)`.
- Prompt "click to enter" (text variant): alpha `smoothstep((T - 4.85)/0.65)*opacity`, times `0.57 + 0.07*sin((T - 4.85)*1.25)` with motion or 0.68 without; chars at `(480 + (i - (n-1)/2)*5.7, 496)`, size 7.1 x 11.8, `tone(alpha, 0.85, 0)`.
- Total build-up 4.85 s (`oc.Z`), then the prompt pulses until input.

Entry: left click anywhere, Enter, keypad Enter or Space (keys already held when the menu opened are ignored until released). Plays the vanilla button click, makes the menu ACTIVE immediately, and starts the exit (with motion) or removes the ASCII screen at once (log "ASCII launch entry accepted with reduced motion; native navigation shown at once"). A second entry during the exit skips it.

Exit (1.16 s, `oc.a`, the menu renders normally underneath and the ASCII layer is drawn on top): black backdrop alpha `1 - smootherstep((t - 0.4)/0.7)`. The logo glyphs are re-rendered from the frozen intro frame and transformed per glyph: `e = smootherstep((t - 0.16)/0.82)`, `pop = 0.035*sin(pi*clamp(t/0.22))`, `sw = smoothstep((t - 0.08)/0.44)*(1 - e)`; around the logo center (480, 236): hexagonal sector `sec = floor((ang + pi/6)/(pi/3))*pi/3`, bulge `sw*r*(0.72*sin(sec) + 0.22*sin(3ang))`, tilt by `0.82*sw` in a pseudo-3D plane with perspective 680, spin `2.75e + 0.1sw`, shrink `(1 + pop)*(1 - e)^0.87`, burst outward along the sector by `sin(pi*e)*sw*11`; glyph size times `1 - 0.5e`; alpha times `1 - smoothstep((t - 0.86)/0.25)`; red and green reduced by `q` and `0.45q` with `q = 0.18*smoothstep((t - 0.15)/0.55)`; a ghost copy offset by `(Y*0.035, -X*0.035)` with alpha factor `0.18*sin(pi*e)` while that exceeds 0.012. Text glyphs: the prompt (y > 470) fades over 0.13 s, the tagline over 0.23 s, both spread horizontally by `1 + 0.055*smoothstep(t/0.3)` and rise 7 px. Final flash: `'+'` at (480, 236), size 3.2 x 5.2, `tone(0.7v, 1.0, 0.15)` with `v = smoothstep((t - 0.88)/0.09)*(1 - smoothstep((t - 0.99)/0.13))*opacity`. Log "ASCII launch exit finished; native navigation uncovered".

#### Account preview (optional, `qv`/`zr`, `p4`/`g4`, `mn`/`qg`)
Layout: area right of the menu column from `navX + menuWidth + 18` to `w - 16`; hidden if that is under 64 px or `h < 180`. Model box width `min(240, avail)`, height `min(360, 0.59h, 1.5*width)`, x `clamp(0.738w - width/2, left, w - 16 - width)`, bottom `min(h - 18, (h + height)/2)`, top `max(58, bottom - height)`; model scale (px per block) `0.94*boxHeight/2.125`; floor `round(bottom - 0.101*scale)`; tall cosmetics extend the box upward. Name rect `(x, top - 24, width, 18)`.

Behavior: when the menu becomes active the player model walks in from the right edge facing left (accelerate 0.14 s, 3.8 blocks/s, decelerate 0.22 s), turns and idles. Idle pose follows the pointer: `X = clamp((mx - centerX)/max(80, 0.8*boxH))`, `Y = clamp((my - top - 0.15*boxH)/max(60, 0.7*boxH))`, smoothed with `1 - exp(-9*dt)`; body yaw `-16 + 4X` degrees, head yaw `-0.3X`, head pitch `0.2Y`. Pointing-hand cursor over the model, RESIZE_ALL while held. Left press picks it up (HELD), release throws it with the drag velocity and spin (THROWN), landing either on its feet (STEADYING) or knocked down with roll (DOWN, "dazed" shows 3 small logos orbiting the head, `FFF2F2F2`), then RISING, RUNNING back home, SETTLING. Impact sound: `SimpleSoundInstance.forUI(PLAYER_BIG_FALL if impact >= 12 else PLAYER_SMALL_FALL, pitch 1.0, volume clamp(impact/16, 0.18, 0.7))`, only for impact >= 4.5, at most every 90 ms. Floor glow: 8 stacked circles scaled 0.13 vertically, color `06989898`, radius `min(0.3*boxW, 0.62*scale)*(1 + 0.9*|sin roll|)/(1 + 0.5*lift)`. The model is drawn with the GUI skin picture-in-picture renderer (26.3 `GuiGraphicsExtractor.skin`, 1.21.11 `GuiGraphics` skin submit), pivot Y -1.0625, scissored to the area; vanilla wide/slim player model plus cape. The name label is the (excluded) account button; a port can draw the username there. Sub-feature is large (about 3,500 lines across the three classes); a simplified walk-in plus pointer tracking reproduces the look.

#### Popup transition for sub-screens (`hw`/`q7`, `ra`/`zq`, `k0`/`n`)
Out of world only. Progress `c` runs 0 to 240 ms (advances only while no overlay and the window is focused; gaps over 500 ms ignored); `e = easeOutBack(c/240)`; transform `scale = 0.965 + 0.035e`, `offsetY = 7*(1 - e)`, applied around the screen center to the whole screen render (mouse coordinates mapped back through `localX/localY`). The backdrop is drawn with the inverse transform so it stays still. Skipped (REST) when motion is not allowed.

#### Unreachable cinematic reveal (present in code, not reachable in 2.3.3)
`m9`/`zv` also implements a WAITING welcome pose (logo centered at (w/2, 0.48h), size `clamp(0.16h, 30, 86)`, idle sway `0.025*sin(idleMs/1800)` rad, "[ref] Client" below it at y `0.48h + size/2 + 14`, scale `min(1.65, brandScale + 0.15)`, `FFE6E6E6`, a pulsing "Press to enter" PRIMARY button `(min(188, w - 32) wide, 28 high, y = 0.48h + size/2 + 42)` with alpha `0.78 + 0.12*sin(idleMs/900)`) and a 1420 ms REVEAL: logo squash for 150 ms, side arc into the lockup from 150 to 760 ms (smootherstep, arc offset `min(42, 0.06w)` sideways and 24 up, rotation `-0.28*sin(pi*e)`), wordmark sliding out from behind the logo 720 to 1320 ms (easeOutCubic, clipped at `logoX + 0.28*size`), buttons staggering in from 700 ms, 70 ms apart (quit 50 ms later), 440 ms each, rising 27 px (rows 0-2) or 16 px with a back-out overshoot `1 + 2.4(t-1)^3 + 1.4(t-1)^2`, start scale 0.78 or 0.9, sway +-7 px (quit -10), and 12 logo sparks. Nothing calls the transition back to WAITING and the ASCII entry jumps straight to ACTIVE, so this path never shows. Port it only if wanted.

#### Input summary
- Before ACTIVE (unused) Enter/Space starts or skips the reveal.
- ACTIVE: vanilla widget navigation; initial focus Singleplayer when the last input was the keyboard; Esc does nothing (screen does not close on Esc).
- Mouse moves feed the account preview and button proximity; scroll goes to the account dropdown (excluded).

#### Visible strings
"[ref] Client" (screen title and wordmark), vanilla `menu.singleplayer`, `menu.multiplayer`, `menu.online`, `menu.quit`, "Minecraft Settings", "Client", "Switch Microsoft account: <name>" (excluded), "View update" / "Later" (excluded), "no limit to the [ref]", "click to enter", "Press to enter" (unreachable), vanilla title screen button "[ref] client". Settings: "Main menu", "Client title screen outside worlds.", "Custom main menu", "Use the client title screen and menu backgrounds instead of vanilla".

#### Assets
`RES/textures/gui/logo.png` (64x64, white hexagram outline on transparent, mcmeta blur+clamp), `RES/textures/gui/logo-hd.png` (512x512, same art, preferred when present, mipmapped), `RES/textures/gui/ascii-intro/glyphs.png` (+ mcmeta blur+clamp; license `RES/licenses/ascii-intro-DejaVu.txt`, Bitstream Vera / DejaVu terms), `RES/shaders/gui/goo.vsh`, `RES/shaders/gui/goo.fsh`; only through the dead atmosphere picker: `RES/shaders/menu/nebula.fsh` (GLSL 330, uniform block `MenuParameters { vec4 View(w, h, time, 0); vec4 Pointer(x, y, 0, 0) }`, fbm nebula over `#0A0E14` at 47%), `RES/shaders/post/fullscreen.vsh`, `RES/textures/menu/golden-hour.png` and `midnight.png` (1672x941 RGB). Fonts: the Inter TTFs in `RES/font/` (parent section). The fullscreen shaders under `RES/shaders/[ref]/` are not used by the menu (they belong to the sky shader feature, streamed class `SRC121/loader/features/q8/n6.java`). All branding art (logo, wordmark text, tagline, the 180x180 mask) is the reference client's and must be replaced.

### 2.3 Loading screen

First-launch sequence: this black intro (during resource loading), then the main menu's ASCII launch screen (if `cinematicMenu`), then the active menu. The ASCII screen belongs to the main menu, not to the overlay.

Trigger: only the initial startup `LoadingOverlay` (constructed with `fadeIn == false`) before the title screen has ever been reached, and only if both startup textures registered (else vanilla is kept; log "Intro assets unavailable; vanilla startup fallback retained"). `motion` is sampled once when textures register.

Every later overlay (resource pack change, F3+T): fully hidden. Its render is cancelled and replaced by rendering the current screen (or only the deferred subtitles in world), `isReadyToFadeOut` returns true immediately, and `tick` removes the overlay as soon as `fadeOutStart >= 0` (log "Resource reload overlay hidden; vanilla completion retained").

Clock: monotonic, but any frame gap over 50 ms is subtracted (the animation pauses during hitches instead of skipping); it records the longest frame and the total stalled time for the final log.

Layout (`b4`/`od.Z`, w and h in GUI px): `logo = max(12, min(104, h/5, w/3))`; `titleW = max(1, min(256, w - 32))`; `titleH = max(1, titleW*96/512)`; `gap = max(8, logo/6)`; `top = (h - logo - gap - titleH)/2`; logo rect `((w - logo)/2, top, logo, logo)`; title rect `((w - titleW)/2, top + logo + gap, titleW, titleH)`; glow `g = min(w, h, 2*logo)`, rect `((w - g)/2, top + (logo - g)/2, g, g)`.

Timeline (ms since the first intro frame; `started` = first render, `ready` = first `tick` with `fadeOutStart >= 0`):

| element | curve |
|---|---|
| logo and glow alpha | `smoothstep(t/450)` |
| logo scale | `0.82 + 0.18*easeOutCubic(t/900)` |
| logo rotation | `-2*pi*(1 - easeOutCubic(t/900))` (one full turn, settling) |
| title characters shown | `clamp(floor((t - 750)/75), 0, 11)` (typewriter, one char per 75 ms, done at 1575 ms) |
| reveal start `R` | `max(ready, started + 2000)` (2000 = 750 + 11*75 + 425) |
| brand fade (logo, glow, title) | `1 - smoothstep((t - R)/400)` |
| black backdrop alpha | `1 - smoothstep((t - R - 400)/500)` |
| done | backdrop alpha reaches 0 (900 ms after R): textures released, title flag set, overlay removed (`setOverlay(null)`), input released |

Without motion: logo static at scale 1 and alpha 1, all 11 characters shown, no 2000 ms minimum; the overlay disappears at once when resources are ready (no fades).

Phases: STARTUP (before the first frame), LOADING (until R), BRAND_FADE, BACKGROUND_REVEAL, MENU_ACTIVE. Once `ready` is set, the destination screen (the title screen, which the TitleScreenMixin swaps for the custom menu) is rendered under the overlay each frame with the mouse at (-1, -1), so it shows through as the backdrop fades.

Drawing (`a.U` / `zl.E`), per frame:
1. Full-screen black, alpha = backdrop alpha.
2. If brand alpha > 0: glow = `startup-brand.png` region u 0, v 1152, 256x256 (the bottom of the atlas, a soft white radial blob) stretched to the glow rect, tint `FFEAF2FF` at alpha `0.2*brandFade*logoAlpha`.
3. Logo = `logo-hd.png` (64x64 UV space) at the logo rect, rotated and scaled about its center, white at alpha `brandFade*logoAlpha`.
4. Title = `startup-brand.png` frame `k` (k = characters shown; region u 0, v `96k`, 512x96) stretched to the title rect, tint `FFF4F4F6` at alpha `brandFade`.

`startup-brand.png` is 512x1408: 12 rows of 512x96 pre-rendered typewriter frames of "[ref] Client" (row 0 empty, row k = first k characters, white Inter-like sans) followed by the 256x256 glow at y 1152. The port must regenerate this atlas with its own name (and the frame count/timing derive from the name length: `chars*75 + 1175` ms minimum).

Logs: "Black intro started; logo spin, soft glow and typewriter title"; "Resources ready; finishing logo/title intro before menu reveal"; "Black intro complete; destination visible and input released. Longest frame {} ms at {} ms into the intro; {} ms of stalls paused the animation instead of skipping it". Logger names use "[ref]/Startup".

## 3. Module inventory

### 3.1 Categories, tabs and where cosmetics live

`module/Category` has COMBAT, MOVEMENT, RENDER, VISUALS, PLAYER and no COSMETICS. The click GUI does not show categories: it shows **tabs**, defined by the tab enum `q4` / `zp` (label, icon):

| Tab | Icon (`RES/textures/gui/icons/`) | Gets |
|---|---|---|
| Favorites | `star` | modules starred by the user (`moduleFavorites`) |
| Combat | `swords` | category COMBAT, plus AutoArmor, AutoGap, Fake Lag |
| Movement | `footprints` | category MOVEMENT |
| Player | `user` | category PLAYER, plus IgnoreEntity |
| Visuals | `eye` | categories RENDER and VISUALS not claimed by another tab, plus Freecam, SmoothCamera, TargetHUD, CustomCrosshair, Damage Markers, Stretched Res |
| Cosmetics | `paintbrush` | a fixed name list (below) |
| Base Finding | `search` | Light Debug, Motion Scanner, Prime Chunk Finder, Holes ESP, every chunk-finder subclass (SusChunkFinder, SpawnerFinder, Base Finder), StorageESP, BlockESP |
| Misc | `list` | the module named after the client, Name Changer, Fake Rank, Fake FPS, Bass Booster, the "[ref] Linux Terminal", the "client tools" (Performance, Stream Proof) and "companions" (Fake Player, Fake Friends, Fake Girlfriend) |
| DonutSmp | `donutsmp` | server-specific modules: FakePay, Order Dropper, Fake Scoreboard, Fake Spawner, the casino rigs (section "DonutSmp Gambling Rigs") and the bots implementing the bot marker interface (Auto Builder, Auto Elytra Pilot, Anchor Hunter, Auto Area Miner; section "DonutSmp Bots") |

Assignment (`q4.L(module)` / `zp.x(module)`) checks in this order: Misc names and client tools, the Combat additions, the Player addition, the Visuals additions, the Cosmetics list, Base Finding, DonutSmp, companions (Misc), then falls back to the category (COMBAT -> Combat, MOVEMENT -> Movement, PLAYER -> Player, RENDER and VISUALS -> Visuals). Tabs can also group their modules into **sections** with a centred header (presentation hook, e.g. "DonutSmp Gambling Rigs"); sections are ignored while searching. The tab a module belongs to is also shown as the second card line during a search.

**Cosmetics** is therefore a GUI grouping, not a type. Its list (from the decoded 1.21.11 tab enum; the 26.3 copy lost its strings) is: Animations, ViewModel, Sword Models, Player Trail, HitFX, Hit Sounds, Click Pulse, JumpFX, TargetAura, SelfVisuals, CustomSky, Sky Shader, China Hat, Wings, Headless Korblox, Hide Armour, Ambient Particles, Item Physic, EchoHand, Hand Chams, Flame Hands, Player Model, Skin Changer, Capes, Crystal Chams, Crystal View, Walk Style, Emotes, Idle Emote, Yart, Pets, Crypto Pets, Boobs, Astral Weapon Trails, Celestial Weather, Fog, WorldLyrics, KillFX, GUI Animation, 3D UI, World Menu, Line Glyphs, Pearl Particles, No Block Rotation, TimeChanger, WorldColor, Motion Blur, Realistic Water, Waving Foliage, Wet Ground, Snow Ground. Player cosmetics in the narrow sense (capes, hats, wings, emotes, pets, skins, models) are a subset; section 4 describes them.

**Legit mode** (Settings > Legit mode, or the switch key pressed three times) hides everything outside an allow-list kept by the developer: visible tabs drop to Favorites, Visuals, Cosmetics and Misc, and blocked modules are suspended ("On; suspended {} and kept their preferences") and come back when it is turned off. Its allow-list (63) is a useful second opinion on "visual only", though it also allows modules this port excludes: Performance, SmoothCamera, Stream Proof, WorldLyrics, Island Lyrics, Fullbright, Zoom, No Block Rotation, Realistic Water, Waving Foliage, Wet Ground, Snow Ground, Walk Style, Pets, Crypto Pets, Emotes, Idle Emote, Yart, TimeChanger, Animations, ViewModel, GUI Animation, 3D UI, World Menu, Line Glyphs, Pearl Particles, Sky Shader, CustomSky, Sword Models, Player Trail, HitFX, KillFX, Item Physic, EchoHand, Flame Hands, Hit Sounds, Player Model, Skin Changer, Menu Background, Capes, JumpFX, Block Overlay, SelfVisuals, WorldColor, Motion Blur, Ambient Particles, Astral Weapon Trails, Celestial Weather, Fog, CustomCrosshair, Click Pulse, HUD, Stretched Res, China Hat, Wings, Headless Korblox, Hide Armour, the module named after the client, Freelook, TNT Timer, Trajectories, Crystal View, Custom Chat. The port does not need Legit mode itself (it only ships visual modules).

Builds: 26.3 registers 195 modules (plus the hidden Prism toggle); 1.21.11 has the same set plus "Prime Chunk Finder" (Base Finding, excluded). No module has a default keybind; all start unbound. The only default keys are the ClickUI key (Right Shift) and per-module extra keys listed in 1.2.

### 3.2 Inventory

Settings column: "3.3" / "3.4" / "3.5" = the module's subsection below lists every setting; "3.6" = UNSURE notes; "-" = not documented (excluded). Category is the code category; Tab is what the GUI shows. Key = default module keybind.

| # | Module (GUI name) | 26.3 / 1.21.11 | Category | Tab | Description | Settings | Key | Verdict | Reason |
|---|---|---|---|---|---|---|---|---|---|
| 1 | Kill Aura (Aura) | `module/v6` / `module/h2` | COMBAT | Combat | Attacks entities near you | - | none | EXCLUDE | Combat |
| 2 | AntiKnockback | `module/vs` / `module/ho` | COMBAT | Combat | Cuts down knockback from hits and explosions | - | none | EXCLUDE | Combat |
| 3 | Backtrack | `module/vl` / `module/hx` | COMBAT | Combat | Keeps players at an older position for a moment so you can still hit them | - | none | EXCLUDE | Combat |
| 4 | Criticals | `module/v0` / `module/h0` | COMBAT | Combat | Helps you time jumps so your hits crit | - | none | EXCLUDE | Combat |
| 5 | AutoTotem | `module/v8` / `module/h5` | COMBAT | Combat | Puts a totem in your offhand automatically | - | none | EXCLUDE | Combat |
| 6 | Hover Totem (HoverTotem) | `module/v2` / `module/hh` | COMBAT | Combat | Moves the totem you hover over into your offhand or a hotbar slot you pick | - | none | EXCLUDE | Combat |
| 7 | Auto Mace (Mace) | `module/v4` / `module/h4` | COMBAT | Combat | Switches to your mace for smash hits. It can also help you land smashes and use Silent Aim | - | none | EXCLUDE | Combat |
| 8 | Elytra Mace | `module/vt` / `module/h9` | COMBAT | Combat | Flies up on your elytra, drops onto the nearest enemy and smashes them with your mace, then flies back up and repeats until they die | - | none | EXCLUDE | Combat |
| 9 | Lunge Swap | `module/vr` / `module/h6` | COMBAT | Combat | Press a key to swap to your Lunge spear and jab | - | none | EXCLUDE | Combat |
| 10 | Totem Hit | `module/vx` / `module/hd` | COMBAT | Combat | Swaps to your sword for a hit while you're holding a totem, then swaps back | - | none | EXCLUDE | Combat |
| 11 | Axe Shield Breaker (Shield Breaker) | `module/vv` / `module/hs` | COMBAT | Combat | When you hit a raised shield it swaps to your best axe for the hit, then back to your slot | - | none | EXCLUDE | Combat |
| 12 | Auto Rod (Rod Swap) | `module/vy` / `module/hq` | COMBAT | Combat | Kill Aura throws a rod from your hotbar at its target after a delay, then switches back to the weapon | - | none | EXCLUDE | Combat |
| 13 | Reach | `module/ve` / `module/hc` | COMBAT | Combat | Changes how far you can hit and reach blocks | - | none | EXCLUDE | Combat |
| 14 | Hitbox Expander (HitBoxes) | `module/vn` / `module/ha` | COMBAT | Combat | Makes other entities' hitboxes bigger for your crosshair. Your reach stays the same | - | none | EXCLUDE | Combat |
| 15 | TriggerBot | `module/vm` / `module/hz` | COMBAT | Combat | Attacks whatever you're aiming at | - | none | EXCLUDE | Combat |
| 16 | AutoClicker | `module/v9` / `module/hf` | COMBAT | Combat | Clicks attack and use for you at the speed you set | - | none | EXCLUDE | Combat |
| 17 | AutoCrystal | `module/vq` / `module/hy` | COMBAT | Combat | Places and breaks end crystals for you | - | none | EXCLUDE | Combat |
| 18 | Crystal Optimizer | `module/v_` / `module/he` | COMBAT | Combat | Removes crystals on your end as soon as you break them so you can place the next one faster | - | none | EXCLUDE | Combat |
| 19 | AnchorTap | `module/vz` / `module/hg` | COMBAT | Combat | Charges and blows up an anchor when you press use | - | none | EXCLUDE | Combat |
| 20 | Anchor Macro | `module/vo` / `module/h1` | COMBAT | Combat | Hold use on an anchor to charge it, then it switches to your totem slot | - | none | EXCLUDE | Combat |
| 21 | AutoAnchor | `module/vk` / `module/hj` | COMBAT | Combat | Places, charges and blows up respawn anchors for you | - | none | EXCLUDE | Combat |
| 22 | AutoCart | `module/vw` / `module/h_` | COMBAT | Combat | Shoots your drawn Flame bow into a TNT cart right after it's placed | - | none | EXCLUDE | Combat |
| 23 | Cart Refill | `module/vj` / `module/hi` | COMBAT | Combat | Moves TNT minecarts from your inventory into your hotbar | - | none | EXCLUDE | Combat |
| 24 | AntiTrap | `module/va` / `module/m` | COMBAT | Combat | Places end crystals next to you so people can't trap you | - | none | EXCLUDE | Combat |
| 25 | AutoWeb | `module/vi` / `module/hr` | COMBAT | Combat | Places cobwebs on the people you fight | - | none | EXCLUDE | Combat |
| 26 | AutoTrap | `module/vb` / `module/hm` | COMBAT | Combat | Traps people with smooth Legit aim or fast Blatant aim while you still look around freely | - | none | EXCLUDE | Combat |
| 27 | IgnoreEntity | `module/vu` / `module/hu` | COMBAT | Player | Lets you place blocks, crystals and fluids through entities | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 28 | Aim Assist | `module/v1` / `module/hw` | COMBAT | Combat | Gently pulls your aim toward targets while you're aiming | - | none | EXCLUDE | Combat |
| 29 | W Tap | `module/vg` / `module/ht` | COMBAT | Combat | Lets go of forward for a moment after a charged sprint hit | - | none | EXCLUDE | Combat |
| 30 | Fly | `module/dc` / `module/i9` | MOVEMENT | Movement | Lets you fly or slowly glide | - | none | EXCLUDE | Movement |
| 31 | Speed | `module/de` / `module/iq` | MOVEMENT | Movement | Makes you move faster | - | none | EXCLUDE | Movement |
| 32 | Grim Speed | `module/dt` / `module/ia` | MOVEMENT | Movement | Sprint jumps normally and adds an experimental speed boost when you bump into entities | - | none | EXCLUDE | Movement |
| 33 | Target Strafe | `module/dy` / `module/is` | MOVEMENT | Movement | Circles around Kill Aura's target for you | - | none | EXCLUDE | Movement |
| 34 | Scaffold | `module/d7` / `module/ic` | MOVEMENT | Movement | Places blocks under your feet as you walk. Your player visibly aims while you can still look around | - | none | EXCLUDE | Movement |
| 35 | Jesus | `module/d2` / `module/iu` | MOVEMENT | Movement | Lets you walk on water. Hold sneak to swim like normal | - | none | EXCLUDE | Movement |
| 36 | NoFall | `module/du` / `module/i6` | MOVEMENT | Movement | Tries to cut down fall damage | - | none | EXCLUDE | Movement |
| 37 | NoSlowdown | `module/d4` / `module/ik` | MOVEMENT | Movement | Stops items and blocks from slowing you down as much | - | none | EXCLUDE | Movement |
| 38 | InventoryMove | `module/dn` / `module/ih` | MOVEMENT | Movement | Keep walking and jumping while an inventory is open | - | none | EXCLUDE | Movement |
| 39 | No Jump Delay | `module/dr` / `module/i4` | MOVEMENT | Movement | Gets rid of the wait between jumps on the ground | - | none | EXCLUDE | Movement |
| 40 | Auto Sprint | `module/dq` / `module/i5` | MOVEMENT | Movement | Sprints for you so you don't have to hold the key | - | none | EXCLUDE | Movement |
| 41 | ElytraFly | `module/dl` / `module/ii` | MOVEMENT | Movement | Gives you control over elytra speed and flight | - | none | EXCLUDE | Movement |
| 42 | EntitySpeed | `module/d_` / `module/in` | MOVEMENT | Movement | Makes whatever you're riding go faster | - | none | EXCLUDE | Movement |
| 43 | Boat Fly | `module/d8` / `module/ix` | MOVEMENT | Movement | Flies your boat wherever you look. Jump goes up and sprint goes down | - | none | EXCLUDE | Movement |
| 44 | AirStuck | `module/ds` / `module/io` | MOVEMENT | Movement | Keeps you frozen in place | - | none | EXCLUDE | Movement |
| 45 | ElytraMotion | `module/d0` / `module/ie` | MOVEMENT | Movement | Keeps you close to your Kill Aura target while flying with elytra | - | none | EXCLUDE | Movement |
| 46 | ElytraHelper | `module/dj` / `module/i0` | MOVEMENT | Movement | Handles elytra takeoff and fireworks for you | - | none | EXCLUDE | Movement |
| 47 | Auto Pearl Catch | `module/d9` / `module/iy` | MOVEMENT | Movement | Throws a pearl and then a wind charge for it to hit, so you teleport in the air | - | none | EXCLUDE | Movement |
| 48 | Auto Elytra Swap | `module/dk` / `module/ij` | MOVEMENT | Movement | Puts on your elytra after a pearl catch and goes back to your chestplate when someone is in range | - | none | EXCLUDE | Movement |
| 49 | Wind Charge Hop | `module/dv` / `module/i7` | MOVEMENT | Movement | Throws a wind charge at the ground for a boost without turning your camera | - | none | EXCLUDE | Movement |
| 50 | Auto MLG | `module/dw` / `module/i_` | MOVEMENT | Movement | Places water under you right before you land from a big fall | - | none | EXCLUDE | Movement |
| 51 | Fullbright | `module/xs` / `module/_j` | RENDER | Visuals | Makes dark places bright | - | none | EXCLUDE | Brightens dark areas (reveals what darkness hides) |
| 52 | Zoom | `module/oc` / `module/w9` | RENDER | Visuals | Hold a key to zoom in. Scroll to change how far, and your mouse slows down so you can aim | 3.6 | none | UNSURE | Up to 16x magnification with reduced sensitivity |
| 53 | ESP | `module/xi` / `module/_3` | RENDER | Visuals | Lets you see entities through walls | - | none | EXCLUDE | Entities through walls |
| 54 | XRay | `module/o0` / `module/we` | RENDER | Visuals | Lets you see ores through blocks | - | none | EXCLUDE | Ores through blocks |
| 55 | No Block Rotation | `module/xy` / `module/_s` | RENDER | Cosmetics | Stops block textures from being randomly rotated | 3.3 | none | PORT | Uniform block texture rotation; removes information |
| 56 | Realistic Water | `sx` / `xs` | RENDER | Cosmetics | Gives water waves, reflections, refraction, darker deep spots and foam along the shore | 3.3 | none | PORT | Water material shader; drop the "Underwater" option (removes the underwater overlay) |
| 57 | Waving Foliage | `sr` / `xd` | RENDER | Cosmetics | Makes trees, grass, flowers and crops sway in the wind | 3.3 | none | PORT | Vertex sway of plants |
| 58 | Wet Ground | `sn` / `x8` | RENDER | Cosmetics | Wet looking dirt, shiny puddles and raindrop ripples on open ground | 3.3 | none | PORT | Puddles and reflections of what is on screen |
| 59 | Snow Ground | `so` / `xp` | RENDER | Cosmetics | Thick snow on the ground, drifts shaped by the wind and heavy snowfall | 3.3 | none | PORT | Snow cover, snowfall, footprints |
| 60 | Tracers | `module/oz` / `module/wo` | RENDER | Visuals | Draws lines to entities | - | none | EXCLUDE | Lines to entities |
| 61 | TNT Timer | `module/oo` / `module/wg` | RENDER | Visuals | Shows how long lit TNT and TNT minecarts have left before they explode | - | none | EXCLUDE | Fuse countdowns through walls |
| 62 | Trajectories | `module/ok` / `module/w_` | RENDER | Visuals | Shows where the projectile in your hand will fly and land | - | none | EXCLUDE | Projectile path prediction (aim aid) |
| 63 | Nametags | `module/xe` / `module/_q` | RENDER | Visuals | Shows names, health and gear above entities | - | none | EXCLUDE | Names, health and gear above entities (through walls) |
| 64 | NoWeather | `module/xv` / `module/_7` | RENDER | Visuals | Hides rain and snow | 3.6 | none | UNSURE | Hides rain/snow and rain darkening |
| 65 | Chams | `module/wx` / `module/pz` | RENDER | Visuals | Puts animated outlines, glow and colored surfaces on entities | - | none | EXCLUDE | Entity chams |
| 66 | Hand Chams | `module/xw` / `module/_f` | RENDER | Cosmetics | Puts animated gradient outlines, fill and glow on your hands and held items | 3.4 | none | UNSURE | Own first-person hands only, no advantage, but carries the excluded "chams" name |
| 67 | Crystal Chams | `sp` / `xb` | RENDER | Cosmetics | Change end crystal colors and motion, or swap them for Gem, Orb or Prism models | 3.6 | none | UNSURE | End-crystal opacity/size changes matter in crystal PvP |
| 68 | Crystal View | `module/w6` / `module/pv` | RENDER | Cosmetics | Shader end crystals with spawn and pop effects | 3.6 | none | UNSURE | "Through Walls" draws crystals over terrain; options strip combat feedback |
| 69 | Custom Chat | `module/w3` / `module/p8` | RENDER | Visuals | Stacks repeated messages, adds timestamps and entry animations, and restyles the chat | 3.3 | none | PORT | Chat restyle, timestamps, stacking |
| 70 | Walk Style | `s_` / `x4` | RENDER | Cosmetics | Walking animations where your knees and elbows actually bend | 3.4 | none | PORT | Bendable limbs on your own model |
| 71 | Emotes | `module/x1` / `module/_1` | RENDER | Cosmetics | Hold a key to pick an emote from a wheel, like in Fortnite | 3.4 | none | PORT | Local emote wheel and animations |
| 72 | Idle Emote | `module/x0` / `module/_e` | RENDER | Cosmetics | Plays an emote on loop when you stand still for a few seconds | 3.4 | none | PORT | Emote while idle |
| 73 | Yart | `module/o_` / `module/wn` | RENDER | Cosmetics | Press a key to hit a yart or a vape and blow out real smoke, even while you move | 3.6 | none | UNSURE | No advantage; smoking/vaping content with a screen effect |
| 74 | Pets | `sc` / `x_` | RENDER | Cosmetics | A little pet that follows you around and talks in speech bubbles. Only you can see it | 3.4 | none | PORT | Local companion |
| 75 | Crypto Pets | `s0` / `xk` | RENDER | Cosmetics | Crypto coins that spin around you | 3.4 | none | PORT | Orbiting coins |
| 76 | ItemESP | `module/xc` / `module/_9` | RENDER | Visuals | Highlights dropped items and XP orbs | - | none | EXCLUDE | Highlights items and XP through walls |
| 77 | TimeChanger | `module/o1` / `module/w1` | RENDER | Cosmetics | Changes the time of day on your screen | 3.3 | none | UNSURE | Client-side time; noon at night lights outdoor areas (visibility at night) |
| 78 | SwingAnimation (Animations) | `module/wr` / `module/p4` | VISUALS | Cosmetics | Change your swing animation and make held items spin | 3.4 | none | PORT | Swing animations; drop the "Only with aura" option |
| 79 | ViewModel | `module/o9` / `module/wy` | VISUALS | Cosmetics | Resize, move and rotate the item in each hand and change swing speed. You can drag the hands around while chat is open | 3.4 | none | PORT | First-person item placement |
| 80 | Removals | `module/xg` / `module/_2` | VISUALS | Visuals | Hides screen effects and mutes ambient sounds | - | none | EXCLUDE | Removes blindness/darkness/water/lava fog, pumpkin/fire overlays, camera clipping |
| 81 | Particle Remover | `module/xh` / `module/_d` | VISUALS | Visuals | Hides the particles you choose | 3.6 | none | UNSURE | Hides combat particles beyond the vanilla option |
| 82 | GUI Animation | `module/xk` / `module/__` | RENDER | Cosmetics | Adds animations to menus, chat, camera changes and chunks loading in | 3.3 | none | PORT | Menu/chat/tab/chunk animations |
| 83 | 3D UI | `module/ow` / `module/wf` | RENDER | Cosmetics | Over the shoulder third person with your inventory floating next to you in 3D | 3.3 | none | PORT | Over-the-shoulder view with the inventory in 3D while a container is open |
| 84 | 3D Click UI (World Menu) | `module/oj` / `module/w0` | RENDER | Cosmetics | Opens the ClickGUI on a panel in the world so you can keep playing | 3.5 | none | UNSURE | Click GUI on an in-world panel while playing; large 3D backport |
| 85 | Line Glyphs | `module/xr` / `module/_4` | VISUALS | Cosmetics | Draws animated sharp lines around you | 3.3 | none | PORT | Decorative lines around you |
| 86 | Pearl Particles | `module/xx` / `module/_z` | VISUALS | Cosmetics | Gives ender pearls a glowing trail | 3.6 | none | UNSURE | Trails every ender pearl within 128 blocks, not only yours |
| 87 | Sky Shader | `module/xf` / `module/_l` | VISUALS | Cosmetics | Adds animated sky effects | 3.3 | none | PORT | Animated sky shader styles; implementation must be re-authored |
| 88 | Sword Skins (Sword Models) | `module/ob` / `module/wr` | VISUALS | Cosmetics | Replaces your first-person sword with a knife or novelty model | 3.4 | none | PORT | First-person model swap; knife assets are not redistributable |
| 89 | StorageESP | `module/op` / `module/_p` | RENDER | Base Finding | Highlights chests and other storage blocks | - | none | EXCLUDE | Reveals hidden information (base finding) |
| 90 | BlockESP | `module/w7` / `module/pc` | RENDER | Base Finding | Highlights the blocks you choose through walls in loaded terrain | - | none | EXCLUDE | Reveals hidden information (base finding) |
| 91 | Player Trail | `module/os` / `module/wj` | VISUALS | Cosmetics | Leaves a fading trail and copies of your player behind you | 3.3 | none | PORT | Own trail/ghosts; drop the Entities and Projectiles toggles |
| 92 | HitFX | `module/x8` / `module/_x` | VISUALS | Cosmetics | Adds particles and rings when you hit something | 3.3 | none | PORT | Effects at your own hits; implementation must be re-authored |
| 93 | KillFX | `module/x2` / `module/_u` | VISUALS | Cosmetics | Plays a finisher effect when a player you hit dies | 3.3 | none | PORT | Finisher effect when a player you hit dies |
| 94 | Item Physic | `module/xt` / `module/_a` | VISUALS | Cosmetics | Dropped items lie flat on the ground, float in water and tumble through the air | 3.4 | none | PORT | Dropped-item presentation; implementation must be designed |
| 95 | Damage Markers | `module/xa` / `module/_m` | VISUALS | Visuals | Shows floating numbers for damage you deal and health you lose | - | none | EXCLUDE | Shows damage dealt to others (health info) |
| 96 | Spotify World Lyrics (WorldLyrics) | `module/ol` / `module/wi` | VISUALS | Cosmetics | Shows lyrics from Spotify, YouTube Music, Riff or Sonora near your crosshair. They follow you and type out letter by letter. The song title,... | 3.3 | none | PORT | Lyrics as world text; third-party lyrics web service and OS media sessions |
| 97 | Island Lyrics | `module/x_` / `module/_n` | RENDER | Visuals | Shows the current lyric from Spotify, YouTube Music, Riff or Sonora in a pill you can move. The song title, artist, album and length get sent to... | 3.3 | none | PORT | Lyrics HUD pill; same data as WorldLyrics |
| 98 | EchoHand | `module/xd` / `module/_w` | RENDER | Cosmetics | Leaves colored afterimages behind your hands and items in first person | 3.4 | none | PORT | First-person afterimages |
| 99 | Flame Hands | `module/xo` / `module/_g` | VISUALS | Cosmetics | Puts animated flames on your hands in first person | 3.4 | none | PORT | First-person particles; implementation must be designed |
| 100 | Hit Sounds | `module/xl` / `module/_i` | VISUALS | Cosmetics | Plays your own sounds when you hit something | 3.3 | none | PORT | Local hit sounds for your own hits |
| 101 | Player Model | `module/xm` / `module/_t` | VISUALS | Cosmetics | Shows a character model instead of your player | 3.4 | none | PORT | Character model replaces your body |
| 102 | Skin Changer | `module/x3` / `module/_8` | VISUALS | Cosmetics | Use a custom skin or copy someone's. Only you can see it | 3.4 | none | PORT | Local skin swap |
| 103 | Menu Background | `module/x4` / `module/_k` | VISUALS | Visuals | Use your own PNG or JPG as the main menu background | 3.5 | none | PORT | Local wallpaper for the main menu |
| 104 | Capes | `module/wv` / `module/p7` | VISUALS | Cosmetics | Wear any official cape, like the MineCon ones. Only you can see it | 3.4 | none | PORT | Local cape swap (downloads official cape art from Mojang) |
| 105 | JumpFX | `module/xn` / `module/_h` | VISUALS | Cosmetics | Adds glowing effects when you jump and land | 3.3 | none | PORT | Effects at your own jumps |
| 106 | Block Overlay | `module/we` / `module/pq` | VISUALS | Visuals | Highlight the block you aim at | 3.3 | none | PORT | Restyled outline of the block you target |
| 107 | TargetAura | `module/oi` / `module/w3` | VISUALS | Cosmetics | Adds a glow effect around your target | - | none | EXCLUDE | Marks your combat target (targeting aid) |
| 108 | SelfVisuals | `module/x6` / `module/_v` | VISUALS | Cosmetics | Adds colors and comets to your player | 3.4 | none | PORT | Materials on your own player; implementation must be designed |
| 109 | WorldColor | `module/o8` / `module/wx` | RENDER | Cosmetics | Changes the colors of the world | 3.6 | none | UNSURE | Exposure/Gamma/ambient tint can brighten past vanilla; PORT if clamped |
| 110 | Motion Blur | `module/x7` / `module/_c` | RENDER | Cosmetics | Adds motion blur when your camera moves | 3.3 | none | PORT | Post-process blur |
| 111 | Ambient Particles | `module/wu` / `module/p6` | VISUALS | Cosmetics | Puts sparkles and comets around you | 3.3 | none | PORT | Decorative sparkles/comets |
| 112 | Astral Weapon Trails | `module/w4` / `module/pk` | VISUALS | Cosmetics | Glowing trails that follow your sword or knife | 3.3 | none | PORT | Ribbons following your weapon |
| 113 | Celestial Weather | `module/wh` / `module/pd` | VISUALS | Cosmetics | Adds meteor showers, stardust and glowing rain and snow | 3.3 | none | PORT | Local meteor/stardust/glow-rain particles |
| 114 | Fog | `module/xb` / `module/_r` | VISUALS | Cosmetics | Adds soft fog in the distance without covering the sky | 3.3 | none | PORT | Adds distance fog only |
| 115 | TargetHUD | `module/od` / `module/ww` | RENDER | Visuals | Shows info about whoever you last fought | - | none | EXCLUDE | Shows the opponent's health and gear |
| 116 | Staff List | `module/x5` / `module/_b` | RENDER | Visuals | Lists staff by checking ranks and symbols in the tab list, plus anyone on your Staff Names list | - | none | EXCLUDE | Detects staff and vanish |
| 117 | CustomCrosshair | `module/wf` / `module/pl` | RENDER | Visuals | Change how your crosshair looks | 3.3 | none | PORT | Crosshair shape/color |
| 118 | Click Pulse | `module/wg` / `module/p2` | RENDER | Cosmetics | Shows a ring coming out of your crosshair when you click | 3.3 | none | PORT | Crosshair ring on click |
| 119 | Freelook | `module/xz` / `module/_o` | RENDER | Visuals | Lets you look around without turning your player | - | none | EXCLUDE | Look around without turning |
| 120 | HUD | `module/xj` / `module/_0` | RENDER | Visuals | Pick what info shows on your screen | 3.3 | none | PORT | Info vanilla already exposes; drop the server-specific staff-name field |
| 121 | CustomSky | `module/xp` / `module/pp` | VISUALS | Cosmetics | Swaps the sky for an animated custom one | 3.3 | none | PORT | Shader sky; clamp "Fog Distance" to <= 1 (above 1 thins fog) |
| 122 | Stretched Res | `module/oa` / `module/wm` | VISUALS | Visuals | Stretches the game view wider but leaves the HUD alone | 3.6 | none | UNSURE | Horizontal world stretch (perception change) |
| 123 | Hats (China Hat) | `module/wm` / `module/pt` | VISUALS | Cosmetics | Wear any combination of hats, from headbands and crowns to a Shakespeare bust | 3.4 | none | PORT | Head accessories; Roblox-derived meshes need a license decision |
| 124 | Wings | `module/oq` / `module/w5` | VISUALS | Cosmetics | Wear glowing wings or Ender Dragon wings | 3.4 | none | PORT | Back attachment |
| 125 | Headless Korblox | `module/x9` / `module/_y` | VISUALS | Cosmetics | Makes you headless and swaps a leg for the Korblox bone leg, like the Roblox combo | 3.4 | none | PORT | Hides head/leg, adds a bone leg |
| 126 | Hide Armour | `module/xq` / `module/_5` | RENDER | Cosmetics | Hides the armour players are wearing | 3.4 | none | PORT | Hides armor layers (removes information) |
| 127 | [ref] (module named after the client) | `module/xu` / `module/_6` | PLAYER | Misc | Copies someone's skin, cape and name on your screen only | - | none | EXCLUDE | Misc tab; copies another player's skin, cape and name (impersonation) |
| 128 | Boobs & Butt (Boobs) | `module/wy` / `module/ps` | RENDER | Cosmetics | Gives player models boobs and a butt using their own skin, and they jiggle | 3.6 | none | UNSURE | No advantage; sexualized body content |
| 129 | Name Changer | `module/w_` / `module/pn` | PLAYER | Misc | Shows any name you want instead of your username. Only you can see it | - | none | EXCLUDE | Misc tab; local name replacement, outside the ported areas |
| 130 | Fake Rank | `module/wk` / `module/p_` | PLAYER | Misc | Shows a fake server rank before your name, like Hypixel MVP++ or DonutSMP media. Only you can see it | - | none | EXCLUDE | Misc tab; fake rank display |
| 131 | Performance | `module/wt` / `module/pa` | PLAYER | Misc | Client effect quality settings always apply. Turn it on for smoother chunk updates and an optional FPS cap for recording | - | none | EXCLUDE | Misc tab; performance options, outside the ported areas |
| 132 | AutoTool | `module/wp` / `module/ip` | PLAYER | Player | Switches to the best tool in your hotbar while you mine | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 133 | Freecam | `module/w8` / `module/px` | PLAYER | Visuals | Lets your camera fly around on its own while your player stays put | - | none | EXCLUDE | Detached camera (sees what the player cannot) |
| 134 | SmoothCamera | `module/wn` / `module/ph` | PLAYER | Visuals | Smooths out your camera as you move | 3.3 | none | PORT | Camera position smoothing, no aim help |
| 135 | Fake Lag | `module/wo` / `module/pg` | PLAYER | Combat | Holds back your movement updates so you look laggy | - | none | EXCLUDE | Combat |
| 136 | AutoArmor | `module/dh` / `module/id` | PLAYER | Combat | Puts on better armor for you, only from the types you allow | - | none | EXCLUDE | Combat |
| 137 | AutoEat | `module/dg` / `module/i2` | PLAYER | Player | Eats food for you when you get hungry | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 138 | ChestStealer | `module/wb` / `module/pr` | PLAYER | Player | Grabs the items out of chests you open | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 139 | AutoRespawn | `module/d5` / `module/ib` | PLAYER | Player | Respawns you right away when you die | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 140 | AutoDisconnect | `module/dx` / `module/iz` | PLAYER | Player | Leaves the server when your health gets low | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 141 | InvCleaner | `module/wl` / `module/pi` | PLAYER | Player | Throws junk items out of your inventory | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 142 | MCFriend | `module/w0` / `module/pe` | PLAYER | Player | Middle click a player to add them as a friend | - | none | EXCLUDE | Friend list used by combat modules; not a visual module |
| 143 | AutoGap | `module/d3` / `module/i8` | PLAYER | Combat | Eats golden apples for you when your health drops | - | none | EXCLUDE | Combat |
| 144 | No Break Delay | `module/wc` / `module/p9` | PLAYER | Player | Gets rid of the wait between breaking blocks | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 145 | Fast Use | `module/wq` / `module/p5` | PLAYER | Player | Gets rid of the wait between using items | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 146 | Auto Drain | `module/dm` / `module/it` | PLAYER | Player | Picks up nearby still water with your empty buckets | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 147 | Stream Proof | `module/w2` / `module/pu` | PLAYER | Misc | Hides the client from OBS and Discord screen capture, but you can still see and use it. Needs Windows 10 2004 or newer, Linux on X11 or XWayland,... | - | none | EXCLUDE | Misc tab; hides the client from capture |
| 148 | Bass Booster | `module/wa` / `module/pm` | PLAYER | Misc | Adds more bass to game sounds and music | - | none | EXCLUDE | Misc tab; audio effect, outside the ported areas |
| 149 | [ref] Linux Terminal | `module/wj` / `module/p0` | PLAYER (class did not decompile; inferred) | Misc | Opens a fake Arch Linux terminal floating in front of you. Type fastfetch and press Enter. Escape lets you walk around it, click it to type again | - | none | EXCLUDE | Misc tab, outside the ported areas |
| 150 | Auto GG | `module/d6` / `module/iv` | PLAYER | Player | Sends a chat message or command of your choice when you kill a player | - | none | EXCLUDE | Chat automation |
| 151 | Waypoints | `ge` / `nh` | RENDER | Visuals | Save spots and see them marked in the world | 3.6 | none | UNSURE | Navigation beams visible through walls |
| 152 | [ref] Maparts | `s2` / `n0` | VISUALS | Visuals | Put your own image on any map by its ID. It gets scaled to 128x128 and only you can see it | 3.3 | none | PORT | Local image on a map item, only for you (rename the module) |
| 153 | MaceExploit | `module/v7` / `module/hk` | COMBAT | Combat | Fakes a fall of the height you set before mace hits without messing up your movement | - | none | EXCLUDE | Combat |
| 154 | Custom FOV | `module/w5` / `module/pb` | RENDER | Visuals | Changes your field of view | 3.6 | none | UNSURE | FOV up to 160, past vanilla 110 |
| 155 | Fake Player | `module/ws` / `module/pj` | PLAYER | Misc | Spawns a fake player on your end to test combat and effects on | - | none | EXCLUDE | Misc tab; fake entity for testing |
| 156 | Fake Friends | `module/wd` / `module/pw` | PLAYER | Misc | Spawns two fake friends beside you that follow you and copy your emotes | - | none | EXCLUDE | Misc tab; fake entities |
| 157 | Fake Girlfriend | `module/w1` / `module/p1` | PLAYER | Misc | Spawns a fake girlfriend who follows you around and keeps wanting to hug you | - | none | EXCLUDE | Misc tab; fake entity companion |
| 158 | Auto Reconnect | `module/df` / `module/il` | PLAYER | Player | Joins the server again if you get disconnected | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 159 | Fake Scoreboard | `module/ww` / `module/pf` | PLAYER | DonutSmp | Replaces the sidebar scoreboard with stats you set | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 160 | Fake FPS | `module/wi` / `module/p3` | PLAYER | Misc | Shows a fake FPS number on the HUD and F3 screen | - | none | EXCLUDE | Misc tab; fake FPS display |
| 161 | Crystal Tap | `module/vc` / `module/hn` | COMBAT | Combat | Hits your crystal the moment it shows up | - | none | EXCLUDE | Combat |
| 162 | Auto Area Miner | `sg` / `xq` | PLAYER (bot base class) | DonutSmp | Mines out everything between two corners from the top down using your 3x3 drill and a pickaxe | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 163 | Auto Elytra Pilot | `s7` / `xj` | PLAYER (bot base class) | DonutSmp | Flies you to an X Z spot on an elytra. It handles takeoff, landing, rockets and stops to mend | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 164 | Anchor Hunter | `si` / `xm` | PLAYER (bot base class) | DonutSmp | For DonutSMP. Uses /rtp to look for respawn anchors, then walks or digs to them and mines them | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 165 | Auto Builder | `s4` / `x7` | PLAYER (bot base class) | DonutSmp | Builds a .litematic or .schem file block by block and walks over to parts it can't reach. It can also mine one out | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 166 | SusChunkFinder | `module/da` / `module/hp` | - | Base Finding | Marks spots where players might have been, using growth and light clues | - | none | EXCLUDE | Reveals hidden information (base finding) |
| 167 | SpawnerFinder | `module/dp` / `module/hb` | - | Base Finding | Highlights loaded spawners and shows what mob they spawn | - | none | EXCLUDE | Reveals hidden information (base finding) |
| 168 | Base Finder | `module/v5` / `module/hl` | - | Base Finding | Looks through loaded blocks for signs of a base | - | none | EXCLUDE | Reveals hidden information (base finding) |
| 169 | Auto Sell | `module/v3` / `module/hv` | PLAYER | Player | Sells the items you pick through the server's sell menu after checking it's the right menu | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 170 | Home Macro | `module/di` / `module/ir` | PLAYER | Player | Deletes a numbered home and sets it again a second later | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 171 | Order Dropper | `module/dz` / `module/i1` | PLAYER | DonutSmp | Empties your DonutSMP orders for one item by dropping the pages, or fills the shulkers you pick with them | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 172 | Light Debug | `module/dd` / `module/i3` | RENDER | Base Finding | Shows underground spots where block light is brighter than skylight | - | none | EXCLUDE | Reveals hidden information (base finding) |
| 173 | Motion Scanner | `module/d1` / `module/iw` | RENDER | Base Finding | Looks for weird skylight patterns below sea level | - | none | EXCLUDE | Reveals hidden information (base finding) |
| 174 | Holes ESP | `module/db` / `module/im` | RENDER | Base Finding | Finds closed off vertical shafts in loaded terrain | - | none | EXCLUDE | Reveals hidden information (base finding) |
| 175 | Air Place | `s6` / `xu` | PLAYER (bot base class) | Player | Places your held block where you aim, using nearby block faces to place against | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 176 | Printer | `sf` / `xx` | PLAYER | Player | Draw a flat pattern with your hotbar blocks and press Print to place it around you. Your camera never moves | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 177 | Auto Farm | `su` / `xe` | PLAYER (bot base class) | Player | Harvests grown crops around you as you walk through a farm | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 178 | Auto Tunnel | `s3` / `xw` | PLAYER (bot base class) | Player | Digs and walks a straight 1x1, 1x2 or 3x3 tunnel, even with a menu open | - | none | EXCLUDE | Automation / player assistance, outside the ported areas |
| 179 | FakePay | `module/wz` / `module/po` | PLAYER | DonutSmp | Shows fake /pay messages that only you can see | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 180 | Fake Spawner | `module/w9` / `module/py` | PLAYER | DonutSmp | Makes blocks look like spawners. Looting them buys the real items through /shop | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 181 | Spin Bot | `module/vh` / `module/h7` | COMBAT | Combat | Spins your player model on your screen only. Where you actually face and move doesn't change | - | none | EXCLUDE | Combat |
| 182 | Paper | `module/x$w` / `module/f$n` | PLAYER (casino rig base) | DonutSmp | Makes the table you pick look like it drew the higher item. Only on your screen | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 183 | 45/45/10 (45-45-10) | `module/x$g` / `module/f$v` | PLAYER (casino rig base) | DonutSmp | Makes the item you pick look like the winner on the 45/45/10 table. Only on your screen | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 184 | 50/50 (50-50) | `module/x$c` / `module/f$b` | PLAYER (casino rig base) | DonutSmp | Makes your pick look like the 50/50 winner without touching the real pull | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 185 | Blackjack | `module/x$z` / `module/f$y` | PLAYER (casino rig base) | DonutSmp | Counts every hand and sets up the dealer's draws to beat the best player | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 186 | Blackjack Force Only | `module/x$d` / `module/f$u` | PLAYER (casino rig base) | DonutSmp | Sets up the dispenser for the draw you want, but the server still decides what drops | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 187 | Even or Odd | `module/x$f` / `module/f$j` | PLAYER (casino rig base) | DonutSmp | Swaps the dealt map card for an even or odd one, whichever you picked | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 188 | Higher or Lower | `module/x$k` / `module/f$e` | PLAYER (casino rig base) | DonutSmp | Sets up the next card to be higher or lower than the reference card | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 189 | Baccarat | `module/x$l` / `module/f$w` | PLAYER (casino rig base) | DonutSmp | Counts the hands and lines up card values for the next draws | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 190 | Mexican Jack | `module/x$j` / `module/f$m` | PLAYER (casino rig base) | DonutSmp | Counts both hands and sets up the dealer's draws | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 191 | Russian Roulette | `module/x$p` / `module/f$o` | PLAYER (casino rig base) | DonutSmp | Shows the trigger item instead of the normal one when armed. Only on your screen | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 192 | Arrow Game | `module/x$n` / `module/f$r` | PLAYER (casino rig base) | DonutSmp | Makes the arrow dispenser and item frames show a win or a loss. Only on your screen | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 193 | Horse Racing | `module/x$b` / `module/f$x` | PLAYER (casino rig base) | DonutSmp | Makes the horse armor you pick look like the winner | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 194 | Armor Game | `module/x$e` / `module/f$s` | PLAYER (casino rig base) | DonutSmp | Makes the armor piece you pick look like the winner | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 195 | Fishing Game | `module/x$u` / `module/f$l` | PLAYER (casino rig base) | DonutSmp | Secretly casts a Lure 3 rod from your inventory any time you use a rod | - | none | EXCLUDE | Server-specific automation, fakes and rigs, outside the ported areas |
| 196 | Prism | `loader/pv$g` / `loader/ib$i` | RENDER | Visuals | Draws the signed Prism artwork on your HUD | - | none | EXCLUDE | Artwork downloaded from the reference client's server per account |

### 3.3 World, effect and HUD-style modules (PORT subsections)

Setting syntax in this subsection: Bool(default), Number(default, min..max, step), Mode(default; options), Color(default ARGB hex), Key(default GLFW code), Text(default); brackets after a setting are its visibility condition. "F:" names the implementation class from the streamed feature groups (`loader/features/q*/`, captured into both trees), which the port re-implements locally. Every module holds `new <F>()` in the full build and a `Supplier` behind a marker resource (e.g. `/[ref]-visuals-streamed.marker`) in the streamed build; drop that indirection.

#### CustomSky (26.3 `xp`, 1.21.11 `pp`; F: 26.3 `q8.m1`, 1.21.11 `q8.om`)
What it does: replaces the overworld/end sky (sky disc, end sky, sunrise band, dark disc) with a procedural sky drawn on a camera-centered cube; optional vanilla sun, moon, stars and clouds on top; can recolor atmospheric fog to the sky's horizon.

Active only when: module running, the dimension's skybox type is OVERWORLD or END (`DimensionType` skybox enum, 1.21.11 `class_2874.class_12326`), and the camera is not in a fluid (`FogType.NONE`). If a style throws, that style is blacklisted until resource reload (F3+T) and the vanilla sky returns; log "Sky ... failed; using vanilla sky".

Hooks:
- `SkyRenderingMixin` -> `SkyRenderer` (1.21.11 `class_9975`). 26.3: `render(GpuBufferSlice, SkyRenderState)` HEAD decides and draws the custom sky into the sky render target, then `renderSkyDisc` and `renderEndSky` HEAD are cancelled when it drew. 1.21.11: the decision/draw happens at `renderSkyDisc` HEAD (`method_62302`, cancellable) and `renderEndSky` (`method_62312`).
- `extractRenderState` RETURN (1.21.11 `method_74926`): sets `SkyRenderState.starBrightness` = 0 when "Stars" off, else Star Brightness x rainBrightness.
- `renderSun` / `renderMoon` HEAD (1.21.11 `method_62303` / `method_62304`): cancelled unless "Show Vanilla Sun/Moon".
- `renderDarkDisc` and `renderSunriseAndSunset` HEAD (1.21.11 `method_62305`, `method_62306`): cancelled while the custom sky is active.
- `renderSunMoonAndStars` HEAD (1.21.11 `method_62307`): cancelled only by Sky Shader.
- `close` HEAD: releases GPU resources.
- Clouds: 26.3 `[ref]CloudRendererMixin` -> `CloudRenderer.render(RenderPass, RenderPipeline)` HEAD cancel unless "Clouds"; 1.21.11 `CloudRendererMixin` -> `LevelRenderer` `method_62204` (adds the clouds pass) for CustomSky and `[ref]CloudRendererMixin` -> `CloudRenderer.render` (`class_9955.method_62168`) for Sky Shader.
- `FogRendererMixin` -> `AtmosphericFogEnvironment` (1.21.11 `class_11398`): `setupFog` RETURN multiplies `environmentalStart/End`, `renderDistanceStart/End`, `skyEnd`, `cloudEnd` by "Fog Distance"; `getBaseColor` RETURN returns the horizon color when "Match Fog" is on.
- `VisualFrameMixin` render HEAD -> frame start (`xp.W()` / `pp.z()`).

Rendering: pipeline built by F `q8.n6.b(name, samplers...)`: location `NS:sky/<name>`, vertex shader `NS:sky/dome`, fragment `NS:sky/<name>`, vertex format POSITION, mode TRIANGLES, no depth test, no depth write, no cull, no blend; uniform blocks `SkyPalette` (160-byte std140 UBO), `DynamicTransforms`, `Projection`. Mesh: 36-vertex unit cube (8 corners, 6 faces) uploaded once ("[ref] sky cube"). `dome.vsh` projects the direction with w = 0 (view-bob translation ignored, bob/hurt rotation kept) and pins depth to the far plane (26.3 uses reversed depth, z = 0; a standard-depth target needs z = w).
Styles (Mode "Sky Style"):
- Nebula (default; renderer `wu`, shader `sky/nebula.fsh`, sampler `NebulaClouds` = `RES/textures/sky/nebula/nebula_clouds.png`, 1254x1254, LINEAR). UBO: Zenith, Horizon, Parameters(x = animation time, z = star brightness), Nebula(exposure, saturation, cloud intensity, star density), Motion(integrated drift seconds, integrated rotation radians), Flow(flow on/off, deformation strength, pattern scale), CloudTint. Triplanar mirrored cloud sampling, procedural star cells (185 per unit), horizon blend with smoothstep(-0.22, 0.12, dir.y).
- Ocean (renderer `w7`, shader `sky/caustics.fsh`, includes `NS:sky_common.glsl`): caustic light cells; Primary = Ocean Base Color, Secondary = Ocean Highlight Color, Effect = (Caustic Scale, Caustic Intensity, Caustic Distortion).
- Israel Flag (renderer `wl`, shader `sky/israel_flag.fsh`): UBO `FlagParameters`(rotation, exposure, horizon blend). National-flag content: a product decision whether to keep it.
Palette (record `o0(zenith, horizon)`): Nebula zenith = 0xFF080413, horizon = 0xFF171025, both passed through saturation/brightness adjust (luma-preserving mix by Nebula Saturation, scaled by Nebula Brightness); Ocean = Ocean Base Color for both; Flag = white.
Time integration: per-frame dt clamped to 0..0.1 s; `Z += dt * AnimationSpeed`, rotation `h += dt * radians(RotationSpeed)` mod 2 pi (Nebula uses its own speed and rotation settings).

Settings: Sky Style Mode(Nebula; Nebula, Ocean, Israel Flag); Animation Speed Number(0.5, 0..2, 0.1) [Ocean]; Stars Bool(true) [Nebula]; Star Brightness Number(0.65, 0..1, 0.05); Clouds Bool(false); Match Fog Bool(true); Fog Distance Number(1.0, 0.1..10, 0.1); Nebula Brightness Number(1.0, 0.2..2, 0.05); Nebula Saturation Number(0.9, 0..1.5, 0.05); Nebula Intensity Number(0.85, 0..1.5, 0.05); Nebula Animation Speed Number(1.0, 0..3, 0.1); Nebula Motion Mode(Flow; Flow, Classic); Nebula Flow Strength Number(0.35, 0..1, 0.05) [Flow]; Nebula Scale Number(1.0, 0.5..2, 0.05); Nebula Color Color(0xFFFFFFFF); Star Density Number(0.45, 0..1, 0.05); Nebula Rotation Speed Number(0.02, 0..0.15, 0.01); Show Vanilla Sun Bool(false); Show Vanilla Moon Bool(false); Horizon Blend Bool(true) [not Nebula]; Exposure Number(1.0, 0.25..2, 0.05) [not Nebula]; Rotation Speed Number(0.02, -0.2..0.2, 0.01) [not Nebula]; Sky Quality Mode(High; Low, Medium, High, Ultra) [Ocean]; Caustic Scale Number(5.0, 2..10, 0.25); Caustic Intensity Number(0.65, 0..1.5, 0.05); Caustic Distortion Number(0.8, 0..2, 0.1); Ocean Base Color Color(0xFF022B4F); Ocean Highlight Color Color(0xFF46DCDD). Brackets = visibility condition. The GUI groups them as Nebula/Ocean appearance, sky globals, stars/vanilla celestials, fog.
Assets: `RES/shaders/sky/dome.vsh`, `sky/nebula.fsh`, `sky/caustics.fsh`, `sky/israel_flag.fsh`, `RES/shaders/include/sky_common.glsl`, `RES/textures/sky/nebula/nebula_clouds.png` (`sky/nebula.vsh` duplicates `dome.vsh` and is not referenced by code; the menu's nebula uses `post/fullscreen` + `menu/nebula.fsh`). The uniform and helper names in these shaders start with the forbidden word (`[ref]TimeResolution` etc. in the `[ref]/` shaders): rename when copying.

#### Sky Shader (26.3 `xf`, 1.21.11 `_l`; F: 26.3 `q8.jy`, 1.21.11 `q8.wh` - NOT captured in either tree)
What it does: draws one of 16 animated full-sky shaders over the sky stage; terrain then covers it. Suppresses vanilla sun/moon/stars, dark disc, sunrise band and clouds after its first successful frame. CustomSky takes precedence (Sky Shader suspends itself while CustomSky is operational; log "CustomSky is enabled; [ref] sky is suspended"). Same activation conditions as CustomSky (overworld/end skybox, camera not in fluid).
Hooks: the same `SkyRenderingMixin` / cloud mixins as CustomSky (it is the fallback branch of the same checks); `FogRendererMixin.getBaseColor` returns the Sky Shader horizon color (`iq.horizon(style, color, intensity)`) when CustomSky is off; frame start in `VisualFrameMixin`.
Feature interface (`SRC121/loader/iq`): `clear()`, `suspend()`, `available(style)`, `render(RenderTarget, style, module)`, `horizon(style, argb, intensity)`. The implementation is missing from both captures, so the port rebuilds it: a full-screen pass using `q8.n6.b("[ref]/<style>")`, which (for names under the `[ref]/` prefix) selects vertex shader `NS:[ref]/fullscreen` and TRANSLUCENT blending and no DynamicTransforms/Projection blocks. `fullscreen.vsh` draws one oversized triangle and rebuilds the view ray from the camera yaw/pitch/FOV in the UBO.
UBO `SkyPalette` as declared by every `[ref]/*.fsh`: TimeResolution(time, width, height), ColorAlpha(rgb tint, alpha), Motion(speed, scale, intensity), Camera(yaw, pitch, fov), six unused vec4. Map: time = elapsed x Speed, color = theme accent (`n3.p`) or Custom Color, alpha = Alpha (forced 1.0 for the "core" styles), scale = Scale, intensity = Intensity.
Styles -> shader file (lowercase, spaces to underscores): Water, Caustic, Nebula, Aurora, Starfall, BlackHole, Plasma, Voronoi, Core Caustic (default), Core Nebula, Sunset, Thunderstorm, Volcano, Sandstorm, Christmas -> `RES/shaders/[ref]/<name>.fsh`. "Core" styles (Core Caustic, Core Nebula, Sunset, Thunderstorm, Volcano, Sandstorm, Christmas) ignore Intensity/Alpha. The horizon color for fog has to be re-derived (sample the shader's horizon band, or use the tint).
Settings: Mode(Core Caustic; list above); Speed Number(1.2, 0.1..5, 0.1); Scale Number(5.0, 1..20, 0.5) [not core, not BlackHole]; Intensity Number(0.01, 0.001..0.05, 0.001) [not core]; Alpha Number(1.0, 0.3..1, 0.05) [not core]; Theme Color Bool(true); Custom Color Color(0xFFFFFFFF) [Theme Color off]; Lightning Rate Number(1.0, 0.25..3, 0.05) [Thunderstorm, Volcano].
Assets: `RES/shaders/[ref]/fullscreen.vsh` and the 16 `.fsh` files (11 carry "Adapted from a CC0 shader"); `pearl.fsh` + `pearl_bloom.png` in the same folder belong to another effect.

#### Celestial Weather (26.3 `wh`, 1.21.11 `pd`; local code, no feature class)
What it does: a local particle "weather" field around the camera: Meteor Shower (meteors with tails, optional surface impacts), Stardust (floating dust), Astral Rain (glowing drops), Glowing Snow. Purely client-side; does not touch real weather.
Hooks: none of its own; implements the world-effect interface (`ah`/`qc`) and is driven by the orchestrator; simulation in the world-field class (`z6` in 1.21.11: up to 256 flights, 1024 sprites, at most 4 terrain queries per tick, frustum culled). Surface impacts query the heightmap (`Heightmap.Types` MOTION_BLOCKING family, `class_2902.class_2903`). "Indoors: Fade" fades out when the camera is sheltered (sky exposure check, logged "doorway fade"). "Dimension Filter: Overworld" limits it to the overworld skybox.
Rendering: sprites and ribbons through the world FX context (`sd`/`y1`), optional bloom through the shared glow pass. Colors: theme palette or Color / Secondary Color.
Settings: Style Mode(Meteor Shower; Meteor Shower, Stardust, Astral Rain, Glowing Snow); Density Number(1.0, 0.1..4, 0.1); Speed Number(1.0, 0..3, 0.1); Size Number(1.0, 0.4..2.5, 0.1); Theme Colors Bool(true); Color Color(0xFFD8EAFF); Secondary Color Color(0xFFA38BFF); Bloom Bool(true); Radius Number(28, 8..48, 1); Wind Strength Number(0.8, 0..6, 0.1); Surface Impacts Bool(true); Render Distance Number(80, 24..128, 4); Dimension Filter Mode(Overworld; Overworld, All); Indoors Mode(Fade; Fade, Allow).
Assets: particle sheets in `RES/textures/particles/` via the shared sprite renderer.

#### Fog (26.3 `xb`, 1.21.11 `_r`)
What it does: adds a height-aware distance fog as a post pass (never removes fog). Valleys and the sea stay hazy, high ground rises out; optional warm sun glow; a low band over the horizon only.
Hooks: `FogRendererMixin.setupFog` RETURN: "Clear Sky" raises `skyEnd` to at least 512 (keeps vanilla fog from climbing up the sky dome). The pass itself runs from the distance-fog renderer (`bn`/`_p`): drawn once before translucent terrain using the opaque depth (so things behind glass, water and ice are fogged) and once after translucent surfaces by their own depth ("before translucent terrain, then translucent surfaces by their own depth"); it copies the depth before translucent terrain into an `OpaqueDepth` texture. Paused when an Iris shader pack is in use (reflection on `net.irisshaders.iris.api.v0.IrisApi.getInstance().isShaderPackInUse()`), and when Iris is present without that API.
Shader `RES/shaders/post/distance_fog.fsh` with `post/fullscreen.vsh` (gl_VertexID triangle), samplers `Depth`, `OpaqueDepth`, UBO `DistanceFog { mat4 InverseViewProjection; vec4 Camera (height above sea level, 1/fog height, depth-is-zero-to-one flag, translucent step flag); vec4 Range (start, end, density, sin(sky band height)); vec4 Tint (rgb, sun glow); vec4 Sun (direction, visibility) }`. Fog shape t = clamp((dist - start)/(end - start)), shape = (1 - e^(-3 t^2))/(1 - e^-3), times mean height density (full below sea level, exp(-h/height) above); sky pixels (depth 0 in reversed-Z) get only the band `density x (1 - smoothstep(0, sinBand, dir.y))`; sun glow `pow(facing, 6) x 0.55 + pow(facing, 48) x 0.45`; interleaved-gradient-noise dither. Output is blended as (color, alpha = fog).
"Fade Underground" uses the camera's sky light; "Color: Sky" uses the native fog color (which CustomSky / Sky Shader may override).
Settings: Start Distance Number(0, 0..256, 4); End Distance Number(48, 16..1024, 8); Height Number(256, 8..256, 4); Sun Glow Number(0.45, 0..1, 0.05); Color Mode(Sky; Sky, Custom); Custom Color Color(0xFFB9C7D9) [Custom]; Sky Height Number(30, 0..30, 1) degrees; Clear Sky Bool(true); Fade Underground Bool(true); Dimension Filter Mode(Overworld; Overworld, All).

#### TimeChanger (26.3 `o1`, 1.21.11 `w1`; F: `q9.w` / `q9.v`) - UNSURE, see 3.6
What it does: overrides the client's overworld time of day; the server clock is untouched. Transform: `floorDiv(serverTicks, 24000) x 24000 + floorMod(setting, 24000)` (keeps the day count so moon phase stays server-driven).
Hooks: 26.3 `port263/ClockManagerMixin263` -> `ClientClockManager.getInstance(Holder<WorldClock>)` RETURN marks the instance for `WorldClocks.OVERWORLD`; `port263/ClockInstanceMixin263` -> `ClientClockManager$ClientClockInstance.totalTicks()` RETURN replaces the value for the marked instance (26.3 world-clock API). 1.21.11 `WorldTimeMixin` -> `Level.getDayTime()` (`class_1937.method_8532`) RETURN, only when `this instanceof ClientLevel` (`class_638`).
Extra entrypoint `TimeChangerThinPilot` (fabric.mod.json client entrypoint): registers the client command `/[ref]time` (toggle) and `/[ref]time <ticks>` (0..24000, multiples of 500; replies "TimeChanger enabled.", "TimeChanger time set to N.", error "Choose a time in steps of 500 ticks."). Port the command under the new client's own name.
Settings: Time Number(6000, 0..24000, 500) "Local clock: 6000 is noon, 18000 is midnight".

#### Motion Blur (26.3 `x7`, 1.21.11 `_c`; F: `q8.b6` / `q8.p`)
What it does: post-process motion blur before the GUI (hand excluded).
Hooks: `VisualFrameMixin` "before GuiRenderer.render()" -> `x7.b()` / `_c.m()`.
Modes: Smooth = camera-rotation reprojection blur: a `Reproject` matrix built from the previous and current yaw/pitch (rotateX(pitch) * rotateY(yaw + pi) of each, previous x transpose(current)), angular velocity smoothed with a 0.03 s time constant and clamped to 60; skips frames where the streak is below a pixel. Classic = history accumulation: `mix(current, history, Strength)` in `post/motion_accumulate.fsh`, then `post/motion_present.fsh`.
Shaders: `post/motion_blur.fsh` (samplers Source, Depth; UBO `MotionBlur { mat4 Reproject; vec4 Lens (tan(fov/2) x aspect, tan(fov/2), max length fraction, sample count); vec4 Pixel (1/w, 1/h, history weight, seed flag) }`), centered soft shutter weights 1 - 2t^2 with per-pixel jitter; samples Low 8, Medium 12, High 20; Max Length is a percent of the screen. The hand is detected as "depth written after the pre-hand depth clear" (reversed depth > 0), so the depth sampler must be the hand-pass depth.
Settings: Mode(Smooth; Smooth, Classic); Strength Number(0.5, 0.1..1, 0.05); Quality Mode(Medium; Low, Medium, High); Max Length Number(12, 2..25, 1).

#### Terrain material system (Realistic Water, Waving Foliage, Wet Ground, Snow Ground)
Shared machinery (1.21.11 names `s5` renderer, `n6` classifier, `yt`, `ql` Sodium bridge, `n5` volumetric water; 26.3 `km` classifier, `k_`, `mo`, `m8`, `ss`):
- Vertex tagging at chunk build time: `FoliageSectionMixin` wraps `ModelBlockRenderer.tesselateBlock` in `SectionCompiler.compile` (1.21.11 `class_9810.method_60904` wrapping `BlockRenderDispatcher.renderBatched`, `class_776.method_3355`) to set a per-block material context; `FoliageVertexMixin` `@ModifyVariable` on `BufferBuilder.addVertex(FFFIFFIIFFF)` (1.21.11 `class_287.method_23919`) rewrites the packed vertex color int to carry a sway weight/material id; `WaterTagMixin` wraps `FluidRenderer.tesselate` (1.21.11 `LiquidBlockRenderer`, `class_775.method_3347`) and rewrites the water vertex color (26.3 `vertex`; 1.21.11 `method_23072` color call) to carry a water kind/flow.
- Draw time: `port263/ChunkMaterialsMixin263` on the chunk draw paths (`DrawIndirect`, `DrawSeparate` `render`, after `RenderPass.setPipeline`) and 1.21.11 `ChunkMaterialsMixin` (`class_11532.method_72170`, wrapping `RenderPass.setPipeline`) swap in the material terrain pipelines `NS:pipeline/[ref]_material/<variant>` built from `RES/shaders/[ref]_material/terrain.vsh/fsh` (and `terrain_decode.vsh`), uniform block `[ref]Material { WindTime, Water, WaterFlags, Wet, Modes, Sun, Sky, Camera, Snow, ViewProjection, InverseViewProjection, SnowTrailInfo, SnowTrailBounds, SnowTracks[48] }`. 26.3's terrain shader imports 26.3-only includes (`terrainglobals.glsl`, `chunksection.glsl`, `MULTIDRAW_TERRAIN` with per-section `ChunkPosition`/`ChunkVisibility`).
- Full-screen passes from the same renderer (`post/fullscreen.vsh` + `[ref]_material/<pass>.fsh`, samplers `SceneColor`, `SceneDepth`): `wet_reflection.fsh` (puddle screen-space reflections), `underwater.fsh` (Realistic Water "Underwater"), `droplet_composite.fsh`; droplet meshes use `droplet_surface.vsh/fsh`. Includes: `RES/shaders/include/wet_ground.glsl`, `snow.glsl`, `snow_surface.glsl`.
- Sodium: with Sodium (no Iris pack), only Wet Ground and Snow Ground render, through a variant of Sodium's chunk program (`SodiumChunkMaterialsMixin`: 26.3 wraps `RenderSystem.getCompiledPipeline` inside `DefaultChunkRenderer.render`; 1.21.11 replaces `ShaderChunkRenderer.compileProgram` and deletes variants in `delete`; `SodiumShaderSourceMixin` patches `ShaderLoader.getShaderSource` with `[ref]_material/sodium_terrain.vsh/fsh` and the includes; `SodiumSnowMeshMixin` tags snow in Sodium's `BlockRenderer` `prepare`/`renderModel`/`bufferQuad`). Waves and foliage keep Sodium's output. With an Iris shader pack all terrain materials are disabled ("native terrain material hooks are unavailable"), snowfall still draws. If Sodium draws nothing through the hook for N frames the variant is dropped until resource reload.
- `VolumetricBlockMixin` -> `ClientLevel.sendBlockUpdated` HEAD (1.21.11 `class_638.method_8413`): feeds poured-water events to Realistic Water's Volumetric droplets (capacity-limited; real fluid still controls swimming).

Realistic Water (26.3 `sx`, 1.21.11 `xs`): waves, world reflections (SSR of on-screen pixels), refraction, darker deep water, shoreline foam, caustics on shallow beds; "Underwater" adds the `underwater.fsh` grade (distance capped at 48 blocks, attenuation exp(-(0.09, 0.025, 0.016) x d), tint (0.025, 0.11, 0.14), sun shafts) and cancels the vanilla underwater screen overlay through `WaterOverlayMixin` (`ScreenEffectRenderer.renderWater`, 1.21.11 `class_4603.method_23069`, HEAD cancel). Status text "Material fallback" when the renderer fell back. Settings: Intensity Number(100, 0..100, 5) %; Waves Number(60, 0..100, 5) %; World reflections Bool(true); Foam Bool(true); Caustics Bool(true); Underwater Bool(true) (port default false or drop, see verdict); Volumetric Bool(false).
Waving Foliage (26.3 `sr`, 1.21.11 `xd`): vertex sway for leaves/vines, natural trees bent from their planted base (log buildings stay still), and plants bent from their base; wind envelope with gusts. Settings: Leaves Bool(true); Trees Bool(true); Plants Bool(true); Strength Number(1.0, 0.2..3, 0.1); Speed Number(1.0, 0.2..3, 0.1); Gusts Number(60, 0..100, 5) %.
Wet Ground (26.3 `sn`, 1.21.11 `x8`): darker wet soil, puddles or a flooded reflective sheet on exposed ground (sky-exposed blocks), sky/world/sun reflections, raindrop ripple normals, wetter in rain. Settings: Style Mode(Puddles; Puddles, Flooded); Puddles Number(45, 0..100, 5) %; Wetness Number(50, 0..100, 5) %; Shine Number(70, 0..100, 5) %; World reflections Bool(true); Raindrops Bool(true); Wetter in rain Bool(true).
Snow Ground (26.3 `so`, 1.21.11 `xp`; F: `q8.l` / `q8.en` = sky-exposure/heightmap helper): snow cover on exposed ground and roofs with wind drifts (relief follows block corners), sparkle, its own local snowfall (cancels vanilla precipitation through `WeatherRenderingMixin` while active), footprints that refill after Trail Time (48 tracked points in the UBO). Settings: Snowfall Bool(true); Quality Mode(High; Low, Medium, High); Footsteps Bool(true); Coverage Number(100, 0..100, 5) %; Depth Number(75, 0..100, 5) %; Sparkle Number(30, 0..100, 5) %; Density Number(85, 0..100, 5) %; Wind Number(35, 0..100, 5) %; Radius Number(24, 12..40, 2); Trail Time Number(12, 2..30, 1) s.

#### No Block Rotation (26.3 `xy`, 1.21.11 `_s`)
`UniformBlockModelSeedMixin` -> `BlockBehaviour.BlockStateBase.getSeed(BlockPos)` HEAD (1.21.11 `class_4970.class_4971.method_26190`) returns the constant 42 while active, so random model/texture rotation is uniform. Needs a chunk rebuild on toggle (`LevelRenderer.allChanged()`). No settings. 1.8.9/1.12.2: the random rotation comes from `MathHelper.getPositionRandom(pos)` used in `BlockRendererDispatcher`/`BlockModelRenderer` (`getCoordinateRandom` in 1.8.9) when picking a weighted model variant; hook that to return a constant.

#### HitFX (26.3 `x8`, 1.21.11 `_x`; F: 26.3 `q8._7`, 1.21.11 `q8.oz` - NOT captured in either tree)
What it does: on each of your attacks on a living entity, emits a burst of world-space particles, an expanding impact ring (on the surface hit or airborne), optional streaks, optional soft "bloom" sprites, an optional screen pulse, and an optional tint on the hurt entity model. Can suppress the vanilla hit particles.
Hooks:
- `AttackVisualMixin` -> `MultiPlayerGameMode.attack(Player, Entity)` TAIL (1.21.11 `class_636.method_2918`): forwards a living target to the orchestrator (`r2.s(entity)` / `s`), which calls the module.
- `HitParticleMixin` -> `LocalPlayer.crit(Entity)` and `magicCrit(Entity)` HEAD cancel (1.21.11 `class_746.method_7277` / `method_7304`) when HitFX replaces the default emitter.
- `HitFxParticleMixin` -> `ParticleEngine.createParticle(ParticleOptions, x, y, z, dx, dy, dz)` HEAD (1.21.11 `class_702.method_3056`): returns null for SMOKE, LARGE_SMOKE, WHITE_SMOKE, CAMPFIRE_COSY_SMOKE, CAMPFIRE_SIGNAL_SMOKE, CRIT, ENCHANTED_HIT, DAMAGE_INDICATOR, SWEEP_ATTACK while the module's suppression flag is on (short window around your hits).
- `HitColorMixin` -> `LivingEntityRenderer.getModelTint(LivingEntityRenderState)` RETURN (1.21.11 `class_922.method_62484`): when `hasRedOverlay` and "Entity Hit Color", returns the module color instead of the red flash.
- "Screen Impact" feeds the WorldColor grade pass (`Impact` vec4 in `post/world_color.fsh`: chromatic offset and edge pulse), so it needs that pass even when WorldColor itself is off.
Emitter contract (`SRC121/loader/y5`): `emit(sprites, hitPos, ..., targetBox, ..., config)` and `emitImpact(sprites, pos, ..., config)` with config record `y5.b(preset, particleType, amount, size, life, maximum, distance, colorFrom, colorTo, bloom, particles, rings, ringSize, ringSpeed, thickness, hitTrails, ringFade, bloomCount, bloomSize, bloomLife, bloomSpread, bloomGravity, bloomFade, animatedColor)`. The implementation is missing, so presets have to be authored again from these parameters, using the world FX sprite sheets (`RES/textures/particles/hitfx.png` 1152x128 = 9 frames of 128, `bloom.png`, `effects.png`, `cash.png` for the Cash preset).
Settings: Preset Mode(Clean; Clean, Energy, Spark, Petal, Heavy, Cash, Bloom); Screen Impact Bool(false); Ring Thickness Number(0.045, 0.01..0.2, 0.005); Particle Type Mode(Star; Spark, Glow, Circle, Star, Triangle, Streak, Textured) [Clean only]; Amount Number(18, 1..100, 1); Size Number(0.08, 0.02..0.3, 0.01); Lifetime Number(0.8, 0.2..4, 0.1) s; Maximum Number(1000, 100..2000, 100); Distance Number(64, 8..128, 8); Theme Colors Bool(true); Color Color(theme `n3.p`); Gradient Color(theme `n3.X`); Bloom Bool(true); Particles Bool(true); Hit Rings Bool(true); Ring Size Number(0.8, 0.2..2, 0.1); Ring Speed Number(1.0, 0.5..3, 0.1); Entity Hit Color Bool(false); Hit Trails Bool(true); Ring Fade Number(0.7, 0.2..3, 0.1) s; Bloom Count Number(15, 3..30, 1); Bloom Size Number(0.25, 0.05..0.5, 0.01) blocks; Bloom Lifetime Number(1.5, 0.5..3, 0.1) s; Bloom Spread Number(0.08, 0.02..0.15, 0.01) blocks/tick; Bloom Gravity Number(0.015, 0.005..0.03, 0.001); Bloom Fade Speed Number(1.0, 0.3..2, 0.1); Bloom Color Animation Bool(false).

#### Hit Sounds (26.3 `xl`, 1.21.11 `_i`)
What it does: plays a chosen sound (optionally a second layered sound, random pitch, random pick) locally when you hit something; optionally mutes vanilla attack sounds.
Hooks: `AttackVisualMixin` `attack` HEAD -> module `A(target)` (only when the attacker is the local player); `HitSoundMixin` -> `SoundEngine.play(SoundInstance)` HEAD (1.21.11 `class_1140.method_4854`) returns `PlayResult.NOT_STARTED` for `entity.player.attack.strong/weak/crit/sweep/knockback/nodamage` while "Mute normal hit sounds" is on.
Playback: `SimpleSoundInstance` in the PLAYERS-volume path, gain = Volume (0..200 %, values above 100 % boost), pitch = Pitch +/- Pitch Random. Custom sounds are sound events `NS:hit.<key>` declared in `RES/sounds.json` (`hit.glass`, `hit.round_hit`, `hit.crisp_tick`, `hit.impact`, `hit.[ref]_anime`, `hit.[ref]_bladeball`, `hit.[ref]_chink`, `hit.[ref]_click`, `hit.[ref]_copperbell`, `hit.[ref]_crystal`, `hit.[ref]_glass1`, `hit.[ref]_glass2`, `hit.[ref]_metalbat`, `hit.[ref]_neverlose`, `hit.[ref]_punch`, `hit.[ref]_slice`, `hit.[ref]_tap`, `hit.[ref]_water`; files `RES/sounds/hit/*.ogg`); the rest are vanilla events.
Sound list (Mode "Sound", default "Attack Crit"): Attack Crit, Attack Strong, Attack Weak, Attack Sweep, Attack Knockback, Orb Pickup, Level Up, Totem Use, Anvil Land, Bell, Anime, Blade Ball, Chink, Click, Copper Bell, Crystal, Glass 1, Glass 2, Metal Bat, Neverlose, Punch, Slice, Tap, Water, Rust Headshot (= `hit.impact`), Glass, Round Hit, Crisp Tick. "Second Sound" has the same list with "None" first (default None).
Settings: Sound Mode(above); Volume Number(1.0, 0..2, 0.05) shown as %; Pitch Number(1.0, 0.5..2, 0.05); Mob Sounds Bool(true); Mute normal hit sounds Bool(true); Pitch Random Number(0, 0..1, 0.05); Only Players Bool(false); Only Crit Bool(false); Random Sound Bool(false); Second Sound Mode(None; ...).
License: see "Network calls / risks" (some hit sounds have no redistribution license).

#### Click Pulse (26.3 `wg`, 1.21.11 `p2`; F: `qa.z` / `qa.a`)
What it does: a ring that expands out of the crosshair on click.
Hooks: Fabric `HudElementRegistry` element `NS:clickpulse` anchored at the crosshair HUD element (`_d.G("crosshair")`); "On Hit" uses `AttackVisualMixin` `attack` HEAD; Left/Right use mouse button presses.
Drawing (`qa.a.draw`): a queue of pulse start times (oldest dropped past a cap); per pulse t = clamp(elapsed / Duration), radius eases from 3 physical pixels to Size with ease-out cubic `1 - (1 - t)^3`, alpha = base alpha x (1 - t)^2; the ring is drawn in physical-pixel space (scale 1/guiScale) as Thickness/2 concentric rounded-rect outlines 2 px apart with corner radius = half size (a circle), via the GUI rounded-outline helper (`zc.T` in 1.21.11).
Settings: Trigger Mode(Both; Both, Left, Right, On Hit); Size Number(14, 6..40, 1); Duration Number(350, 120..1000, 10) ms; Thickness Number(2, 2..8, 2) px; Theme Color Bool(true); Color Color(0xFFFFFFFF).

#### JumpFX (26.3 `xn`, 1.21.11 `_h`; F: `q8.k` / `q8.ow`, jump ring pipeline `q8.na`)
What it does: effects at your own jumps and/or landings (local player only; skipped while dead, spectating, in water or lava, climbing, riding, elytra gliding, ability-flying, or with Fly/Freecam on).
Hooks: `LivingEntityMixin` -> `LivingEntity.jumpFromGround()` HEAD/RETURN (1.21.11 `class_1309.method_6043`) observes the jump; landing is detected per tick; `ClientPlayNetworkHandlerMixin.setValuesFromPositionPacket` RETURN resets state after a server position correction.
Modes: Terrain (outlines the block shapes around the landing spot with a soft expanding wave, VoxelShape edges), Star of David (default), Ripple, Shockwave, Rune, Bloom, Corona, Vortex, Spectrum (shader rings: `RES/shaders/jump/jumpring.vsh/fsh`, uniform block `JumpParameters { vec4 JumpColorTime }`, compile-time `JUMP_STYLE` define per style, vertex format ENTITY with float payloads packed into UV1/UV2), and Cloud, End Rod, Crit, Flame, Soul Flame, Happy Villager (rings of vanilla particles, Radius and Points settings).
Settings: Mode(Star of David; list above); Trigger Mode(Land; Jump, Land, Both); Maximum Radius Number(1.0, 1..8, 0.25) blocks; Pulse Duration Number(1.0, 0.3..3, 0.05) s; Wave Width Number(0.9, 0.5..3, 0.05) [Terrain]; Outline Thickness Number(0.04, 0.005..0.08, 0.005); Color Theme Mode(Custom; Theme, White, Custom); Color Color(0xFF1800FF); Opacity Number(0.35, 0.05..1, 0.05); Glow Intensity Number(2.0, 0..2, 0.05); Circle Colour Color(0xFF6FC3FF); Circle Colour 2 Color(0xFFC77DFF); Circle Size Number(1.6, 0.5..6, 0.1); Circle Duration Number(0.9, 0.2..3, 0.1); Circle Through Walls Bool(false) (your own circles only); Radius Number(0.6, 0.1..3, 0.1); Points Number(16, 4..64, 1); Only Sprinting Bool(false).
License: the jump shaders are "second reference client" assets (see risks).

#### KillFX (26.3 `x2`, 1.21.11 `_u`; F: `q8.jc` / `q8.y`)
What it does: when a player you recently damaged dies (confirmed from server death events after observed server damage; never predicted; entity event 3 = death, event 35 = totem pop cancels the pending finisher), plays a finisher on the corpse; at most 4 at once; the original corpse is hidden while a finisher uses its skinned parts.
Hooks: `ClientPlayNetworkHandlerMixin` -> `handleDamageEvent` TAIL and `handleEntityEvent` TAIL (`ClientPacketListener`, 1.21.11 `class_634`); `KillFxCorpseMixin` -> `EntityRenderDispatcher.extractEntity` RETURN tags the victim's render state, and `EntityRenderDispatcher.submit(EntityRenderState, CameraRenderState, x, y, z, PoseStack, SubmitNodeCollector)` HEAD cancels drawing the tagged corpse (1.21.11 `class_898.method_72977` / `method_72976`). Finishers snapshot the victim's avatar render state (player model parts with skin) and animate the six parts.
Styles: Random (no immediate repeat), Execution (double helix, slices, pieces drop onto terrain), Singularity (collapsing star vortex then a ring of light), Soul Pyre (skin burns away, soul embers), Star of David (six skinned parts form two interlocking triangles facing you), Tung Tung (a towering "Tung Tung Sahur" model slams the victim; uses the Sahur pet mesh), Tung Tung Floss (Sahur jumps on the body and dances the Floss), Sakura (petal shockwave, sphere of petals, yin-yang seal), Shatter (frost, cracks, ice shards that melt), Rug Pull (a price chart pumps from $0 to $1,000, a red candle crashes, profit drops to -$67,000, a headline falls). Sounds: 22 vanilla `SoundEvents` as wind-up/finish cues at Volume.
Settings: Style Mode(Random; list above); Colors Mode(Style; Style, Theme, Custom); Primary Color Color(0xFF65DCFF) [Custom]; Secondary Color Color(0xFFFF80DD) [Custom]; Bloom Bool(true); Sound Bool(true); Volume Number(0.55, 0..1, 0.05) [Sound]; Render Distance Number(48, 8..64, 4).
Assets: `RES/models/pets/sahur/mesh.bin` + `albedo.png` (CC BY 4.0, `RES/models/pets/sahur/NOTICE.txt`), particle sheets; the cosmetics/emote document covers the mesh format.

#### Ambient Particles (26.3 `wu`, 1.21.11 `p6`)
What it does: sparkles that drift up and down around you plus small flying comets with ribbon tails. World effect (`ah`/`qc`), sprites + ribbons through `sd`/`y1`, optional bloom.
Settings: Style Mode(Both; Both, Sparkles, Comets); Theme Colors Bool(true); Color Color(0xFFE8D9FF); Tail Color Color(0xFF9854EA); Bloom Bool(true); Radius Number(12, 4..32, 1); Height Number(10, 2..24, 1); Density Number(160, 0..512, 1) sparkles/s (fills the region on enable); Lifetime Number(5, 1..8, 0.25) s; Speed Number(1.5, 0..6, 0.1); Vertical Travel Number(3, 0..8, 0.25); Sideways Travel Number(2.5, 0..8, 0.25); Motion Period Number(5, 1..12, 0.25) s; Maximum Particles Number(1536, 128..2048, 64); Size Number(0.05, 0.015..0.15, 0.005); Comet Count Number(12, 0..32, 1); Trail Length Number(0.8, 0.2..2, 0.1) s; Trail Width Number(0.025, 0.01..0.08, 0.005); Opacity Number(0.7, 0.1..1, 0.05).

#### Player Trail (26.3 `os`, 1.21.11 `wj`; F: `q8.mg` / `q8.x`, ghosts `q8.w2`, ribbon engine `zx`, curves `qs`)
What it does: ribbons that trail behind you (Ribbon, Glow, Comet, Helix, Stardust) or "Ghost Echo" frozen copies of your player model that fade out. Ribbon engine: 32 sources x 128 points; curves for alpha/width over lifetime; optional particles shed from the whole body.
Sources: "Player" (you), "Entities" (nearby living entities) and "Projectiles" (arrows and other projectiles; `Projectile`, 1.21.11 `class_1676`). Port only "Player" unless the other two are approved (verdict).
Ghost Echo: snapshots your avatar render state every Snapshot Interval, keeps up to Maximum Ghosts, re-submits each with the Ghost Style material (Original, Theme Tint, Custom Tint, Hologram, Silhouette) and Ghost Fade.
Settings: Style Mode(Ribbon; Ribbon, Glow, Comet, Ghost Echo, Helix, Stardust); Alpha Curve Mode(LINEAR; LINEAR, SMOOTH, FADE_IN_OUT, HOLD_FADE, QUICK_FADE); Width Curve Mode(TAPER_TAIL; CONSTANT, TAPER_TAIL, TAPER_BOTH, HEAD_HEAVY); Snapshot Interval Number(1.2, 0.1..4, 0.1) s; Ghost Lifetime Number(2.4, 0.3..8, 0.1) s; Maximum Ghosts Number(6, 1..12, 1); Ghost Opacity Number(0.45, 0.05..0.9, 0.05); Ghost Style Mode(Original; Original, Theme Tint, Custom Tint, Hologram, Silhouette); Ghost Fade Mode(Smooth; Smooth, Linear); Player Bool(true); Entities Bool(false); Projectiles Bool(true); Full Body Bool(true); Width Number(0.12, 0.02..0.6, 0.01); Lifetime Number(1.2, 0.2..5, 0.1) s; Bloom Bool(true); Smoothing Bool(true); Color Color(theme `n3.p`); Gradient Color(theme `n3.X`); Trail Particles Bool(true); Particle Density Number(1.0, 0.25..3, 0.05) per block.

#### Astral Weapon Trails (26.3 `w4`, 1.21.11 `pk`; blade capture 26.3 `se`/`mr`, 1.21.11 `sj`)
What it does: an energy ribbon that follows the blade of your held sword or knife during swings (both hands, first and third person), with sparks.
Capture: the blade line is taken from the item model's baked quads ("native sword layer and articulated knife blade capture", at most 128 samples kept; models with no usable blade quads keep ordinary rendering). Hook: 1.21.11 `HeldItemRendererMixin` -> `ItemInHandRenderer` (`class_759`) `renderItem` (`method_3233`) wrapping `ItemStackRenderState.submit` (`class_10444.method_65604`); 26.3 `FirstPersonHandsMixin263` (ItemInHandRenderer port) calling `se`/`mr`. History is cleared after a teleport.
Rendering: RenderTypes `NS:weapon_trail_body` (TRANSLUCENT) and `NS:weapon_trail_light` (LIGHTNING blend), LEQUAL depth, no depth write, no cull; optional bloom halo.
Settings: Style Mode(Astral; Astral, Prismatic, Void); Trail Duration Number(0.28, 0.1..0.7, 0.02) s; Width Number(0.65, 0.15..1, 0.05); Intensity Number(1.0, 0.2..2, 0.1); Theme Colors Bool(true); Primary Color Color(0xFF79DFFF); Secondary Color Color(0xFF747DFF); Bloom Bool(true); Sparks Bool(true); First Person Bool(true); Motion Smoothing Bool(true).

#### Line Glyphs (26.3 `xr`, 1.21.11 `_4`; F: `q8._m` / `q8.nn`)
Animated sharp line segments that grow around you (world effect, ribbons through `sd`/`y1`). Settings: Count Number(70, 10..200, 5); Slow Speed Bool(false); Color Mode(Theme; Theme, Rainbow, Single).

#### WorldLyrics (26.3 `ol`, 1.21.11 `wi`; F: `q8.mu` / `q8.w6`, world text pipeline `q8.e0`) and Island Lyrics (26.3 `x_`, 1.21.11 `_n`)
What they do: read the song playing in a desktop app, fetch time-synced lyrics, and show them. WorldLyrics: lyric lines (or single words) as world-space text near the crosshair that follow you and type in letter by letter, with a fading trail. Island Lyrics: a movable HUD pill with the current line, optional song/artist between lines, a spinning client logo on the left and equalizer bars on the right (layout and spring motion adapted from "Lyrics Cord 2.1.0" by polishtraps85, MIT). Both share one lyrics worker.
Media source (shared worker): Windows = WinRT `Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager` through JNA (26.3 `ka`, "Direct Windows media-session reader ready through JNA", needs `RoInitialize`); Linux = MPRIS on the D-Bus session bus (26.3 `k4`), falling back to the `playerctl` process; macOS = AppleScript to the Spotify app via `/usr/bin/osascript` (26.3 `z`; Spotify only, needs the Automation permission). Player filter: Spotify, YouTube Music, Riff, Sonora, Any Player.
Lyrics: HTTPS GET `https://lrclib.net/api/get?track_name=&artist_name=&album_name=&duration=` with fallback `.../api/search?track_name=...` (1.21.11 `yh`, `java.net.http.HttpClient`), title cleanup regexes (drops "(official video)", "- Topic" etc.), honors `Retry-After`/429; handles synced, plain-only and instrumental results. The request's User-Agent names the reference client and its domain: the port must send its own.
World text: pipelines `NS:world_text_<a>_<b>` with fragment shader `RES/shaders/world_text.fsh`, font `NS:world_semibold` (`RES/font/world_semibold.json` -> Inter SemiBold `semibold.ttf`, size 32, oversample 2); "Through Walls" draws without depth test.
WorldLyrics settings: Style Mode(Calm; Calm, Floating, Dreamy); Motion Mode(Pop; Pop, Wave, Fade); Density Number(16, 4..32, 1); Size Number(1.0, 0.5..2, 0.1); Color Color(0xFFF4EFFF); Gradient Bool(true); Glow Bool(true); Through Walls Bool(true); Player Mode(Spotify; Spotify, YouTube Music, Riff, Sonora, Any Player); Display Mode(Line; Line, Word); Timing Offset Number(0, -3..3, 0.05) s.
Island Lyrics settings: Player Mode(Spotify; same list); Display Mode(Line; Line, Word, Karaoke); Timing Offset Number(0, -3..3, 0.05) s; Lyric Color Color(0xFFECECEC); Show Song Bool(true); Logo Bool(true); Equalizer Bool(true). Position comes from the HUD editor.

#### GUI Animation (26.3 `xk`, 1.21.11 `__`)
What it does: entrance animation for container screens (with input remapped so clicks land where the animated slot is), hovered-item animation, player list slide in/out, chat messages easing into view (received, typed, and the client's search text), optional FOV and perspective-switch easing, optional chunk fade-in curve.
Hooks (26.3 / 1.21.11):
- `GuiContainerAnimationMixin` -> `Screen.init(II)` TAIL (open time), `Screen.extractBackground` HEAD/RETURN (1.21.11 `class_437.method_25423`, `method_25420` = renderBackground) to transform the backdrop and contents.
- `GuiContainerInputMixin` -> `MouseHandler.onButton` (mouseClicked/mouseReleased args), `handleAccumulatedMovement` (mouseDragged/mouseMoved), `onScroll` (mouseScrolled) `@ModifyArgs` to inverse-map pointer coordinates during the animation (1.21.11 `class_312.method_1601`, `method_55793`, `method_1598`).
- `GuiItemAnimationMixin` -> `AbstractContainerScreen.extractSlot` HEAD/RETURN (1.21.11 `class_465.method_2385` = renderSlot).
- `GuiTabAnimationMixin` -> 26.3 `Hud.extractTabList` / 1.21.11 `Gui` `method_55804`, `@ModifyExpressionValue` on `KeyMapping.isDown()` so the list keeps drawing while it slides out; `GuiTabTransformMixin` -> `PlayerTabOverlay.extractRenderState` / `render` HEAD/RETURN (1.21.11 `class_355.method_1919`) applies the slide.
- `GuiChatAnimationMixin` -> `ChatComponent$1.accept` wrapping `ChatGraphicsAccess.handleMessage(int, float, FormattedCharSequence)` (1.21.11 `class_338$1`, `class_338$class_12233.method_75807`) to offset/fade new lines (shared with Custom Chat's Animation).
- `EditBoxAnimationMixin` -> `EditBox.extractWidgetRenderState` / 1.21.11 `class_342.method_48579` (renderWidget): eases typed text.
- `CameraMixin` (see SmoothCamera) for Perspective Change (distance easing in `alignWithEntity`) and Camera Zoom (`calculateFov` RETURN).
- `GuiChunkAnimationMixin` -> `SectionRenderDispatcher$RenderSection.getVisibility` RETURN (1.21.11 `class_846$class_851.method_76298`), reshaping the section fade-in with the chosen curve when "Chunk Update" is off.
Settings: Player List Bool(true); Inventory Bool(true); Camera Zoom Bool(false); Chunk Update Bool(true); Perspective Change Bool(false); Chat Messages Bool(true); Items Bool(true); Chunk Animation Mode(Quart; Quart, Circ, Sine, Cubic); Duration Number(6, 2..10, 1) in tenths of a second, shown as "0.6 s" (internal name "Speed").

#### 3D UI (26.3 `ow`, 1.21.11 `wf`; F: `q8.jp` / `q8.o1`)
What it does: when the inventory (or every container) opens, the camera moves to an over-the-shoulder third person and the menu is drawn as a tilted 3D panel at one side of the screen; your model can turn (only you see it).
Hooks: `CameraMixin` (26.3 `Camera.update` HEAD and at `calculateFov`; 1.21.11 `class_4184.method_19321` HEAD/TAIL) for the camera pose and transition; 1.21.11 `Ui3DCameraMixin` (`GameRenderer.method_76295` HEAD); `GuiContainerAnimationMixin` for open/close; `Ui3DGuiMixin` hides the HUD when "Show HUD" is off (26.3 wraps `Hud.extractRenderState` inside `Gui.extractRenderState`; 1.21.11 `Gui.render` `class_329.method_1753` HEAD cancel); `Ui3DRenderStateMixin` -> `GuiRenderState.reset` and `traverse` (tags the elements that belong to the container screen; 1.21.11 `class_11246.method_70926`, `method_71074`); `Ui3DGuiRendererMixin` -> `GuiRenderer.addElementToMesh` wrapping `pipeline()`, `buildVertices(VertexConsumer)` and `scissorArea()` (1.21.11 `class_11228.method_71287`, `class_11244`) to project those elements' vertices through the 3D panel transform; `Ui3DScreenAccessor` reads `AbstractContainerScreen.leftPos/topPos/imageWidth/imageHeight`; `LivingEntityRendererMixin.extractRenderState` RETURN sets the local player's body yaw per Player Facing; `GuiContainerInputMixin` maps the mouse onto the tilted panel.
Settings: Screens Mode(Inventory; Inventory, All Containers); Side Mode(Right; Right, Left); Menu Angle Number(14, 0..45, 1) degrees; Menu Screen Height Number(76, 30..90, 1) %; Camera Distance Number(1.1, 0.6..4, 0.1); Camera Offset Number(0.5, 0..1.5, 0.05); Camera Height Number(0.1, -0.6..0.6, 0.05); Camera Pitch Number(3, -15..40, 1); Transition Number(320, 0..800, 10) ms; Dim Background Bool(false); Show HUD Bool(true); Player Facing Mode(Forward; Forward, Camera, Custom); Player Turn Number(180, -180..180, 5) [Custom].

#### Block Overlay (26.3 `we`, 1.21.11 `pq`; F: `q8.ja` / `q8.j`)
What it does: replaces the vanilla block outline with a glowing outline and optional fill that glides between targeted blocks. Only the block you are already targeting.
Hooks: Fabric `BeforeBlockOutline` (26.3 `LevelRenderEvents`, 1.21.11 `WorldRenderEvents.BEFORE_BLOCK_OUTLINE`) returns false to skip the vanilla outline; `AfterBlockOutlineExtraction` stores the selection shape in a render-state data key (`RenderStateDataKey`). Shapes: the targeted block's VoxelShape edges/boxes, cached; overly complex shapes keep the native outline.
Settings: Transition Number(240, 0..300, 10) ms (0 = instant); Color Mode Mode(Theme; Theme, Custom); Color Color(0xFFEAEAEA); Outline Thickness Number(0.015, 0.005..0.05, 0.005) blocks; Fill Bool(true).

#### CustomCrosshair (26.3 `wf`, 1.21.11 `pl`; F: `q8.bn` / `q8.f`)
What it does: replaces the crosshair with a vector shape, a user drawing, or an image; color, outline, spin, click spin.
Hooks: `CrosshairMixin` -> 26.3 `Hud.extractCrosshair` / 1.21.11 `Gui.renderCrosshair` (`class_329.method_1736`) HEAD cancel, then draws through a Fabric `HudElementRegistry` element `NS:customcrosshair` at the crosshair HUD anchor. The same mixin's `@ModifyExpressionValue` on `CameraType.isFirstPerson()` belongs to Freecam (not ported).
Styles: Star of David (default), 67, Draw Your Own, Cross, Dot, Heart, Star, Crown, Tung Tung (image; `RES/crosshair/crosshair.png`, 400x400). Legacy names "6-7" -> "67", "Custom Image" -> "Tung Tung". "Draw Your Own" stores the cells in the Text setting "Drawing" (default from the built-in drawing preset) and has an editor.
Settings: Style Mode(Star of David; list above); Drawing Text(default preset cells); Size Number(7, 2..24, 1) (radius, half the image width); Thickness Number(1, 1..5, 1); Theme Color Bool(true); Color Color(0xFF009BFF); Outline Bool(false); Spin Bool(true); Spin Speed Number(180, 30..720, 15) deg/s; Click Spin Bool(false); Click Spin Time Number(350, 100..1000, 25) ms.

#### Custom Chat (26.3 `w3`, 1.21.11 `p8`; F: `q8.bs` / `q8.nc`)
What it does: restyled chat (own layout, Inter font, panel/bubble/line backgrounds, rounded corners, accent bar), repeat stacking "[x2]", timestamps, entry animations, width/offset, 1000-message history.
Hooks (26.3 / 1.21.11 `ChatComponent` = `class_338`, `GuiMessage` = `class_303`):
- `CustomChatMixin`: `addMessage(Component, MessageSignature, GuiMessageTag)` around `addMessageToDisplayQueue` (arrival time, stacking; 1.21.11 `method_44811`/`method_1815`); `@ModifyConstant` 100 -> 1000 in `addMessageToQueue` and `addMessageToDisplayQueue` (`method_58744`, `method_1815`) for Longer History; `getWidth()` RETURN (`method_1811`); `getLineHeight` (`method_44752`) and the render line-spacing option read (26.3 `extractRenderState(ChatGraphicsAccess, int, int, DisplayMode)`, 1.21.11 `method_1805`) for Text Size / Line Height.
- `CustomChatLineMixin`: `ChatComponent$1.accept(GuiMessage.Line, int, float)` HEAD/RETURN brackets each line for backgrounds and animation.
- `[ref]ChatDisplayMixin`: `GuiMessage.splitLines` `@ModifyArg` on `ComponentRenderUtils.wrapComponents` (1.21.11 `method_75757`, `class_341.method_1850`): applies the name-replacement filter, then Custom Chat's decorations (timestamp prefix, "[xN]" suffix).
- `[ref]ChatRefreshMixin`: `ChatComponent.tick` HEAD (1.21.11 `method_45584`): re-wraps the history when the decoration fingerprint changes, keeping the scroll position.
- `GuiChatAnimationMixin`: entry animation (shared with GUI Animation).
Settings: Renderer Mode([ref]; [ref], Vanilla) (the first option is the client's own name: rename); Font Mode(Inter; Inter, Minecraft); Text Size Number(9, 6..14, 0.5) GUI px; Line Height Number(1.32, 1.1..1.8, 0.02); Background Mode(Panel; Panel, Bubbles, Lines, None); Background Opacity Number(0.45, 0..1, 0.05); Corner Radius Number(6, 0..14, 0.5); Border Bool(false); Accent Bar Bool(false); Anti Spam Bool(true); Spam Range Number(5, 1..20, 1); Timestamps Bool(false); Time Format Mode(HH:mm; HH:mm, HH:mm:ss, h:mm a); Animation Mode(Slide; Slide, Slide + Fade, Fade, None); Animation Speed Number(1.0, 0.3..3, 0.1); Width Number(0, 0..600, 10) (0 = Chat Width option); X Offset Number(0, 0..200, 1); Y Offset Number(0, -100..300, 1); Longer History Bool(true).

#### SmoothCamera (26.3 `wn`, 1.21.11 `ph`; F: `qa.p` / `qa.t`)
What it does: smooths the camera position following the player (third person; first person optional). Rotation is untouched.
Hooks: `CameraMixin` -> `Camera.alignWithEntity` after both `setPosition(...)` calls (the pivot injector; 1.21.11 `class_4184.method_19321` after `method_19327`/`method_19322`); "Reset On Perspective" clears the state on a perspective change.
Math (`qa.t.advance`): dt clamped to 0..0.05 s. Default mode: exponential lag per axis, `pos = target + (prev - target) x base^(dt x 60)` with separate horizontal/vertical bases. Smooth mode: horizontal follow capped at "Smooth Horizontal Speed" blocks/s with a 1-block leash; vertical uses a critically damped spring (smooth time `max(0.06, 0.42 / verticalSpeed)`, SmoothDamp-style polynomial), snapping when more than 6 blocks off.
Settings: Mode(Default; Default, Smooth); Enable First POV Bool(false); Reset On Perspective Bool(true); Smooth Horizontal Speed Number(2.2, 0.1..10, 0.1); Smooth Vertical Speed Number(1.4, 0.1..10, 0.1).

#### HUD (26.3 `xj`, 1.21.11 `_0`)
What it is: the switchboard for the client's HUD widgets; positions come from the HUD editor (`_8`) and layout registry (`_d`); widgets live in `z1` (keybinds, potions), `gx` (cooldowns, inventory, staff), `na` (TargetHUD, excluded) and others. Rendering belongs with the HUD/overlay section of the render utilities; listed here for the inventory.
Port: Watermark (with the new client's name), Module List (Card or Rows), Info Panel (coords, FPS, ping...), Keybinds, Potions, Armor, Speed graph, Inventory, Cooldowns, Keystrokes, the panel style toggles. Drop "Staff Names" (DonutSMP staff detection) and the retired Radar/Music Bar options.
Settings: HUD Font Mode(Inter; Inter, SF Pro, Minecraft) (maps to the font enum; no SF Pro binary ships, 11 px for TTF fonts, 9 px for Minecraft); Staff Names Text("") [drop]; Watermark Bool(true); Module List Bool(true); Info Panel Bool(true); Keybinds Bool(true); Potions Bool(false); Armor Bool(true); Speed Bool(false); Inventory Bool(false); Cooldowns Bool(false); Radar Bool(false) [retired]; Keystrokes Bool(false); Music Bar Bool(false) [retired]; Watermark User/IP/FPS/Time Bool(true each); Watermark Logo Side Mode(Left; Left, Right); Keybind Display Mode(Always; Always, Active Only); Cooldown Items Mode(Combat; Combat, All); Inventory Header Bool(true); Radar Range Number(47, 20..80, 5) [retired]; Radar Mobs Bool(false) [retired]; Keystrokes Mouse/Space/CPS Bool(true each); Keystrokes Arrows Bool(false); Keystrokes Padding Number(5, 1..10, 1); Keystrokes BG Alpha Number(150, 0..255, 5); Keystrokes Shadow Bool(true); Music Layout Mode(Bottom; Bottom, Compact); Music Progress Bool(true); Music Time Bool(true); Armor Layout Mode(Horizontal; Horizontal, Vertical); Armor Spacing Number(5, 0..20, 1); Armor Durability Mode(Percent; Off, Percent, Remaining); Armor Bars Bool(true); Armor Background Bool(false); Armor Empty Slots Bool(true); Armor Reverse Bool(false); Armor Held Items Bool(false); Armor Low Health Warning Bool(true); Armor Low Health Hearts Number(4, 0.5..10, 0.5); Speed Header Color(0xB3000000); Speed Background Color(0xB3000000); Speed Line Color(0xFFE3E7ED); Speed Card Background Bool(true); Blur Panels Bool(true); Light Sweep Bool(true); Panel Glow Bool(true); Module List Style Mode(Card; Card, Rows).

#### [ref] Maparts (26.3 `s2`, 1.21.11 `n0`; F: `q8.n` / `q8.e2`)
What it does: lets you assign a local image to a map id (per server or world); that map shows your picture (scaled to 128x128) only on your client; optional hiding of the map's decorations.
Hooks: `[ref]MapartTextureMixin` -> `MapTextureManager.prepareMapTexture(MapId, MapItemSavedData)` HEAD cancellable (1.21.11 `class_10093.method_62624`) returns the replacement texture id `NS:mapart/<scope>/<id>`; `[ref]MapartMarkersMixin` -> `MapRenderer.extractRenderState(MapId, MapItemSavedData, MapRenderState)` TAIL (1.21.11 `class_330.method_62230`) clears decorations when "Hide Markers".
Data: `maparts.json` in the client config folder, keyed `server:<address>` / `world:<name>` -> map id -> image path. Image choice via LWJGL TinyFileDialogs (`*.png *.jpg *.jpeg *.bmp *.gif *.tga`) or a typed path; failed loads retry after 30 s. "Map Colors" quantizes to the map palette (`MapColor`, 1.21.11 `class_3620`), optionally with dithering.
Settings: Style Mode(Full Color; Full Color, Map Colors); Dither Bool(true); Hide Markers Bool(true).
Display name: "[ref] Maparts" (contains the client name: rename).

### 3.4 Player cosmetics (PORT subsections)

Settings are listed as `Name` type default (range, step) "description". Types: Bool, Number (double), Mode (string, options), Color (ARGB int), Key (key code, -1 unbound), Text. Every module's own keybind defaults to unbound (-1). "Status" is the text the GUI shows under the module.

#### 3.4.1 Capes

What it does: replaces your own cape texture with one of 49 official Mojang capes. Only your client sees it.

Hooks:
- 26.3 `[ref]PlayerSkinMixin` on `AbstractClientPlayer.getSkin()` at RETURN; 1.21.11 `class_742.method_52814` (AbstractClientPlayer.getSkin) RETURN. The returned `PlayerSkin` passes through, in order: the appearance profile (`SRC/s9.i`), Skin Changer (`x3.h`), then Capes (`wv.M(uuid, skin)`). Capes acts only when the UUID equals the local player's and the module is runtime-active: it returns `new PlayerSkin(body, capeTexture, elytra = null, model, secure)`. Elytra null makes vanilla draw the elytra with the cape texture.
- `PlayerInfo.getSkin()` (1.21.11 `class_640.method_52810`) only gets the appearance-profile override, not Capes.
- Rendering is vanilla `CapeLayer`/`WingsLayer`; nothing custom.

Loading (`SRC/gl`, `SRC121/y6`): one `SkinTextureDownloader(proxy, textureManager, executor)` (lazily created); `downloadAndRegisterSkin(id = NS:capes/<hash>, path = <gameDir>/config/<NS>/capes/<hash>.png, url, legacyProcessing = false)`. Futures are cached by hash. On failure the cache file is deleted on a background executor (thread name `[ref]CapeCache`), and the hash is blocked for 30 s before a retry. The module retries automatically 30 s after a failure (`onTick` checks the deadline). Selecting a new cape bumps a generation counter so late completions of an older request are ignored.

Status strings: "Choose a cape", "Loading <label>...", "Could not load <label>. Retrying in 30 seconds", "<label>", "Original cape restored" (on disable).

Settings:
- `Cape` Mode default "MineCon 2011", searchable, options = the catalog below; GUI row label uses the catalog label; each option row draws an icon: the cape front (u 1, v 1, 10x16 from the 64x32 texture) at x+4, or a 10x16 fill 0x30FFFFFF while loading; the icon advances the row by 18 px.

Catalog (`SRC/g9`, `SRC121/ny`): name / label (if different) / texture hash:

| Name | Hash |
|---|---|
| MineCon 2011 | 953cac8b779fe41383e675ee2b86071a71658f2180f56fbce8aa315ea70e2ed6 |
| MineCon 2012 | a2e8d97ec79100e90a75d369d1b3ba81273c4f82bc1b737e934eed4a854be1b6 |
| MineCon 2013 | 153b1a0dfcbae953cdeb6f2c2bf6bf79943239b1372780da44bcbb29273131da |
| MineCon 2015 | b0cc08840700447322d953a02b965f1d65a13a603bf64b17c803c21446fe1635 |
| MineCon 2016 | e7dfea16dc83c97df01a12fabbd1216359c0cd0ea42f9999b6e97c584963e980 |
| Migrator | 2340c0e03dd24a11b15a8b33c2a7e9e32abb2051b2481d0ba7defd635ca7a933 |
| Vanilla | f9a76537647989f9a0b6d001e320dac591c359e9e61a31f4ce11c88f207f0ad4 |
| Cherry Blossom | afd553b39358a24edfe3b8a9a939fa5fa4faa4d9a9c3d6af8eafb377fa05c2bb |
| 15th Anniversary | cd9d82ab17fd92022dbd4a86cde4c382a7540e117fae7b9a2853658505a80625 |
| Purple Heart | cb40a92e32b57fd732a00fc325e7afb00a7ca74936ad50d8e860152e482cfbde |
| Followers / "Follower's" | 569b7f2a1d00d26f30efe3f9ab9ac817b1e6d35f4f3cfb0324ef2d328223d350 |
| MCC 15th Year | 56c35628fe1c4d59dd52561a3d03bfa4e1a76d397c8b9c476c2f77cb6aebb1df |
| Minecraft Experience | 7658c5025c77cfac7574aab3af94a46a8886e3b7722a895255fbf22ab8652434 |
| Mojang Office | 5c29410057e32abec02d870ecb52ec25fb45ea81e785a7854ae8429d7236ca26 |
| Founders / "Founder's" | 99aba02ef05ec6aa4d42db8ee43796d6cd50e4b2954ab29f0caeb85f96bf52a1 |
| Pan | 28de4a81688ad18b49e735a273e086c18f1e3966956123ccb574034c06f5d336 |
| Common | 5ec930cdd2629c8771655c60eebeb867b4b6559b0e6d3bc71c40c96347fa03f0 |
| Home | 1de21419009db483900da6298a1e6cbf9f1bc1523a0dcdc16263fab150693edd |
| Menace | dbc21e222528e30dc88445314f7be6ff12d3aeebc3c192054fba7e3b3f8c77b1 |
| Yearn | 308b32a9e303155a0b4262f9e5483ad4a22e3412e84fe8385a0bdd73dc41fa89 |
| Copper | 5e6f3193e74cd16cdd6637d9bae5484e3a37ff2a14c2d157c659a07810b1bdca |
| Zombie Horse | a3f6e4f14801f3ea55e3d95b9b4ef3b5e8802d947f669de93d6ec4b9354a436b |
| Moonlight Trail | fe8a02dfe9e390e44ff33d69feef9d3943f76d3901015bbd50f0b67722d288bd |
| Crafter | 479eacefa3cdd7aca94207f36c0dd449653ddf259daf40544a5866baf05eee22 |
| Builder | 2c579968c64c1719740fd8c2a451461879b238002574fce48f7d1a7c36a1c7d4 |
| Hero | bb384a1079b9a6f2811520c7991b6e8150d02e5a96457e44509e30822f72f38e |
| Twisted | 24aafc451aa2cc34ddc7265211678585c0ef4da4d32edb75ecec1bd8b5408381 |
| Aurora | 7c418dfbd37412a55e9f1425c9807a591ad10cf71b1edb576a587be9114c277f |
| Mojang Studios | 9e507afc56359978a3eb3e32367042b853cddd0995d17d0da995662913fb00f7 |
| Mojang | 5786fe99be377dfb6858859f926c4dbc995751e91cee373468c5fbf4865e7151 |
| Mojang Classic / "Mojang (Classic)" | 8f120319222a9f4a104e2f5cb97b2cda93199a2ee9e1585cb8d09d6f687cb761 |
| Realms MapMaker | 17912790ff164b93196f08ba71d0e62129304776d0f347334f8a6eae509f8a56 |
| Scrolls Champion | 3efadf6510961830f9fcc077f19b4daf286d502b5f5aafbd807c7bbffcaca245 |
| Cobalt | ca35c56efe71ed290385f4ab5346a1826b546a54d519e6a3ff01efa01acce81 |
| Moderator | ae677f7d98ac70a533713518416df4452fe5700365c09cf45d0d156ea9396551 |
| Translator | 1bf91499701404e21bd46b0191d63239a4ef76ebde88d27e4d430ac211df681e |
| Chinese Translator | 2262fb1d24912209490586ecae98aca8500df3eff91f2a07da37ee524e7e3cb6 |
| Cheapsh0t | ca29f5dd9e94fb1748203b92e36b66fda80750c87ebc18d6eafdb0e28cc1d05f |
| Millionth Customer | 70efffaf86fe5bc089608d3cb297d3e276b9eb7a8f9f2fe6659c23a2d8b18edf |
| dB | bcfbe84c6542a4a5c213c1cacf8979b5e913dcb4ad783a8b80e3c4a7d5c8bdac |
| Snowman | 23ec737f18bfe4b547c95935fc297dd767bb84ee55bfd855144d279ac9bfd9fe |
| Spade | 2e002d5e1758e79ba51d08d92a0f3a95119f2f435ae7704916507b6c565a7da8 |
| Prismarine | d8f8d13a1adf9636a16c31d47f3ecc9bb8d8533108aa5ad2a01b13b1a0c55eac |
| Turtle | 5048ea61566353397247d2b7d946034de926b997d5e66c86483dfb1e031aee95 |
| Birthday | 2056f2eebd759cce93460907186ef44e9192954ae12b227d817eb4b55627a7fc |
| Valentine | e578ef995fabcf0a94768f9651ac3aaba30c59ef85d2438e9b3e0cc1d810652b |
| Oxeye | 7706b5f5fc90329691e59277dcc66ba20572219fa8e5da472afd5235fad12cc8 |
| Blueprint | fdcf48f01ec480d1d7cbec27f7ddce48c9da2be6724641109444dae58d4cd013 |
| Bacon | fd14214cd8073059e93d9c626260f5df85e5a959181537119df56cadaf5002cc |

Assets: none bundled. Network: textures.minecraft.net.

#### 3.4.2 China Hat (GUI name "Hats", search alias "China Hat")

What it does: wear any combination of head accessories, in third person and on the menu skin preview, optionally previewed on nearby players.

Classes: module `SRC/module/wm` / `SRC121/module/pt`; interface `SRC/loader/u0` / `SRC121/loader/m2`; implementation `SRC/loader/features/q8/bi` (REF121 `q8/o6`); mesh-hat enum `SRC/loader/features/q8/f` (REF121 `q8/w_`); HRN1 parser and glow pipeline `SRC/loader/features/q8/jd`; Dominus hood mesh `SRC/loader/features/q8/mt`.

Hooks: no mixin. Runs in the cosmetic dispatcher: "ChinaHat" stage, `prepare(state, partialTick)` at end of extraction, render in the world pass and a glow pass; head transform from the captured render state (`k1.A`). Self only renders in third person. Hooded Dominus hats report `hooded(entityId)`; Headless Korblox reads that to hide the head under the hood.

What it draws:
- Cone: procedural cone, gradient Top Color -> Rim Color (or the theme gradient), radius/height/offset/opacity settings, optional fine outline on the brim.
- Kippah: procedural dome (radius, height, offset, opacity) with an embroidered Star of David in Star Color, optional hem outline.
- Crown, Halo: procedural accessories (meshes adapted from the "Lyrics Cord" mod), shared Accessory Opacity, accessory color = theme.
- Horns: HRN1 mesh `horns.bin`/`horns.png` recolored per style, with animated fire between the horns (Fire Size, Fire Heat). Styles (only one at a time; enabling one turns the others off), each (horn, fire, core, dark) color: Fiery Horns (0xFFFF1100, 0xFFFF5900, 0xFFFFF700, 0xFF400000), Poisoned Horns (0xFF1FD11A, 0xFF7CFF1F, 0xFFE8FF5C, 0xFF0C3300), Frozen Horns (0xFF2A8CFF, 0xFF59C8FF, 0xFFE6FBFF, 0xFF0A2A5C). The dark color is not a setting.
- Dominus hood: HRN1 `dominus.bin` tinted by Dominus Color (white keeps the shading).
- Mesh hats (HRN1 + PNG; `texture id`, label, mesh id when shared):
  black_valkyrie "Black Valkyrie"; blue_valkyrie "Blue Valkyrie"; emerald_valkyrie "Emerald Valkyrie"; black_sparkle_fedora "Black Sparkle Time Fedora"; purple_sparkle_fedora "Purple Sparkle Time Fedora"; void_star "Void Star"; shakespeare "Shakespeare"; and hooded (hide the head) Dominus hats: dominus_empyreus, dominus_frigidus (mesh dominus_empyreus), dominus_infernus (mesh dominus_empyreus), dominus_messor (mesh dominus_empyreus), dominus_vespertilio, dominus_aureus, dominus_astra, dominus_rex (mesh dominus_empyreus), dominus_pittacium, dominus_praefectus, dominus_formidulosus, dominus_desperationis, deadly_dark_dominus, diy_dominus_empyreus, diy_deadly_dark_dominus (mesh diy_dominus_empyreus); labels are the id in title case ("Dominus Empyreus", "DIY Deadly Dark Dominus", ...).
- Headbands: procedural cloth band with two tails that trail behind (Tail Length): Karate "Headband" (Headband Color, optional sun Emblem), "Ninja Headband" (cloth + forehead plate), "Flame Headband" (cloth + animated flames), "Rainbow Headband" (striped, optional Rainbow Shift).
- Mesh hats are drawn as 3-vertex triangles in RenderType `[ref]_china_hat_<id>`; glow triangles are drawn again with the glow colors into the shared bloom pass. Several hats stack using each hat's `rise`.
- Enable log: "Cosmetic enabled; hats={}, sizes={}, cached geometry, depth tested; Kippah, Crown, Halo, horns, Dominus and headbands follow vanilla head pose".

Settings (all Bool unless typed):
- Hat toggles: `Cone` true, `Kippah`, `Crown`, `Halo`, `Horns` (shown as "Fiery Horns"), `Poisoned Horns`, `Frozen Horns`, `Dominus`, one toggle per hooded Dominus hat (15, all false), `Black Valkyrie`, `Blue Valkyrie`, `Emerald Valkyrie`, `Black Sparkle Time Fedora`, `Purple Sparkle Time Fedora`, `Void Star` "Wear The Void Star", `Shakespeare`, `Headband` (shown "Karate Headband"), `Ninja Headband`, `Flame Headband`, `Rainbow Headband`; all false except Cone.
- Per-hat size: `<Hat> Size` Number 1.0 (0.6-1.4, 0.05), shown as "Size" under each hat. A saved legacy shared "Accessory Size" is copied into each hat's size on load.
- `Self` true "Show your hat in third person"; `Other Players` false "Local preview on nearby players; never advertises their hats".
- Cone: `Theme Colors` true (shown "Cone Theme"), `Top Color` 0xFFCBA9FF, `Rim Color` 0xFF7855BC, `Radius` 0.6 (0.25-1.0, 0.05) "Brim radius in blocks" (shown "Cone Radius"), `Height` 0.3 (0.1-0.7, 0.05) (shown "Cone Height"), `Offset` 0.04 (0-0.5, 0.01) (shown "Cone Offset"), `Opacity` 0.65 (0.1-1.0, 0.05), `Outline` true.
- Kippah: `Kippah Color` 0xFF172B50, `Star Color` 0xFFFFE2A3, `Kippah Size` 0.22 (0.15-0.3, 0.01), `Kippah Height` 0.08 (0.03-0.14, 0.01), `Kippah Offset` 0.005 (0-0.1, 0.005; shown with 3 decimals), `Kippah Opacity` 1.0 (0.1-1.0, 0.05).
- `Accessory Opacity` 1.0 (0.1-1.0, 0.05) for Crown/Halo.
- Horns: `Horn Color` 0xFFFF1100, `Horn Theme` false, `Fire Color` 0xFFFF5900, `Fire Core Color` 0xFFFFF700, `Fire Theme` false, `Fire Size` 1.0 (0.5-2.0, 0.05), `Fire Heat` 1.0 (0.5-2.0, 0.05); Poisoned and Frozen have their own `... Horn Color`, `... Fire Color`, `... Fire Core Color` with the defaults above (shown as "Horn Color", "Fire Color", "Fire Core Color").
- `Dominus Color` 0xFFFFFFFF.
- Headbands: `Headband Theme` false, `Headband Color` 0xFFF2EFE6, `Headband Emblem` true (shown "Emblem"), `Emblem Color` 0xFFD2232A, `Tail Length` 0.42 (0.2-0.6, 0.01), `Ninja Cloth Color` 0xFF1C1E26, `Plate Color` 0xFFB8BEC6, `Flame Cloth Color` 0xFF161616, `Flame Color` 0xFFFF4A12, `Flame Tip Color` 0xFFFFD23C, `Rainbow Shift` false.
- Visibility: color/size settings show only while their hat is on.

Assets: RES `models/hats/*.bin|*.png` (see licensing). Procedural hats need none.

#### 3.4.3 Wings

What it does: draws glowing membrane wings or Ender Dragon wings on your back (third person), optionally replacing the elytra, and previews them on friends/others.

Classes: module `SRC/module/oq` / `SRC121/module/w5`; interface `SRC121/loader/ik`; implementation `SRC/loader/features/q8/b7` (REF121 `q8/ec`), membrane simulation `SRC/_3`, dragon pose `SRC/loader/features/q8/my`.

Hooks:
- `ElytraWingsMixin`: `WingsLayer.submit(PoseStack, SubmitNodeCollector, int, HumanoidRenderState, float, float)` HEAD, cancel when the state is an `AvatarRenderState`, the chest slot is not empty and the wearer is replaced (`oq.C(state)`). 1.21.11 `class_979.method_17161`.
- `SelfCapeMixin.elytraUnderWings`: in `CapeLayer.submit(..., AvatarRenderState, ...)` wrap `CapeLayer.hasLayer(ItemStack, LayerType)`: result && !(layer == WINGS && replaced) so the cape still shows while wings replace an elytra. 1.21.11 `class_972.method_4177` wrapping `method_64257`.
- World pass: dispatcher "Wings" stage (`prepare` at extraction end, `render`, `renderGlow` into the shared bloom pass, `renderDragon`).

Behavior (from `prepare`):
- Iterates `level.players()`. Self: needs `Self` and a non-first-person camera. Others: friend check by name against MCFriend's list -> `Friends`, else `Others`; at most 32 other wearers, within 96 blocks (distance squared 9216).
- Skips players that are dead, invisible, spectating, sleeping, in water or visually crawling.
- Per wearer it tracks: tick time, crouching, walk speed, fall flying, firework boost ("Rocket boost: power strokes on your wings"), elytra roll from `elytraAnimationState`, fall-flying ticks and view pitch, and smooths them in a per-player state object.
- Wing root transform: the captured body pose (`k1.r(state)`) times the wing local transform (crouch-aware); falls back to a computed transform at the player position with interpolated body yaw when no state was captured.
- Luminous: articulated membrane wings, 146 base quads per wearer, two-color gradient. Colors: c1' = lerp(c1, c2, (sin(2t)+1)/2), c2' = lerp(c1, c2, (sin(2t+2.1)+1)/2), t in seconds (shared clock). Custom Colors off -> theme primary/secondary.
- Ender Dragon: vanilla Ender Dragon wing model parts built from the vanilla layer definition, vanilla dragon texture tinted by Dragon Color; Dragon Color alpha 0 hides them; alpha sets opacity.
- Replace Elytra: with an elytra on, the vanilla elytra layer is skipped and the wings open, dive and beat with the flight; off: elytra wearers keep the vanilla elytra and show no wings.
- Enable logs: "Articulated membrane wings enabled on the native torso; shared bloom, 146 base quads per wearer, 32 nearby previews" / "Ender Dragon wings enabled; vanilla dragon wing parts on the native torso, 32 nearby previews".

Settings: `Self` true "Show your wings in third person"; `Friends` true; `Others` false; `Size` Number 1.0 (0.75-1.35, 0.05); `Custom Colors` true "Cycle between your two colors" (Luminous only); `Color 1` 0xFFFF3296; `Color 2` 0xFF3296FF; `Style` Mode "Luminous" (Luminous, Ender Dragon); `Dragon Color` 0xFFFFFFFF (Ender Dragon only); `Replace Elytra` true. The GUI groups them as (Self, Friends, Others, Replace Elytra) and (Style, Size, Custom Colors, Color 1, Color 2, Dragon Color).

Assets: none (vanilla dragon texture).

#### 3.4.4 Emotes (and the emote wheel)

What it does: hold a key to open an 8-slot wheel, release over an emote to play it on your own player, with props and optional music.

Classes: module `SRC/module/x1` / `SRC121/module/_1`; catalog `SRC/p` / `SRC121/j`; parser `SRC/k9` / `SRC121/zn`; pose applier `SRC/r9`; render-state duck `SRC/hp`; wheel screen `SRC/kb` / `SRC121/x1`; wedge texture builder `SRC/bw` / `SRC121/d`; implementation `SRC/loader/features/q8/_6` (REF121 `q8/ea`); prop mesh parser `SRC/rr`, prop renderers `SRC/loader/features/q8/_x` (REF121 `q8/n3`, `q8/w3`, `SRC121/_m`).

Catalog (wheel names, file, prop): Take the L (take_the_l.json); Floss (floss.json); Maybach Bounce (maybach_bounce.json, prop maybach, world); Money Spread (money_spread.json, prop cash_fans, hand); AK Spray (ak_spray.json, prop ak47, hand); Crypto Mining (crypto_mining.json, prop crypto_rock, world, with the diamond_pickaxe tool and Crypto Pets coins); Sad (sad.json). Plus "Empty" for an unused slot. Icon = `NS:textures/gui/emotes/<file>.png`; music sound event = `NS:emote.<file without .json>` (not in sounds.json; supplied by an optional "emote music resource pack"; missing music logs "No music for {}: add {} with the emote music resource pack").

Hooks (26.3 Mojang / 1.21.11 intermediary):
- `EmoteAvatarMixin`: `AvatarRenderer.extractRenderState(Avatar, AvatarRenderState, float)` TAIL (`class_1007.method_62604`): sample the emote into the state; if no emote weight, sample Yart, then the Fake Girlfriend companion (out of scope). Adds to `AvatarRenderState` (inner mixin `State`): `float[] sample`, `float weight`, `String prop`, `float cycle`.
- `EmoteAvatarMixin`: `AvatarRenderer.setupRotations(AvatarRenderState, PoseStack, float, float)` RETURN (`class_1007.method_4212`): apply body translation/rotation from the sample, blended by weight.
- `EmoteModelMixin`: `HumanoidModel.setupAnim(HumanoidRenderState)` TAIL (`class_572.method_17087`): set head/body/arm/leg rotations from the sample; for `PlayerModel`, apply elbow/knee bends through the bendable rig (see Walk Style).
- `EmoteHandPropMixin`: `ItemInHandLayer.submit(PoseStack, SubmitNodeCollector, int, ArmedEntityRenderState, float, float)` HEAD cancellable (`class_989.method_17162`): draw hand props (cash fans, rifle) and cancel vanilla held items while they show; `ItemInHandLayer.submitArmWithItem` HEAD cancellable (`class_989.method_4192`): Yart prop.
- World props: dispatcher "EmoteProps" stage.

Playback (`q8/_6`): starts from the wheel or Idle Emote; optional camera switch to third person and back ("Third Person"); stop reasons logged: "blend finished", "emote finished", "world or player changed", "movement input", "jump", "sneak", "took damage", "attack or item use", "pose changed"; blends in and out (weight).

Wheel screen (`kb` / `x1`, a `Screen` titled "Emotes"):
- Opens while the Wheel Key is held; closing without a pick logs "Wheel closed without an emote".
- Scale = min(1, (min(screenW, screenH) - 24) / 328); everything is drawn around the screen center at that scale.
- 8 wedges, place 0 = top, clockwise; place -> slot mapping [0, 4, 1, 5, 2, 6, 3, 7] (top = Slot 1, top-right = Slot 5, right = Slot 2, bottom-right = Slot 6, bottom = Slot 3, bottom-left = Slot 7, left = Slot 4, top-left = Slot 8).
- Hover: place = floorMod(round(atan2(dx, -dy) / (pi/4)), 8) when the cursor is more than 54*scale from the center, else none. A selection indicator angle follows the hovered wedge with exponential smoothing (time constant 0.045 s), and fades in/out over 160 ms.
- Open animation: master progress 0 -> 1 over 420 ms; wedge i starts at 0.06 + 0.045*i and takes 0.5 of the progress; each wedge slides in by 36 px and rotates in by 0.5 rad, scaling 0.7 -> 1.0; hovered wedge pushes out 7 px. Hover/press values animate over 160 ms.
- Icons: 50x50 px at radius 98 + wedge offset, from the 192x192 icon; empty slots draw a small plus (11x1 and 1x11 bars) and the word "Empty".
- Center hub texts: "Play", "Replay", "Stop", "Cancel", "No emote"; bottom hint, at 154*scale below the center: "Release <key> to play" + a middle dot (U+00B7) separator + "Esc to cancel".
- The wedge shape is a texture `NS:emote/wheel_wedge` generated at the current GUI scale ("Prepared wheel wedge at {} pixels per GUI unit"); if that fails, plain slot markers are drawn.
- Colors come from the GUI theme (documented with the theme); slot fill alpha 0.92 (0.7 for empty), hover blends toward the accent.

Settings: `Wheel Key` Key 66 (B) "Hold to open the emote wheel, release over an emote to play it"; `Slot 1`..`Slot 8` Mode (emote names + "Empty"), defaults Maybach Bounce, Money Spread, Crypto Mining, Floss, Take the L, AK Spray, Sad, Empty; slot options draw the emote icon as a 44 px preview; `Third Person` true; `Music Volume` Number 0.3 (0-1, 0.05) "0% is silent" (its value text is overridden, presumably as a percentage).

Assets: RES `emotes/*.json`, `textures/gui/emotes/*.png`, `models/emotes/*`, `textures/particles/cash.png` (1056x256 bill art, public-domain US banknote art marked SPECIMEN).

#### 3.4.5 Idle Emote

Plays an emote on loop after you stand still for the delay; stops when you move. Uses the Emotes engine (`startIdle`), logs "Started {} after {}s standing still (wheel module {})".

Settings: `Emote` Mode default "Sad" (all catalog emotes, no "Empty"); `Delay` Number 3.0 s (1-30, 0.5).

#### 3.4.6 Pets

What it does: a companion that follows you and shows client notifications in speech bubbles. Only you see it.

Classes: module `SRC/sc` / `SRC121/x_`; implementation `SRC/loader/features/q8/_w` (REF121 `q8/or`); Sahur mesh `SRC/mu` + `SRC121/ge` (RenderType `[ref]_<name>_pet`, Sampler0 `NS:models/pets/sahur/albedo.png`).

Hooks: dispatcher "Pets" stage (world) and a HUD pass for bubbles (`SRC121/s.Y(GuiGraphics)`). Speech bubbles take the client's notifications (title, text, color, duration, type; types include WARNING and DANGER).

Settings: `Pet` Mode "Tung Tung Tung Sahur" (Dragon, Jellyfish, Rune Orb, Ghost, Tung Tung Tung Sahur); `Realism` Bool false "Detailed anatomy, natural finishes and reactive gaze"; `Realistic Pet` Mode "Tung Tung Tung Sahur" (Dragon, Jellyfish, Rune Orb, Bee, Ghost, Tung Tung Tung Sahur); `Realistic Size` 1.0 (0.5-2.5, 0.05); `Size` 1.3 (0.5-2.5, 0.05); `Position` Mode "Shoulder" (Shoulder, Orbit, Behind); `Sparkle trail` true; `In first person` true; `Speech bubbles` true; `Color mode` Mode "Natural" (Natural, Theme, Custom); `Custom color` 0xFFE9B949; per style (Dragon: finishes Scales/Obsidian/Gold, glow 50; Jellyfish: Glass/Energy/Crystal, 70; Rune Orb: Glass/Crystal/Obsidian, 70; Ghost: Wisp/Silk/Glass, 50): `<Pet> finish` Mode, `<Pet> natural colours` Bool false, `<Pet> colour` 0xFFE9B949, `<Pet> glow` Number (0-100, 5), `<Pet> glow colour` 0xFFE9B949.

Assets: Sahur mesh/albedo (CC BY 4.0, keep `models/pets/sahur/NOTICE.txt`). The procedural pets need no assets.

#### 3.4.7 Crypto Pets

Coins that orbit you. Module `SRC/s0` / `SRC121/xk`; implementation `SRC/loader/features/q8/be` (REF121 `q8/nb`); mesh loader `SRC/q` + `SRC121/xr` (BTC1 mesh, per-coin albedo, RenderType per coin). Dispatcher "CryptoPets" stage.

Settings: `Count` 5 (1-12, 1); `Size` 1.3 (0.5-2.5, 0.05); `Radius` 1.2 blocks (0.6-3.0, 0.05); `Orbit speed` 1.0 (0-3, 0.05); `Sparkle trail` true; `In first person` true; `Include <Coin> coins` Bool true for each of Bitcoin, Ethereum, Litecoin, Monero, Solana.

Assets: RES `models/pets/bitcoin/mesh.bin` and the five `albedo.png` (original textures; names and logos are trademarks).

#### 3.4.8 Sword Models (GUI "Sword Skins", aliases "CS:GO Swords", "Knives")

What it does: in first person, swords (item tag `#minecraft:swords`) are drawn as a knife or novelty model with its own idle, equip, inspect and attack animations; an inspect key plays the inspect animation.

Classes: module `SRC/module/ob` / `SRC121/module/wr`; catalog enum `SRC121/loader/ah`; interface `SRC121/loader/z`; implementation `SRC/loader/features/q8/mv` with renderer `q8/bf` and model loader `q8/b0` + `q8/bh` (REF121 `q8/os`, its loader/renderer were not captured).

Catalog (display, asset id, f, g, m as stored): Bayonet "bayonet" (1.0, 6.2, 0.85); Stiletto "stiletto" (1.0, 3.9333, 1.0); Butterfly "butterfly" (0.7667, 4.1, 1.0, x offset -0.021); Karambit "karambit" (1.0, 4.8333, 1.0); Luxury Watch "dress_watch" (0.3, 5.2, 1.0); Ledger Nano S "ledger_nano_s" (1, 1, 1); Purple Silicone "purple_silicone" shown as "Pink Silicone" (1, 1, 1). f and g match the KNM1 equip and inspect durations in seconds; m is an attack-timing factor. Luxury Watch, Ledger and Pink Silicone are "novelty" models: no Finish, no Idle Motion; inspect works for knives and the watch only.

Hooks:
- `FirstPersonHandsMixin263` on 26.3 `FirstPersonHandsAndItemsRenderer` (the 26.3 name of ItemInHandRenderer; this one mixin is shared by Sword Skins, Animations, ViewModel and Flame Hands): `submitHandsWithItems` HEAD (frame setup), `submitArmWithItem` HEAD/RETURN, Redirects of `swingArm` and `applyItemArmTransform`, WrapOperation of `ItemStackRenderState.submit` (draw the knife instead of the item) and of `renderPlayerHand`/`AvatarRenderer.renderRightHand|renderLeftHand` (arm pose for knife animations). 1.21.11 `HeldItemRendererMixin` on `class_759` (ItemInHandRenderer): `renderHandsWithItems` (`method_3233`) HEAD/RETURN, `renderArmWithItem` (`method_3228`) around `swingArm` (`method_65816`) and `applyItemArmTransform` (`method_3224`), and the `ItemStackRenderState` submit (`class_10444.method_65604`).
- `SwingSpeedMixin`: `LivingEntity.getModifiedSwingDuration()` RETURN (1.21.11 `class_1309.method_6028`): knife attack timing.
- `ShaderReloadMixin`: `ShaderManager.apply(...)` TAIL: rebuild model GPU data after shader reload.
- Model draw (inferred from the settings and assets; the 1.21.11 renderer was not captured, the 26.3 one is `q8/bf`): albedo-textured quads in hand space, optional enchantment glint on the model geometry, blade parts (`tint` true) get the moving Finish (galaxy_clouds/glow/stars textures for Galaxy, tints for the others).

Logs worth matching: "{} sword swapped to {} drawn with sword model {}; keeping the skin"; vanilla draws use poses ("{} {} is being used ({}); vanilla draws its use pose instead of {}").

Settings: `Model` Mode "Bayonet" (Bayonet, Stiletto, Butterfly, Karambit, Luxury Watch, Ledger Nano S, Purple Silicone[label Pink Silicone]); `Finish` Mode "Galaxy" (Galaxy, Violet, Rose, Ice, Steel), hidden for novelty models; `Model Scale` 1.0 (0.7-1.3, 0.05); `Hand X` 0 (-0.2-0.2, 0.01); `Hand Y` 0 (-0.2-0.2, 0.01); `Hand Z` 0 (-0.2-0.15, 0.01); `Inspect Key` Key 71 (G) "Inspect main-hand knife or watch, or offhand if main hand is not a sword"; `Inspect Speed` 2.0 (0.5-2.0, 0.05) "2 matches the reference showcase tempo"; `Idle Motion` true; `Enchantment Glint` true (hidden for Pink Silicone); `Reset Defaults` Bool false, hidden action: turning it on resets every setting.

Assets: RES `knives/*` (licensing: see 6.2).

#### 3.4.9 Walk Style

What it does: walking animations where knees and elbows bend.

Classes: module `SRC/s_` / `SRC121/x4`; pose generator `SRC/loader/features/q8/jk` (REF121 implementation not captured); bendable rig `SRC/qn` (REF121 `SRC121/zz`).

Hooks (`mixin/[ref]/cosmetic/`):
- `WalkPlayerModelMixin` on `PlayerModel`: `setupAnim(AvatarRenderState)` HEAD (restore the rig), TAIL (compute the style pose and apply joints), `translateToHand(AvatarRenderState, HumanoidArm, PoseStack)` RETURN (move the held item with the bent forearm). 1.21.11 `class_591.method_62110` etc.
- `WalkModelPartAccess`: accessors for `ModelPart` children map and cube list.
- `WalkHandRendererMixin` on `AvatarRenderer.renderHand(...)` HEAD: keeps the first-person arm unbent.

Rig (`qn`): for right/left arm, right/left leg and their overlay parts (sleeves, pants) it splits the limb cube at 4 px (arms) or 6 px (legs) into an upper cube and a lower cube; the lower cube is attached as a child part `[ref]_walk_joint` rotated by the bend angle; UVs are kept so skins map correctly. The same rig applies emote `bend` values.

Settings: `Style` Mode "Natural" (Natural, Swagger, Robot, Sneaky, Hands in pockets, Ninja run, Zombie, Bouncy, Runway); `Strength` 100% (30-150, 5).

#### 3.4.10 Skin Changer

What it does: use a PNG from the skins folder or copy any Minecraft player's skin, on your own player only.

Classes: module `SRC/module/x3` / `SRC121/module/_8`; implementation `SRC/loader/features/q8/bw` (REF121 `q8/wc`).

Hooks: the skin pipeline in `[ref]PlayerSkinMixin` (see Capes); `SkinTextureProcessInvoker` invoker for `SkinTextureDownloader.processLegacySkin(NativeImage, String)` to convert 64x32 skins.

Behavior:
- Folder `<gameDir>/config/<NS>/skins` (created on demand; a button opens it). Library scan: regular files ending in `.png`, names <= 128 chars, sorted case-insensitively, at most 256; options = "None", "Default", then file names. Valid file names: 5..128 chars, no `/` or `\`, no control chars, ends with `.png`.
- PNG validation: 33 bytes .. 128 KiB, PNG signature, IHDR, width 64, height 64 or 32 ("Skin must be 64x64 or legacy 64x32").
- Copy Player: username `[A-Za-z0-9_]{1,16}`; GET `https://api.mojang.com/users/profiles/minecraft/<name>` -> id; GET `https://sessionserver.mojang.com/session/minecraft/profile/<id>` -> base64 `textures` property -> SKIN url (+ `metadata.model == "slim"`); url must match the textures.minecraft.net pattern.
- Image is processed as a legacy skin, registered as a dynamic texture `skin-changer-<id>`, and returned in place of the body texture; "Default" uses the vanilla default skin for the player.
- Model: Auto (copied player's arm type, else the original), Wide, Slim.
- Works on the menu preview without a world ("Menu preview loading the saved selection without a world").
- Worker: single-thread executor named `[ref]-SkinChanger`.

Settings: `Skin` Mode "None" (None, Default, files; searchable; accepts any valid file name) shown while Copy Player is empty; `Model` Mode "Auto" (Auto, Wide, Slim) shown unless Skin is None and Copy Player is empty; `Copy Player` Text "" "Minecraft username; leave empty to use the selected skin". Status: "Select a skin or enter a username", "Looking up <name>...", "Loading <file>", "Copied <name>", "Original skin restored", "Skin failed: <message>", "Enter a Minecraft username (1 to 16 characters)".

#### 3.4.11 Player Model

What it does: shows a character model instead of your own body.

Classes: module `SRC/module/xm` / `SRC121/module/_t`; implementation `SRC/loader/features/q8/j3` (REF121 `q8/ne`).

Hooks:
- `PlayerModelAvatarMixin`: `AvatarRenderer.extractRenderState` TAIL, local player only: if the model is ready, mark the state invisible (`isInvisible`, `isInvisibleToPlayer`), clear head/legs/feet equipment, clear the chest unless it is a glider (elytra stays), remove shoulder parrots, then hand the state to the module.
- `PlayerModelHeldItemMixin`: Redirect `ArmedModel.translateToHand` inside `ItemInHandLayer.submitArmWithItem` so held items sit in the character's hands (1.21.11 `class_989.method_4192` / `class_3881.method_2803`).
- Dispatcher "PlayerModel" stage draws the character mesh at the player with walk animation.

Settings: `Character` Mode "Tung Tung Tung Sahur" (adds "Banana" only if `models/player/banana/mesh.bin` exists; it does not ship); `Scale` 1.0 (0.5-2.0, 0.05); `Show Timing` false (debug CPU timing).

#### 3.4.12 Headless Korblox

What it does: hides the head (Headless Horseman) and swaps a leg for the Korblox Deathspeaker bone spike.

Classes: module `SRC/module/x9` / `SRC121/module/_y`; helpers `SRC/kl`, layer `SRC/m7`, spec record `SRC/pb(legs, hip, tip, glow, length, thickness)`; implementation `SRC/loader/features/q8/jm` (REF121 `q8/ex`).

Hooks:
- `RobloxAvatarMixin`: `AvatarRenderer.<init>(Context, boolean)` TAIL adds the spike render layer (via `RobloxLayerAccessor` invoker for `LivingEntityRenderer.addLayer`) and marks the model; `extractRenderState` TAIL stores the headless level (0 none, 1 head hidden, 2 head and head equipment hidden) and the leg spec in the state (inner mixin `State`). Level 2 clears `headEquipment`, `headItem`, `wornHeadType`, `wornHeadProfile`. A hooded Dominus hat also counts as headless.
- `RobloxPlayerModelMixin`: `PlayerModel.setupAnim(AvatarRenderState)` HEAD restores `head.visible`; TAIL hides `head` (and the hat layer) and the chosen leg(s).
- Spike layer (`m7`): skipped for invisible or spectating players; draws the spike on `rightLeg`/`leftLeg` with the entity overlay coords.
- 1.21.11: `class_1007` `<init>` and `method_62604`; `class_591.method_62110`.

Settings: `Self` true; `Other Players` false; `Headless` true; `Hide Helmets` true "Also hide helmets, carved pumpkins and skulls so no head shows; off lets them float like Roblox hats"; `Korblox` true; `Leg` Mode "Right" (Right, Left, Both); `Length` 1.0 (0.6-2.8, 0.05) "1 matches the Roblox leg, the longest reaches the foot"; `Thickness` 1.0 (0.6-1.5, 0.05); `Hip Color` 0xFF1C1B18; `Tip Color` 0xFF64AFB4 (gradient hip -> tip); `Tip Glow` 0.3 (0-1, 0.05) "How brightly the point glows in the dark".

#### 3.4.13 SelfVisuals (implementation not captured)

What it does: restyles your own player model and arms with materials, and adds comets orbiting you.

Classes: module `SRC/module/x6` / `SRC121/module/_v`; implementation slot `SRC/loader/features/q8/jq` (placeholder) / REF121 `q8/e5` (absent).

Hooks (26.3 / 1.21.11):
- `SelfBodyMixin`: `LivingEntityRenderer.getRenderType(...)` HEAD cancellable (`class_922.method_24302`): replace the local player's body render type with the material.
- `SelfArmsMixin`: `AvatarRenderer.renderHand(...)` wrap `SubmitNodeCollector.submitModelPart(...)` (`class_1007.method_23205`, `class_11659.method_73491`): first-person arm material.
- `SelfArmorMixin`: `HumanoidArmorLayer.submit` HEAD (`class_970.method_17157`): suppress armor when the material replaces it.
- `SelfCapeMixin.cape`: `CapeLayer.submit` HEAD cancellable (`x6.d(state)`): cancel the vanilla cape when SelfVisuals draws it itself (Affect Cape).
- `ClientPlayNetworkHandlerMixin.setValuesFromPositionPacket` and `SpeedPositionBaselineMixin` (Entity teleport methods): reset comet trails after teleports.
- Dispatcher "Comets" stage; the body pass runs before translucent terrain so glass and water blend over the player (log "Drawing before translucent terrain; glass, water and ice blend over the player"; fallback at END_MAIN).

Settings: `Style` Mode "Rainbow Outline" (Rainbow Outline, Hologram, Comets, Outline, Liquid Glass, Solid, Glow, Metallic, Camo, Marble, Glitter, Ghost); `Rainbow Speed` 0.18 cycles/s (0-2, 0.01); `Direction` Mode "Downward" (Downward, Upward, Horizontal, Static); `Gradient Scale` 0.5 cycles/block (0.1-2, 0.05); `Saturation` 0.62 (0-1, 0.02); `Brightness` 0.95 (0.1-1, 0.025); `Model Opacity` 1.0 (0.05-1, 0.05); `Outline` true; `Outline Color` 0xFFFFFFFF; `Outline Thickness` 1.5 px (0.5-5, 0.5); `Outline Opacity` 0.7 (0-1, 0.05); `Outline Bloom` false; `Model Bloom` false; `Affect Cape` false; `Comet Size` 0.055 blocks (0.025-0.12, 0.005); `Orbit Speed` 0.32 orbits/s (0.05-1.2, 0.01); `Orbit Radius` 0.52 blocks (0.3-1.0, 0.01); `Trail Length` 0.24 s (0.08-0.6, 0.01); `Glow Intensity` 1.0 (0.2-2, 0.05); `Comet Bloom` true; `Theme Colors` true; `Comet Color` theme primary; `Tail Color` theme secondary; `Glass Opacity` 0.62 (0.1-1, 0.02); `Refraction Strength` 3.5 px (0-12, 0.25); `Surface Flow` 0.65 (0-2, 0.05); `Gloss` 0.78 (0-1, 0.02); `Edge Highlight` 0.8 (0-1, 0.02); `Iridescence` 0.18 (0-1, 0.02); `Enhanced Refraction` true; `Theme Palette` false; `Primary Color` 0xFFFFC23A; `Secondary Color` 0xFF2A1A04; `Shading` 0.6 (0-1, 0.05); `Pattern Scale` 1.0 (0.25-4, 0.05); `Pattern Speed` 0.25 (0-2, 0.05); `Affect Armor` false; `Affect Held Items` false; `First Person Arms` false; `Third Person` true.

Reimplementation: design each style as a shader on the player model (outline via a screen-space silhouette pass like Hand Chams; Liquid Glass via scene-copy refraction; patterned styles via procedural noise in model UV space). Only the setting semantics above are known.

#### 3.4.14 Hide Armour (aliases "Hide Armor", "No Armor", "No Armour")

`SelfArmorMixin`: `HumanoidArmorLayer.submit` HEAD cancellable, for player states only: hide when `!SelfOnly || isLocalPlayer` (`SRC/loader/features/qa/q.hides`). Elytra, skulls and other layers are untouched. Setting: `Self Only` false.

#### 3.4.15 Flame Hands (implementation not captured)

What it does: animated flame particles emitted from your hands in first person.

Hooks: 26.3 `FirstPersonHandsMixin263` (arm submit HEAD/RETURN records hand transforms; `renderMapHand` before `popPose` covers map hands); 1.21.11 `FlameHandMixin` on `class_759`: `renderHandsWithItems` (`method_3233`) HEAD, `method_3219` RETURN, `method_3216` before `popPose`. `ShaderReloadMixin` rebuilds GPU state.

Behavior to implement: a CPU particle system per hand in hand space; emits Density particles/s from each enabled hand, each living Lifetime s, rising with Buoyancy and swirling with Turbulence, lagging behind camera/player motion by Inertia Lag; color from Primary (emission) to Secondary (Gradient mode) or rainbow; textures RES `textures/particles/flame.png` (64x64) / `flame_glow.png` (1000x1000) for Bloom/Glow render modes (assumed from names; the mapping was in the missing class).

Settings: `Hands` Mode "Both" (Both, Main Only, Off Only); `Render Mode` Mode "Bloom" (Bloom, Glow); `Color Mode` Mode "Static" (Static, Gradient, Rainbow); `Primary Color` 0xFFFF5014; `Secondary Color` 0xFFFFC800; `Size` 0.25 (0.05-0.8, 0.01); `Density` 100/s (10-300, 5); `Lifetime` 0.35 s (0.1-2, 0.05); `Buoyancy` 0.5 (0-2, 0.05); `Turbulence` 0.3 (0-1, 0.05); `Inertia Lag` 0.5 (0-1, 0.05) (shown "Inertia/Lag"); `Only When Holding` false.

#### 3.4.16 EchoHand (Java implementation not captured; shaders shipped)

What it does: colored afterimages (Echo Trail) or flames (Flame) trail behind your first-person hands and items.

Hook: `EchoHandMixin` on `GameRenderer.render3dHud`, wrapping `renderItemInHand(CameraRenderState, PlayerRenderState, GpuTextureView)` (1.21.11 `class_757.method_3188` wrapping `method_3172(float, boolean, Matrix4f)`). Skipped in panoramic mode. After the vanilla hand pass it calls EchoHand (capture and composite), Hand Chams, and the stream-proof hand path.

Shaders (RES `shaders/core/echo_hand.vsh` fullscreen triangle, `echo_hand.fsh`, `hand_flame.fsh`, GLSL 150 with a std140 block `EchoParameters { vec4 ResolutionStrengthRadius; vec4 TrailLagCompositeTime; vec4 CameraShiftOuter; vec4 MaterialColor; vec4 FlameMotion; vec4 FlameShape; }`; samplers: scene+hand, scene only, history (r = recent hand silhouettes, g = this frame's hand), hand depth, scene depth). Implement a ping-pong history texture that decays by Trail each frame, shifted by camera rotation (CameraShift) and delayed by Lag, composited outside the current hand silhouette when Outside Only.

Settings: `Mode` Mode "Echo Trail" (Echo Trail, Flame); `Echo Trail` Bool true; `Strength` 0.75 (0.05-1.5, 0.05); `Radius` 11 (2-28, 0.5); `Trail` 0.84 (0.55-0.96, 0.01); `Lag` 1.15 (0-3, 0.05); `Color` 0xC8E6DDD2; `Outside Only` true; `Flame Color` Mode "Custom" (Custom, Client, Rainbow); `Flame Color Value` 0xE6FFFFFF; flame-only Numbers: `Flame Strength` 0.85 (0-2), `Rise Speed` 0.0 (0-2), `Wobble` 0.65 (0-2), `Length` 0.95 (0.1-2.5), `Flame Brightness` 0.9 (0-2), `Width` 1.0 (0.1-3), `Fire` 1.0 (0-3), `Turbulence` 1.0 (0-3), all step 0.05; `Only Items` false.

#### 3.4.17 Hand Chams (own hands only) - UNSURE, see 3.6

What it does: animated two-color gradient outline, fill and glow on your first-person hands and held items.

Hooks: the same `EchoHandMixin` wrapper; Hand Chams runs after the hand pass (`xw.H()` on success, `xw.P()` to clear on failure). Pipeline: render the hand pass into a mask target, edge-detect it (`shaders/post/chams_hand_mask.fsh`, `chams_edge.fsh`), blur for the halo (`chams_blur.fsh`), composite (`chams_composite.fsh`: halo = pow(glow.a, 0.6) * intensity; alpha = edge.a + halo*(1 - edge.a)). Uniform block `ChamsParameters { vec4 Shape; vec4 Motion; vec4 Color1; vec4 Color2; vec4 Direction; }`.

Settings (`SRC/ae`, `SRC121/op`): `Color 1` 0xFF0096FF; `Color 2` 0xFF0A2878; `Line Width` 2 px (1-8, 0.5); `Outline Opacity` 1.0 (0-1, 0.05); `Fill Opacity` 0.25 (0-1, 0.05); `Glow Radius` 12 px (0-32, 1); `Glow Intensity` 0.75 (0-1, 0.05); `Speed` 0.5 cycles/s (0-3, 0.1); `Gradient Scale` 1.0 (0.25-4, 0.25).

Port only the hand mask path; the same settings class also feeds the entity Chams module, which is excluded.

#### 3.4.18 Animations (GUI "SwingAnimation"; the Swing setting shows as "Mode")

What it does: replaces the first-person swing transform with a preset, optionally spins held items, and can slow your local swing.

Classes: module `SRC/module/wr` / `SRC121/module/p4`; interface `SRC121/loader/y1`; implementation `SRC/loader/features/q8/br` + math `SRC/loader/features/q8/me` (REF121 implementation not captured).

Hooks: first-person arm hooks listed under Sword Models (`swingArm` and `applyItemArmTransform` redirects); `SwingSpeedMixin` for the swing duration override.

Math (`me.U`), per hand, given raw swing progress r:
- p = ease(r): clamp r to [0,1]; if |curve - 1| > 0.001, p = p^curve; if Smooth Motion, e = p < 0.5 ? 4p^3 : 1 - (-2p + 2)^3 / 2 and p = p + (e - p) * SmoothAmount.
- s1 = sin(sqrt(p)*pi), s2 = sin(p*pi), side = -1 for the left/off hand else 1, S = SwingStrength*10. Rx/Ry/Rz rotate in degrees.
- Base translate: "Module 8" uses the vanilla swing offset T(side*-0.4*s1, 0.2*sin(sqrt(p)*2pi), -0.2*s2); every other preset uses T(side*0.56, -0.52, -0.72).
- Mode 1: vanilla attack rotation Ry(side*(45 - 20*sin(p^2*pi))), Rz(side*-20*s1), Rx(-80*s1), Ry(side*-45). Module 8 also ends with this.
- Mode 2: Rx(50), Ry(side*-60), Rz(side*(110 + Legacy*s1)).
- Mode 3: Rx(50), Ry(side*(-30*(1 - s1) - 30 + (Legacy - 20)*s1)), Rz(side*110).
- Mode 4: Ry(side*90), Rz(side*-30), Rx(-80 - Legacy*s2).
- Mode 5 and "360": Rx(-360*p).
- For all others, first T(0, -Down*0.18*s2, 0) when Down > 0, then:
  - Module 1: Ry(side*(-45 - 20*s1)), Rz(side*-20*s1), Rx(-80*s1), Ry(side*45), Rx(-S*s2).
  - Module 2: T(0, 0.15, -0.3 - Distance), Ry(side*90), Rz(side*-60), Rx(-Angle - S*s2).
  - Module 3: Rx(p*pi - S*s2).
  - Module 4: T(0, 0.15, -0.3 - Distance), Ry(side*70), Rz(side*-30), scale 0.9, Rx(-Angle - S*s2).
  - Module 5: Ry(side*45), Rx(-20*s2), Rz(side*-20*s2), Rx(-80*s2), Ry(side*-45).
  - Module 6: Ry(side*(45 - 20*s2)), Rz(side*-20*s2), Rx(-80*s2), Ry(side*-45), Rx(-S*s2).
  - Module 7: T(0, 0, -0.1*SwingStrength*s2), Ry(side*75), Rz(side*(-37.5*s2 - 60)), Rx(-75).
  - Slant: T(0, 0, -(0.3 + Distance)*s2), Rx(-35*s2), Rz(side*35*s2).
  - Triangle: a = three-phase angle: while raw progress < 0.03 a = j*120 (swing armed); once a new swing passes 0.08 the phase advances (h = j, j = (j + 1) mod 3); a = h*120 + p*120. Then T(0, 0.02*s2, -Distance*0.35*s2), Ry(side*45), Rx(-a), Rz(side*10*s2), Ry(side*-45).
  - Shift / Break: T(side*0.18, 0.17, -0.35 - Distance), Ry(side*90), Rz(side*(Shift ? -60 : -30)), Rx(-90 - S*s2 + Turn).
  - Lunge: T(side*(0.22 + 0.2*s2), -0.04 + 0.1*s2, -0.35 - Distance - 0.28*s2), Ry(side*(45 - s2*S*0.35)), Rz(side*s2*-S*0.3), Rx(-s2*S), Ry(side*30).
  - Spear: T(0, 0.07, -0.18 - Distance - 0.22*s2), scale(1, 1, 1 + s2*SwingStrength*0.03), Rx(-90), Ry(side*20).
  - Down: T(side*-0.18*s2, 0.05 + 0.18*s2, -0.22 - Distance), Ry(side*65), Rz(side*5), Rx(-110 - 80*s2).
  - Jelly: T(0, 0.04, -0.2 - Distance - 0.2*s2), Ry(side*35), scale(1, 1, 1 + s2*p*SwingStrength*0.06), Rx(-90).
  - Shake: w = sin(p*pi*8)*SwingStrength; T(0, 0.04*s2, -0.2 - Distance*0.5), Ry(side*(110 + w)), Rx(-110), Ry(side*75), Rx(35 + w).
- Item 360: extra rotation about the Spin Axis by toDegrees(phase(clock, SpinSpeed/4) mod 2pi).
- Slow: overrides the local swing duration with Speed ticks.

Settings: `Swing` Mode "Module 6" (Mode 1-5, Module 1-8, 360, Slant, Triangle, Shift, Break, Lunge, Spear, Down, Jelly, Shake); `Only with aura` Bool false (drop in the port); `Legacy Strength` 20 (20-75, 0.1) for Mode 2-4; `Swing Strength` 8.0 (1-10, 0.1); `Angle` 100 (0-360, 1) for Module 2/4; `Turn` 0 (-90-90, 0.5) for Shift/Break; `Down Strength` 0 (0-1, 0.05); `Distance` 0.25 (0-0.8, 0.01); `Smooth Motion` true; `Smooth Amount` 0.65 (0-1, 0.05); `Motion Curve` 1.0 (0.45-2.5, 0.05); `Item 360` false; `Spin Axis` Mode "X" (X, Y, Z); `Spin Speed` 3.6 (0.2-12, 0.1); `Slow` false; `Speed` 12 ticks (1-50, 1). Hidden legacy settings kept for config compatibility: `Duration`, `Strength`, `Only During Swing`, `Equip Motion`, `Animate Offhand`.

#### 3.4.19 ViewModel

What it does: resize, move and rotate the item in each hand, change swing speed, and drag the hands with the mouse while chat is open.

Classes: module `SRC/module/o9` / `SRC121/module/wy`; chat drag controller `SRC/u` with hand screen bounds from `SRC/p5`.

Transforms per hand (side = -1 for the left-handed side): translate(side*X, Y, Z); then rotate X by Pitch, Y by side*Yaw, Z by side*Roll (degrees) and uniform scale; the bare arm rotates around a pivot at (+/-6/16, 0.75, 0). Swing duration = max(2, round(vanilla / SwingSpeed)) when SwingSpeed != 1 (through `SwingSpeedMixin`).

Chat drag (`ChatScreenMixin` + `u`): left-press on a hand's on-screen box starts dragging and updates X/Y ("Dragging {} in chat"); right-click resets that hand's size and position ("Reset {} size and position from chat"); the wheel changes scale by 0.05 per notch.

Settings: for `Main` (main hand) and `Off` (offhand): `<Hand> Scale` 1.0 (0.1-2, 0.05) shown "Size"; `<Hand> X` 0 (-2.5-2.5, 0.01) shown "Sideways"; `<Hand> Y` 0 (-2-2, 0.01) shown "Height"; `<Hand> Z` 0 (-2-1, 0.01) shown "Depth" ("Negative moves the ... away from you"); `<Hand> Pitch`, `<Hand> Yaw`, `<Hand> Roll` 0 (-180-180, 1). `Swing Speed` 1.0 (0.25-3, 0.25) shown "Speed".

#### 3.4.20 Item Physic (implementation not captured)

What it does: dropped items lie flat on the ground, float in water and tumble in the air.

Hooks (`ItemPhysicMixin`): `ItemEntityRenderer.extractRenderState(ItemEntity, ItemEntityRenderState, float)` TAIL stores `grounded = onGround()` and `floating = !onGround && isInWater()` in the state (inner mixin `State`); in `ItemEntityRenderer.submit(...)`, just before `submitMultipleFromCount(...)`, apply the pose (`SRC/sj.l`). 1.21.11 `class_916.method_62470` and `method_3996` before `method_72986`.

Pose (`sj.l`): undo vanilla bob and spin: rotate Y by -spin (vanilla `ItemEntity.getSpin(age, bobOffset)`), translate down by the vanilla bob (sin(age/10 + bobOffset)*0.1 + 0.1) and by -(model bbox minY) + 1/16; then translate up by the sampled height and either billboard toward the camera scaled (1.1, 1.1, 1) ("2D") or rotate Y yaw, X pitch, Z roll from the sampler. The sampler (inputs grounded, floating, physics mode, age, bobOffset, bbox minY/minZ/maxZ) was in the missing class: implement flat-on-ground (pitch 90 degrees, stable random yaw), slow float bob in water, and age-driven tumbling in the air.

Setting: `Physics` Mode "Normal" (Normal, 2D).

---

### 3.5 Menu modules

#### Menu Background (PORT)
26.3 `SRC/module/x4.java`, 1.21.11 `SRC121/module/_k.java`. Display name "Menu Background", category VISUALS, Visuals tab, allowed in Legit mode, default key none. Description "Use your own PNG or JPG as the main menu background".

What it changes: draws a user image as the out-of-world menu wallpaper, under the side waves. Purely cosmetic, local files only.

Hook: no mixin of its own. The standard backdrop (`n.w` / `se.P`) calls its static `draw(graphics, w, h, reveal)`; the backdrop is reached from MenuBackgroundMixin (`Screen.renderWithTooltipAndSubtitles` redirect of the `renderBackground` call; 26.3 `extractRenderStateWithTooltipAndSubtitles` / `extractBackground`). Returns whether it drew, which suppresses the waves unless "Side Waves" is on.

Settings:

| name | type | default | range / options | description |
|---|---|---|---|---|
| Image | Mode (searchable) | "None" | "None" plus image files found in the folder (also accepts any valid file name typed in) | "Choose a PNG or JPG from the backgrounds folder" |
| Fit | Mode | Fill | Fill, Fit, Stretch | "Fill covers the screen and crops the edges, Fit shows the whole image, Stretch ignores its shape" |
| Dim | Number | 25 | 0 to 80, step 1 (percent) | "Darkens the image so buttons and text stay readable, in percent" |
| Show On | Mode | Main menu | Main menu, All menus | "Main menu only, or every out-of-world client menu such as world and server lists" |
| Side Waves | Bool | false | | "Keep the menu's monochrome side waves over the image" |

Settings page extras (click GUI): buttons "Refresh images" (rescan, rebuild page) and "Open backgrounds folder" (creates it, opens with the OS file manager via `Util.getPlatform().openPath`), help text "Put a PNG or JPG in config/[ref]-client/backgrounds, refresh, then pick it under Image." plus the status line.

Rendering: only while the module is operational and an image is loaded; with "Main menu" only when the current screen is the custom main menu. Alpha = `fadeIn*reveal`, fade-in 260 ms (`q5`) each time a different image becomes current (instant without motion). Fit modes: Stretch draws to the full screen; Fit scales by `min(w/iw, h/ih)` and centers; Fill (default) crops centered to cover. Then a black fill at alpha `dim/100*alpha`.

Loading: folder `<gameDir>/config/[ref]-client/backgrounds` (port: its own folder). Listing on a daemon single-thread executor (thread name "[ref]-MenuWallpaper"), at most once per second, regular files only, names 5 to 128 chars, no `/`, `\`, leading dot or control characters, extension `.png`/`.jpg`/`.jpeg` (case-insensitive), sorted case-insensitively, at most 256. Load: resolves the name inside the folder and rejects anything whose parent is not the folder; reads at most 64 MiB; checks magic bytes (PNG signature, or JPEG `FF D8 FF`); `stbi_info_from_memory` for size; rejects over 8192 px per side or over 40 megapixels; PNG via `NativeImage.read`, JPEG via `stbi_load_from_memory` (4 channels) copied into a `NativeImage`; mip levels generated (`SRC121/z4`); uploaded on the render thread as dynamic texture `NS:menu-wallpaper/<generation>`; previous texture released. Failures set a status and retry after 30 s or on refresh. Status strings: "Add a PNG or JPG to the backgrounds folder", "Choose an image", "Loading <name>", "<name> (<w>x<h>)", "Could not load <name>: <reason>", "Could not upload <name>", "Could not draw <name>", "Could not read the backgrounds folder", "Could not open the backgrounds folder", "Standard menu background" (after disable), "Module off or not authorized" (drop the authorization part). Error texts: "Not a PNG or JPEG image", "Image must be at most 64 MiB", "Image must be at most 8192 pixels on a side and 40 megapixels", "Unreadable image: ", "Unreadable JPEG: ".

Assets: none bundled.

#### World Menu (UNSURE)
26.3 `SRC/module/oj.java`, 1.21.11 `SRC121/module/w0.java`. Name "World Menu", display name "3D Click UI", category RENDER, shown in the Cosmetics tab, allowed in Legit mode. Description "Opens the ClickGUI on a panel in the world so you can keep playing". Not a main menu feature: when enabled, opening the click GUI in a world cancels the screen (ClickGuiExitMixin, `setScreen` HEAD cancellable: 26.3 `Gui.setScreen`, 1.21.11 `Minecraft.setScreen`; the panel is drawn from the same mixin after the GUI render state reset, 26.3 `Gui.extractRenderState`, 1.21.11 `GameRenderer.render`) and instead renders the click GUI on a world-space panel that is picked with the crosshair/mouse, can be grabbed and set down, and closes past a distance; game input stays live. Settings: Placement (Mode, "Pinned" / "Follow", default Pinned), Close Distance (4 to 48, step 1, default 15 blocks), Menu Height (30 to 90 %, step 1, default 50), Panel Size (0.5 to 4.0 blocks, step 0.1, default 1.5). Reason for UNSURE: it lets the player keep moving and fighting while toggling or tuning modules (no information advantage, but it removes the pause a screen imposes), and it depends on rendering the full click GUI in world space, a large backport on every target. Recommend leaving it out of the first port.

### 3.6 UNSURE modules

Excluded from the first port by default; each needs a decision. Reasons and what porting would involve:

- **TimeChanger** (`o1` / `w1`, subsection in 3.3): purely client-side time, but setting noon while it is night lights outdoor areas that would be dark, which is a visibility gain at night. Mainstream PvP clients ship it. PORT if accepted as-is; a safe variant clamps to the server's day/night state.
- **Hand Chams** (`xw` / `_f`, subsection in 3.4): only outlines and fills your own first-person hands and item through a hand-mask post pass; it never draws other entities or through walls. No advantage, but it carries the "chams" name the scope excludes and shares its settings class with the excluded entity Chams module.
- **Yart** (`o_` / `wn`): press the Hit Key (default 72, `H`) to take a hit from a rolled "yart" or a box-mod vape, with smoke particles; "Lung Collapse" (Bool, default true: "Hit it too hard and your lung collapses: you cough, the screen goes dark red and you wait it out"); Model (Mode: yart, vape). Uses the emote engine (`RES/emotes/yart_hit.json`, `vape_hit.json`) and `ItemInHandLayer` hooks. No advantage; drug/smoking content.
- **Boobs** (`wy` / `ps`, GUI "Boobs & Butt", aliases Breasts, Chest, Butt, Booty, Jiggle, Female Model): adds two chest blobs and two butt cheeks built from the wearer's skin, with jiggle physics. Settings: Self (Bool true), Other Players (Bool false, "Local preview on nearby players; only you see it"), Boobs (Bool true), Butt (Bool true), Jiggle Physics (Bool true). Hooks `BoobsAvatarMixin` (render state), `BoobsPlayerModelMixin`, `BoobsArmorLayerMixin`. No advantage; sexualized content.
- **Crystal Chams** (`sp` / `xb`): restyles end crystals: Model (Mode Vanilla; Vanilla, Gem, Orb, Prism), Color mode (Mode Theme; Theme, Custom, Rainbow, Original), Color (0xFFE9B949), Opacity (100, 10..100 %, step 5), Glow (Bool true), Rings (Bool true), Size (100, 20..300 %, step 5), Spin rate (100, 0..600 %, step 10), Bounce (100, 0..300 %, step 10), Base (Mode Default; Default, Always, Never). Lower opacity and size let you see past crystals in crystal PvP. Implementation not captured.
- **Crystal View** (`w6` / `pv`): shader-shaded end crystals with spawn and pop effects. Settings: Style (Mode, default "Prism Gem"; shapes replace the model, others shade the vanilla model), Color Mode (Theme; Theme, Custom, Chroma), Color (0xFF7AA2F7), Second Color (0xFF3D59A1), Bob (true), Spawn Animation (true), Pop Effect (true), Pop Style (Afterimage; Afterimage, Explosion), Ground Ring (true), Pop Sound (Shatter; None, Shatter, Crystal, Glass, Kill Pop, Chime, Amethyst; sounds from `RES2`), Mute Vanilla Boom (false), Hide Vanilla Particles (true), Through Walls (false, "Draw crystals over terrain"). "Through Walls" is ESP and the two "vanilla" options strip combat feedback; a port without those three options would be cosmetic. Shaders `RES/shaders/crystal/*`, hooks `[ref]/cosmetic/Crystal*Mixin`, `CrystalViewParticleMixin`, `CrystalViewSoundMixin`.
- **World Menu** (`oj` / `w0`, GUI "3D Click UI", subsection in 3.5): the click GUI on a world-space panel while you keep playing.
- WorldColor, NoWeather, Pearl Particles, Particle Remover, Stretched Res, Custom FOV, Zoom, Waypoints: see the notes that follow.

- WorldColor (26.3 `o8`, 1.21.11 `wx`; F `q8._q` / `q8.nv`): post pass `NS:world_color` (`post/fullscreen.vsh` + `post/world_color.fsh`, sampler Source, UBO `Grade { Controls (saturation, contrast, exposure stops, gamma); Tint (rgb, vignette); Shadows; Highlights; Impact (HitFX screen impact rgb, strength); Pixel (texel size) }`) before the GUI; lightmap tint via `WorldColorLightmapMixin` (26.3 `LightmapRenderStateExtractor.extract` HEAD/TAIL; 1.21.11 `LightTexture.updateLightTexture`, `class_765.method_3313`, wrapping `RenderPass.setPipeline` with `post/lightmap_tint`). Settings: Saturation(1.0, 0..2, 0.05), Contrast(1.0, 0.5..1.5, 0.025), Exposure(0, -2..2, 0.05), Gamma(1.0, 0.5..2, 0.05), Tint/Shadow Tint/Highlight Tint Color(0xFFFFFFFF), Vignette(0, 0..0.4, 0.01), Ambient Color(0xFFAE79FF), Ambient Strength(0, 0..1, 0.05). HitFX's Screen Impact needs this pass regardless.
- NoWeather (26.3 `xv`, 1.21.11 `_7`): `WeatherRenderingMixin` -> `WeatherEffectRenderer.render` HEAD cancel (1.21.11 `class_9976.method_62320`); `WeatherStateMixin` -> `Level.getRainLevel(float)`/`getThunderLevel(float)` HEAD return 0 for ClientLevel (1.21.11 `class_1937.method_8430`/`method_8478`). Its feature class (`qb.h`) is only a signed-entitlement gate (`hidden()` = true). No settings.
- Pearl Particles (26.3 `xx`, 1.21.11 `_z`; F `q8.m3`/`q8.ey`): scans `ClientLevel.entitiesForRendering()` for `ThrownEnderpearl` within 128 blocks (32 max, 4096 particles), spawns bloom sprites per tick. Settings: Color(0xFF78B3FF), Color Animation Bool(false), Spawn Rate(10, 1..10, 1), Size(0.3, 0.05..0.5, 0.01), Lifetime(0.5, 0.5..3, 0.1), Spread(0.2, 0.01..0.2, 0.01), Gravity(0.008, 0..0.03, 0.001), Fade Speed(2.0, 0.3..2, 0.1). Owner filter (`getOwner() == player`) would make it PORT.
- Particle Remover (26.3 `xh`, 1.21.11 `_d`; F `qa.v`/`qa.x`): one Bool per particle group (explosions, smoke, potions, crits, totem, fireworks, portal, water, nature, mobs, blocks, ...); `ParticleRemoverMixin` -> `ParticleEngine.createParticle` `@WrapWithCondition` on its `add(Particle)` call and `add(Particle)` HEAD cancel (1.21.11 `class_702.method_3056` / `method_3058`). Declares a network impact flag.
- Stretched Res (26.3 `oa`, 1.21.11 `wm`; F `qa.m`/`qa.k`): `StretchedResMixin` -> `GameRenderer.getProjectionMatrix` `@ModifyArg` index 1 (aspect) of `Matrix4f.perspective` (1.21.11 `method_22973`); Stretch(1.33, 1..2, 0.01).
- Custom FOV (26.3 `w5`, 1.21.11 `pb`; F `q4.z`/`q4.n`): `CameraMixin.calculateFov`/`calculateHudFov` RETURN (26.3); FOV(110, 30..160, 1).
- Zoom (26.3 `oc`, 1.21.11 `w9`; F `qa.u`/`qa.l`): FOV divide in `CameraMixin.calculateFov`, `ZoomMouseMixin` -> `MouseHandler.turnPlayer` `@ModifyArgs` on `LocalPlayer.turn(DD)` (sensitivity) and `onScroll` HEAD cancel (wheel magnification) (1.21.11 `class_312.method_1606`, `method_1598`). Settings: Zoom Key Key(67 = GLFW C); Activation Mode(Hold; Hold, Toggle); Magnification(4, 1.25..16, 0.25); Scroll Zoom Bool(true); Remember Magnification Bool(false); Reduce Sensitivity Bool(true); Smooth Transition Bool(true); Transition Time(0.15, 0..0.5, 0.01) s.
- Waypoints (26.3 `ge`, 1.21.11 `nh`; F `q8.mk`/`q8.oq`): `waypoints.json`; beams, tracers, labels, distance; Add Waypoint Key Key(-1).

## 4. Cosmetics system

### 4.1 How cosmetics are organized

- There is no COSMETICS category. Cosmetic modules are ordinary `Module` subclasses in VISUALS or RENDER. The click GUI tab enum (`SRC/q4`, `SRC121/zp`) has a "Cosmetics" tab (icon `paintbrush`) and assigns modules to it by name from a fixed set. The set (REF121) is: Animations, ViewModel, Sword Models, Player Trail, HitFX, Hit Sounds, Click Pulse, JumpFX, TargetAura, SelfVisuals, CustomSky, Sky Shader, China Hat, Wings, Headless Korblox, Hide Armour, Ambient Particles, Item Physic, EchoHand, Hand Chams, Flame Hands, Player Model, Skin Changer, Capes, Crystal Chams, Crystal View, Walk Style, Emotes, Idle Emote, Yart, Pets, Crypto Pets, Boobs, Astral Weapon Trails, Celestial Weather, Fog, WorldLyrics, KillFX, GUI Animation, 3D UI, World Menu, Line Glyphs, Pearl Particles, No Block Rotation, TimeChanger, WorldColor, Motion Blur, Realistic Water, Waving Foliage, Wet Ground, Snow Ground. Only the player/hand/item part of that tab is covered in this section; world and effect modules are covered elsewhere.
- Every cosmetic is selected and stored locally as ordinary module settings in the client config. There is no ownership, unlock, store or entitlement check anywhere in the cosmetic code. The "Other Players" / "Friends" / "Others" toggles on Hats, Wings, Headless Korblox and Boobs are local previews: the setting text says "Local preview on nearby players; never advertises their hats" / "only you see it". Nothing is sent to other players.
- The only cross-player feature, the appearance profile of the module named after the reference client (Misc tab, not in this section's scope), logs "Local appearance enabled; multiplayer sharing is removed" (`SRC/loader/features/q8/bj`, `SRC121/loader/features/q8/nk`). It stores a local skin/cape/name override in `<gameDir>/config/[ref]-appearance.json` (record `SRC121/u2`: `skin`, `cape`, `slim`, `hideCape`, `name`, `cosmetics` JSON of at most 4096 chars) and can import a Mojang player's skin. Other players never see it.
- Module/implementation split: each cosmetic module class is a thin local wrapper (settings, status text, enable/disable, static accessor). The real work sits in an implementation class from the streamed feature group `q8` (visuals) or `qa`, behind a small interface in `SRC/loader/` (`SRC121/loader/`). The wrapper constructs the implementation directly, unless the resource `/[ref]-visuals-streamed.marker` exists, in which case the loader supplies it through a static `Supplier` pair ("The streamed <X> host requires its bootstrap marker"). The port implements everything locally; drop the supplier indirection.
- World-space cosmetics (hats, wings, pets, coins, emote props, comets, etc.) are drawn by one shared dispatcher: `SRC/r2` (26.3) / `SRC121/s` (1.21.11). It registers on Fabric API level render events: 26.3 `LevelExtractionEvents.END_EXTRACTION` (prepare), `LevelRenderEvents.AFTER_OPAQUE_TERRAIN`, `BEFORE_TRANSLUCENT_TERRAIN`, `END_MAIN`, `AFTER_BLOCK_OUTLINE_EXTRACTION`, `BEFORE_BLOCK_OUTLINE`; 1.21.11 the same set under `WorldRenderEvents` (`END_EXTRACTION`, `BEFORE_ENTITIES`, `BEFORE_TRANSLUCENT`, `END_MAIN`, ...), plus `ClientTickEvents.START/END_CLIENT_TICK`. Each cosmetic runs as a named stage ("ChinaHat", "Wings", "Pets", "CryptoPets", "EmoteProps", "PlayerModel", ...); an exception in a stage disables only that stage and logs "Cosmetic stage=<name>; isolated until resource reload". Port this as one world-render hook per target with per-stage try/catch and a re-enable on resource reload.
- Head/body attachment: world-pass cosmetics do not recompute the vanilla model pose. A shared helper (`SRC/k1`) fetches the entity's render state captured during extraction (`k1.P(entity, partialTick)`) and the PoseStack matrix of the head or body part from it (`k1.A(state, poseStack)`), so hats and wings follow vanilla head pose, crouch and swim. On targets without render states, capture the head/body matrix inside the player renderer (a render layer or a post-render hook) and reuse it.
- Shared animation clock (`SRC121/x0`): seconds = (client ticks + partialTick) * 0.05; frame delta = clamp(now - last, 0, 0.1) s. Color cycles below use this clock.
- Menu preview: `MenuCosmeticsSkinMixin` targets the GUI player-skin picture renderer (26.3 `GuiSkinRenderer.renderToTexture(GuiSkinRenderState, PoseStack, SubmitNodeCollector)`, HEAD and TAIL; 1.21.11 `class_11238.method_70912`, HEAD and after the buffer `endBatch`). At TAIL it draws the local cape (entity-solid, full bright), hats, wings, headless and Korblox leg on the account skin model shown on the main menu (`SRC/ky`, `SRC121/f`/`y4`; log "Account model cosmetics: cape={}, hats={}, wings={}, headless={}, korblox={}"). The menu screen itself is documented in the menu section.

### 4.2 Cosmetic catalog

| Cosmetic | Module (26.3 / 1.21.11) | Model / texture source | Selection | Shown on others | Needs network |
|---|---|---|---|---|---|
| Official capes (49) | Capes `wv` / `p7` | Mojang cape PNGs downloaded from `https://textures.minecraft.net/texture/<hash>`, cached at `<gameDir>/config/<NS>/capes/<hash>.png`, registered as `NS:capes/<hash>` | local setting | no (self only) | yes, first download; cache afterwards |
| Custom / copied skin | Skin Changer `x3` / `_8` | PNG files in `<gameDir>/config/<NS>/skins/`, or a Mojang player's skin (api.mojang.com, sessionserver.mojang.com, textures.minecraft.net) | local | no (self only) | only for Copy Player |
| Hats: Cone, Kippah, Crown, Halo, 4 headbands | China Hat `wm` / `pt` (shown as "Hats") | procedural geometry in code; Crown/Halo meshes adapted from the "Lyrics Cord" mod (MIT, credited in RES `licenses/asset-attributions.txt`) | local | optional local preview | no |
| Hats: Horns (Fiery/Poisoned/Frozen) | China Hat | RES `models/hats/horns.bin` + `horns.png` (Roblox export) recolored per style, plus procedural fire | local | preview | no |
| Hats: Dominus hood + 15 Dominus variants, 3 Valkyrie helms, 2 Sparkle Time fedoras, The Void Star | China Hat | RES `models/hats/<id>.bin` (HRN1) + `<id>.png`; Roblox catalog assets, no license | local | preview | no |
| Hat: Shakespeare bust | China Hat | RES `models/hats/shakespeare.bin`/`.png` (original mesh, public-domain portrait) | local | preview | no |
| Wings: Luminous membrane | Wings `oq` / `w5` | procedural (146 base quads per wearer) | local | Friends on, Others off (local preview, up to 32) | no |
| Wings: Ender Dragon | Wings | vanilla dragon wing model parts + vanilla dragon texture, tinted | local | same | no |
| Emotes (7 wheel emotes) | Emotes `x1` / `_1` | RES `emotes/*.json` (Emotecraft v3), GUI icons `textures/gui/emotes/*.png`, props `models/emotes/<prop>/mesh.bin` (LPM1) + `albedo.png`, cash bills `textures/particles/cash.png`; optional music from an external resource pack (`NS:emote.<name>`) | local wheel slots | no (local player only) | no |
| Idle emote | Idle Emote `x0` / `_e` | same emotes | local | no | no |
| Smoke "hit" emote | Yart `o_` / `wn` | RES `emotes/yart_hit.json`, `vape_hit.json`, props `models/emotes/yart/albedo.png` and `models/emotes/vape/albedo.png` (procedural geometry) | local | no | no |
| Pets (6 styles) | Pets `sc` / `x_` | Sahur: RES `models/pets/sahur/mesh.bin` (SAH1) + `albedo.png` (CC BY 4.0); Dragon, Jellyfish, Rune Orb, Ghost, Bee: procedural | local | no ("Only you can see it") | no |
| Crypto coins (5 kinds) | Crypto Pets `s0` / `xk` | RES `models/pets/bitcoin/mesh.bin` (BTC1) shared by all coins + `models/pets/<coin>/albedo.png` (bitcoin, ethereum, litecoin, monero, solana) | local | no | no |
| Knife / novelty first-person models (7) | Sword Models `ob` / `wr` (shown as "Sword Skins") | RES `knives/<id>.bin` (KNM1) + `<id>.png`; galaxy finish textures `knives/galaxy_clouds.png`, `galaxy_glow.png`, `galaxy_stars.png`; knives are Valve CS:GO assets (no redistribution license) | local | no (first person) | no |
| Character body replacement | Player Model `xm` / `_t` | Sahur mesh (as Pets); "Banana" only if `models/player/banana/mesh.bin` exists (it does not ship) | local | no (self only) | no |
| Headless + Korblox bone leg | Headless Korblox `x9` / `_y` | procedural spike; hides vanilla head/leg | local | preview | no |
| Bendable-limb walk styles (9) | Walk Style `s_` / `x4` | procedural joint rig on the player model | local | no (self) | no |
| Body materials and comets (12 styles) | SelfVisuals `x6` / `_v` | procedural + post shaders; implementation not captured | local | no (self) | no |
| Breast/butt body mod | Boobs `wy` / `ps` | cubes built from the player's own skin | local | preview | no |
| End crystal restyles | Crystal Chams `sp` / `xb`, Crystal View `w6` / `pv` | procedural + RES `shaders/crystal/*`, RES2 sounds `pop.shatter`, `pop.burst` | local | applies to all crystals | no |
| Hand effects | Flame Hands `xo`/`_g`, EchoHand `xd`/`_w`, Hand Chams `xw`/`_f` | particle textures, RES `shaders/core/echo_hand.*`, `hand_flame.fsh`, `shaders/post/chams_*` | local | no (first person) | no |
| Signed HUD artwork "Prism" | Prism (loader, RENDER) | downloaded from the reference client's server per account (`SRC/loader/PrismPilot`) | server | no | yes (reference server) |

### 4.3 Asset formats

All formats are custom. Parsers validate strictly and reject trailing bytes; reproduce the validation so corrupt assets fail cleanly (the reference marks the cosmetic "hidden until restart" and logs).

**KNM1 (knives, RES `knives/*.bin`)** - big-endian (Java `DataInputStream`). Parser `SRC/loader/features/q8/bh`.
- u32 magic `0x4B4E4D31` ("KNM1"); u32 metadata length L (2..1048576); L bytes UTF-8 JSON; then, for each JSON part in order, `vertices` big-endian floats; then EOF.
- JSON: `version` 3 (knives) or 4 (watch/ledger/silicone); `scale` float 0.1..2 (knives 0.6-0.643, novelty 1); optional `durations` {`equip`, `inspect`, `attack`} seconds (v3 only; e.g. bayonet 1.0/6.2/1.1667); `root` and `arm` motion objects; optional `arm_fit`; `parts` array.
- Part: `name` (v3 one of body, safe, blade, bite, latch; v4 one of body, case, swivel; no duplicates), `pivot` [x,y,z] (each |c| <= 2), `vertices` = float count (> 0, multiple of 32, <= 2,000,000), `tint` bool (true = blade gets the Finish material), optional per-part tracks `equip`, `inspect`, `attack` (and `idle` on purple_silicone), `source_geometry` (informational).
- Vertex = 8 floats: x, y, z, u, v, nx, ny, nz (|v| <= 4). 4 vertices per quad (source triangles were paired into quads).
- Valid assemblies: v3 {body, blade} or {safe, blade, bite, latch} (butterfly); v4 {body, case} (watch) or {body, swivel} (ledger) or {body}.
- Motion tracks (`root`, `arm`, part tracks): object {idle, equip, inspect, attack} -> array of frames; frame = 7 floats: translation x,y,z + rotation quaternion x,y,z,w. 30 fps (frames = duration*30+1: equip 31, inspect 187, attack 36). `arm_fit` tracks are 60 fps. `idle` has 1 frame. v4 assets have 2-frame tracks and take their timing from code (see Sword Skins).
- Shipped: bayonet (v3, blade 8356 + body 12352 vertices), stiletto, butterfly (4 parts), karambit, dress_watch (body + case), dress_watch_slim (body, used for slim arms), ledger_nano_s (body + swivel), purple_silicone (body). Albedo PNGs 1024x1024 (ledger 1032x1044, silicone 128x192).

**HRN1 (hats, RES `models/hats/*.bin`)** - little-endian. Parser `SRC/loader/features/q8/jd.O(bytes, requireGlow)`; the REF121 parser class was not captured.
- u32 magic `0x314E5248` ("HRN1" as LE int); u32 vertexCount V (1..65535); u32 triangleCount T (1..8192); file size must equal 12 + 22*V + 6*T.
- Vertex (22 bytes): 5 floats x, y, z, u, v (each |f| <= 2), then u8 shade a, u8 glow g (both /255).
  - vertex color = grey(a + (1 - a) * g); glow-pass color = grey(pow(g, 1.2) * 0.9); grey(v) = 0xFF000000 | v*255 in R, G and B.
- Triangle: 3 x u16 indices (< V). "Glow triangles" = triangles with any vertex g > 0; drawn again in a glow pass.
- Coordinates are head-local blocks (y up); at draw time a vertex becomes (x*s, -0.5 - y*s, z*s) in head space, s = hat size. `rise` = max y (blocks above the head, used to stack hats); `centerZ` = mean z.
- Drawn with a RenderType named `[ref]_china_hat_<id>`: texture `NS:models/hats/<id>.png` on Sampler0, vertex format position + uv + color (no normals, lighting baked into the shade byte). The pipeline definition was stripped from 26.3 and not captured in REF121; use a cutout or translucent entity-style pipeline with depth test.

**SAH1 / BTC1 (pets)** - big-endian. Parsers `SRC/mu` (Sahur), `SRC/q` (Bitcoin).
- u32 magic `0x53414831` ("SAH1") or `0x42544331` ("BTC1"); u32 vertex count N (3..9000 for SAH1, 3..3072 for BTC1, multiple of 3); N vertices; EOF. Non-indexed triangle list.
- Vertex: 5 floats x, y, z (|c| <= 0.5), u, v (0..1); u32 ARGB color whose alpha must be 0xFF (baked vertex lighting).
- SAH1 also yields minY and height (max - min >= 0.001). Sahur notice: 1,800 triangles, 0.6-block height, face toward +Z, 512x512 albedo.
- Crypto coins use the BTC1 mesh with each coin's own `albedo.png` (512x512).

**LPM1 (emote props, RES `models/emotes/<prop>/mesh.bin`)** - big-endian container with zlib. Parser `SRC/rr`.
- File <= 256 KiB. u32 magic `0x4C504D31` ("LPM1"); u32 inflated size S (1..1048576); zlib stream to EOF that must inflate to exactly S bytes.
- Payload: u8 materialCount (1..32); per material: u8 kind (0..3), u8 reserved (must be 0), 4 floats a, b, c, d.
- u8 partCount (1..4); per part:
  - u8 flags (0 or 1; 1 = mirrored across x, part must start at min x = 0);
  - 3 floats min xyz, 3 floats max xyz (size = max - min >= 0);
  - u16 vertexCount (3..16384);
  - positions as three planes (all x, then all y, then all z): each value an i16 delta added to a running u16 (`acc = (acc + delta) & 0xFFFF`); coordinate = min + acc / 65535 * size;
  - u16 triangleCount (1..16384); per triangle three i16: `a = prevA + d0`, `b = a + d1`, `c = a + d2`;
  - per triangle u8 material index;
  - u8 instanceCount (1..8); per instance 3 floats offset xyz + u8 flags (0/1, 1 = mirrored instance).
- Total triangles <= 16384; EOF after the last part.
- Expansion: for each instance (and each mirror copy of a mirrored part) emit every triangle; mirrored copies negate x and reverse winding. UV comes from the triangle's material by planar projection: kind 0 -> (b, d) (flat atlas texel); kind 1 -> (a*z + b, c*y + d); kind 2 -> (a*z + b, c*x + d); kind 3 -> (a*x + b, c*y + d). UVs must lie in [0,1] of the prop's `albedo.png` (atlases 32x16, maybach 256x208). Smooth normals are rebuilt by averaging face normals per source vertex.
- Shipped props: ak47 (CC0 voxel conversion), maybach (original geometry), crypto_rock and diamond_pickaxe (original). `vape` and `yart` have only a tiny albedo (16x1, 8x1): their geometry is generated in code.

**Emote animations (RES `emotes/*.json`)** - Emotecraft emote JSON, version 3 (parser `SRC/k9`, `SRC121/zn`, which refuses anything else: "Only Emotecraft JSON emotes are supported").
- Top level: `version` 3, `name`, `author`, `description`, `emote` {`isLoop`, `returnTick` (0..endTick, loop restarts here), `beginTick`, `endTick` (> 0), `stopTick`, `degrees` (false: values in radians), optional `easeBeforeKeyframe`, `moves`}.
- Move: {`tick`, `easing` (all shipped moves use LINEAR; parser also knows STEP and the Emotecraft easing names), one part object}. Parts: `head`, `body` (alias `torso`), `rightArm`, `leftArm`, `rightLeg`, `leftLeg`, and two prop channels `prop`, `tool`. Axes: `x`, `y`, `z` (pixels), `pitch`, `yaw`, `roll` (radians), `bend` (elbow/knee bend, radians); prop channels also use `scale`, `hold`, `spread` (cash-fan spread). Unknown keys are counted as "ignored" and logged.
- Interpolation per part per axis between keyframes, linear; NaN rejected.
- Files: take_the_l (endTick 15), floss (41), maybach_bounce (37, return 10), money_spread (35, return 12), ak_spray (51, return 20), crypto_mining (27, return 10), sad (198, from a Roblox animation), vape_hit and yart_hit (64, not looping; head and prop only).

**GUI emote icons** - RES `textures/gui/emotes/<file>.png`, 192x192, `.mcmeta` `{"texture":{"blur":true,"clamp":true}}`; drawn at 50x50 GUI px on the wheel.

**Capes** - 64x32 Mojang cape PNGs, fetched at runtime (not bundled).

### 4.4 Local vs server

- Selection, ownership and display are all local; there is no cosmetic server, no sync protocol and no list fetched from the reference client's servers for any cosmetic in this section.
- External calls made by cosmetics: Capes (textures.minecraft.net), Skin Changer Copy Player (api.mojang.com -> sessionserver.mojang.com -> textures.minecraft.net), the appearance profile (same Mojang endpoints). The returned texture URL must match `https://textures\.minecraft\.net/texture/[a-fA-F0-9]+` (http is rewritten to https first).
- The only reference-server dependency is that the implementation classes are streamed by the reference loader; the port replaces them with local code.

### 4.5 What is needed offline

- Everything except Capes and Copy Player works offline once the RES assets are bundled.
- Capes: either ship nothing and fetch on demand with the same disk cache (works offline after the first download), or drop the module. Do not bundle Mojang capes.
- Asset licensing decides what can be bundled at all; see 6.2.

---

## 5. APIs that need backporting

The reference client targets 26.3 (Java 25) and 1.21.11 (Java 21); REF121 is a working implementation of nearly everything on 1.21.11, so for that target "do what REF121 does" is the answer unless a row says otherwise. 1.12.2 and 1.8.9 (Forge, Java 8, LWJGL 2, OpenGL 2.1 class contexts on many machines) need real replacements. `common/` is Java 8 with no Minecraft imports, so it must also avoid records, `var`, switch expressions, `List.of`/`Set.of`/`Map.of`, `Math.clamp`, `String.strip/isBlank/repeat`, `java.net.http`, `Files.readString/writeString`, `InputStream.readAllBytes`.

### 5.1 Framework, click GUI, fonts, input

| Concern | 26.3 (REF) | 1.21.11 (REF121 does it this way) | 1.12.2 Forge | 1.8.9 Forge |
|---|---|---|---|---|
| Screen ownership | `Minecraft.gui.screen()`, `Gui.setScreen(s)`, `gui.overlay()` | `Minecraft.screen` (`field_1755`), `setScreen` (`method_1507`), `getOverlay()` | `mc.currentScreen`, `mc.displayGuiScreen` | same |
| 2D drawing context | `GuiGraphicsExtractor` (render-state extraction: draws are recorded into `GuiRenderState`, then rendered) | `GuiGraphics` (`class_332`) that still records into `GuiRenderState`; pose is a `Matrix3x2fStack` | immediate mode: `GlStateManager` push/translate/scale/rotate, `Tessellator` + `BufferBuilder`, `Gui.drawRect`, `drawModalRectWithCustomSizedTexture` | same with `WorldRenderer` |
| Screen methods | `extractRenderState(g, mx, my, pt)`, `extractBackground`, `mouseClicked(MouseButtonEvent, boolean)`, `mouseReleased(MouseButtonEvent)`, `mouseDragged(MouseButtonEvent, dx, dy)`, `mouseScrolled(x, y, h, v)`, `keyPressed(KeyEvent)`, `charTyped(CharacterEvent)` | `render`/`renderBackground` (`method_25394`/`method_25420`) with the same event records (1.21.9+) | `drawScreen(mx, my, pt)`, `mouseClicked(x, y, button)`, `mouseReleased`, `mouseClickMove(x, y, button, ms)`, `handleMouseInput` + `Mouse.getEventDWheel()` for scroll, `keyTyped(char, keyCode)` | same |
| Custom SDF shapes | `RenderPipeline` in `com.mojang.renderpearl.api.pipeline`, custom `VertexFormat`s with int UV1/UV2, `GuiElementRenderState` submitted with `guiRenderState.submitGuiElement` | blaze3d `RenderPipeline` builder (`withVertexShader`, `withShaderDefine`, `withVertexFormat`), `class_11244` element, `guiRenderState.method_70919` | one GLSL 120 program (`#version 120`, `fwidth` is core) drawing quads immediately; pass local position, half size and radius as float vertex attributes (or as uniforms per draw); compile the variants (fill, rim, glow, ripple) with `#define`s; check `OpenGlHelper.shadersSupported` and fall back to the 9-slice glass textures | same; ARB shader objects on very old drivers |
| Glow / shadow / sweep | shader variants of the same program | same | same program; the sweep variant can be dropped on legacy | same |
| Scissor | `enableScissor/disableScissor` (stacked, transformed by the pose) | `method_44379`/`method_44380` | `GL11.glScissor` in framebuffer pixels (multiply by the scale factor, flip Y), own stack; apply the GUI's unit scale | same |
| Matrix transforms (open effects, unit scale) | `Matrix3x2f` (JOML) multiplied onto the pose; mouse mapped with the inverse | same | `GlStateManager.translate/rotate/scale` (3D API) plus a JOML-free 2x3 matrix in `common/` for hit-testing and mouse mapping | same |
| Backdrop blur, bloom | `RenderTarget`/`GpuTexture` chains, `RenderPass` with UBOs (`PostParameters`, `PanelParameters`), dual-filter shaders | blaze3d equivalents (`class_276`, `RenderSystem.getDevice()`) | `Framebuffer` objects at 1/2, 1/4... size, GLSL 120 versions of `blur_down/up/panel`, uniforms instead of UBOs; composite per panel with the rounded mask | same; skip blur if `OpenGlHelper.isFramebufferEnabled()` is false |
| GUI unit scale | `Window.calculateScale(2, false)`, `getGuiScale()`, framebuffer size | `method_4476(2, false)`, `method_4495()`, `method_4489/4506` | `ScaledResolution` logic re-implemented (scale for guiScale 2, capped by 320x240 per unit), `mc.displayWidth/Height` | same |
| Custom cursor shapes | `requestCursor(CursorTypes.POINTING_HAND)` | same (1.21.9+) | not available (LWJGL 2 has only custom cursor images); skip | same |
| Text rendering | font JSON `ttf` providers, `Style.withFont(FontDescription.Resource)`, plus the client's FreeType "exact size" pages | same (`class_11721`); REF121's own rasterizer `zs` uses FreeType (`org.lwjgl.util.freetype`) | no TTF provider and no FreeType: rasterize Inter with `java.awt.Font` (antialiased, fractional metrics) into glyph atlases per (face, pixel size), render with the GUI's unit scale; keep the role table (1.8.2) in `common/` | same; mind Java 8 font hinting and `TextLayout` metrics |
| Ellipsis glyph and Unicode | U+2026 from Inter | same | present in Inter; make sure the atlas includes U+2026 and the dot U+00B7 | same |
| Keybind registration | Fabric `KeyMappingHelper.registerKeyMapping`, `KeyMapping.Category.register(id)` | Fabric `KeyBindingHelper.registerKeyBinding(new KeyMapping(name, Type.KEYSYM, 344, KeyMapping.Category.register(NS:main)))` | `ClientRegistry.registerKeyBinding(new KeyBinding(name, Keyboard.KEY_RSHIFT, category))` | same |
| Key codes | GLFW codes; mouse buttons 1..8 in the client's own space | GLFW | LWJGL 2 `Keyboard` codes (Right Shift 54, `/` 53, B 48, C 46, G 34, H 35) and mouse buttons as `-100 + button` in `KeyBinding`; store GLFW codes in `common/` configs and translate in the adapter | same |
| Key / mouse input hooks | mixin `KeyboardHandler.keyPress` HEAD, `charTyped`; mouse handler | same (`class_309.method_1466`, `method_1457`) | `InputEvent.KeyInputEvent` + `Keyboard.getEventKey()/getEventKeyState()`, `InputEvent.MouseInputEvent` | same |
| Module tick | mixin `LocalPlayer.tick` HEAD | same (`class_746.method_5773`) | `TickEvent.ClientTickEvent` (phase START, player non-null) or `TickEvent.PlayerTickEvent` client side | same |
| End-of-tick work, lifecycle | Fabric `ClientTickEvents`, `ClientLifecycleEvents.CLIENT_STOPPING`, `ScreenEvents` | same | `TickEvent.ClientTickEvent` (END), a JVM shutdown hook or `FMLModDisabledEvent`-free save on `Minecraft.shutdown` mixin, `GuiOpenEvent` / `GuiScreenEvent.InitGuiEvent` | same |
| HUD elements (toasts, HUD) | Fabric `HudElementRegistry.addLast(id, element)` | same (1.21.6+) | `RenderGameOverlayEvent.Post` (`ElementType.ALL`) | same |
| Resource reload | `ResourceLoader.get(PackType.CLIENT_RESOURCES).registerReloader(id, SimpleResourceReloader)` | same | `IResourceManagerReloadListener` on `((IReloadableResourceManager) mc.getResourceManager())` | same |
| Sounds | `SimpleSoundInstance(Identifier, SoundSource.MASTER, vol, pitch, RandomSource, false, 0, Attenuation.NONE, 0, 0, 0, true)`; `sounds.json` events | same (`class_1109`) | `PositionedSoundRecord.getMasterRecord(SoundEvent, pitch)`; register `SoundEvent`s in `RegistryEvent.Register<SoundEvent>` | `PositionedSoundRecord.create(new ResourceLocation(ns, "gui.open"), pitch)`; older `sounds.json` schema (`category`, `sounds` list) |
| Identifiers | `Identifier` | `ResourceLocation` (`class_2960.method_60655(ns, path)`) | `new ResourceLocation(ns, path)` | same |
| Texture metadata | `.png.mcmeta` `{"texture":{"blur":true,"clamp":true}}` | same | same (supported since 1.6) | same |
| Player head in the sidebar | `PlayerFaceRenderer`/skin lookup | same | `mc.getSkinManager()` / `NetworkPlayerInfo.getLocationSkin()`, draw the 8x8 face + hat layer from the skin texture | same |
| Config folder | `FabricLoader.getInstance().getConfigDir()` | same | `Loader.instance().getConfigDir()` or the `FMLPreInitializationEvent` suggested folder | same |
| JSON | Gson from the game (2.10+): `JsonParser.parseString`, `JsonObject.isEmpty` | same | Gson 2.8.0: `new JsonParser().parse(...)`, no `isEmpty` | Gson 2.2.4: `new JsonParser().parse(...)`, no `JsonObject.size()`/`isEmpty()` (use `entrySet()`); consider coding `common/` against the 2.2.4 API or shading one Gson |
| Atomic file writes | `Files.move(tmp, target, ATOMIC_MOVE, REPLACE_EXISTING)` | same | same (NIO is in Java 8) | same |
| MixinExtras (`@WrapOperation`, `@ModifyReturnValue`) | bundled with Fabric | bundled | needs MixinBooter (or similar) for mixins on Forge 1.12.2 | Mixin on 1.8.9 needs a tweaker/loader; avoid MixinExtras-only injectors |

Notes:
- The click GUI itself has no 26.3-only behavior beyond the render API; its layout, theme, animation, input routing and widgets belong in `common/` behind a small renderer interface: `fillRoundRect(x, y, w, h, r, color)`, `gradientRoundRect(..., top, bottom, horizontal)`, `rim(..., top, bottom, width)`, `glow(..., spread, inner, outer)`, `blurRegion(x, y, w, h, radii, opacity)`, `texture(id, ...)`, `icon(name, x, y, size, color)`, `text(role, s, x, y, color)`, `textWidth(role, s)`, `pushScissor/popScissor`, `pushMatrix(m)/popMatrix`, `playSound(event, volume)`. The 9-slice fallback textures make every shape drawable without shaders on weak GPUs.
- 1.21.11 differs from 26.3 mainly in names: `GuiGraphics` vs `GuiGraphicsExtractor`, `blaze3d` vs `renderpearl`, `Minecraft.setScreen` vs `Gui.setScreen`, `KeyBindingHelper` vs `KeyMappingHelper`. REF121's GUI code is a direct reference for that adapter.
- 1.8.9 and 1.12.2 lack the vanilla GUI scale 2 heuristics used by `au`/`xo`; compute the unit from the framebuffer size directly.

### 5.2 Main menu and loading screen

API differences for these parts (26.3 name, 1.21.11 equivalent as used by REF121, then what 1.12.2 / 1.8.9 Forge would use):

| Concern | 26.3 | 1.21.11 (REF121 does it this way) | 1.12.2 / 1.8.9 |
|---|---|---|---|
| Current screen / overlay | `Minecraft.gui.screen()`, `gui.setScreen`, `gui.overlay()`, `gui.setOverlay` | `Minecraft.screen`, `setScreen`, `getOverlay`, `setOverlay` | `mc.currentScreen`, `displayGuiScreen`; no overlay concept |
| Title screen replacement | mixin `TitleScreen.init` + deferred `setScreen` | same | Forge `GuiOpenEvent`: replace `GuiMainMenu` before it shows (no one-frame flash) |
| 2D drawing | `GuiGraphicsExtractor` (render-state extraction: `pose()`, `blit(RenderPipeline, Identifier, ...)`, `nextStratum()`, `requestCursor`, `skin(...)`) | `GuiGraphics` with a `Matrix3x2fStack` pose, same method set (`blit` with `RenderPipelines.GUI_TEXTURED`, `nextStratum`, `requestCursor`) | `GlStateManager` push/translate/rotate/scale (convert the 2D matrices), `Gui.drawModalRectWithCustomSizedTexture` / `Tessellator` with `BufferBuilder` (1.12.2) or `WorldRenderer` (1.8.9), manual blend state, `GL11.glScissor` with GUI-scale conversion |
| Custom geometry (side waves) | `GuiElementRenderState` submitted to `GuiRenderState`, pipeline `RenderPipelines.GUI` | `class_11244` element via `guiRenderState.submitGuiElement` | one `Tessellator` batch of `POSITION_COLOR` quads, smooth shading on |
| Render pipeline package | `com.mojang.renderpearl.api.pipeline.RenderPipeline` | `com.mojang.blaze3d.pipeline.RenderPipeline` | none; raw GL programs |
| Screen render hooks | `extractRenderState`, `extractRenderStateWithTooltipAndSubtitles`, `extractBackground`, `extractMenuBackgroundTexture`, `AbstractSelectionList.extractListBackground/extractListSeparators`, `AbstractWidget.extractRenderState` + `containsPointInScissor` | `render`, `renderWithTooltipAndSubtitles`, `renderBackground`, `renderMenuBackgroundTexture`, `renderListBackground/renderListSeparators`, `AbstractWidget.render` + `containsPointInScissor` | `drawScreen`, `drawDefaultBackground`/`drawBackground`; `GuiSlot.drawContainerBackground` and `overlayBackground` (dirt) to override; no scissor containment check needed |
| Subtitles after backdrop | `gui.hud.extractDeferredSubtitles()` | `gui.renderDeferredSubtitles()` | not needed |
| Input | `KeyEvent`, `MouseButtonEvent`, `CharacterEvent`, `mouseClicked(event, doubleClick)` | same (1.21.9+ events) | `keyTyped(char, int)`, `mouseClicked(x, y, button)`, `mouseReleased`, `mouseClickMove`, `handleMouseInput` for scroll; LWJGL2 `Keyboard`/`Mouse` |
| Cursor shapes | `CursorTypes.POINTING_HAND`, `RESIZE_ALL` | same (1.21.9+) | none on LWJGL2; skip |
| Last input type / focus | `getLastInputType().isKeyboard()`, `setInitialFocus` | same | none; skip keyboard focus styling |
| Player skin preview | `GuiSkinRenderer` PiP (`renderToTexture(state, pose, SubmitNodeCollector)`) | `GuiSkinRenderer.renderToTexture(state, pose)` + `BufferSource.endBatch` | `GuiInventory.drawEntityOnScreen`-style rendering of a fake `EntityOtherPlayerMP`/`AbstractClientPlayer`, or a custom `ModelPlayer` draw with the skin bound |
| Mipmapped logo texture | `ReloadableTexture` subclass (`gc`) with mip levels | same (`x6`) | `SimpleTexture` + `GL30.glGenerateMipmap` (or skip mipmaps; linear filter) |
| Shader effects (goo) | `RenderPipeline` builder, custom vertex format with int UV1/UV2, GLSL 330 | same | GLSL 120 `ShaderGroup`-free program via `OpenGlHelper` (1.12.2) / ARB (1.8.9), float attributes instead of ints; or use the soft-glow fallback only (recommended for legacy) |
| Nebula (unused) | `RenderPass` into a `TextureTarget` with a UBO | same | not needed |
| Loading overlay | `LoadingOverlay.registerTextures/tick/isReadyToFadeOut/extractRenderState` | same names (intermediary `method_18819`, `method_74217`, `method_74218`, `render`) | no equivalent: 1.8.9/1.12.2 show `Minecraft.drawSplashScreen` once and Forge `SplashProgress` on its own thread and GL context during loading; resource reloads block the main thread. Practical port: disable nothing, and play the black intro as a full-screen overlay on the first `GuiMainMenu` open (2000 ms minimum plus 900 ms reveal), or replace Forge's splash via `config/splash.properties` (`enabled=false`) and accept a static frame during loading |
| Sounds | `SimpleSoundInstance` (vanilla `playDownSound` for buttons) | same | `PositionedSoundRecord.getMasterRecord(SoundEvents.UI_BUTTON_CLICK, 1f)` (1.12.2) / `create(new ResourceLocation("gui.button.press"), 1f)` (1.8.9) |
| Fonts | TTF providers in font JSON (Inter) | same | no TTF provider; needs the shared custom TTF renderer (parent section) |
| Vanilla menu screens | `SelectWorldScreen`, `JoinMultiplayerScreen`, `RealmsMainScreen`, `OptionsScreen`, `Minecraft.stop()` | same | `GuiWorldSelection` (1.12.2) / `GuiSelectWorld` (1.8.9), `GuiMultiplayer`, `RealmsBridge.switchToRealms(parent)`, `GuiOptions(parent, settings)`, `mc.shutdown()` |
| Default GUI scale | `Options` constructor `@ModifyArg` | same | set `GameSettings.guiScale = 2` on first launch only (no options.txt yet) |

Other notes: the menu reads the panorama speed option as a motion switch; 1.8.9 has no such option (1.12.2 neither), so use the port's own motion setting. The account preview's vanilla fall sounds are `ENTITY_PLAYER_BIG_FALL` / `ENTITY_PLAYER_SMALL_FALL` (1.12.2 `SoundEvents`; 1.8.9 `game.player.hurt.fall.big/small`).

### 5.3 Player cosmetics

26.3 APIs these parts depend on, and what each target uses instead. "1.21.11 reference" points at REF121, which already implements the same feature on 1.21.11.

| 26.3 API used | 1.21.11 | 1.12.2 Forge | 1.8.9 Forge |
|---|---|---|---|
| Entity render states: `AvatarRenderState`, `HumanoidRenderState`, `ItemEntityRenderState`, `EndCrystalRenderState` with mixin-added fields, filled in `extractRenderState` | Same design (`class_10055`, `class_10034`, `class_10039`); the 1.21.11 reference mixins target the same methods | No render states: keep per-entity cosmetic state in a map keyed by entity id (weak keys), update it in `RenderPlayer.doRender` / `RenderPlayerEvent.Pre` and on client tick | Same as 1.12.2 |
| `SubmitNodeCollector` (deferred submission), `RenderType`/`RenderSetup` builders, `RenderPipeline` (`com.mojang.renderpearl.api.pipeline`), `GpuTextureView` | `class_11659` OrderedRenderCommandQueue + `RenderPipeline` (blaze3d) + 1.21.11 render setup; reference code shows both | Immediate mode: `Tessellator`/`BufferBuilder` + `GlStateManager`, `DefaultVertexFormats.POSITION_TEX_COLOR(_NORMAL)` | `Tessellator`/`WorldRenderer` + `GlStateManager`, same vertex formats |
| `AvatarRenderer` (player renderer), `PlayerModel.setupAnim(AvatarRenderState)`, `HumanoidModel.setupAnim(HumanoidRenderState)`, `AvatarRenderer.setupRotations` | `class_1007`, `class_591.method_62110`, `class_572.method_17087`, `class_1007.method_4212` | `RenderPlayer`, `ModelPlayer.setRotationAngles(...)` (mixin TAIL), `RenderPlayer.applyRotations` | `RenderPlayer`, `ModelPlayer.setRotationAngles`, `RendererLivingEntity.rotateCorpse` |
| `CapeLayer`, `WingsLayer`, `HumanoidArmorLayer`, `ItemInHandLayer`, `RenderLayer`, `LivingEntityRenderer.addLayer` | `class_972`, `class_979`, `class_970`, `class_989`, layer API | `LayerCape`, `LayerElytra`, `LayerBipedArmor`, `LayerHeldItem`, `LayerRenderer` via `RenderLivingBase.addLayer` | `LayerCape`, (no elytra), `LayerBipedArmor`, `LayerHeldItem`, `LayerRenderer` via `RendererLivingEntity.addLayer` |
| `PlayerSkin` record with `ClientAsset.Texture` (cape/elytra), `AbstractClientPlayer.getSkin()`, `SkinTextureDownloader.downloadAndRegisterSkin`, `processLegacySkin` | `class_8685` PlayerSkin + `class_12079.class_12081` (ClientAsset texture), `class_10538` SkinTextureDownloader (reference uses it for capes) | Override `AbstractClientPlayer.getLocationSkin()` / `getLocationCape()` / `getSkinType()`; download with `ThreadDownloadImageData` + `ImageBufferDownload` (legacy skin fix) or your own HTTP + `DynamicTexture` | Same as 1.12.2 (`getLocationCape`, `ImageBufferDownload`) |
| `Identifier` | `class_2960` ResourceLocation | `ResourceLocation` | `ResourceLocation` |
| First-person: `FirstPersonHandsAndItemsRenderer` (`submitArmWithItem`, `swingArm`, `applyItemArmTransform`, `renderPlayerArm`, `renderMapHand`), `FirstPersonHandsAndItems.extractRenderState` | `class_759` ItemInHandRenderer (`method_3233`, `method_3228`, `method_65816`, `method_3224`); see `SRC121/mixin/HeldItemRendererMixin`, `FlameHandMixin` | `ItemRenderer.renderItemInFirstPerson(AbstractClientPlayer, float, float, EnumHand, float, ItemStack, float)`, `transformSideFirstPerson`, `transformFirstPerson`, `renderArmFirstPerson` | `ItemRenderer.renderItemInFirstPerson(float)`, `transformFirstPersonItem(float, float)`, `doItemUsedTransformations`, `renderPlayerArm` |
| `GameRenderer.render3dHud` -> `renderItemInHand(CameraRenderState, PlayerRenderState, GpuTextureView)` (hand capture for EchoHand / Hand Chams) | `class_757.method_3188` -> `method_3172(float, boolean, Matrix4f)` | `EntityRenderer.renderHand(float, int)`; capture with a `Framebuffer` | `EntityRenderer.renderHand(float, int)`; `Framebuffer` (needs FBO support) |
| `LivingEntity.getModifiedSwingDuration()` | `class_1309.method_6028` (getCurrentSwingDuration) | `EntityLivingBase.getArmSwingAnimationEnd()` (private; mixin/AT) | `EntityLivingBase.getArmSwingAnimationEnd()` |
| Fabric `LevelExtractionEvents` / `LevelRenderEvents` for the world pass | Fabric `WorldRenderEvents` (`END_EXTRACTION`, `BEFORE_ENTITIES`, `BEFORE_TRANSLUCENT`, `END_MAIN`) | `RenderWorldLastEvent` (after translucent) and `RenderPlayerEvent.Post` for per-player attachments | `RenderWorldLastEvent`, `RenderPlayerEvent.Post` |
| `ShaderManager.apply` reload hook, core shaders GLSL 150/330 with std140 uniform blocks | Same style (1.21.5+ pipelines, UBOs) | No core shaders: write GLSL 120 programs with plain uniforms via `OpenGlHelper`/GL20; reload on `IResourceManagerReloadListener` | GLSL 120 via `OpenGlHelper` (ARB fallback on old GPUs); same reload listener |
| `GuiSkinRenderer.renderToTexture` (menu skin picture) | `class_11238.method_70912` | `GuiInventory.drawEntityOnScreen` style live entity rendering | Same |
| `ItemEntityRenderer.submitMultipleFromCount`, `ItemEntity.getSpin` | `class_916.method_72986` | `RenderEntityItem.doRender` (bob and spin computed inline: `sin((age + pt)/10 + hoverStart)*0.1 + 0.1`, rotation `((age + pt)/20 + hoverStart)` rad) | `RenderEntityItem.doRender`, same math |
| `PlayerModel` limb parts as `ModelPart` with child maps and cube lists (bendable rig) | `class_630` ModelPart + accessors (reference `SRC121/zz`) | `ModelRenderer`: build extra upper/lower `ModelRenderer`s with `addBox` at the same texture offsets, swap visibility | Same with `ModelRenderer` |
| Item tag `#minecraft:swords` | `class_3489.field_42611` | `ItemSword` instance check | `ItemSword` instance check |
| `DataComponents.GLIDER`, `wornHeadType`/`wornHeadProfile` | same components | `Items.ELYTRA`; skull via `ItemSkull` | no elytra; `ItemSkull` |
| `NativeImage`, `DynamicTexture` | `class_1011`, `class_1043` | `BufferedImage` + `DynamicTexture` | `BufferedImage` + `DynamicTexture` |
| GLFW key codes, `KeyEvent` | GLFW | LWJGL2 `Keyboard` codes (B=48, G=34, H=35) | LWJGL2 codes |

Further notes:
- Java 8 on 1.8.9/1.12.2: the asset parsers (records, `Math.clamp`, `readNBytes`, `InputStream.readAllBytes`, `List.of`) need Java 8 equivalents; keep them in `common/`, they have no Minecraft imports.
- The emote engine (Emotecraft JSON parser, keyframe sampler, prop channels), the asset decoders (KNM1, HRN1, SAH1/BTC1, LPM1), the cape catalog, the swing math, the wheel geometry and all settings belong in `common/`. Per-version adapters only push sampled values into the model and submit geometry.
- 1.8.9 has no offhand: Sword Skins, ViewModel and Animations drop their offhand settings there; 1.8.9 also has no elytra, so Wings' Replace Elytra and Capes' elytra texture do not apply.
- 1.8.9/1.12.2 swing progress is `getSwingProgress(partialTicks)`; the first-person transforms in 3.18 assume the 1.9+ arm transform (`transformSideFirstPerson` style) and need a 1.8.9 variant built on `transformFirstPersonItem`.
- Bloom/glow passes (wings, hats, comets) assume a shared bloom framebuffer from the render utilities; on 1.8.9/1.12.2 that needs FBO plus a blur shader, or draw the glow geometry additively without bloom.

---

### 5.4 World, effect and HUD-style modules

REF121 has a working implementation of every hook listed in 3.3 under intermediary names; 1.21.11 is mostly a straight port of REF121's code. The differences from 26.3 that matter here:

| 26.3 API used | 1.21.11 (REF121 shows it) | 1.12.2 Forge | 1.8.9 Forge |
|---|---|---|---|
| Render API `com.mojang.renderpearl.api.*` (RenderPass, RenderPipeline, CompiledRenderPipeline, GpuBufferSlice, GpuTexture, CommandEncoder, GpuDevice) | Same concepts under `com.mojang.blaze3d.*` (`pipeline.RenderPipeline`, `systems.RenderPass`, `systems.CommandEncoder`, `buffers.GpuBufferSlice`, `textures.GpuTexture`) | No pipeline objects: `GlStateManager` state, `OpenGlHelper.glUseProgram`, `Tessellator`/`BufferBuilder`, `Framebuffer` | Same as 1.12.2 with `WorldRenderer` instead of `BufferBuilder` |
| Reversed depth (cleared to 0, far plane at z = 0); the shipped shaders assume it (`sky/dome.vsh` z = 0, `motion_blur.fsh` "depth > 0 is the hand", `distance_fog.fsh` "depth <= 0 is sky"; `underwater.fsh`/SSR take a flag) | Standard depth (cleared to 1): flip those tests; REF121 has no resources, so its own shader variants are not available | Standard depth; the main `Framebuffer` depth is a renderbuffer, not a texture: depth-reading passes (Fog, Motion Blur hand mask, Wet Ground/Realistic Water SSR, underwater) need a depth texture attachment (mixin `Framebuffer.createFramebuffer`) or a `glBlitFramebuffer` copy | Same as 1.12.2 |
| GLSL `#version 330`/`330 core` with std140 UBOs, `gl_VertexID`, `uintBitsToFloat`, `#moj_import` | Same (1.21.11 core shaders are 150/330 with UBOs since 1.21.5) | Legacy context from LWJGL 2: rewrite to GLSL 120 with plain uniforms and a client-side full-screen quad, or gate on GL 3.3 support (macOS gives 2.1). `#moj_import` does not exist: inline the includes | Same |
| Render-state extraction everywhere (`GameRenderer.extract`, `SkyRenderer.extractRenderState`, `EntityRenderDispatcher.extractEntity`/`submit`, `LightmapRenderStateExtractor`, `Screen.extractBackground`, `AbstractContainerScreen.extractSlot`, `EditBox.extractWidgetRenderState`, `ChatComponent.extractRenderState`, `PlayerTabOverlay.extractRenderState`, `Hud.extract*`) and `GuiGraphicsExtractor` | Partial: entities and sky extract (1.21.9+ submit model: `EntityRenderDispatcher.extractEntity`/`submit`, `SkyRenderer.extractRenderState`); GUI still immediate through `GuiGraphics` (`class_332`) + `GuiRenderState`; `renderBackground`, `renderSlot`, `renderWidget`, `ChatComponent.render`, `PlayerTabOverlay.render`, `Gui.renderCrosshair` | Immediate mode: `GuiScreen.drawScreen`, `GuiContainer.drawSlot`, `GuiTextField.drawTextBox`, `GuiNewChat.drawChat`, `GuiPlayerTabOverlay.renderPlayerlist`, `GuiIngame`/`GuiIngameForge` | Same names (MCP) |
| `Hud` class (crosshair, tab list, HUD layers) and `Minecraft.gui.setScreen()/screen()` | `Gui` (`class_329`), `Minecraft.setScreen`/`screen` | `GuiIngameForge` + Forge `RenderGameOverlayEvent.Pre/Post` (`ElementType.CROSSHAIRS`, `PLAYER_LIST`); `Minecraft.displayGuiScreen` | Same |
| World clocks (`ClientClockManager`, `WorldClock`, `WorldClocks.OVERWORLD`) for TimeChanger | `Level.getDayTime()` RETURN for `ClientLevel` (`WorldTimeMixin`) | Hook the client world's time read used by the sky (`World.getWorldTime` and `World.getCelestialAngle`/`WorldProvider.calculateCelestialAngle`; check the Forge-patched call chain) | Same |
| `AtmosphericFogEnvironment.setupFog`/`getBaseColor` (FogData fields) | Same class (`class_11398`, 1.21.6+) | `EntityRenderer.setupFog`; Forge `EntityViewRenderEvent.FogColors`, `FogDensity`, `RenderFogEvent` | Same events (1.8.9 Forge) |
| `SkyRenderer` methods (`renderSkyDisc`, `renderSunMoonAndStars`, ...), `CloudRenderer.render`, `WeatherEffectRenderer.render` | Same classes (`class_9975`, `class_9955`, `class_9976`) | `RenderGlobal.renderSky/renderClouds`, `EntityRenderer.renderRainSnow`; cleanest is Forge `WorldProvider.setSkyRenderer/setCloudRenderer/setWeatherRenderer(IRenderHandler)` | Same |
| Chunk draw path `DrawIndirect`/`DrawSeparate`, `MULTIDRAW_TERRAIN`, `terrainglobals.glsl`, section visibility | `ChunkSectionsToRender` (`class_11532`), `SectionCompiler`, `RenderSection.getVisibility` | Fixed-function terrain (`RenderGlobal.renderBlockLayer`, VBO or display lists): the material system needs a custom GLSL 120 program bound around each layer and vertex tags written in `BlockModelRenderer`/`BlockFluidRenderer` (the OptiFine approach); chunk fade-in = per-`RenderChunk` translation (ChunkAnimator approach) | Same |
| Fabric `LevelRenderEvents` / `LevelExtractionEvents`, `HudElementRegistry`, `ClientCommandRegistrationCallback`, `ClientTickEvents` | `WorldRenderEvents`, `HudElementRegistry`, same command and tick APIs | Forge `RenderWorldLastEvent` (end of world only: add a mixin before `renderBlockLayer(TRANSLUCENT)` in `EntityRenderer.renderWorldPass` for "before translucent" effects), `DrawBlockHighlightEvent` (cancel for Block Overlay), `RenderGameOverlayEvent`, `ClientCommandHandler.instance.registerCommand`, `TickEvent.ClientTickEvent`/`RenderTickEvent` | Same |
| `MultiPlayerGameMode.attack` | `class_636.method_2918` | `PlayerControllerMP.attackEntity`, or Forge `AttackEntityEvent` (fires client-side for the local player) | Same |
| `ClientboundDamageEventPacket`, entity events 3 (death) and 35 (totem) | Same | `SPacketEntityStatus` opcode 2 (hurt) / 3 (death) / 35 (totem); no damage-event packet | `S19PacketEntityStatus` 2 / 3; no totem |
| `LocalPlayer.crit/magicCrit`, `ParticleEngine.createParticle`, `ParticleTypes` | Same (`class_746`, `class_702`) | `EntityPlayerSP.onCriticalHit/onEnchantmentCritical`, `ParticleManager.spawnEffectParticle`, `EnumParticleTypes` | `EffectRenderer.spawnEffectParticle`; no SWEEP_ATTACK/DAMAGE_INDICATOR |
| `SoundEngine.play` + `entity.player.attack.*` events | Same | Forge `PlaySoundEvent` (set result null); attack sounds exist (1.9+) | `PlaySoundEvent`; there are no attack sounds to mute, and the vanilla options of Hit Sounds (Attack Crit...) do not exist: keep only bundled sounds |
| `LivingEntity.jumpFromGround` | `class_1309.method_6043` | `EntityLivingBase.jump`, Forge `LivingJumpEvent` | Same |
| `Camera.update/alignWithEntity/calculateFov` | `Camera.setup` (`class_4184.method_19321`), `GameRenderer.getFov` | `EntityRenderer.orientCamera`, `getFOVModifier`, Forge `EntityViewRenderEvent.FOVModifier`/`CameraSetup` | `orientCamera`, `getFOVModifier` (check event availability) |
| `ChatComponent`, `GuiMessage.splitLines` | `class_338`, `class_303` | `GuiNewChat.setChatLine` (100-line constant), `drawChat`, `GuiUtilRenderComponents.splitText` | Same |
| `MapTextureManager.prepareMapTexture`, `MapRenderer.extractRenderState` | `class_10093`, `class_330` | `MapItemRenderer` (`updateMapTexture`, `Instance.render` draws decorations), map id from `MapData` name `map_<id>` | Same |
| LWJGL 3 TinyFileDialogs (Maparts) | Available | Not available (LWJGL 2): typed path, or `java.awt.FileDialog` off the render thread | Same |
| `java.net.http.HttpClient`, records, switch expressions, `Math.clamp`, `List.of`, `Path.of` | Java 21 | `common/` is Java 8: `HttpURLConnection`, own clamp helpers, classes for records | Same |
| JNA for WinRT media sessions | JNA 5.x on the classpath | Launcher ships an old JNA (4.4.0 on 1.12.2, 3.4.0 on 1.8.9; verify): WinRT vtable calls through old JNA are painful; consider shipping a newer shaded JNA or dropping Windows media-session support | Same |
| GUI vertex projection for 3D UI (`GuiRenderer.addElementToMesh`, `GuiRenderState.traverse`) | Same classes (`class_11228`, `class_11246`) | Easier: wrap `GuiContainer.drawScreen` in a perspective/rotation matrix (`GlStateManager` push/projection) and inverse-map the mouse | Same |
| MixinExtras injectors (`@WrapOperation`, `@WrapMethod`, `@WrapWithCondition`, `@ModifyReturnValue`, `@ModifyExpressionValue`) | Bundled with Fabric Loader | Need MixinExtras on the Forge mixin stack (MixinBooter or equivalent) | Old Mixin 0.7 stacks lack MixinExtras: use plain `@Inject`/`@Redirect` |

Per-module effort on the legacy targets (rough): low = TimeChanger, No Block Rotation, Click Pulse, CustomCrosshair, Custom Chat, Block Overlay, Hit Sounds, SmoothCamera, Line Glyphs, Ambient Particles, Celestial Weather (given a world-sprite renderer in `common/`); medium = CustomSky, Sky Shader (shader rewrite to GLSL 120), Fog and Motion Blur (depth texture), HitFX, JumpFX, Player Trail ribbons, Astral Weapon Trails (needs blade geometry from item models), GUI Animation, 3D UI, Maparts, HUD; high = terrain materials (Realistic Water, Waving Foliage, Wet Ground, Snow Ground), KillFX and Ghost Echo (avatar part snapshots), lyrics (OS media sessions).

## 6. Other notes

### 6.1 Mod compatibility code in the ported parts

- Click GUI, menu, loading screen, HUD, toasts: no mod checks. The GUI blur samples the main framebuffer after the world is drawn, so it also blurs whatever a shader pack produced.
- Terrain materials (Realistic Water, Waving Foliage, Wet Ground, Snow Ground): Sodium without an Iris shader pack gets a variant of Sodium's chunk program for Wet Ground and Snow Ground only (`@Pseudo` mixins with `require = 0`; bridge `ql` in 1.21.11, which only enables itself for Sodium 0.8.x and not with Iris); with an Iris shader pack all terrain materials turn off (snowfall still draws). Any failure, or frames without a draw, drops the variant until resource reload. The 26.3 and 1.21.11 Sodium internals differ, so these hooks are per version (details in 3.3).
- Fog pauses while `IrisApi.getInstance().isShaderPackInUse()` is true (reflection; also when Iris is present without that API).
- HitFX allocates separate per-frame buffers when VulkanMod is loaded.
- Other compat in the client (excluded parts): StorageESP's Iris check, the "Single Color Blocks" performance option backing off under Iris or Sodium, and `MIXCFG2`'s config plugin that skips a mixin when Shulker Box Tooltip is installed.
- Legacy targets: the equivalent concern is OptiFine. Disable CustomSky, Sky Shader, Fog, the terrain materials and post passes while an OptiFine shader pack is active (reflect `net.optifine.shaders.Shaders.shaderPackLoaded`, or `Config.isShaders()` on older OptiFine).

### 6.2 Fonts and licenses shipped with them

| File | Font | License file | Used by |
|---|---|---|---|
| `RES/font/regular.ttf` | Inter Regular 4.001 | `RES/fonts/Inter-OFL.txt` (SIL OFL 1.1) | `click_regular`, `click_body`, `click_help`, `regular` |
| `RES/font/medium.ttf` | Inter Medium 4.001 | same | `click_navigation`, `click_medium`, `medium` |
| `RES/font/semibold.ttf` | Inter SemiBold 4.001 | same | `click_title`, `click_brand`, `click_module`, `click_semibold`, `click_section`, `click_eyebrow`, `semibold`, `clock`, `world_semibold` |
| `RES/font/hud.ttf` | Inter Medium 4.001 (same file as medium) | same | `hud` |
| `RES/font/quicksand_{bold,medium,semibold}.ttf` | Quicksand 3.006 | `RES/fonts/Quicksand-OFL.txt` (OFL 1.1, Reserved Font Name "Quicksand") | nothing: no font JSON or code references them |
| (none) | Fira Sans / Fira Sans Condensed | `RES/fonts/OFL.txt`, `RES/fonts/FiraSansCondensed-OFL.txt` | license files only; no Fira font is shipped |
| `RES/textures/gui/ascii-intro/glyphs.png` | DejaVu Sans Mono rendered to a bitmap | `RES/licenses/ascii-intro-DejaVu.txt` (Bitstream Vera terms, DejaVu changes public domain) | ASCII launch screen |
| `RES/textures/gui/icons/*.png` | Lucide icons rasterized at 96x96 | `RES/licenses/lucide.txt` (ISC) | click GUI |

Inter can be bundled with its OFL text. Quicksand is unused; if the port wants it, keep the OFL text and do not ship a modified version under the name "Quicksand". The mod's own code license is a proprietary EULA (`fabric.mod.json`: `LicenseRef-[ref]Client-EULA`); the port relies on the developer's permission, not on that file.

Other bundled assets and their stated terms (from `RES/licenses/asset-attributions.txt` and the notices next to the assets):

| Assets | Terms | Port |
|---|---|---|
| Knife models/textures (`RES/knives/` bayonet, butterfly, karambit, stiletto + galaxy textures) | Valve CS:GO assets via a MIT-licensed code repository; "The code license does not license model or texture redistribution" | do not bundle |
| Roblox hats (`RES/models/hats/` Dominus family, Valkyrie helms, Sparkle Time fedoras, The Void Star, horns) and the "Sad" emote (converted Roblox animation) | Roblox catalog/Studio exports, no license | do not bundle |
| `RES/sounds/hit/impact.ogg` ("Rust headshot") | supplied to the developer, no license | do not bundle |
| Jump-ring shaders (`RES/shaders/jump/`) and several hit sounds | from an upstream client under a permission granted to the developer only ("inclusion does not establish a general redistribution license") | ask, or replace |
| Sahur pet model (`RES/models/pets/sahur/`), Ledger Nano S model (`RES/knives/ledger_nano_s.*`) | CC BY 4.0 | bundle with attribution |
| Crown/halo meshes, Island Lyrics layout | MIT (Lyrics Cord by polishtraps85) | keep the notice |
| AK-47 emote prop | CC0 | ok |
| Kenney interface sounds, particle sheets | CC0 | ok |
| Cash texture | adapted US government (public-domain) banknote art, marked SPECIMEN | ok |
| Coin pets, Maybach, crypto rock, pickaxe, dress watch, silicone case, Shakespeare bust | original to the developer (trademarked marks drawn after logos) | covered by the developer's permission |
| Logo, `startup-brand.png`, ASCII logo mask, tagline, menu wallpapers | the reference client's brand | replace with the port's own |

### 6.3 Network calls made by ported parts

- Capes: `GET https://textures.minecraft.net/texture/<hash>` through the vanilla skin downloader, cached under the config folder; retried every 30 s after a failure.
- Skin Changer "Copy Player": `api.mojang.com/users/profiles/minecraft/<name>`, `sessionserver.mojang.com/session/minecraft/profile/<uuid>`, then the textures.minecraft.net URL (validated against `https://textures\.minecraft\.net/texture/[a-fA-F0-9]+`).
- WorldLyrics / Island Lyrics: `GET https://lrclib.net/api/get` (fallback `/api/search`) with title, artist, album and duration; the reference User-Agent names the reference client and its site, so it must change. They also read the OS media session (WinRT through JNA on Windows, D-Bus/`playerctl` on Linux, AppleScript to Spotify on macOS).
- Main menu account preview: vanilla `SkinManager` for the signed-in profile.
- Nothing in the ported parts talks to the reference client's servers once the streamed implementations are re-implemented locally. Left out because they do: Prism, the Configs page "Discover" tab, Settings > Account and Updates, the updater, Discord presence (local IPC to the Discord app), sign-in, feature streaming, telemetry.

### 6.4 Content and naming flags

- Religious/national/political content: the "Israel mode" preset (Kippah hat, Star of David crosshair, Israel Flag sky, "Cash" particles), the Star of David default style of CustomCrosshair and JumpFX and a KillFX style, the Israel Flag CustomSky style, and the brand logo itself (a hexagram). Recommend dropping the preset and the flag sky, and choosing neutral defaults.
- Other content to decide on: Boobs, Yart (smoking/vaping), the AK Spray emote, crypto coins and "Rug Pull" chart, meme models (Tung Tung Tung Sahur), the "67" crosshair.
- Every identifier that contains the reference name must be renamed in the port: the asset namespace (`NS`), sound folders `sounds/gui/[ref]/` and events `hit.[ref]_*`, shader folders `shaders/[ref]/` and `shaders/[ref]_material/`, shader defines `[ref]_UI_*`, uniform blocks and fields `[ref]*`, `textures/sky/[ref]_noise.png`, `textures/gui/[ref]/`, JSON key `[ref]Preset`, config folders `[ref]-loader`, `[ref]-client`, `[ref]-appearance.json`, the modules "[ref]", "[ref] Maparts", "[ref] Linux Terminal", the `/[ref]time` command, KeyMapping ids `key.[ref]-client.*`, RenderType ids, mixin names (`[ref]GuiTextMixin`, package `mixin/[ref]/...`), thread names, log tags, defaults such as "[ref]GF".
- `OptionsDefaultsMixin` makes GUI scale 2 the default for new installs (a vanilla behavior change); keep it optional.

### 6.5 Porting risks

1. **Source integrity.** REF was edited by an earlier build effort (static initializers stripped, decoder stubs, placeholder feature classes, a few changed bodies). Every constant here comes from REF121, which is pristine; anything that exists only in REF (Walk Style and Animations implementations, some 26.3-only mixins in `mixin/port263/`) should be double-checked against its 26.3 API use rather than trusted for values.
2. **Missing implementations.** Never captured in either tree: Sky Shader, the HitFX emitter, SelfVisuals, Flame Hands, EchoHand (Java side; shaders exist), Crystal Chams, Item Physic. They have to be designed from their settings, hooks and shaders and will not match exactly.
3. **Undecompiled render methods.** The row/card/button widget (`am` / `yx`), the text field (`a_` / `yu`), parts of the main menu, its buttons, the ASCII intro and the account preview failed to decompile in both trees; their specs were rebuilt from bytecode listings and need a visual check against the running reference client.
4. **Render architecture.** 26.3 records draws into render states (GUI and entities) and uses `renderpearl` pipelines with UBOs and reversed depth; 1.21.11 is close; 1.12.2/1.8.9 are immediate mode with GLSL 120, no depth textures, no FreeType, LWJGL 2 input and Java 8. The SDF shape renderer, blur, fonts, hand/entity attachment (captured head/body matrices) and every post effect need legacy rewrites; the terrain material modules may stay 1.21.11-only.
5. **Licensing and branding.** Several bundled asset groups cannot be redistributed (6.2) and all brand art must be regenerated without the reference name.
6. **Cross-module coupling.** Ported modules read excluded ones: Animations' "Only with aura" reads Kill Aura, Wings' friend preview reads MCFriend, Pets' speech bubbles read the toast system, Headless Korblox reads China Hat's hood state, HitFX's screen impact needs WorldColor's post pass, the cosmetic presets drive a dozen modules. Stub or drop these links.
7. **Native/OS paths.** Lyrics (WinRT/D-Bus/AppleScript) and file pickers (TinyFileDialogs, LWJGL 3 only).

### 6.6 Area notes: network and risks, as found per area

#### Main menu and loading screen

Network calls in these parts:
- Account preview: vanilla `SkinManager` lookup of the current game profile (Mojang session and texture servers), plus the Skin Changer override (cosmetics section). Fine to keep or use the local default skin.
- Update notice and its buttons (`UpdateRuntime`): calls the reference client's update service. Excluded.
- Account switcher dropdown and the license gate in TitleScreenMixin (`auth.v.I()`, sign-in screen): reference client services. Excluded.
- Loading intro, ASCII screen, backdrop, Menu Background module: no network (local files and jar resources only).

Risks:
1. Branding is baked into assets and code: the logo (a white interlaced hexagram), `logo-hd.png`, the 180x180 ASCII mask, the typewriter atlas `startup-brand.png` (frames of the reference name), the wordmark string, the tagline "no limit to the [ref]", and the backgrounds folder name. All must be replaced, and none may be copied (the repo must not contain the reference name, so the atlas must be regenerated from the port's own name and font).
2. Four central render methods (main menu render, button render, ASCII intro, account preview render) did not decompile in either tree; the formulas above were reconstructed from bytecode and should be checked visually against a running reference client if one is available.
3. The loading overlay has no counterpart on 1.8.9/1.12.2 (Forge splash runs on its own thread with its own GL context); the intro must become a post-load overlay there.
4. The goo hover effect needs a custom shader with integer vertex attributes and a CPU distance-field per label; on legacy targets use the soft-glow fallback.
5. The account preview is large (toy physics at 240 Hz, 11 stages, custom player model); scope it down or skip it, and it depends on the cosmetics renderer.
6. The cinematic reveal (welcome pose, logo arc, staggered buttons) is dead code in 2.3.3; implementing it would be a design choice, not a faithful port.
7. The 26.3 tree is not pristine (static blocks stripped, enum constants replaced by `((X)null).field` artifacts); constants here come from REF121. The font-style enum's constant-to-name mapping was lost in both trees (Vineflower dropped the hidden enum names), so the exact faces for the wordmark and button labels are inferred.
8. The backdrop applies to all out-of-world vanilla screens when `customMenu` is on and replaces vanilla list backgrounds; mods that draw their own screens (config screens) get the flat fills too.
9. Forcing GUI scale 2 changes a vanilla default (an external behavior users notice); keep it optional or drop it.

#### Player cosmetics

Network calls made by the ported parts:
- Capes: `GET https://textures.minecraft.net/texture/<hash>` through the vanilla skin downloader, cached on disk; retry every 30 s after a failure.
- Skin Changer Copy Player: `GET https://api.mojang.com/users/profiles/minecraft/<name>`, `GET https://sessionserver.mojang.com/session/minecraft/profile/<uuid>`, then the textures.minecraft.net skin URL (validated by regex).
- Nothing in this section contacts the reference client's servers once the implementations are local.

Risks:
1. Asset licensing. Knife models and textures are Valve CS:GO assets ("The code license does not license model or texture redistribution"). All Dominus, Valkyrie, Sparkle Time fedora, Void Star and the horns meshes are Roblox catalog/Studio exports with no license. The "Sad" emote is converted from a Roblox animation. These cannot be assumed redistributable; plan replacement assets or ship without them. Sahur (CC BY 4.0) and Ledger Nano S (CC BY 4.0) need attribution; the AK-47 prop is CC0; Crown/Halo come from an MIT mod; coin textures, Maybach, crypto rock, pickaxe, watch, Pink Silicone and Shakespeare are original.
2. Missing implementations. SelfVisuals, Flame Hands, EchoHand (Java side), Crystal Chams and Item Physic were never captured in either build; Walk Style and Animations exist only in REF (26.3), and the hat HRN1 pipeline definitions only partly. These must be designed, not ported, and will not match the original exactly.
3. 26.3 tree damage. Static blocks were stripped in REF, so pipelines, enum labels and catalogs exist only in REF121; some REF feature classes contain stub members added by the build effort (for example `b7.m` in the wings code). Cross-check any REF-only class before trusting a constant.
4. Render-state architecture. The cosmetics depend on extraction-time render states and a captured head/body matrix (`k1`, which even proxies `SubmitNodeCollector`). 1.12.2/1.8.9 have neither; the adapters must capture model part matrices inside the player renderer and the attachment math must be expressed against that, or hats/wings will drift from the head when crouching or swimming.
5. Shader portability. Hand Chams, EchoHand, the glow passes and SelfVisuals use GLSL 150/330 with std140 uniform blocks, depth samplers and multiple render targets. 1.8.9/1.12.2 need GLSL 120 rewrites and FBO capture of the hand pass; some machines on 1.8.9 lack FBO support.
6. Content decisions for the user: Boobs, Yart (smoking/vaping, lung-collapse screen effect), AK Spray, the Kippah/Star of David hat, the "Tung Tung Tung Sahur" meme model, crypto coins. The inventory (3.2) marks Boobs and Yart UNSURE; the others are PORT with a note.
7. Emote music depends on an external resource pack with `NS:emote.<name>` sound events; without it emotes are silent (by design).

#### World, effect and HUD-style modules

- Terrain materials: Sodium without an Iris pack -> only Wet Ground and Snow Ground, through a variant of Sodium's chunk program (`SodiumChunkMaterialsMixin`, `SodiumShaderSourceMixin`, `SodiumSnowMeshMixin`, all `@Pseudo` with `require = 0`; the bridge is `ql` in 1.21.11, uses `GL31C`); Realistic Water waves and Waving Foliage keep Sodium's output; any failure or N frames without a draw drops the variant until resource reload. Iris shader pack -> all terrain materials off, snowfall still drawn. 26.3 and 1.21.11 Sodium internals differ (`DefaultChunkRenderer`/`getCompiledPipeline` vs `ShaderChunkRenderer.compileProgram` + `ShaderLoader.getShaderSource`): the hooks are version-specific.
- Fog: paused while `IrisApi.getInstance().isShaderPackInUse()` is true, and when Iris is loaded without that API.
- VulkanMod (1.21.11 `_x`): when `vulkanmod` is loaded, effect buffers rewritten within one frame get separate per-frame storage.
- Everything else in this list does not check Sodium/Iris; on 1.12.2/1.8.9 the equivalent concern is OptiFine (shader packs replace sky, fog and terrain programs, and OptiFine owns `RenderGlobal`/`EntityRenderer` hooks): disable CustomSky, Sky Shader, Fog, the material system and post passes while an OptiFine shader pack is active (reflect `net.optifine.shaders.Shaders.shaderPackLoaded` or `Config.isShaders()`).

Network:
- WorldLyrics / Island Lyrics: HTTPS GET to `lrclib.net` (`/api/get`, fallback `/api/search`) with the track title, artist, album and duration; third party, no account. The User-Agent names the reference client and its domain: replace it. These are the only network calls among the ported modules.
- Excluded here and calling out: Prism (downloads signed artwork from the reference client's server for an active account, `PrismPilot` + `fw` delivery, thread "[ref]-prism-delivery"). NoWeather's feature `qb.h` only verifies a signed entitlement handed over by the loader (no request of its own); drop it.
- Local files only: Maparts (`maparts.json` + user images), Waypoints (`waypoints.json`), CustomCrosshair drawing (setting value).

Risks:
1. Missing implementations: the Sky Shader feature (`q8.jy` / `q8.wh`) and the HitFX emitter (`q8._7` / `q8.oz`) were not captured in either tree; 26.3's `q8/jy.java` and `q8/_7.java` are 7-line placeholders written by the earlier build effort. Both have to be re-authored from their interfaces (`iq`, `y5`), settings and shaders.
2. Terrain material system: a replacement chunk shader with vertex tagging, tied to 26.3/1.21.11 chunk internals and to Sodium internals; no equivalent hook surface on 1.12.2/1.8.9. Consider shipping these four modules on 1.21.11 only, or deferring them.
3. Asset licensing: jump-ring shaders (`RES/shaders/jump/`) and some hit sounds are "second reference client" assets used under a permission given to the reference client's developer only ("inclusion does not establish a general redistribution license for third parties"); the "Rust Headshot" impact sound (`RES/sounds/hit/impact.ogg`) has no license at all. Do not bundle them without separate permission; Kenney sounds and particle sheets are CC0, the sky shaders say "Adapted from a CC0 shader", the Sahur mesh used by KillFX is CC BY 4.0 (attribution required), the Island Lyrics layout derives from MIT code (keep the notice), the cash texture is public-domain BEP artwork. Sources: `RES/licenses/asset-attributions.txt`, `RES/sounds/hit/license.txt`, `RES/textures/particles/kenney-license.txt`.
4. Depth convention: 26.3 assets assume reversed-Z; porting the shaders unchanged to 1.21.11/1.12.2/1.8.9 inverts sky/hand/fog tests.
5. Names that contain the reference client's name and must be renamed in the port: module "[ref] Maparts"; Custom Chat Renderer option "[ref]"; the JumpFX "Only Sprinting" description ("Emit [ref] effects..."); command `/[ref]time`; shader folders `shaders/[ref]/`, `shaders/[ref]_material/`; uniform blocks and fields `[ref]Material`, `[ref]TimeResolution`, `[ref]ColorAlpha`, `[ref]Motion`, `[ref]Camera`, `[ref]Unused*`, `[ref]Rotate*` helpers, define `[ref]_WATER`; RenderType ids `[ref]_effects`, `[ref]_cash`; sound events and files `hit.[ref]_*`; texture `textures/sky/[ref]_noise.png`; log tags and buffer labels ("[ref] sky cube", "[ref] post parameters").
6. Content choices to make explicitly: "Star of David" is the default style of CustomCrosshair and JumpFX and a KillFX style, "Israel Flag" is a CustomSky style, plus meme/crypto content (Tung Tung Sahur, Rug Pull chart, "67" crosshair).
7. 26.3 source edits: the 26.3 tree was modified by a build effort (stripped static initializers, placeholder feature classes, some inlined values); default values and option lists above come from the decoded 1.21.11 copy, which agrees with 26.3 wherever both are readable.
8. Lyrics OS integration: Windows WinRT through JNA, Linux D-Bus/`playerctl`, macOS AppleScript to Spotify (Automation permission prompt): three native paths with their own failure modes; on Java 8 targets the HTTP client must be replaced too.
9. Performance budgets are part of the design (HitFX 1000-particle cap, Ambient 1536 sprites, Celestial 256 flights / 1024 sprites / 4 terrain queries per tick, Player Trail 32 x 128 ribbon points, Pearl 32 pearls / 4096 particles, KillFX 4 finishers); keep them in the port.
