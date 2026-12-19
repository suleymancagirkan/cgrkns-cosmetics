<div align="center">

<img src="branding/title_banner.png" alt="Cgrkn's Cosmetics" width="540" />

# Cgrkn's Cosmetics

**A Minecraft mod for HD skins, HD capes, and multiplayer cosmetic syncing.**

[![Minecraft](https://img.shields.io/badge/Minecraft-26.4.1-52A535?style=flat-square&logo=minecraft&logoColor=white)](https://fabricmc.net/)
[![Fabric](https://img.shields.io/badge/Fabric-Client--Only-DBD0B4?style=flat-square)](https://fabricmc.net/)
[![Java](https://img.shields.io/badge/Java-25_LTS-ED8B00?style=flat-square&logo=openjdk&logoColor=white)](https://adoptium.net/)
[![License](https://img.shields.io/badge/License-Apache_2.0-3B82F6?style=flat-square)](LICENSE)

**English** | [Türkçe](README.md)

</div>

Customize your character with HD skins and capes up to 2048x2048 without breaking the vanilla UI look. Players using the mod see each other's cosmetics, even on servers that don't have the mod installed.

<div align="center">
  <img src="docs/screenshots/01-hd-skin-gui.png" alt="Skin menu" width="760" />
</div>

## Features

- **HD Skins:** Supports skins from `64x64` up to `2048x2048`. Switch between Classic (Steve) and Slim (Alex) arm models.
- **Capes:** 36 official Minecraft capes, plus custom HD cape uploads (`2:1`, OptiFine, or square `.png`). Includes a 3D cape and Elytra preview.
- **Chat Heads:** A 2D head icon reflecting the sender's active skin is shown at the start of every chat message. Works with custom server chat formats and is compatible with Sodium, ImmediatelyFast, and TRender.
- **F5 Nametag & Badge:** See your own nametag in third-person view. Players using the mod get a mod badge on their nametag and in the `TAB` list.
- **Multiplayer Sync:** Works on any server via Cloudflare Worker + R2. Identical files are never uploaded twice (SHA-256), and it runs on Cloudflare's free tier.

<details>
<summary><b>More screenshots</b></summary>
<br />

| Cape Showcase | F5 Nametag | Chat Heads |
| :---: | :---: | :---: |
| <img src="docs/screenshots/02-capes-3d-showcase.png" width="260" /> | <img src="docs/screenshots/03-f5-nametag-badge.png" width="260" /> | <img src="docs/screenshots/04-chat-player-heads.png" width="260" /> |

</details>

## Installation

**Requirements:** Minecraft `26.4.1`, Fabric Loader `0.20.1+`, Fabric API, Java 25.

1. Copy the mod's `.jar` file into your `mods` folder along with Fabric API.
2. Press **`K`** in game. You can change the key under *Options → Controls → Key Binds*.
3. **Skin:** In the `Skins` tab, click **Import PNG** or drag the file onto the menu. Choose the arm type and click **Apply**.
4. **Cape:** Pick a cape in the `Capes` tab and click **Equip Cape**.

<details>
<summary><b>Local folder structure</b></summary>

```text
config/cgrknshdskins/
├── config.json        # Selected skin, model type, cape, and settings
├── sync_token.key     # Locally generated sync key
├── skins/             # Imported skins
├── capes/
│   ├── custom/        # Uploaded custom capes
│   └── cache/         # Downloaded official capes
└── sync_cache/        # Cached textures of other players
```

</details>

## Sync Server (Cloudflare Worker + R2)

To set up your own sync service:

```bash
cd cloudflare-worker
npx wrangler login
npx wrangler r2 bucket create cgrkns-cosmetics
npx wrangler deploy
```

Then paste `https://cgrkns-cosmetics-sync.<account>.workers.dev` into **`K` → `Sync & Settings`** in game and click **Test & Sync**. To make the address the default for everyone, update the `CloudflareSyncManager.DEFAULT_SYNC_API_URL` constant.

## Development

Requires JDK 25.

```bash
./gradlew build       # build/libs/cgrknscosmetics-1.0.0.jar
./gradlew runClient   # Launches the development client
```

## Roadmap

- [x] HD skin support and Classic/Slim model switching
- [x] 3D showcase interface
- [x] Chat head icons
- [x] 36 official capes, custom cape upload, and 3D Elytra preview
- [x] F5 nametag and mod badge
- [x] Cloudflare Worker + R2 sync
- [ ] 3D animated wings system (Dragon / Angel Wings, custom Elytra)

## License

Licensed under the [Apache License 2.0](LICENSE).