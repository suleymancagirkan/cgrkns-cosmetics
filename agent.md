You are an expert Minecraft Fabric mod developer. Build a clean, modular, client-side HD Skin & Customization mod on top of the existing empty Fabric template in this repository.

## Project Context
- **Minecraft Version:** 26.4.1
- **Mod Loader:** Fabric (Client-side only — register under `client` entrypoint in `fabric.mod.json`)
- **Java Version:** JDK 25 LTS (auto-detect exact target from `build.gradle` / `gradle.properties`)
- **Mappings:** Auto-detect from `build.gradle` (use only the exact class and method signatures present in this workspace—do NOT rely on outdated 1.20/1.21 signatures).

## Core Goals (Phase 1 — Build Now)
1. **HD Skin Support (up to 2048x2048):**
   - Lift Minecraft's default 64x64 skin resolution restriction using minimal, targeted Mixins (prefer `@Inject` or `@WrapOperation` via MixinExtras; inspect the actual skin downloading/processing classes in 26.4.1 first).
   - Support square HD skin textures up to `2048x2048` (64, 128, 256, 512, 1024, 2048 — validate power-of-two dimensions and enforce a hard max of 2048x2048 to prevent OOM).
   - Preserve crisp rendering (avoid downscaling or cropping `NativeImage`, and properly dispose/release old `DynamicTexture` / texture resources when switching skins to prevent VRAM leaks).
   - Load skins from a local directory (`config/<modid>/skins/`) and allow the player to import a `.png` file from their computer via a native file dialog (with a safe fallback if running headless or on unsupported OS environments).
   - Support both Classic (4px arms) and Slim (3px arms) player models.

2. **Keybind & Vanilla-Style GUI:**
   - Register a configurable keybind (default: `K`) using Fabric API (`KeyBindingHelper`) under a custom category to open the Customization Screen.
   - Design the screen using **strictly Minecraft vanilla-style UI aesthetics** (`Screen`, `Button`, `GuiGraphics`/`DrawContext`, vanilla beveled panels, dark translucent background, pixel-crisp typography, subtle hover/selection highlights). Do NOT use modern flat/web-style overlays.
   - **Layout:**
     - **Left panel:** Live, interactive 3D player model preview rendered with the currently selected HD skin (supports click-and-drag horizontal rotation, idle pose, and toggle between Classic/Slim).
     - **Right panel:** Tabbed navigation designed for future expansion:
       - `Skins` tab (active): Scrollable grid/list of imported local HD skins, showing thumbnail/name/resolution badge (e.g., `1024x1024`), plus buttons for **Import PNG**, **Apply**, **Delete**, and **Model: Classic/Slim**.
       - `Capes` tab (placeholder): Disabled or clean "Coming Soon" vanilla-styled panel ready to hook into the customization system later.
     - **Top/Bottom bar:** Clear title, active resolution limit indicator (`Max: 2048x2048`), and `Done` / `Close` button.

3. **Persistence & Clean Architecture:**
   - Save the selected skin filename, model type (Classic/Slim), and future customization fields in a JSON config file (`config/<modid>/config.json`) using Gson.
   - Structure packages cleanly so **Capes & extra cosmetics** can be added later without refactoring the skin system:
     - `config/` (JSON config & persistence)
     - `skin/` (HD texture loader, validator, cache/registry, local file importer)
     - `cosmetic/` (minimal interface & placeholder registry for future `Cape` support)
     - `mixin/` (minimal Mixins for texture processing & player skin override, registered in `<modid>.mixins.json` under `client`)
     - `client/gui/` (vanilla-styled screen, tabs, 3D player preview widget)
     - `client/keybind/` (Fabric keybinding registration)

## Implementation Rules
- First inspect `build.gradle`, `gradle.properties`, `fabric.mod.json`, `<modid>.mixins.json`, and existing source files before writing any code.
- Verify all Minecraft 26.4.1 and Fabric API class names, method signatures, and rendering APIs directly against the project dependencies.
- Keep Mixins as small and safe as possible; auto-create `config/<modid>/skins/` if missing.
- Ensure `fabric.mod.json` has `"environment": "client"` (or proper `client` entrypoint) so it doesn't crash dedicated servers.
- When finished, run `./gradlew compileJava` (or `./gradlew build`) to verify everything compiles cleanly on Java 25 with zero errors, and fix any issues before summarizing your