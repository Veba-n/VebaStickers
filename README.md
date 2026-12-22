<div align="center">

![VebaStickers Banner](https://cdn.modrinth.com/data/MXMlqbJb/images/61b41a361b2a6b569d8cb2871df1d8d888c21588.jpeg)

# VebaStickers

**Server-side chat stickers and inline emojis for Minecraft Java & Bedrock (GeyserMC / Floodgate).**  
Works on vanilla clients without Forge, Fabric, or custom launchers, with automatic Unicode fallbacks when players skip the resource pack.

[![Version](https://img.shields.io/badge/version-2.0.0-2563EB?style=flat-square)](https://github.com/Veba-n/VebaStickers/releases/latest)
[![Build](https://github.com/Veba-n/VebaStickers/actions/workflows/build.yml/badge.svg)](https://github.com/Veba-n/VebaStickers/actions/workflows/build.yml)
[![Modrinth](https://img.shields.io/badge/Modrinth-VebaStickers-00AF5C?style=flat-square&logo=modrinth&logoColor=white)](https://modrinth.com/plugin/vebastickers)
[![Java](https://img.shields.io/badge/Java-17%2B-orange?style=flat-square)](https://adoptium.net)
[![Platform](https://img.shields.io/badge/Paper%20%7C%20Purpur%20%7C%20Spigot%20%7C%20Folia-1F2328?style=flat-square)](https://papermc.io)
[![Bedrock](https://img.shields.io/badge/Bedrock-GeyserMC%20%26%20Floodgate-EA580C?style=flat-square)](https://geysermc.org)

[Preview](#preview) · [Quick Start](#installation--quick-start) · [Features](#features-in-detail) · [Configuration](#configuration-reference) · [Migration](#migration-engine-beta) · [Troubleshooting](#troubleshooting--faq) · [Türkçe Rehberler](docs/tr/GUIDE_USER.md)

</div>

---

## Table of Contents

- [Preview](#preview)
- [How VebaStickers Works](#how-vebastickers-works)
- [Built-In Content & Pack Size](#built-in-content--pack-size)
- [Scope & Trade-Offs](#scope--trade-offs)
- [Version Support & Fallbacks](#version-support--fallbacks)
- [Installation & Quick Start](#installation--quick-start)
- [Resource Pack Delivery & Deployment Scenarios](#resource-pack-delivery--deployment-scenarios)
- [Features in Detail](#features-in-detail)
  - [Player Onboarding Wizard (`PackPromptMenu`)](#1-player-onboarding-wizard-packpromptmenu)
  - [Sticker Gallery & 3x3 Enlarged Showcase (`/sticker`)](#2-sticker-gallery--3x3-enlarged-showcase-sticker)
  - [Emoji Picker (`/emoji`) & In-Game Listeners](#3-emoji-picker-emoji--in-game-listeners)
  - [Zero-Pack Fallback Engine](#4-zero-pack-fallback-engine)
  - [Smart Chat Tab-Completion & Auto-Replacements](#5-smart-chat-tab-completion--auto-replacements)
  - [3D Floating Holograms Above Heads](#6-3d-floating-holograms-above-heads)
  - [Bedrock Crossplay (GeyserMC & Floodgate)](#7-bedrock-crossplay-geysermc--floodgate)
  - [Shortcuts & Quick Access](#8-shortcuts--quick-access)
  - [Multi-Language Localization (16 Languages)](#9-multi-language-localization-16-languages)
  - [Economy, Shop & LuckPerms Permissions](#10-economy-shop--luckperms-permissions)
  - [Admin Dashboard (`/vsa`)](#11-admin-dashboard-vsa)
- [Discord Integration (Webhook Bridge & DiscordSRV Helper)](#discord-integration)
- [PlaceholderAPI Reference](#placeholderapi-reference)
- [Migration Engine `[BETA]`](#migration-engine-beta)
- [Adding Custom Stickers & Emojis](#adding-custom-stickers--emojis)
- [Commands & Permissions Reference](#commands--permissions-reference)
- [Configuration Reference (`config.yml`)](#configuration-reference)
- [Built-In HTTP Server Endpoints](#built-in-http-server-endpoints)
- [Building from Source & Project Layout](#building-from-source--project-layout)
- [Troubleshooting & FAQ](#troubleshooting--faq)
- [Documentation & Telemetry](#documentation--telemetry)
- [Contributing & License](#contributing--license)

---

## Preview

| Java Chat (Stickers & Inline Emojis) | Bedrock Chat (GeyserMC) |
|:---:|:---:|
| <img src="https://cdn.modrinth.com/data/cached_images/10b225cc6b6986abea4365b538329d29225445e2_0.webp" width="420" alt="Java chat stickers and emojis" /> | <img src="https://cdn.modrinth.com/data/cached_images/5cd95a19e936a7bb62b6c16e6ad33924a2d93b7c.jpeg" width="420" alt="Bedrock chat stickers and emojis" /> |

| Sticker Gallery (`/sticker` — 28-Slot Grid) | 3D Floating Hologram Above Player |
|:---:|:---:|
| <img src="https://cdn.modrinth.com/data/cached_images/5a36704f3a3a7925b603140364b6cd8e1864a94b.png" width="420" alt="28-slot sticker gallery GUI" /> | <img src="https://cdn.modrinth.com/data/cached_images/913636a8fa6af0b70ed7965837fc83188da0f084_0.webp" width="420" alt="3D floating sticker hologram above player" /> |

---

## How VebaStickers Works

VebaStickers keeps **stickers** (`VisualItemType.STICKER`) and **emojis** (`VisualItemType.EMOJI`) separated end-to-end — in YAML config, GUI menus, per-message limits, and chat rendering:

- **Stickers** are large chat graphics (meant to stand out like Telegram/WhatsApp stickers) with vertical line padding so consecutive messages do not overlap, optional floating holograms above the sender's head, and a dedicated catalog browser (`/sticker`).
- **Emojis** are compact inline glyphs designed to blend naturally into sentences, signs, renamed items, books, private messages, TAB lists, and scoreboards (`/emoji`).
- **Per-Viewer Rendering**: Each player's chosen resource pack mode (`FULL_GUI`, `STICKERS_ONLY`, or text-only fallback) determines what they receive. A player who accepted the pack sees the custom font glyph; a player on the same server who declined it sees a configured native Unicode character (`🔥`, `💀`, `❤`) or readable label instead of a missing-glyph `□` box.
- **No Global Chest Overrides**: Standard survival/creative chests, double chests, ender chests, and admin menus keep vanilla textures. Only the enlarged 3x3 showcase view prepends an isolated negative-space backdrop glyph (`<white>\uF808\uEE01\uF8F0</white>`) to its inventory title.

---

## Built-In Content & Pack Size

| Content Type | Count | Config File | Default Categories |
|---|---:|---|---|
| **Stickers** | **71** | `src/main/resources/stickers.yml` | `cats`, `dogs`, `enik_enike`, `special_characters` |
| **Emojis** | **101** | `src/main/resources/emojis.yml` | `smileys`, `essentials`, `minecraft`, `memes`, `ranks`, `symbols` |
| **Languages** | **16** | `src/main/resources/languages/*.yml` | `ar`, `de`, `en`, `es`, `fr`, `hi`, `it`, `ja`, `ko`, `nl`, `pl`, `pt`, `ru`, `tr`, `uk`, `zh` |

**Resource pack disk footprint (measured on current v2.0.0 assets):**

- Raw template textures in `src/main/resources/pack_template/assets/minecraft/textures`: **~5.6 MB** uncompressed.
- Generated universal Java pack (`VebaStickers_ResourcePack.zip`): **~9.9 MB** compressed (705 entries).
  - Includes auto-generated `2048x2048` legacy bitmap sheets (`unicode_page_e1.png` ~2.8 MB, `unicode_page_e2.png` ~0.6 MB) for Minecraft 1.12 clients.
  - Includes both `textures/item/` and `textures/items/` compatibility paths for legacy and modern client pipelines.
  - Removing unused default stickers or targeting only modern clients significantly reduces the resulting zip size.

---

## Scope & Trade-Offs

VebaStickers focuses solely on chat stickers, inline emojis, player onboarding, Discord webhook mirroring, and Bedrock pack export. Choosing the right tool depends on what your server actually needs:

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

VebaStickers compiles against `paper-api:1.20.4-R0.1-SNAPSHOT` with a **Java 17** toolchain, `api-version: '1.13'`, and `folia-supported: true` in `plugin.yml`.

> **Runtime requirement:** **Java 17+** is required regardless of which Minecraft version your server runs.

At startup, `ServerVersion.java` detects the server software and version, routing chat, resource packs, and holograms into the matching tier:

| Server Tier | Chat Engine | Resource Pack / Item Model Pipeline | 3D Floating Holograms | Color / Notes |
|---|---|---|---|---|
| **1.12.x** *(requires Java 17+ JVM)* | `AsyncPlayerChatEvent` | OptiFine CIT rules + auto-generated `2048x2048` `unicode_page_*.png` sheets | `ArmorStand` | Legacy 16-color downsampling. Modern `font/*.json` and `TextDisplay` do not exist on 1.12 clients |
| **1.13 – 1.15** | `AsyncPlayerChatEvent` | Flattened materials; `CustomModelData` on 1.14+ | `ArmorStand` | Legacy color downsampling |
| **1.16 – 1.20** | Paper `AsyncChatEvent` *(Spigot: `AsyncPlayerChatEvent`)* | `models/item/paper.json` `CustomModelData` overrides | `ArmorStand` (default) or `TextDisplay` (1.19.4+) | Full Hex / RGB MiniMessage support |
| **1.21+ / 26.x+** | Paper `AsyncChatEvent` *(Spigot: `AsyncPlayerChatEvent`)* | `items/paper.json` + `models/item/paper.json` | `ArmorStand` (default) or `TextDisplay` (Java only) | `pack.mcmeta` declares `supported_formats: [3, 64]` and `min_format`/`max_format: [3, 0]–[99, 0]` |

Check which tier and engine are active at any time with:

```text
/vsa status
```

It prints the detected server version, active chat engine (`AsyncChatEvent` vs `AsyncPlayerChatEvent`), model pipeline (`CustomModelData` vs `OptiFine CIT`), hologram support, and pack delivery status.

---

## Installation & Quick Start

1. **Requirements**:
   - Paper, Purpur, Spigot, CraftBukkit, or Folia server running **Java 17 or newer**.
   - Optional plugins (`softdepend` in `plugin.yml`): `LuckPerms`, `PlaceholderAPI`, `Geyser-Spigot`, `floodgate`, `Vault`, `PlayerPoints`, `DiscordSRV`.
2. **Install**:
   - Download `VebaStickers-2.0.0.jar` from [GitHub Releases](https://github.com/Veba-n/VebaStickers/releases/latest) or [Modrinth](https://modrinth.com/plugin/vebastickers) (or [build from source](#building-from-source--project-layout)).
   - Place the JAR inside your server's `plugins/` folder and restart the server.
3. **First Boot**:
   - The plugin creates `plugins/VebaStickers/` with `config.yml`, `stickers.yml`, `emojis.yml`, `messages.yml`, and 16 files under `languages/`.
   - If `performance.async-pack-generation: true` (default), it builds the Java resource pack off the main thread.
   - If `Geyser-Spigot` is detected (or when running `/vsa exportbedrock`), it compiles `VebaStickers_Bedrock.mcpack` and drops it into `plugins/Geyser-Spigot/packs/`.
4. **Verify**:
   - Join as an operator and run `/vsa status` and `/vsa verify`.
   - Open `/vsa setup` or `/vsa welcome` to walk through initial settings and test Discord/pack delivery.
   - If players connect behind a shared host or reverse proxy, configure `http-server` / `pack-delivery` as described below.

---

## Resource Pack Delivery & Deployment Scenarios

The built-in micro HTTP server (`PackHttpServer`) serves the pack directly with IP rate limiting (`30 req/min` default) and HTTP Range request resume support. When `pack-delivery.strategy` is `"AUTO"`, VebaStickers falls back in order: **Embedded HTTP Server → `server.properties` → `fallback-url`**.

### Scenario 1 — Direct IP & Port (Default, VPS / Dedicated)

Open TCP port `8085` (or your chosen port) in your firewall:

```yaml
http-server:
  enabled: true
  port: 8085
  host: "auto"
  public-url: ""
```

Players receive `http://<SERVER_IP>:8085/pack.zip`.

### Scenario 2 — Custom Domain Without Reverse Proxy

```yaml
http-server:
  enabled: true
  port: 8085
  host: "mc.myserver.com"
  public-url: ""
```

Players receive `http://mc.myserver.com:8085/pack.zip`.

### Scenario 3 — Nginx / Caddy Reverse Proxy with HTTPS (Recommended for Production)

Configure `config.yml`:

```yaml
http-server:
  enabled: true
  port: 8085
  public-url: "https://pack.myserver.com"
```

Example Nginx location block:

```nginx
server {
    listen 443 ssl;
    server_name pack.myserver.com;

    location / {
        proxy_pass http://127.0.0.1:8085;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    }
}
```

Players receive `https://pack.myserver.com/pack.zip` over TLS without exposing port `8085`.

### Scenario 4 — Shared Hosting (No Extra Open Ports)

If your host blocks extra ports, VebaStickers can write the pack URL into `server.properties` (requires a restart to apply) or serve from an external CDN:

```yaml
http-server:
  enabled: false

pack-delivery:
  strategy: "EXTERNAL"
  fallback-to-server-properties: false
  fallback-url: "https://cdn.example.com/VebaStickers_ResourcePack.zip"
```

To force a fresh download on clients after modifying textures or changing URLs, run:

```text
/vsa remove-cache          # Clears saved choice & hash for yourself / prompts again
/vsa remove-cache <player> # Targets a specific player
```

---

## Features in Detail

### 1. Player Onboarding Wizard (`PackPromptMenu`)

Instead of forcing every player into a custom UI pack immediately, new players get a 27-slot setup menu on join with a persistent remember-preference toggle:

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/2e84d112329668a6e18dea359384f3f098e2cca3.png" width="380" alt="Full HD + Modern GUI option" />
  <img src="https://cdn.modrinth.com/data/cached_images/9b3c36cd46612ff1e02b7a47373359dd5d95f386.png" width="380" alt="Stickers Only (Vanilla Chests) option" />
</p>
<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/ce4ad743aba745ca533660f3d362ecdafbbe6637.png" width="380" alt="Skip download / text mode option" />
  <img src="https://cdn.modrinth.com/data/cached_images/b75364f7681334a9a432f3556874defb09fea4bb.png" width="380" alt="Remember preference toggle" />
</p>

| Mode | Pack Downloaded? | Experience |
|---|---|---|
| **Full HD + Modern GUI** (`FULL_GUI`) | Yes | High-res chat stickers, emojis, and themed custom GUI overlays |
| **Stickers Only (Vanilla Chests)** | Yes | High-res chat stickers and emojis, while keeping plain vanilla chest menus |
| **Skip Download (Text Mode)** | No | Zero downloads; players receive native Unicode fallback symbols (`🔥`, `💀`, `❤`) and hover tooltips |

Players can reopen the pack prompt anytime via `/sticker pack` or clear their saved preference with `/sticker remove-cache`.

---

### 2. Sticker Gallery & 3x3 Enlarged Showcase (`/sticker`)

`StickerMenu` provides two viewing modes inside a 54-slot inventory (players toggle between them via `/sticker mode`, `/sticker style`, or the GUI button):

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/5a36704f3a3a7925b603140364b6cd8e1864a94b.png" width="420" alt="28-slot sticker gallery" />
  <img src="https://cdn.modrinth.com/data/cached_images/fda6d4df3a3a7925b603140364b6cd8e1864a94b.png" width="420" alt="3x3 enlarged sticker showcase" />
</p>

- **28-Slot Grid Mode (default)** — Shows 28 stickers per page (`GRID_SLOTS`: rows 2–5, columns 2–8) for fast browsing, with category tabs, **Favorites**, **Recents**, chat search prompt (`/sticker search <query>`), sound toggle, and language selector.
- **3x3 Enlarged Showcase Mode (`MEGA`)** — Shows **2 enlarged stickers per page**, where each sticker genuinely occupies a **3x3 slot block** as a unified clickable hitbox:
  - Left sticker block: slots `10, 11, 12 / 19, 20, 21 / 28, 29, 30`
  - Right sticker block: slots `14, 15, 16 / 23, 24, 25 / 32, 33, 34`
  - Clicking any of the 9 slots inside a block immediately sends that sticker.
  - The 54-slot title prepends the negative-space backdrop glyph `<white>\uF808\uEE01\uF8F0</white>` so standard chests are never affected.
- **Sticker Catalog Book (`/sbook`)** — Opens a written-book-style interactive catalog where clicking entries triggers stickers directly.

---

### 3. Emoji Picker (`/emoji`) & In-Game Listeners

Use `/emoji` (or `/e`, `/emojis`, `/emoteler`, `/ifadeler`) to browse all 101 built-in emojis across 6 categories, search by name/code, or send one directly (`/emoji send <id>`).

Beyond main chat, dedicated listeners inject emojis into four additional areas (each toggleable under `integrations:` in `config.yml` and gated by its own permission):

| Surface | Listener Class | Config Key | Permission | Notes |
|---|---|---|---|---|
| **Signs** | `SignEmojiListener` | `integrations.signs.enabled` | `vebastickers.emoji.sign` | Set `use-fallback-char: true` if you want native Unicode characters written onto signs instead of PUA glyphs |
| **Anvils** | `AnvilEmojiListener` | `integrations.anvils.enabled` | `vebastickers.emoji.anvil` | Default `op` — lets players place emojis in renamed items |
| **Books** | `BookEmojiListener` | `integrations.books.enabled` | `vebastickers.emoji.book` | Converts `:emoji:` codes inside written books |
| **Private / Broadcast Commands** | `CommandEmojiListener` | `integrations.commands.enabled` | `vebastickers.emoji.command` | Monitors `msg`, `tell`, `whisper`, `w`, `r`, `reply`, `broadcast`, `bc`, `shout`, `me` by default (configurable via `monitored-commands`) |

---

### 4. Zero-Pack Fallback Engine

Resource packs are optional (`force-pack: false` by default). For every chat message containing stickers or emojis, VebaStickers builds viewer-appropriate components:

- Players **with** the pack see the custom resource-pack glyph (`\uE101`, `\uE201`, etc.) with optional hover tooltip and click action (`SUGGEST_COMMAND` by default so clicking a sticker prefills its code).
- Players **without** the pack see the item's `fallback` Unicode symbol (e.g. `🔥`, `💀`, `❤️`, `⭐`) or formatted hover tag — avoiding broken `□` missing-glyph boxes in chat.
- You can also expose the fallback character anywhere via PlaceholderAPI: `%veba_fallback_<id>%`.

---

### 5. Smart Chat Tab-Completion & Auto-Replacements

- **Colon Tab-Completion** (`settings.tab-completion-enabled: true`): Typing `:` followed by a prefix in chat triggers dynamic suggestions with available sticker and emoji codes.
- **Emoticon Auto-Conversion** (`auto-replacements.enabled: true`): Translates classic ASCII emoticons into `:code:` emojis automatically. Default mappings in `config.yml`:

  | Input | Mapped Code | Input | Mapped Code |
  |---|---|---|---|
  | `:)` | `:smile:` | `:D` / `xD` | `:laugh:` |
  | `<3` | `:heart:` | `</3` | `:broken_heart:` |
  | `;)` | `:wink:` | `:(` | `:sob:` |
  | `B)` | `:cool:` | `:fire:`, `:skull:`, `:star:`, `:gg:`, `:rip:` | Same code |

  Add or override any mapping under `auto-replacements.map` and run `/vsa reload`.

---

### 6. 3D Floating Holograms Above Heads

When a player sends a sticker in chat, `FloatingStickerManager` can briefly display it floating above their head (`floating-stickers.duration-ticks: 70` = 3.5 seconds, `height-offset: 2.15`, `hide-from-sender: true`).

Two engines are supported via `floating-stickers.type`:

| Value | Compatibility | Notes |
|---|---|---|
| **`ARMOR_STAND`** *(default / `AUTO`)* | MC **1.12 – 1.21.4+** (Java **and** Bedrock) | Invisible marker armor stand equipping the custom sticker model; visible to both Java and Geyser players |
| **`TEXT_DISPLAY`** | MC **1.19.4+** (Java only) | Uses modern `TextDisplay` billboard entities with configurable `scale` (`2.2` default); automatically hidden from Bedrock players because font scale matrices do not translate across Geyser |

Toggle holograms globally or per-setup via `/vsa toggleholo` or `/vsa hologram`.

---

### 7. Bedrock Crossplay (GeyserMC & Floodgate)

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/b9ae74ae180bacd0a60c4e09ec2da1e39be595ca.jpeg" width="270" alt="Bedrock UI 1" />
  <img src="https://cdn.modrinth.com/data/cached_images/2a48ce478b846548752006c7a67370b73ec956bd.jpeg" width="270" alt="Bedrock UI 2" />
  <img src="https://cdn.modrinth.com/data/cached_images/aa11a209d9d7844634d493f92a30994543325c2d.jpeg" width="270" alt="Bedrock UI 3" />
</p>

`BedrockPackManager` and `GeyserFormService` handle Bedrock players connecting via GeyserMC and Floodgate:

- **Automatic Glyph Atlases**: Generates 16x16 Bedrock sprite sheets (`glyph_E0.png`, `glyph_E1.png`, `glyph_E2.png`, `glyph_F0.png`) and `font/glyph_mapping.json` inside `VebaStickers_Bedrock.mcpack` while avoiding Xbox controller glyph collisions.
- **Auto-Deployment to Geyser**: Automatically copies `VebaStickers_Bedrock.mcpack` into `plugins/Geyser-Spigot/packs/` (also checks `Geyser/` and `geyser/`). Rebuild manually anytime with `/vsa exportbedrock`.
- **Touch-Friendly Cumulus Form UI**: Bedrock players receive native Bedrock Forms when running `/sticker`, `/sticker form`, `/sticker mobile`, `/sticker bedrock`, or tapping the Bedrock Emote button (`shortcuts.bedrock-emote-button: true`).
- **Chat Tap Inspect**: When `floating-stickers.bedrock-click-inspect: true`, tapping stickers opens a rich inspection modal.

---

### 8. Shortcuts & Quick Access

All shortcuts live under `shortcuts:` in `config.yml`:

- `shortcuts.java-double-f: true` — Double-tap `F` (Swap Hand) with empty hands to open `/sticker`.
- `shortcuts.java-shift-f: true` — Press `Shift + F` with an empty hand to open `/sticker`.
- `shortcuts.bedrock-emote-button: true` — Tap the Emote button on Bedrock/mobile clients to open the Form sticker picker.

---

### 9. Multi-Language Localization (16 Languages)

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/1de8f576ac95c9aff6a00fca65795bc83e282ff6.png" width="420" alt="In-game language selector menu" />
</p>

Bundled languages (`src/main/resources/languages/`):

`ar` (Arabic) · `de` (German) · `en` (English) · `es` (Spanish) · `fr` (French) · `hi` (Hindi) · `it` (Italian) · `ja` (Japanese) · `ko` (Korean) · `nl` (Dutch) · `pl` (Polish) · `pt` (Portuguese) · `ru` (Russian) · `tr` (Turkish) · `uk` (Ukrainian) · `zh` (Chinese)

- Set the server default with `language: "en"`.
- Enable `per-player-language: true` to auto-detect client locales and let players switch languages anytime via `/sticker lang <code>` or the Language GUI button.
- Admins can override server/player language with `/vsa lang`.

---

### 10. Economy, Shop & LuckPerms Permissions

- Works with **Vault** and **PlayerPoints** when installed; otherwise falls back to built-in balance/points tracking (`starting-balance`, `starting-points`).
- Set prices directly in-game with `/vsa price` or manage shop toggles with `/vsa economy`.
- Grant or revoke access per player, per pack, or per LuckPerms group:

```text
# Give a player access to a single sticker or entire pack
/vsa give <player> <sticker_id>
/vsa givepack <player> <category_id>

# LuckPerms examples
/lp group vip permission set sticker.vip+ true
/lp group admin permission set sticker.bypass.cooldown true
/lp group admin permission set sticker.bypass.limit true
```

---

### 11. Admin Dashboard (`/vsa`)

<p align="center">
  <img src="https://cdn.modrinth.com/data/cached_images/7244059b0edb2e36fd510b3920e9ebf0f6866c27.png" width="400" alt="Admin Dashboard Overview" />
  <img src="https://cdn.modrinth.com/data/cached_images/e572e91fb0adbd8ace9cb72aa9fc4356ecacfe22.png" width="400" alt="Admin Dashboard Settings" />
</p>

Run `/vsa` (or `/vsa gui`, `/stickeradmin`) to open the management hub without editing YAML files manually:

- View runtime tier, pack hash, HTTP server state, and active item counts.
- Manage stickers, categories, prices, bans, and LuckPerms group assignments.
- Open the Discord Webhook configuration GUI (`/vsa discord`).
- Trigger imports from ItemsAdder, Oraxen, Nexo, or vanilla resource packs.
- Rebuild packs, export Bedrock `.mcpack`, and clear player caches live.

---

## Discord Integration

VebaStickers supports two complementary options:

### 1. Standalone Async Discord Webhook Bridge (Recommended)

No bot token or DiscordSRV required. Messages dispatch from a background worker queue with HTTP 429 rate-limit protection (`rate-limit-delay-ms: 250`, `queue-capacity: 500`).

**Quick setup via commands:**

```text
/vsa discord seturl https://discord.com/api/webhooks/...
/vsa discord seteventsurl https://discord.com/api/webhooks/...   # optional separate channel
/vsa discord mode ALL_CHAT                                     # ALL_CHAT | STICKERS_AND_EMOJIS | STICKERS_ONLY
/vsa discord avatar MC_HEADS                                   # MC_HEADS | CRAVATAR | MINOTAR | VISAGE | CUSTOM
/vsa discord toggle
/vsa discord test
```

**Supported features:**
- Separate webhook URLs for chat vs server events (`events-url`).
- 3D player head avatar rendering via `MC_HEADS`, `CRAVATAR`, `MINOTAR`, `VISAGE`, or custom `{uuid}`/`{name}` URL template.
- Rich embeds for stickers (`embed-color`, `embed-title`, `show-player-author`, `embed-footer`).
- Event mirroring with individual toggles and embed templates: **Join**, **Quit**, **Death**, **Advancement** (`filter-recipes: true` avoids recipe spam), and **Server Start/Stop**.
- Mass-ping protection (`filter-mentions: true` strips `@everyone` and `@here`).
- Custom Discord emoji mapping (`custom-emoji-mapping`), including custom guild emojis `<:name:ID>`.

### 2. DiscordSRV Translation Helper (`DiscordSRVHook`)

If `DiscordSRV` is installed, `DiscordSRVHook` detects it and exposes `convertMinecraftToDiscord(text)` and `convertDiscordToMinecraft(text)` helper methods using `integrations.discordsrv.custom-emoji-mapping`. For full rich-embed sticker mirroring out of the box, use the standalone webhook bridge above.

---

## PlaceholderAPI Reference

`StickerPlugin.java` registers **both** `%vebastickers_*%` and `%veba_*%` identifiers via `StickerExpansion`.

| Placeholder | Description / Output |
|---|---|
| `%veba_emoji_<id>%` | HD resource pack glyph for an emoji |
| `%veba_sticker_<id>%` | HD resource pack glyph for a sticker |
| `%veba_fallback_<id>%` | Native Unicode fallback character (e.g. `🔥`) |
| `%veba_code_<code>%` | Looks up `:fire:` or `fire` and returns its glyph |
| `%veba_has_<id>%` | `true` or `false` based on player permission |
| `%veba_total%` | Total loaded stickers + emojis |
| `%veba_total_emojis%` | Total loaded emojis |
| `%veba_total_stickers%` | Total loaded stickers |
| `%veba_categories_count%` | Number of loaded categories |
| `%veba_unlocked_count%` | Unlocked stickers + emojis for the player |
| `%veba_unlocked_emojis%` | Unlocked emojis for the player |
| `%veba_unlocked_stickers%` | Unlocked stickers for the player |
| `%veba_favorites_count%` | Player's saved favorite count |
| `%veba_recents_count%` | Player's recent sticker count |
| `%veba_sound_status%` | Sound toggle state (`§aEnabled` / `§cDisabled`) |
| `%veba_view_mode%` | Player's preferred GUI view mode |

*Every placeholder works identically with the `%vebastickers_*%` prefix.*

**Example usage:**
- **TAB / Scoreboards / Chat Formats**: Place `%veba_emoji_crown%` or `%veba_code_fire%` inside prefixes, suffixes, or scoreboard lines.
- **Fallback-safe menus (DeluxeMenus, Holograms)**: Use `%veba_fallback_star%` for text shown to clients without the resource pack.

---

## Migration Engine `[BETA]`

`PackImportManager` supports importing existing emoji/sticker assets from:

- **ItemsAdder** (`itemsadder` / `ia` / `items_adder`)
- **Oraxen** (`oraxen` / `orx`)
- **Nexo** (`nexo` / `nx`)
- **Vanilla `font/*.json` Resource Packs** (`resourcepack` / `rp` / `vanilla`)
- **Single PNG images** (`/vsa importimage`)

**Safety flags supported in `/vsa`:**

| Flag | Aliases | Purpose |
|---|---|---|
| `--dry-run` | `--dryrun`, `--preview` | Preview what would be imported without writing any files |
| `--overwrite` | `--force` | Allow overwriting existing IDs on conflict |
| `--as <type>` | `--type` | Import as emoji or sticker |
| `--source <src>` | `--from` | Force source format parser |
| `--category <id>` | `--cat` | Target category ID |
| `--perm <node>` | `--permission` | Assign permission node to imported items |
| `--name <label>` | — | Custom display name |

**Backup & Rollback:** Imports create timestamped backup snapshots before modifying configuration files. `rollbackImportAsync(backupId)` / `/vsa restore` reverts an import if something looks wrong. Always run `--dry-run` first on production servers.

---

## Adding Custom Stickers & Emojis

You can add assets either through `/vsa add` / `/vsa importimage` or manually in `plugins/VebaStickers/stickers.yml` / `emojis.yml`:

1. Place your PNG texture in the pack template/textures directory (keep stickers square, e.g. `128x128`, and emojis compact, e.g. `16x16`–`64x64`).
2. Add an entry to `stickers.yml` or `emojis.yml` with a unique `id`, `:code:`, PUA Unicode character (`\uE000–\uF8FF`, avoiding collisions), `custom-model-data`, `category`, and `fallback` native Unicode character.
3. Run `/vsa verify` to check for missing textures or conflicts.
4. Run `/vsa reload` (and `/vsa exportbedrock` if using GeyserMC).
5. Run `/vsa remove-cache` if testing with a client that already cached the previous pack hash.

---

## Commands & Permissions Reference

### Player Commands

| Command | Aliases *(incl. localized)* | Description |
|---|---|---|
| `/emoji [gui \| search <q> \| send <id> \| list \| help]` | `/emojis`, `/e`, `/emoteler`, `/ifadeler` | Open the emoji picker, search, list, or send emojis |
| `/sticker [subcommand]` | `/s`, `/stickers`, `/emote`, `/emotes`, `/cikartma`, `/cikartmalar`, `/katalog`, `/veba`, `/vebasticker`, `/vebastickers` | Open the sticker gallery or manage personal preferences |
| `/sbook` | `/stickerbook`, `/sskitap`, `/skitap` | Open the interactive sticker catalog book |

Key `/sticker` subcommands: `gui`, `book`, `mode`/`style`, `fav`/`favorites`, `recent`/`recents`, `search <q>`, `cancelsearch`, `send <id>`, `inspect <id>`, `toggle`, `lang <code>`, `pack`/`rp`, `form`/`bedrock`, `remove-cache`, `help`.

### Administrative Commands (`/stickeradmin`)

Aliases: `/sadmin`, `/vsa`, `/vebaadmin`, `/vadm` *(permission: `sticker.admin`)*.

| Command | Purpose |
|---|---|
| `/vsa gui` *(or `/vsa menu`, `/vsa panel`)* | Open the interactive Admin Dashboard GUI |
| `/vsa setup` / `/vsa welcome` | Run quick setup or open the interactive admin guide book |
| `/vsa status` / `/vsa verify` / `/vsa sync` | Inspect version tier, chat engine, delivery status, and scan textures |
| `/vsa reload` | Reload config, stickers, emojis, and language files |
| `/vsa pack` / `/vsa resendpack` | Rebuild and resend the Java resource pack |
| `/vsa remove-cache [player]` | Clear cached pack hashes and re-prompt without restarting |
| `/vsa exportbedrock` | Rebuild and export `VebaStickers_Bedrock.mcpack` |
| `/vsa import` / `/vsa importemojis` / `/vsa importimage` | `[BETA]` Import packs or single images |
| `/vsa itemsadder` / `oraxen` / `nexo` / `resourcepack` | `[BETA]` Source-specific pack migration commands |
| `/vsa purge` / `/vsa restore` | Purge or restore import/backup snapshots |
| `/vsa add` / `remove` / `give` / `take` / `givepack` / `takepack` | Manage items and player unlocks |
| `/vsa category [create \| delete \| list]` | Manage categories |
| `/vsa sticker [move \| delete \| info]` | Move, delete, or inspect individual stickers |
| `/vsa ban` / `/vsa unban` | Ban or unban players from using stickers |
| `/vsa price` / `/vsa economy` | Configure Vault / PlayerPoints shop pricing |
| `/vsa hologram` / `/vsa toggleholo` | Configure or toggle 3D floating holograms |
| `/vsa lang` | Change server/player language settings |
| `/vsa discord [gui \| status \| test \| toggle \| seturl \| seteventsurl \| mode \| avatar]` | Manage the standalone async Discord Webhook bridge |
| `/vsa stats` / `/vsa top` / `/vsa list` / `/vsa info` / `/vsa test` | Usage stats, inspection, and diagnostics |
| `/vsa update` | Check Modrinth/GitHub update status |

### Permissions

| Permission | Default | Description |
|---|---|---|
| `sticker.gui` | `true` | Open sticker gallery and book |
| `sticker.use` | `true` | Send basic stickers |
| `vebastickers.use` | `true` | General permission for stickers and emojis |
| `vebastickers.emoji.sign` | `true` | Use emojis on signs |
| `vebastickers.emoji.anvil` | `op` | Use emojis when renaming items on anvils |
| `vebastickers.emoji.book` | `true` | Use emojis in books |
| `vebastickers.emoji.command` | `true` | Use emojis in monitored private/broadcast commands |
| `sticker.use.*` | `op` | Send all stickers |
| `sticker.vip+` | `op` | Access the VIP+ sticker category |
| `sticker.category.*` | `op` | Access all sticker categories |
| `sticker.bypass.cooldown` | `op` | Bypass chat sticker cooldown |
| `sticker.bypass.limit` | `op` | Bypass per-message sticker and emoji limits |
| `sticker.admin` | `op` | Full access to `/stickeradmin` and Admin Dashboard |

---

## Configuration Reference

Main sections in `src/main/resources/config.yml`:

| Section | Key Options & Defaults |
|---|---|
| Top-level | `prefix`, `language: "en"`, `per-player-language: true` |
| `settings` | `max-stickers-per-message: 3`, `max-emojis-per-message: 10`, `cooldown-seconds: 3.0`, `inline-stickers-enabled: true`, `tab-completion-enabled: true`, `hover-tooltip-enabled: true`, `click-action: "SUGGEST_COMMAND"` |
| `auto-replacements` | `enabled: true`, `map` (ASCII emoticon → `:code:`) |
| `sound` | `enabled: true`, `name: "block.note_block.chime"`, `volume: 1.0`, `pitch: 1.6` |
| `http-server` | `enabled: true`, `port: 8085`, `host: "auto"`, `public-url: ""`, `rate-limit: 30`, `range-requests: true` |
| `pack-delivery` | `strategy: "AUTO"` (`AUTO`, `HTTP`, `SERVER_PROPERTIES`, `EXTERNAL`), `fallback-to-server-properties: true`, `fallback-url: ""` |
| `resource-pack` | `send-on-join: true`, `url: ""`, `sha1-hash: ""`, `prompt-message`, `force-pack: false` |
| `gui` | `title`, `size: 54`, `show-locked-stickers: true`, `locked-item-material: "GRAY_DYE"` |
| `shortcuts` | `enabled: true`, `java-double-f: true`, `java-shift-f: true`, `bedrock-emote-button: true` |
| `floating-stickers` | `enabled: true`, `type: "ARMOR_STAND"` (`ARMOR_STAND` / `TEXT_DISPLAY` / `AUTO`), `duration-ticks: 70`, `scale: 2.2`, `height-offset: 2.15`, `hide-from-sender: true`, `bedrock-click-inspect: true` |
| `economy` | `enabled: true`, `default-sticker-price: 0.0`, `default-pack-price: 0.0`, `starting-balance: 0.0`, `starting-points: 0.0` |
| `performance` | `async-pack-generation: true`, `incremental-build: true` |
| `metrics` | `enabled: true` (bStats ID `34438`) |
| `updates` | `check-updates: true` |
| `discord.webhook` | `enabled: false`, `url`, `events-url`, `bot-name`, `avatar-provider: "MC_HEADS"`, `mode: "ALL_CHAT"`, `performance.*`, `embeds.*`, `chat.*`, `stickers.*`, `emojis.*`, `events.*`, `custom-emoji-mapping` |
| `integrations` | `signs.*`, `anvils.*`, `books.*`, `commands.monitored-commands`, `discordsrv.custom-emoji-mapping` |

---

## Built-In HTTP Server Endpoints

When `http-server.enabled: true`, `PackHttpServer` exposes:

| Endpoint | Purpose |
|---|---|
| `GET /pack.zip` | Serves the generated Java resource pack (supports HTTP `Range` resume & rate limiting) |
| `GET /textures/...` | Serves sticker/emoji textures (used by embeds and diagnostics) |
| `GET /stickers/...` | Alias route for texture lookup |
| `GET /health` | Lightweight liveness check |
| `GET /status` | Runtime status output for pack server diagnostics |

---

## Building from Source & Project Layout

Requirements: **JDK 17+** (Gradle wrapper is included).

```bash
git clone https://github.com/Veba-n/VebaStickers.git
cd VebaStickers

# Build shaded distribution JAR (output: build/libs/VebaStickers-2.0.0.jar)
./gradlew clean shadowJar

# Run the JUnit 5 test suite (18 test classes)
./gradlew test
```

> Gradle is the primary build tool used in CI ([`.github/workflows/build.yml`](.github/workflows/build.yml)). Builds are reproducible (`preserveFileTimestamps = false`, `reproducibleFileOrder = true`) and relocate `org.bstats` to `com.veba.sticker.lib.bstats`. CI also verifies that built JARs contain readable, unobfuscated `com/veba/sticker/` classes.

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/          # Bug report & feature request templates
│   ├── PULL_REQUEST_TEMPLATE.md
│   └── workflows/build.yml      # CI build, unobfuscation check, JUnit tests & tag releases
├── docs/tr/                     # Turkish user & admin guides
│   ├── GUIDE_ADMIN.md
│   └── GUIDE_USER.md
├── gradle/wrapper/
├── src/
│   ├── main/java/com/veba/sticker/
│   │   ├── command/             # /sticker, /emoji, /stickeradmin
│   │   ├── discord/             # Async webhook worker & payload builder
│   │   ├── gui/                 # PackPromptMenu, StickerMenu, EmojiMenu, AdminMenu, DiscordSettingsMenu, etc.
│   │   ├── hook/                # Geyser/Floodgate, LuckPerms, PlaceholderAPI, Vault/PlayerPoints, DiscordSRVHook
│   │   ├── listener/            # Paper/Spigot chat, signs, anvils, books, commands, shortcuts, pack events
│   │   ├── manager/             # DynamicPackManager, BedrockPackManager, PackImportManager, FloatingStickerManager, etc.
│   │   ├── model/               # Sticker, StickerCategory, StickerSizeProfile, VisualItemType
│   │   ├── pack/                # PackHttpServer & PackDeliveryManager
│   │   └── util/                # ServerVersion, SchedulerUtil (Folia), ColorUtil, PdcUtil, UpdateChecker, etc.
│   ├── main/resources/          # plugin.yml, config.yml, stickers.yml, emojis.yml, 16 languages, pack_template
│   └── test/java/com/veba/sticker/  # 18 JUnit 5 test classes
├── build.gradle
├── pom.xml
├── settings.gradle
└── LICENSE
```

---

## Troubleshooting & FAQ

**Players see `□` squares instead of stickers or emojis.**  
Confirm the player did not decline the pack and check `/vsa status` for the pack URL. Open `http://<host>:<port>/health` from outside the server network to confirm the port is reachable (or switch to Nginx reverse proxy / external CDN). For players who intentionally declined, verify `fallback` characters exist in `stickers.yml` / `emojis.yml`.

**I updated a texture or sticker, but clients still see the old version.**  
Run `/vsa reload` (and `/vsa exportbedrock` for Bedrock), then run `/vsa remove-cache` to clear saved client choices and SHA-1 hashes without restarting the server.

**My shared hosting provider blocks port `8085`.**  
Set `http-server.enabled: false`, upload `VebaStickers_ResourcePack.zip` to a direct-download host/CDN, and set `pack-delivery.strategy: "EXTERNAL"` with `pack-delivery.fallback-url` (or let `fallback-to-server-properties: true` write it into `server.properties` and restart).

**Can I run VebaStickers on Minecraft 1.12.2?**  
Only if the server JVM itself runs **Java 17+**. On 1.12.x, chat uses `AsyncPlayerChatEvent`, holograms use `ArmorStand`, and client packs rely on OptiFine CIT plus generated `2048x2048` `unicode_page_*.png` sheets rather than modern `font/*.json` or `TextDisplay`.

**Why don't Bedrock players see `TEXT_DISPLAY` holograms?**  
Font scale matrices on Java `TextDisplay` entities do not translate cleanly via Geyser, so `FloatingStickerManager` hides them from Bedrock clients. Leave `floating-stickers.type: "ARMOR_STAND"` (the default) for universal Java + Bedrock visibility.

**Does VebaStickers break normal chests or custom GUIs from other plugins?**  
No. Standard chests, double chests, ender chests, and admin GUIs remain vanilla. Only the enlarged 3x3 showcase (`MEGA` mode) uses an isolated negative-space font glyph (`\uF808\uEE01\uF8F0`) in its inventory title.

**Does it work on Folia?**  
`plugin.yml` declares `folia-supported: true` and async/region scheduling routes through `SchedulerUtil`.

**Does it require DiscordSRV or a Discord bot token?**  
No. The built-in async webhook dispatcher works standalone via `/vsa discord`. If DiscordSRV is installed, `DiscordSRVHook` provides translation helper methods.

**Can I migrate safely from ItemsAdder / Oraxen / Nexo?**  
The migration engine is marked `[BETA]`. Always run with `--dry-run` first to preview imported entries; imports create timestamped backup snapshots so `/vsa restore` can roll back changes if needed.

---

## Documentation & Telemetry

- **Turkish Admin Guide**: [`docs/tr/GUIDE_ADMIN.md`](docs/tr/GUIDE_ADMIN.md)
- **Turkish Player Guide**: [`docs/tr/GUIDE_USER.md`](docs/tr/GUIDE_USER.md)
- **Telemetry**: Anonymous metrics are collected via [bStats](https://bstats.org/plugin/bukkit/VebaStickers/34438) to track version adoption. Disable anytime by setting `metrics.enabled: false` in `config.yml`.

---

## Contributing & License

- **Issues & PRs**: Use the templates under `.github/ISSUE_TEMPLATE/` and `.github/PULL_REQUEST_TEMPLATE.md`. Run `./gradlew test` and `./gradlew clean shadowJar` before submitting a pull request.
- **License (`All Rights Reserved` — Public Source / Source-Available)**: The source code in this repository is published openly for reading, security auditing, learning, and issue/PR review. All copyright and commercial/redistribution rights remain reserved to **Veba** — see [`LICENSE`](LICENSE) for exact terms.
