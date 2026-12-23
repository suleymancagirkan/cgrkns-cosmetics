<div align="center">

<img src="branding/title_banner.png" alt="Cgrkn's Cosmetics" width="540" />

# Cgrkn's Cosmetics

**Client-side HD Skins, Official & Custom HD Capes, Customizable 3D Wings, Floating 3D Mini Companions, Interactive 3D Wardrobe Room, 3D Photo Studio, and Multiplayer Cosmetic Sync (`1.21` – `26.4.1`).**

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21_--_26.4.1-52A535?style=flat-square&logo=minecraft&logoColor=white)](https://fabricmc.net/)
[![Fabric](https://img.shields.io/badge/Fabric-Client--Only-DBD0B4?style=flat-square)](https://fabricmc.net/)
[![Java](https://img.shields.io/badge/Java-21_%2F_25_LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![License](https://img.shields.io/badge/License-Apache_2.0-3B82F6?style=flat-square)](LICENSE)

</div>

Customize your character with HD skins up to `2048x2048`, 36 official capes, custom HD capes, tintable 3D animated wings, and an in-game 3D Photo Studio without breaking the classic vanilla UI aesthetic. Players using the mod see each other's cosmetics on any server—even vanilla servers without server-side plugins.

<div align="center">
  <img src="docs/screenshots/01-hd-skin-gui.png" alt="Skin & Cosmetics menu" width="760" />
</div>

## Features

- **HD Skins (`64x64` → `2048x2048`):** Drag-and-drop or import `.png` HD skins and switch freely between Classic (Steve) and Slim (Alex) arm models.
- **Official & Custom HD Capes:** Equip any of the 36 official Minecraft capes or upload custom HD capes (`2:1`, OptiFine, or square `.png`) with live 3D showcase preview.
- **Customizable 3D Wings:** 5 sculpted & pixel-art 3D wing styles (*Feathered*, *Dragon*, *Valkyrie*, *Crystal Shard*, *Fairy Butterfly*) plus custom `.png` wing uploads. Customize **Color** (9 presets + animated RGB Chroma), **Scale** (`65%`–`155%`), and **Tilt / Dihedral Angle**, with smooth idle breathing, walk/sprint motion, and Elytra glide replacement.
- **Floating Animated 3D Mini Companions:** Summon reactive 3D mini figurines hovering beside or orbiting your head—including **Mini-Me** (a flying chibi clone of your own active HD skin with waving & fluttering fairy wings/halo!), **Baby Dragon**, **Spirit Phoenix**, **Arcane Orb**, **Flying Axolotl**, or upload any custom Minecraft skin `.png` (`64x64`–`2048x2048`) as a custom floating mini doll!
- **Interactive 3D Dressing & Wardrobe Room (`3B Dolap Odası`):** Step inside a lantern-lit 3D room featuring an animated double-door wooden wardrobe cabinet, a 3D cape stand, a 3D wing wall trophy mount, a floating companion pedestal, and **4 live 3D Armor-Stand Mannequins** wearing your saved outfit presets. Click directly on any 3D furniture in the room to glide the camera and customize, or share portable `CGRKN1:...` outfit style codes!
- **3D Photo Studio & High-Res PNG Exporter:** Pose your character with all equipped HD cosmetics in 5 studio poses (*Heroic*, *Victory Wave*, *Action Walk*, *Sky Glide*, *Back Showcase*) and 4 backdrops (*Transparent PNG*, *Midnight Glow*, *Sunset Gold*, *Collector Card*), orbit the 3D camera, and export `2x2` SSAA posters up to `2048x2560` directly to `config/cgrknshdskins/studio/`.
- **2D Chat Heads:** Renders a sharp 2D face + hat icon matching each sender's active HD skin at the start of every chat message.
- **F5 Nametag & Blue Star Badge:** View your own nametag in third-person (`F5`) and spot fellow mod users via a crisp 4-pointed blue star pixel badge on nametags and in the `TAB` list.
- **Multiplayer Sync (Cloudflare Worker + R2):** Zero-cost, SHA-256 deduplicated cosmetic sync across all supported Minecraft versions (`1.21` through `26.4.1`).

<details>
<summary><b>More screenshots</b></summary>
<br />

| Cape & Wing Showcase | 3D Photo Studio | F5 Nametag & Chat Heads |
| :---: | :---: | :---: |
| <img src="docs/screenshots/02-capes-3d-showcase.png" width="250" /> | <img src="docs/screenshots/05-photo-studio.png" width="250" /> | <img src="docs/screenshots/03-f5-nametag-badge.png" width="250" /> |

</details>

## Supported Minecraft Versions (`1.21` – `26.4.1`)

All 19 stable releases between `1.21` and `26.4.1` are natively supported via 6 engine-band Fabric JARs built into `dist/`:

| Release JAR (`dist/`) | Supported Minecraft Versions | Java |
| :--- | :--- | :---: |
| `cgrknscosmetics-1.0.0+mc1.21-1.21.1.jar` | `1.21`, `1.21.1` | Java 21+ |
| `cgrknscosmetics-1.0.0+mc1.21.2-1.21.4.jar` | `1.21.2`, `1.21.3`, `1.21.4` | Java 21+ |
| `cgrknscosmetics-1.0.0+mc1.21.5-1.21.8.jar` | `1.21.5`, `1.21.6`, `1.21.7`, `1.21.8` | Java 21+ |
| `cgrknscosmetics-1.0.0+mc1.21.9-1.21.11.jar` | `1.21.9`, `1.21.10`, `1.21.11` | Java 21+ |
| `cgrknscosmetics-1.0.0+mc26.1-26.3.jar` | `26.1`, `26.1.1`, `26.1.2`, `26.2`, `26.3` | Java 25+ |
| `cgrknscosmetics-1.0.0+mc26.4-26.4.1.jar` | `26.4`, `26.4.1` | Java 25+ |

## Installation

1. Install **Fabric Loader** and **Fabric API** for your Minecraft version, then drop the matching `cgrknscosmetics-1.0.0+mc....jar` into your `mods/` folder.
2. Press **`K`** in game (configurable under *Options → Controls → Key Binds*).
3. Equip **Skins**, **Capes**, or **3D Wings**, or click **Photo Studio** in the top-right corner to export transparent 4K character renders.

<details>
<summary><b>Local folder structure</b></summary>

```text
config/cgrknshdskins/
├── config.json        # Selected skin, arm model, cape, wing style/color/scale/tilt, and sync settings
├── sync_token.key     # Locally generated Ed25519/HMAC sync token
├── skins/             # Imported HD skins (.png)
├── capes/
│   ├── custom/        # Uploaded custom HD capes (.png)
│   └── cache/         # Cached official capes
├── wings/
│   └── custom/        # Uploaded custom wing textures (.png)
├── companions/
│   └── custom/        # Uploaded custom floating mini-character skins (.png)
├── studio/            # Exported high-res transparent & backdrop PNG posters
└── sync_cache/        # Cached textures of other players
```

</details>

## Sync Server (Cloudflare Worker + R2)

```bash
cd cloudflare-worker
npx wrangler login
npx wrangler r2 bucket create cgrkns-cosmetics
npx wrangler deploy
```

Paste your deployed Worker URL into **`K` → `Sync & Settings`** in game and click **Test & Sync**.

## Building All Versions

Requires **JDK 25** to run Gradle (compiles `:common` and `1.21.x` modules with `--release 21`, and `26.x` modules with `--release 25`):

```bash
./gradlew cleanDist build   # Builds all 6 release JARs into dist/
```

## Roadmap

- [x] HD skin support (`64x64` – `2048x2048`) & Classic/Slim model switching
- [x] 36 official capes + custom HD cape uploads
- [x] 2D HD chat head icons
- [x] Third-person (`F5`) own nametag & 4-pointed blue star mod badge
- [x] Cloudflare Worker + R2 multiplayer sync
- [x] 5 customizable 3D animated wing styles (color, RGB chroma, size, tilt, custom PNG)
- [x] Multi-version Fabric architecture (`1.21` through `26.4.1`)
- [x] In-game 3D Photo Studio & transparent high-res PNG poster exporter
- [x] Floating animated 3D Mini-Figurine Companions (Mini-Me HD clone, Baby Dragon, Spirit Phoenix, Arcane Orb, Flying Axolotl & custom doll PNGs)
- [x] Interactive 3D Dressing & Wardrobe Room with 4 live 3D outfit mannequins & shareable `CGRKN1:...` style codes

## License

Licensed under the [Apache License 2.0](LICENSE).
