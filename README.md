<div align="center">

![VebaStickers Banner](https://cdn.modrinth.com/data/MXMlqbJb/images/61b41a361b2a6b569d8cb2871df1d8d888c21588.jpeg)

# VebaStickers

**Server-side chat stickers and inline emojis for Minecraft Java & Bedrock (GeyserMC/Floodgate).**  
Works on vanilla clients without Forge, Fabric, or custom launchers, with automatic fallback glyphs when players skip the resource pack.

[![Version](https://img.shields.io/badge/version-2.0.0-2563EB?style=flat-square)](https://github.com/Veba-n/VebaStickers/releases/latest)
[![Build](https://github.com/Veba-n/VebaStickers/actions/workflows/build.yml/badge.svg)](https://github.com/Veba-n/VebaStickers/actions/workflows/build.yml)
[![Modrinth](https://img.shields.io/badge/Modrinth-VebaStickers-00AF5C?style=flat-square&logo=modrinth&logoColor=white)](https://modrinth.com/plugin/vebastickers)
[![Java](https://img.shields.io/badge/Java-17%2B-orange?style=flat-square)](https://adoptium.net)
[![Platform](https://img.shields.io/badge/Paper%20%7C%20Purpur%20%7C%20Spigot%20%7C%20Folia-1F2328?style=flat-square)](https://papermc.io)
[![Bedrock](https://img.shields.io/badge/Bedrock-GeyserMC%20%26%20Floodgate-EA580C?style=flat-square)](https://geysermc.org)

[Quick Preview](#preview) · [Features](#features) · [Version Support](#version-support--fallbacks) · [Commands & Permissions](#commands--permissions) · [Building from Source](#building-from-source) · [Türkçe Rehberler](docs/tr/GUIDE_USER.md)

</div>

---

## Preview

| Java Chat (Stickers & Inline Emojis) | Bedrock Chat (GeyserMC) |
|:---:|:---:|
| <img src="https://cdn.modrinth.com/data/cached_images/10b225cc6b6986abea4365b538329d29225445e2_0.webp" width="420" alt="Java chat stickers and emojis" /> | <img src="https://cdn.modrinth.com/data/cached_images/5cd95a19e936a7bb62b6c16e6ad33924a2d93b7c.jpeg" width="420" alt="Bedrock chat stickers and emojis" /> |

| Sticker Gallery (`/sticker`) | 3D Floating Hologram (Java 1.19.4+) |
|:---:|:---:|
| <img src="https://cdn.modrinth.com/data/cached_images/5a36704f3a3a7925b603140364b6cd8e1864a94b.png" width="420" alt="Sticker gallery GUI" /> | <img src="https://cdn.modrinth.com/data/cached_images/913636a8fa6af0b70ed7965837fc83188da0f084_0.webp" width="420" alt="3D floating sticker hologram above player" /> |

---

## Features

- **Separate Stickers & Emojis**: Ships with **71 stickers** (`stickers.yml`) across 4 categories and **101 emojis** (`emojis.yml`) across 6 categories. Stickers render as larger chat graphics with vertical spacing and optional floating holograms; emojis stay compact for inline use in text.
- **Zero-Pack Fallback**: Players who decline or skip the resource pack see mapped native Unicode symbols (`🔥`, `💀`, `❤`) or readable hover tags instead of missing-glyph `□` boxes.
- **Player Onboarding Wizard (`PackPromptMenu`)**: 27-slot join menu letting players pick **Full HD + Custom GUI**, **Stickers Only (Vanilla Chests)**, or **Text Mode (No Pack)**, with a remember-preference toggle and live cache reset via `/vsa remove-cache`.
- **Vanilla Container Preservation**: Leaves standard chests, double chests, ender chests, and admin GUIs untouched. Custom background rendering in the enlarged sticker showcase uses isolated negative-space font glyphs rather than replacing `generic_54.png`.
- **In-Game Emoji Listeners**: Supports emojis in chat (`ChatListener` / `SpigotChatListener`), signs (`SignEmojiListener`), anvils (`AnvilEmojiListener`), books (`BookEmojiListener`), and private message commands (`CommandEmojiListener`).
- **Smart Tab-Completion & Emoticon Mapping**: Prefix-based `:code:` suggestions and optional auto-conversion for common text emoticons (`:)`, `<3`, etc.).
- **Bedrock Crossplay (GeyserMC & Floodgate)**: Generates Bedrock glyph sheets (`glyph_E0.png`–`glyph_F0.png`) and `.mcpack` output, with Cumulus Form UI support for mobile/console players.
- **PlaceholderAPI Hooks**: Exposes both `%vebastickers_*%` and `%veba_*%` identifiers for TAB, scoreboards, holograms, and menus.
- **Discord Integration**: Built-in asynchronous **standalone Discord Webhook bridge** (`/vsa discord`) with customizable avatars and rich embeds, plus a `DiscordSRVHook` translation helper for code/glyph conversion.
- **Migration Engine `[BETA]`**: Imports from ItemsAdder, Oraxen, Nexo, and vanilla `font/*.json` packs via `/vsa` with `--dry-run`, `--overwrite`, and timestamped backup/rollback.
- **Multi-Language Support**: **16 languages** bundled under `src/main/resources/languages/` (`ar`, `de`, `en`, `es`, `fr`, `hi`, `it`, `ja`, `ko`, `nl`, `pl`, `pt`, `ru`, `tr`, `uk`, `zh`).
- **Folia Support & Economy**: Declared `folia-supported: true` in `plugin.yml`, with optional LuckPerms, Vault, and PlayerPoints hooks.

### Pack Size & Built-In Assets

- Built-in template textures (`src/main/resources/pack_template/assets/minecraft/textures`): **~5.6 MB** uncompressed.
- Full generated `VebaStickers_ResourcePack.zip` (Java universal pack): **~9.9 MB** compressed. This includes auto-generated `2048x2048` legacy `unicode_page_e1.png` / `unicode_page_e2.png` sheets (~3.4 MB) for MC 1.12 clients and dual `item/` + `items/` compatibility paths. If you only target modern versions or trim default stickers, the generated pack is smaller.

---

## Scope & Trade-Offs

VebaStickers solves a narrower problem than full custom-content engines. Picking the right plugin depends on what your server needs:

| Area | VebaStickers | Full Asset Suites (ItemsAdder, Oraxen, Nexo) | Lightweight Unicode Emoji Plugins |
|---|---|---|---|
| **Primary scope** | Chat stickers, inline emojis, onboarding & Geyser export | Custom blocks, items, armor, furniture, HUDs & emojis | Text-only or minimal glyph replacements |
| **Pack footprint** | Focused on stickers/emojis (~9.9 MB universal default pack; grows only with added stickers/emojis) | Proportional to your custom blocks, models, sounds, and textures | None or very small |
| **No-pack experience** | Built-in per-item native Unicode / badge fallback | Configurable via font/text rules depending on setup | Native Unicode (or missing glyph if custom font) |
| **Container GUIs** | Leaves vanilla chest textures untouched; isolated negative-space glyphs for showcase view | Modern versions also support negative-space font GUIs without global chest overrides | Vanilla only |
| **Live reload** | Built-in pack rebuild & player cache reset (`/vsa remove-cache`) | Modern versions support reload commands and self-hosting | Reload command |
| **Bedrock (Geyser)** | Built-in `.mcpack` builder + Cumulus Form UI | Typically requires separate pack conversion or addon tools | Native Unicode only |
| **Built-in library** | 101 emojis + 71 stickers included | Bring-your-own or marketplace packs | Usually small built-in set |

---

## Version Support & Fallbacks

VebaStickers compiles against `paper-api:1.20.4-R0.1-SNAPSHOT` with **Java 17** toolchain and `api-version: '1.13'`. **`Java 17+` is required on the server runtime** regardless of Minecraft version.

At startup, `ServerVersion.java` detects the server version and selects compatible pipelines automatically:

| Server Tier | Chat Listener | Resource Pack / Model Pipeline | 3D Floating Holograms | Color / Notes |
|---|---|---|---|---|
| **1.12.x** *(Java 17+ server)* | `AsyncPlayerChatEvent` | OptiFine CIT rules + generated `2048x2048` `unicode_page_*.png` sheets | `ArmorStand` fallback | Legacy 16-color downsampling; modern `font/*.json` and `TextDisplay` are not available on 1.12 clients |
| **1.13 – 1.15** | `AsyncPlayerChatEvent` / Paper fallback | Flattened materials; `CustomModelData` on 1.14+ | `ArmorStand` fallback | Legacy color downsampling |
| **1.16 – 1.20** | Paper `AsyncChatEvent` (Spigot: `AsyncPlayerChatEvent`) | `models/item/paper.json` `CustomModelData` | `TextDisplay` on **1.19.4+**, `ArmorStand` below | Full RGB / Hex colors |
| **1.21+ / 26.x+** | Paper `AsyncChatEvent` (Spigot: `AsyncPlayerChatEvent`) | `items/paper.json` + `models/item/paper.json` | `TextDisplay` (Java only) | `pack.mcmeta` declares `supported_formats` `[3, 64]` and `min_format`/`max_format` `[3, 0]`–`[99, 0]` |

> **Note:** On Spigot/CraftBukkit without Paper's `AsyncChatEvent`, chat handling automatically falls back to `AsyncPlayerChatEvent`. `TextDisplay` holograms are hidden from Bedrock players because font scale matrices do not translate cleanly across Geyser.

---

## Screenshots

### Onboarding Wizard (`PackPromptMenu`)

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/2e84d112329668a6e18dea359384f3f098e2cca3.png" width="380" alt="Full HD + Modern GUI option" />
  <img src="https://cdn.modrinth.com/data/cached_images/9b3c36cd46612ff1e02b7a47373359dd5d95f386.png" width="380" alt="Stickers Only (Vanilla Chests) option" />
</p>
<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/ce4ad743aba745ca533660f3d362ecdafbbe6637.png" width="380" alt="Skip download / text mode option" />
  <img src="https://cdn.modrinth.com/data/cached_images/b75364f7681334a9a432f3556874defb09fea4bb.png" width="380" alt="Remember preference toggle" />
</p>

### Sticker Gallery & 3x3 Enlarged Showcase (`/sticker`)

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/5a36704f3a3a7925b603140364b6cd8e1864a94b.png" width="420" alt="28-slot sticker gallery" />
  <img src="https://cdn.modrinth.com/data/cached_images/fda6d4df36a49b32911f7ab959c8dfc2af175b81.png" width="420" alt="3x3 enlarged sticker showcase" />
</p>

- **Standard Gallery**: 28-slot paginated grid with category tabs, recents, favorites, search, and sound toggle.
- **3x3 Enlarged Showcase**: Displays the selected sticker at 2.6x scale across a 9-slot clickable hitbox.

### Bedrock Form UI (GeyserMC / Floodgate)

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/b9ae74ae180bacd0a60c4e09ec2da1e39be595ca.jpeg" width="270" alt="Bedrock UI 1" />
  <img src="https://cdn.modrinth.com/data/cached_images/2a48ce478b846548752006c7a67370b73ec956bd.jpeg" width="270" alt="Bedrock UI 2" />
  <img src="https://cdn.modrinth.com/data/cached_images/aa11a209d9d7844634d493f92a30994543325c2d.jpeg" width="270" alt="Bedrock UI 3" />
</p>

### Language Selector & Admin Dashboard (`/vsa`)

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/1de8f576ac95c9aff6a00fca65795bc83e282ff6.png" width="280" alt="Language selector menu" />
  <img src="https://cdn.modrinth.com/data/cached_images/7244059b0edb2e36fd510b3920e9ebf0f6866c27.png" width="280" alt="Admin dashboard 1" />
  <img src="https://cdn.modrinth.com/data/cached_images/e572e91fb0adbd8ace9cb72aa9fc4356ecacfe22.png" width="280" alt="Admin dashboard 2" />
</p>

---

## Installation

1. Download the latest `VebaStickers-2.0.0.jar` from [Releases](https://github.com/Veba-n/VebaStickers/releases/latest) or [Modrinth](https://modrinth.com/plugin/vebastickers) (or [build from source](#building-from-source)).
2. Place the JAR into your server's `plugins/` folder.
3. Optional integrations (`softdepend` in `plugin.yml`): `LuckPerms`, `PlaceholderAPI`, `Geyser-Spigot`, `floodgate`, `Vault`, `PlayerPoints`, `DiscordSRV`.
4. Start the server (Java 17+). Default configs, 16 language files, and pack templates are generated in `plugins/VebaStickers/`.
5. Configure pack hosting in `config.yml` (embedded HTTP server, reverse proxy, native delivery, or external CDN URL) and run `/vsa status` to verify delivery.

---

## PlaceholderAPI

Both `%vebastickers_*%` and `%veba_*%` prefixes are registered in `StickerPlugin.java` (`StickerExpansion`).

| Placeholder | Output |
|---|---|
| `%veba_emoji_<id>%` | HD resource pack glyph for an emoji |
| `%veba_sticker_<id>%` | HD resource pack glyph for a sticker |
| `%veba_fallback_<id>%` | Native Unicode fallback character (e.g. `🔥`) |
| `%veba_code_<code>%` | Looks up `:fire:` or `fire` and returns the glyph |
| `%veba_has_<id>%` | `true` or `false` depending on player permission |
| `%veba_total%` | Total loaded stickers + emojis |
| `%veba_total_emojis%` | Total loaded emojis |
| `%veba_total_stickers%` | Total loaded stickers |
| `%veba_categories_count%` | Number of loaded categories |
| `%veba_unlocked_count%` | Unlocked stickers + emojis for the player |
| `%veba_unlocked_emojis%` | Unlocked emojis for the player |
| `%veba_unlocked_stickers%` | Unlocked stickers for the player |
| `%veba_favorites_count%` | Player's favorite count |
| `%veba_recents_count%` | Player's recent count |
| `%veba_sound_status%` | Sound toggle state (`Enabled` / `Disabled`) |
| `%veba_view_mode%` | Player's preferred GUI view mode |

*(Replace `veba_` with `vebastickers_` if you prefer the full prefix.)*

---

## Commands & Permissions

### Player Commands

| Command | Aliases *(incl. localized)* | Description |
|---|---|---|
| `/emoji [gui \| search <q> \| send <id> \| list \| help]` | `/emojis`, `/e`, `/emoteler`, `/ifadeler` | Open the emoji picker or search/send emojis |
| `/sticker [gui \| book \| fav \| recent \| search <q> \| send <id> \| lang <code> \| pack \| toggle \| remove-cache]` | `/s`, `/stickers`, `/emote`, `/emotes`, `/cikartma`, `/cikartmalar`, `/katalog`, `/veba`, `/vebasticker`, `/vebastickers` | Open the sticker gallery or manage personal settings |
| `/sbook` | `/stickerbook`, `/sskitap`, `/skitap` | Open the interactive sticker catalog book |

### Admin Commands (`/stickeradmin`)

Aliases: `/sadmin`, `/vsa`, `/vebaadmin`, `/vadm` (permission: `sticker.admin`).

- `/vsa gui` — Open the admin dashboard GUI.
- `/vsa setup` / `/vsa welcome` — Run quick setup or open the admin guide book.
- `/vsa status` / `/vsa verify` / `/vsa sync` — Inspect runtime version tier, active chat engine, pack delivery, and textures.
- `/vsa reload` — Reload configs, stickers, emojis, and language files.
- `/vsa remove-cache [player]` — Clear cached pack hashes and re-prompt players without restarting.
- `/vsa exportbedrock` — Rebuild and export the Bedrock `.mcpack` bundle.
- `/vsa discord [gui \| status \| test \| toggle \| seturl \| seteventsurl \| mode \| avatar]` — Manage the standalone async Discord webhook bridge.
- `/vsa import` / `/vsa itemsadder` / `/vsa oraxen` / `/vsa nexo` / `/vsa resourcepack` — `[BETA]` Import packs (supports `--dry-run`, `--overwrite`, `--as`, `--category`, `--perm`, `--name`, plus backup/rollback).
- `/vsa add` / `/vsa remove` / `/vsa give` / `/vsa take` / `/vsa ban` / `/vsa unban` / `/vsa price` / `/vsa economy` — Manage items, access, bans, and Vault/PlayerPoints pricing.

### Permissions

| Permission | Default | Description |
|---|---|---|
| `sticker.gui` | `true` | Open sticker gallery and book |
| `sticker.use` | `true` | Send basic stickers |
| `vebastickers.use` | `true` | General permission to use stickers and emojis |
| `vebastickers.emoji.sign` | `true` | Use emojis on signs |
| `vebastickers.emoji.anvil` | `op` | Use emojis when renaming items on anvils |
| `vebastickers.emoji.book` | `true` | Use emojis in books |
| `vebastickers.emoji.command` | `true` | Use emojis in private message commands |
| `sticker.use.*` | `op` | Send all stickers |
| `sticker.vip+` | `op` | Access the VIP+ sticker category |
| `sticker.category.*` | `op` | Access all sticker categories |
| `sticker.bypass.cooldown` | `op` | Bypass chat sticker cooldown |
| `sticker.bypass.limit` | `op` | Bypass per-message sticker/emoji limits |
| `sticker.admin` | `op` | Full administrative access |

---

## Discord Integration

- **Standalone Webhook Bridge (Recommended)**: Configured via `config.yml` or `/vsa discord`. Sends asynchronous HTTP webhooks with player avatars and optional rich embeds without requiring a Discord bot token or DiscordSRV.
- **DiscordSRV Helper**: `DiscordSRVHook` detects `DiscordSRV` when installed and exposes `convertMinecraftToDiscord` / `convertDiscordToMinecraft` helpers using `integrations.discordsrv.custom-emoji-mapping`. For full rich-embed sticker mirroring, use the standalone webhook bridge.

---

## Building from Source

Requirements: **JDK 17+** (Gradle wrapper is included).

```bash
git clone https://github.com/Veba-n/VebaStickers.git
cd VebaStickers

# Build shaded distribution JAR (output: build/libs/VebaStickers-2.0.0.jar)
./gradlew clean shadowJar

# Run JUnit 5 test suite
./gradlew test
```

> Gradle is the primary build system used in CI ([`.github/workflows/build.yml`](.github/workflows/build.yml)). Builds are configured for reproducible output (`preserveFileTimestamps = false`, `reproducibleFileOrder = true`) with `org.bstats` relocated to `com.veba.sticker.lib.bstats`.

### Repository Layout

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/          # Bug report & feature request templates
│   ├── PULL_REQUEST_TEMPLATE.md
│   └── workflows/build.yml      # CI build, obfuscation check, tests & tag releases
├── docs/tr/                     # Turkish user & admin guides
│   ├── GUIDE_ADMIN.md
│   └── GUIDE_USER.md
├── gradle/wrapper/
├── src/
│   ├── main/java/com/veba/sticker/
│   ├── main/resources/          # plugin.yml, config.yml, stickers/emojis.yml, 16 languages, pack_template
│   └── test/java/com/veba/sticker/
├── build.gradle
├── pom.xml
├── settings.gradle
└── LICENSE
```

---

## Documentation

- **Turkish Admin Guide**: [`docs/tr/GUIDE_ADMIN.md`](docs/tr/GUIDE_ADMIN.md)
- **Turkish Player Guide**: [`docs/tr/GUIDE_USER.md`](docs/tr/GUIDE_USER.md)
- **Telemetry**: Anonymous usage metrics are collected via [bStats](https://bstats.org/plugin/bukkit/VebaStickers/34438) (can be disabled in `config.yml`).

---

## Contributing

Bug reports and pull requests are welcome via GitHub Issues and PRs using the templates under `.github/`. Run `./gradlew test` and `./gradlew clean shadowJar` before opening a pull request.

---

## License

See [`LICENSE`](LICENSE) for the current licensing terms governing this repository and its compiled artifacts.
