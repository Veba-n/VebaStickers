<div align="center">

![VebaStickers Banner](https://cdn.modrinth.com/data/MXMlqbJb/images/61b41a361b2a6b569d8cb2871df1d8d888c21588.jpeg)

# VebaStickers - Chat Stickers & Emojis (v2.0.0)

[![Version](https://img.shields.io/badge/Release-v2.0.0-2563EB.svg?style=for-the-badge&logo=semantic-release&logoColor=white)](https://modrinth.com/plugin/vebastickers)
[![Supported MC](https://img.shields.io/badge/Minecraft-1.12.x_to_26.x+-16A34A.svg?style=for-the-badge&logo=coffeescript&logoColor=white)](https://modrinth.com/plugin/vebastickers)
[![Crossplay](https://img.shields.io/badge/Bedrock-GeyserMC%20%26%20Floodgate-EA580C.svg?style=for-the-badge&logo=android&logoColor=white)](https://geysermc.org)
[![Client Mods](https://img.shields.io/badge/Client_Mods-0_Required_(Vanilla)-7C3AED.svg?style=for-the-badge&logo=box&logoColor=white)](https://modrinth.com/plugin/vebastickers)
[![Pack Size](https://img.shields.io/badge/Pack_Size-95%25_Optimized_(~2.5MB)-059669.svg?style=for-the-badge&logo=speedtest&logoColor=white)](https://modrinth.com/plugin/vebastickers)
[![Built-in Library](https://img.shields.io/badge/Built--in-101+_Emojis_%26_71+_Stickers-D97706.svg?style=for-the-badge&logo=sparkles&logoColor=white)](https://modrinth.com/plugin/vebastickers)

> **The Industry-Leading Server-Side Chat Stickers & Emojis Engine for Minecraft.**  
> **Native Cross-Platform Crossplay: Java Edition (1.12.x – 26.x+ Game Drops) & Bedrock Edition via GeyserMC.**  
> **Send full-scale Telegram/WhatsApp-style HD chat stickers (`ChatSticker`) and compact inline chat emojis across Minecraft chat, signs, anvils, books, TAB, and scoreboards without requiring client mods, Forge, Fabric, or custom launchers.**

</div>

<!--
  📋 Modrinth v2.0.0 Görsel Güncelleme Rehberi (Yayın sırasında görünmez / HTML yorumudur):
  "Coming Soon..." yazan <table> kutularındaki <img ...> satırlarını yüklediğiniz Modrinth görsel linkiyle değiştirebilirsiniz.
  Hazır görseli bulunan bölümler: PackPromptMenu (4 görsel), Sticker Gallery & Mega Vitrin (2 görsel), Bedrock UI & Chat (4 görsel), 3D Hologram, Dil Menüsü ve Admin Paneli.
  Yeni eklenecek 7 ekran görüntüsü:
    - ss_02_emoji_menu.png          (/emoji 54-slot menüsü)
    - ss_04_zero_pack_fallback.png  (Zero-Pack Fallback karşılaştırması)
    - ss_05_universal_ingame.png    (Tabela + Örs + Kitap + /msg kolajı)
    - ss_06_papi_tab_scoreboard.png (TAB & Scoreboard PlaceholderAPI)
    - ss_07_chat_autocomplete.png   (:s TAB önerisi & :) dönüşümü)
    - ss_08_discord_bridge.png      (Discord Webhook/Embed + Minecraft sohbeti)
    - ss_09_admin_importer.png      (/vsa ItemsAdder & Oraxen içe aktarma paneli)
-->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

**VebaStickers 2.0** is an enterprise-grade, high-performance Minecraft visual expression platform engineered to completely revolutionize server communication. Combining a **unified Sticker & Emoji hybrid architecture**, an innovative **Zero-Pack Fallback Engine (which eliminates broken `□` square glyphs forever)**, **universal in-game integration (Signs, Anvils, Books, Private Messages)**, **comprehensive PlaceholderAPI hooks (TAB, Scoreboard, Holograms)**, **comprehensive migration from ItemsAdder, Oraxen, Nexo, and Vanilla `font/*.json` packs (with `/vsa` Hub GUI, `--dry-run`, and rollback)**, and a **bi-directional DiscordSRV bridge**, VebaStickers 2.0 stands as the definitive visual messaging solution for modern Minecraft networks.

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## What's New in Version 2.0.0 (The Major Milestone)

- **Unified Visual Expression Engine (Stickers + Emojis)**:
  - **Stickers (`VisualItemType.STICKER`)**: Large, expressive 128x128 Retina graphics, golden-ratio chat scaling, 3D floating billboard holograms above player heads, 3x3 mega vitrin stage, and newline padding to prevent chat overlapping.
  - **Emojis (`VisualItemType.EMOJI`)**: Compact, pixel-perfect inline font glyphs (`height: 9, ascent: 7`) that integrate seamlessly into running sentences, shop signs, item names, book pages, TAB lists, and scoreboards with zero line displacement.
  - **Dedicated Commands**: `/sticker` (for sticker collection) and `/emoji` (aliases: `/e`, `/emojis`, `/emoteler`, `/ifadeler`) for the 54-slot interactive categorized emoji picker.
- **"Zero-Pack Fallback" Engine (Broken Square `□` Elimination)**:
  - Players who download the resource pack receive crystal-clear **128x128 Retina HD glyphs** (`\uE201`).
  - Players who decline or skip the resource pack (Text Mode) automatically receive **original Minecraft native Unicode emojis** (`🔥`, `💀`, `❤`, `⭐`, `⚔️`, `👑`) or interactive MiniMessage hover badges. **No player ever sees a broken missing-glyph box `□`!**
- **Universal In-Game Ecosystem Integration**:
  - **Sign Emojis (`SignEmojiListener`)**: Create eye-catching shop and warp signs (`[Shop] :diamond: SALE :fire:`) with permission node `vebastickers.emoji.sign`.
  - **Anvil Item Renaming (`AnvilEmojiListener`)**: Embed emojis directly into weapon, tool, and armor names (`Excalibur :sword:`, `King's Crown :crown:`) with permission `vebastickers.emoji.anvil`.
  - **Book & Quill (`BookEmojiListener`)**: Author lore books, quest journals, and server rules illustrated with inline emojis (`vebastickers.emoji.book`).
  - **Private Messaging & Broadcasts (`CommandEmojiListener`)**: Native emoji parsing in `/msg`, `/tell`, `/w`, `/r`, `/bc`, `/broadcast`, and `/me` (`vebastickers.emoji.command`).
- **PlaceholderAPI & External Plugin Ecosystem (`%veba_...%` & `%vebastickers_...%`)**:
  - Expose emojis and fallback characters to **TAB**, **Scoreboard plugins** (TitleManager, AnimatedScoreboard), **DeluxeMenus**, **DecentHolograms**, and **LuckPerms** prefixes/suffixes (`[VIP %veba_emoji_star%]`).
  - Placeholders include `%veba_emoji_<id>%`, `%veba_fallback_<id>%`, `%veba_code_<kod>%`, `%veba_sticker_<id>%`, `%veba_total_stickers%`, `%veba_total_emojis%`, `%veba_player_pack_mode%`, and `%veba_player_language%`.
- **Out-of-the-Box 100+ Ready-to-Use Emojis**:
  - Comes pre-bundled with **101 hand-crafted emojis across 6 popular categories** (Smileys, Gestures, Hearts/Symbols, Minecraft RPG/Combat, Food/Drinks, Nature/Miscellaneous). Zero Photoshop work, zero manual YAML typing—plug and play immediately!
- **Comprehensive Migration Engine `[BETA]` (ItemsAdder, Oraxen, Nexo & Vanilla `font/*.json`)**:
  - Migrate your entire collection from live plugin folders, local `imports/` ZIPs/folders, or HTTP/Google Drive URLs:
    - `/vsa import detect` (auto-scans installed `ItemsAdder`, `Oraxen`, `Nexo`, and local `imports/` archives)
    - `/vsa import <itemsadder|oraxen|nexo|resourcepack> [zip/url/path] [category] [--as auto|emoji|sticker] [--dry-run] [--overwrite]`
    - `/vsa import rollback [id]` (restores timestamped pre-import snapshots in one command)
  - Supports `.mcmeta` animated primary-frame extraction, `rows` x `columns` / `chars` bitmap sprite-sheet slicing, smart `--as auto|emoji|sticker` classification, conflict-free PUA/CMD allocation, and the interactive 54-slot **`/vsa` Import & Migration Hub GUI**.
  - *⚠️ **BETA Notice:** Always back up your `plugins/VebaStickers/` directory and run `--dry-run` before running a live migration.*
- **Bi-Directional DiscordSRV & Webhook Integration**:
  - Synchronizes chat visuals between Minecraft and Discord: in-game stickers and emojis render with Discord emojis and rich embeds, while Discord messages reflect in-game as native emojis.
  - Includes a built-in high-speed standalone Discord Webhook system (`/vsa discord` GUI) for servers without DiscordSRV.
- **Bedrock Edition Dynamic Atlas Sync**:
  - Dynamic compilation of Bedrock glyph font sheets (`glyph_E0.png`, `glyph_E1.png`, `glyph_E2.png`, `glyph_F0.png`) packaging 170+ glyphs automatically.
  - Automatically exports and deploys `VebaStickers_Bedrock.mcpack` into `Geyser-Spigot/packs`.
  - Touch-friendly Cumulus Form UIs and Geyser Emote button shortcut trigger.
- **Pure Vanilla Container Isolation**:
  - Guarantees 100% untouched vanilla chests, double chests, Ender chests, and admin menus. Only the sticker mega vitrin utilizes isolated negative-space font glyphs (`\uF808\uEE01\uF8F0`), preventing global texture overrides.
- **Interactive Player Onboarding Wizard (`PackPromptMenu`)**:
  - 27-slot setup wizard offering: **Full HD + Modern GUI**, **Stickers Only (Classic Vanilla Chests)**, or **Skip (Text Mode)** with permanent preference memory.
  - Administrators and players can instantly purge cache and re-prompt preferences via `/vsa remove-cache [all|<player>]`.

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Technical Feature Matrix: VebaStickers 2.0 vs Alternatives

| Feature / Metric | VebaStickers 2.0 | ItemsAdder / Oraxen | YEmojis / Standard Emoji Plugins |
|---|---|---|---|
| **Primary Architectural Focus** | **Unified HD Stickers + Compact Emojis** | Full Server Asset Overhaul (Blocks/Items/Armors) | Low-Res 16x16 Text Glyphs Only |
| **Zero-Pack Fallback (No Broken `□`)** | **Native Unicode (`🔥`, `💀`, `❤`) or Badge** | Broken square box `□` or complex manual configs | None (Pure Unicode only or broken box) |
| **Container Texture Isolation** | **100% Pure Vanilla Preserved (Zero chest overwrite)** | Overwrites `generic_54.png` globally | None |
| **Interactive Onboarding Wizard** | **27-Slot Setup Wizard (Full GUI / Vanilla Chest / Text)** | None / Forced Pack Prompt | Plain Text Prompt |
| **Live Cache Purge & Choice Reset** | **Instant SHA-1 Purge & In-Game Re-Prompt (`/vsa remove-cache`)**| Manual Server Restart Required | None |
| **Client Requirement** | **Zero (100% Vanilla Cross-Platform)** | Zero (Requires 30–70 MB+ Resource Pack) | Zero |
| **Supported Minecraft Range** | **1.12.x – 26.x+ Game Drops (Universal)** | 1.16.5+ or 1.20.4+ | Mostly Modern 1.19+ Only |
| **Pack Size for 100 Emojis + 70 Stickers** | **~2.5 MB (Zero-Redundancy Linker)** | 35 – 70 MB+ | ~5 – 10 MB |
| **Built-in Ready Emojis** | **101 Emojis + 71 Stickers Out-of-the-Box** | None (User must source assets) | Few or low-res emojis |
| **Universal In-Game Ecosystem** | **Chat, Signs, Anvils, Books, Private Messages** | Chat & Inventories | Chat Only |
| **PlaceholderAPI Integration** | **TAB, Scoreboards, Holograms, DeluxeMenus, LP** | Custom syntax | Partial |
| **Comprehensive Migration Engine `[BETA]`** | **ItemsAdder, Oraxen, Nexo & Vanilla `font/*.json` (`/vsa` Hub, `--dry-run`, Rollback)** | Not Applicable | None |
| **Discord Bridge** | **Bi-directional DiscordSRV + Standalone Webhook** | DiscordSRV manual hook | None |
| **Bedrock Crossplay Integration** | **Native Form UI + Auto `.mcpack` Push + Emote Hook** | Complex Bedrock Toolchain | Text-Only or Broken Glyphs |
| **Restricted Port Delivery** | **4-Tier (HTTP -> SSL Reverse Proxy -> Native -> CDN)** | Requires Open Port or External Web Host | Manual Setup |
| **3D Floating Visuals** | **`TextDisplay` Billboard Head Hologram (Java)** | Heavy ArmorStand / Particle hacks | None |
| **Multi-Language (i18n)** | **16 Languages (Auto-Detect Player Locale)** | Manual Translation | Single Language |

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Interactive Setup & Onboarding Wizard (`PackPromptMenu`)

VebaStickers respects your players' visual preferences. Instead of forcing heavy GUI modifications onto players who prefer classic Minecraft aesthetics, VebaStickers introduces the interactive **Pack Prompt Onboarding Wizard**:

<table align="center" width="100%">
  <tr>
    <th style="text-align:center; width:50%;">1. Full HD + Modern GUI</th>
    <th style="text-align:center; width:50%;">2. Stickers Only (Vanilla Chests)</th>
  </tr>
  <tr>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/2e84d112329668a6e18dea359384f3f098e2cca3.png" width="450" alt="Full HD + Modern GUI Option"/></td>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/9b3c36cd46612ff1e02b7a47373359dd5d95f386.png" width="450" alt="Stickers Only (Vanilla Chests) Option"/></td>
  </tr>
  <tr>
    <th style="text-align:center; width:50%;">3. Skip Download (Text Mode)</th>
    <th style="text-align:center; width:50%;">4. Remember My Preference</th>
  </tr>
  <tr>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/ce4ad743aba745ca533660f3d362ecdafbbe6637.png" width="450" alt="Skip Download Option"/></td>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/b75364f7681334a9a432f3556874defb09fea4bb.png" width="450" alt="Remember Preference Toggle"/></td>
  </tr>
</table>

### The Setup Modes Explained:
1. **Full HD + Modern GUI (Slot 11)**:
   - Downloads the complete resource pack.
   - Enables HD chat stickers, emojis, modern neon inventory window frames, and custom vector icons.
   - Recommended for players who want the ultimate cutting-edge visual overhaul.
2. **Stickers Only - Vanilla GUI (Slot 13)**:
   - Downloads the sticker & emoji resource pack for chat and item slots.
   - **Preserves 100% classic vanilla Minecraft chests**: All GUI menus remain standard vanilla double chests with classic icons (Nether Star, Emerald, Clock, Arrow), while stickers and emojis remain full HD!
3. **Skip Download - Text Mode with Zero-Pack Fallback (Slot 15)**:
   - Declines the resource pack download.
   - Emojis automatically render as **native Minecraft Unicode symbols** (`🔥`, `💀`, `❤`) or formatted fallback text (`:pepe:`) with rich hover tooltips. Zero download overhead, zero network lag, and **zero broken `□` boxes**!
4. **Remember My Preference Toggle (Slot 22)**:
   - Allows players to toggle whether the server should remember their decision permanently or re-prompt them upon each login.
   - Players can re-open this menu at any time by running `/sticker pack`!

<!-- 📸 Not (modrinth/ss_01_pack_prompt_menu.png): Yukarıdaki 4'lü PackPromptMenu görsellerini v2.0 ile yenilemek isterseniz yukarıdaki <table> içindeki <img src="..."> linklerini güncelleyebilirsiniz. -->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Dedicated Visual Browsing: Emojis (`/emoji`) & Stickers (`/sticker`)

VebaStickers 2.0 provides two distinct, tailored user interfaces for emojis and stickers:

### 1. Dedicated Interactive Emoji Picker (`/emoji`, `/e`)
- **54-Slot Categorized Grid**: Browse 101+ built-in emojis organized across 6 distinct categories.
- **One-Click Chat Insertion**: Click any emoji to instantly paste or send it to chat.
- **Shift + Click Burst Send**: Keep the menu open and send continuous combos.
- **Search & Filter**: Search emojis instantly by code or keyword (`/emoji search <query>`).

<table align="center" width="100%">
  <tr>
    <th style="text-align:center;">54-Slot Unified Emoji Picker GUI (<code>/emoji</code>)</th>
  </tr>
  <tr>
    <td align="center">
      <br />
      <img src="https://img.shields.io/badge/%F0%9F%93%B8_Screenshot-Coming_Soon...-1E293B?style=for-the-badge&logo=modrinth&logoColor=00AF5C" alt="54-Slot Emoji Picker Screenshot Coming Soon" />
      <br /><br />
      <em>Preview of the 6-category, 101+ built-in emoji picker menu with live search — <strong>coming soon...</strong></em>
      <br /><br />
    </td>
  </tr>
</table>
<!-- 📸 Görsel 2 (modrinth/ss_02_emoji_menu.png): Oyunda /emoji açıp 6 kategori + 101 emojiyi çekin, sonra yukarıdaki <td> içeriğini şu satırla değiştirin:
      <img src="GÖRSEL_URL_BURAYA" width="700" alt="54-Slot Unified Emoji Menu" />
-->

---

### 2. WhatsApp-Style Sticker Gallery & 3x3 Mega Vitrin (`/sticker`)

<table align="center" width="100%">
  <tr>
    <th style="text-align:center; width:50%;">WhatsApp Gallery Mode (28-Slot Grid)</th>
    <th style="text-align:center; width:50%;">Mega Vitrin Mode (Enlarged 3x3 Stage)</th>
  </tr>
  <tr>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/5a36704f3a3a7925b603140364b6cd8e1864a94b.png" width="450" alt="WhatsApp Style 28-Slot Gallery"/></td>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/fda6d4df36a49b32911f7ab959c8dfc2af175b81.png" width="450" alt="Mega Vitrin 3x3 Showcase"/></td>
  </tr>
</table>

- **WhatsApp Gallery (28 Slots)**: Dense catalog layout designed for large sticker collections with category tabs, favorites filter, recents list, sound toggles, and live search.
- **3x3 Mega Vitrin**: Centers the selected sticker at **2.6x scale** surrounded by an invisible **9-slot interactive hitbox**—clicking anywhere in the 3x3 grid triggers the sticker immediately.

<!-- 📸 Not (modrinth/ss_03_sticker_gallery.png): Yukarıdaki WhatsApp Galeri & 3x3 Mega Vitrin görsellerini v2.0 ile yenilemek isterseniz yukarıdaki <table> içindeki <img src="..."> linklerini güncelleyebilirsiniz. -->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Zero-Pack Fallback Engine: No More Broken Boxes (`□`)

One of the greatest historical flaws in Minecraft resource pack plugins is the dreaded "missing glyph box" (`□`). When a player does not download the pack, custom unicode characters appear as ugly missing squares.

VebaStickers 2.0 solves this permanently with its **Dual-View Zero-Pack Fallback Engine**:

| Viewing Player Status | What They See in Chat / Signs / Menus | Technical Rendering |
|---|---|---|
| **Resource Pack Installed** | **Crystal-clear 128x128 Retina HD Glyph** | Custom Unicode (`\uE201`) mapped to HD texture |
| **Resource Pack Skipped (Zero-Pack)** | **Original Native Minecraft Unicode** (`🔥`, `💀`, `❤`, `⭐`, `⚔️`) | Native UTF-8 font character with hover badge |
| **Legacy / Vanilla Clients** | **Text Code + Interactive Tooltip** (`:fire:`) | Fallback text with click-to-copy & author hover card |

<table align="center" width="100%">
  <tr>
    <th style="text-align:center;">Zero-Pack Fallback: Resource Pack vs Text Mode Comparison</th>
  </tr>
  <tr>
    <td align="center">
      <br />
      <img src="https://img.shields.io/badge/%F0%9F%93%B8_Screenshot-Coming_Soon...-1E293B?style=for-the-badge&logo=modrinth&logoColor=00AF5C" alt="Zero-Pack Fallback Comparison Screenshot Coming Soon" />
      <br /><br />
      <em>Side-by-side preview (HD Pack Client vs Zero-Pack Native Unicode Client) — <strong>coming soon...</strong></em>
      <br /><br />
    </td>
  </tr>
</table>
<!-- 📸 Görsel 4 (modrinth/ss_04_zero_pack_fallback.png): Paketli + paketsiz iki istemcide :fire: :diamond: yan yana çekin, sonra yukarıdaki <td> içeriğini şu satırla değiştirin:
      <img src="GÖRSEL_URL_BURAYA" width="700" alt="Zero-Pack Fallback Side-by-Side Comparison" />
-->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Universal In-Game Ecosystem (Signs, Anvils, Books & Commands)

VebaStickers 2.0 brings emojis beyond chat into every facet of Minecraft gameplay:

1. **Sign Emojis (`SignEmojiListener`)**:
   - Write `:diamond:`, `:fire:`, `:star:`, or `:sword:` on any sign.
   - Automatically converted on placement and fully permission-guarded (`vebastickers.emoji.sign`).
2. **Anvil Item Renaming (`AnvilEmojiListener`)**:
   - Add epic emoji icons to custom enchanted weapons, armor sets, and server rewards (`Excalibur :sword:`, `Crown :crown:`).
   - Fully protected by `vebastickers.emoji.anvil` to prevent unauthorized naming.
3. **Book & Quill Authoring (`BookEmojiListener`)**:
   - Illustrate server guidebooks, quest journals, and rules with inline emojis (`vebastickers.emoji.book`).
4. **Private Messaging & Broadcasts (`CommandEmojiListener`)**:
   - Seamless emoji parsing in `/msg`, `/tell`, `/w`, `/r`, `/bc`, `/broadcast`, and `/me` commands (`vebastickers.emoji.command`).

<table align="center" width="100%">
  <tr>
    <th style="text-align:center;">Universal In-Game Emojis (Signs, Anvils, Books &amp; Private Messages)</th>
  </tr>
  <tr>
    <td align="center">
      <br />
      <img src="https://img.shields.io/badge/%F0%9F%93%B8_Screenshot-Coming_Soon...-1E293B?style=for-the-badge&logo=modrinth&logoColor=00AF5C" alt="Universal In-Game Ecosystem Screenshot Coming Soon" />
      <br /><br />
      <em>In-game showcase of emojis rendered on shop signs, anvil-renamed weapons, books, and <code>/msg</code> — <strong>coming soon...</strong></em>
      <br /><br />
    </td>
  </tr>
</table>
<!-- 📸 Görsel 5 (modrinth/ss_05_universal_ingame.png): Tabela + Örs kılıç ismi + Kitap + /msg kolajını çekin, sonra yukarıdaki <td> içeriğini şu satırla değiştirin:
      <img src="GÖRSEL_URL_BURAYA" width="700" alt="Universal In-Game Ecosystem" />
-->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## PlaceholderAPI & External Ecosystem Integration

Enhance your entire server's user interface by injecting VebaStickers emojis and stickers into any plugin that supports PlaceholderAPI:

### Supported Placeholders:
- `%veba_emoji_<id>%`: Returns the HD resource pack glyph (`\uE201`).
- `%veba_fallback_<id>%`: Returns the native Unicode fallback character (`🔥`).
- `%veba_code_<kod>%`: Automatically parses `:fire:` or `fire` into the appropriate glyph.
- `%veba_sticker_<id>%`: Returns the sticker font glyph (`\uE101`).
- `%veba_total_stickers%`: Total number of loaded stickers.
- `%veba_total_emojis%`: Total number of loaded emojis.
- `%veba_player_pack_mode%`: Current pack mode of player (`FULL_HD`, `STICKERS_ONLY`, `TEXT_ONLY`).
- `%veba_player_language%`: Active language code of the player (e.g., `en`, `tr`, `de`).

### Popular Integrations:
- **TAB Plugin**: Render verified badges, VIP crowns, hearts, and ping icons directly next to player names.
- **Scoreboards**: Place vibrant coin, gem, level, and skull icons on sidebars.
- **LuckPerms**: Add emojis directly to prefixes and suffixes (`[VIP %veba_emoji_star%] PlayerName`).
- **Holograms & Menus**: Enhance DeluxeMenus and DecentHolograms with animated visual markers.

<table align="center" width="100%">
  <tr>
    <th style="text-align:center;">TAB List &amp; Scoreboard Showcase (PlaceholderAPI)</th>
  </tr>
  <tr>
    <td align="center">
      <br />
      <img src="https://img.shields.io/badge/%F0%9F%93%B8_Screenshot-Coming_Soon...-1E293B?style=for-the-badge&logo=modrinth&logoColor=00AF5C" alt="PlaceholderAPI TAB and Scoreboard Screenshot Coming Soon" />
      <br /><br />
      <em>Live TAB player list and sidebar scoreboard powered by <code>%veba_emoji_&lt;id&gt;%</code> — <strong>coming soon...</strong></em>
      <br /><br />
    </td>
  </tr>
</table>
<!-- 📸 Görsel 6 (modrinth/ss_06_papi_tab_scoreboard.png): TAB + Scoreboard yanına %veba_emoji_star% vb. koyup çekin, sonra yukarıdaki <td> içeriğini şu satırla değiştirin:
      <img src="GÖRSEL_URL_BURAYA" width="700" alt="TAB and Scoreboard PlaceholderAPI Integration" />
-->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Smart Chat Tab-Completion & Emoticon Auto-Conversion

- **Interactive Tab-Completion**: Typing `:s` in chat automatically suggests matching emojis and stickers (`:smile:`, `:star:`, `:sword:`, `:sob:`), making typing effortless.
- **Instant Smiley Transformation**: Classic text emoticons are automatically transformed into vibrant emojis:
  - `:)` / `:-)` ➔ `:smile:`
  - `:D` / `:-D` ➔ `:laugh:`
  - `<3` ➔ `:heart:`
  - `;)` ➔ `:wink:`
  - `:-P` / `:p` ➔ `:tongue:`
  - `:(` ➔ `:sad:`

<table align="center" width="100%">
  <tr>
    <th style="text-align:center;">Chat Tab-Completion &amp; Automatic Emoticon Conversion</th>
  </tr>
  <tr>
    <td align="center">
      <br />
      <img src="https://img.shields.io/badge/%F0%9F%93%B8_Screenshot-Coming_Soon...-1E293B?style=for-the-badge&logo=modrinth&logoColor=00AF5C" alt="Chat Tab-Completion Screenshot Coming Soon" />
      <br /><br />
      <em>Interactive <code>:s</code> chat suggestions and instant <code>:)</code> auto-replacement preview — <strong>coming soon...</strong></em>
      <br /><br />
    </td>
  </tr>
</table>
<!-- 📸 Görsel 7 (modrinth/ss_07_chat_autocomplete.png): Sohbette :s TAB öneri kutusu ve :) -> emoji dönüşümünü çekin, sonra yukarıdaki <td> içeriğini şu satırla değiştirin:
      <img src="GÖRSEL_URL_BURAYA" width="700" alt="Smart Chat Autocomplete and Emoticon Conversion" />
-->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Bi-Directional DiscordSRV & Webhook Bridge

Bridge the visual gap between your Minecraft server and Discord community:
- **In-Game to Discord**: When players send stickers or emojis in Minecraft, they render seamlessly on Discord via DiscordSRV rich embeds or standalone webhooks.
- **Discord to In-Game**: Emojis sent by Discord members are automatically mapped to in-game VebaStickers glyphs in chat.
- **Standalone Webhook Mode**: If your server doesn't use DiscordSRV, VebaStickers includes its own async HTTP webhook dispatcher with avatar rendering, customizable bot names, and rich embed toggles (`/vsa discord` GUI).

<table align="center" width="100%">
  <tr>
    <th style="text-align:center;">Discord Webhook &amp; Rich Embed Mirroring</th>
  </tr>
  <tr>
    <td align="center">
      <br />
      <img src="https://img.shields.io/badge/%F0%9F%93%B8_Screenshot-Coming_Soon...-1E293B?style=for-the-badge&logo=modrinth&logoColor=00AF5C" alt="Discord Webhook Bridge Screenshot Coming Soon" />
      <br /><br />
      <em>Side-by-side preview of Minecraft chat and 3D avatar / sticker rich embeds in Discord — <strong>coming soon...</strong></em>
      <br /><br />
    </td>
  </tr>
</table>
<!-- 📸 Görsel 8 (modrinth/ss_08_discord_bridge.png): Minecraft sohbeti + Discord kanalındaki embed görüntüsünü çekin, sonra yukarıdaki <td> içeriğini şu satırla değiştirin:
      <img src="GÖRSEL_URL_BURAYA" width="700" alt="Discord Webhook and Bridge Showcase" />
-->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Comprehensive Migration Engine `[BETA]` (ItemsAdder, Oraxen, Nexo & Vanilla Packs)

> ⚠️ **BETA Notice — Please Back Up Before Migrating:**  
> *The automated migration & pack importer engine is currently marked **BETA**. Third-party ItemsAdder, Oraxen, Nexo, and custom resource packs vary widely in YAML syntax and folder structure. To prevent any unexpected changes or data loss, **always create a manual backup of your `plugins/VebaStickers/` folder** (and source plugin configs/packs) before running a live import, and run **`--dry-run`** (or **Dry-Run Preview** inside `/vsa`) first. Live imports also store automatic rollback snapshots (`/vsa import rollback [id]`).*

Switching to VebaStickers has never been easier. Don't waste hours reconfiguring hundreds of textures:
- **Auto-Detection (`/vsa import detect`)**:
  - Scans `plugins/ItemsAdder`, `plugins/Oraxen`, `plugins/Nexo`, and `plugins/VebaStickers/imports/` automatically and prints clickable dry-run or live migration actions.
- **ItemsAdder, Oraxen, Nexo & Vanilla `font/*.json` Support**:
  - **ItemsAdder**: Parses `font_images` & `contents/<ns>/configs/*.yml`, resolves `contents/<ns>/resourcepack/` textures, and preserves permissions & `scale_ratio`.
  - **Oraxen & Nexo**: Scans `glyphs/*.yml` (`pack/textures` & `pack/assets`), preserves `chat.placeholders`, and slices `rows` x `columns` sprite sheets.
  - **Vanilla Resource Packs & URLs**: Parses `assets/*/font/*.json` bitmap `chars` grids and supports remote HTTP/Google Drive ZIPs or local folders/ZIPs (`/vsa import <itemsadder|oraxen|nexo|resourcepack> [zip/url/path] [category]`).
- **Animated `.mcmeta`, Sprite-Sheet Slicing & Smart Classification (`--as auto|emoji|sticker`)**:
  - Extracts primary frames from animated `.mcmeta` vertical strips, slices multi-glyph bitmap sheets while skipping empty cells, and routes compact glyphs to `emojis.yml` and HD graphics to `stickers.yml` (or forces `--as emoji` / `--as sticker`).
- **Safe Preview & Snapshot Rollback (`--dry-run`, `--overwrite`, `/vsa import rollback`)**:
  - Test any migration without writing to disk via `--dry-run`, update existing entries cleanly with `--overwrite`, and undo any import via `/vsa import rollback [id]`.
- **Interactive `/vsa` Import & Migration Hub GUI**:
  - Manage detected plugins, browse local `imports/` files, cycle `--as` / `--dry-run` modes, and trigger one-click rollbacks directly from the 54-slot `/vsa` dashboard.

<table align="center" width="100%">
  <tr>
    <th style="text-align:center;">Admin Dashboard &amp; Import &amp; Migration Hub (<code>/vsa</code>)</th>
  </tr>
  <tr>
    <td align="center">
      <br />
      <img src="https://img.shields.io/badge/%F0%9F%93%B8_Screenshot-Coming_Soon...-1E293B?style=for-the-badge&logo=modrinth&logoColor=00AF5C" alt="Admin Dashboard Importer Screenshot Coming Soon" />
      <br /><br />
      <em>Preview of the 15-view admin suite and interactive ItemsAdder / Oraxen / Nexo / Vanilla migration hub — <strong>coming soon...</strong></em>
      <br /><br />
    </td>
  </tr>
</table>
<!-- 📸 Görsel 9 (modrinth/ss_09_admin_importer.png): /vsa panelindeki ItemsAdder/Oraxen içe aktarma veya /vsa discord ekranını çekin, sonra yukarıdaki <td> içeriğini şu satırla değiştirin:
      <img src="GÖRSEL_URL_BURAYA" width="700" alt="Admin Dashboard and One-Click Importer" />
-->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Cross-Platform Bedrock Crossplay (GeyserMC & Floodgate Native)

<h3 align="center">Bedrock Edition UI & Crossplay</h3>
<table align="center" width="100%">
  <tr>
    <td align="center" width="33%"><img src="https://cdn.modrinth.com/data/cached_images/b9ae74ae180bacd0a60c4e09ec2da1e39be595ca.jpeg" width="300" alt="Bedrock UI 1"/></td>
    <td align="center" width="33%"><img src="https://cdn.modrinth.com/data/cached_images/2a48ce478b846548752006c7a67370b73ec956bd.jpeg" width="300" alt="Bedrock UI 2"/></td>
    <td align="center" width="33%"><img src="https://cdn.modrinth.com/data/cached_images/aa11a209d9d7844634d493f92a30994543325c2d.jpeg" width="300" alt="Bedrock UI 3"/></td>
  </tr>
</table>

- **Automated `.mcpack` Generation**: Automatically compiles Bedrock font sheets (`glyph_E0.png` through `glyph_F0.png`) and pushes `VebaStickers_Bedrock.mcpack` directly into Geyser's `packs/` folder.
- **Native Bedrock Form UI**: Bedrock players interact with mobile/console-friendly Cumulus Form UIs instead of awkward Java inventory windows.
- **Geyser Emote Button Trigger**: Tapping the Emote button on mobile or console immediately opens the sticker & emoji catalog.
- **3D Entity Glitch Guard**: 3D floating TextDisplay holograms are automatically filtered for Bedrock clients, preventing client-side entity desyncs.

<!-- 📸 Not (modrinth/ss_10_bedrock_geyser.png): Yukarıdaki Bedrock Edition UI görsellerini v2.0 ile yenilemek isterseniz yukarıdaki <table> içindeki <img src="..."> linklerini güncelleyebilirsiniz. -->

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## In-Game Player Experience & Visual Enhancements

### Chat Graphics & Inline Codes
<table align="center">
  <tr>
    <th style="text-align:center">Java Edition Chat</th>
    <th style="text-align:center">Bedrock Edition Chat</th>
  </tr>
  <tr>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/10b225cc6b6986abea4365b538329d29225445e2_0.webp" width="450" alt="Java chat ss"/></td>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/5cd95a19e936a7bb62b6c16e6ad33924a2d93b7c.jpeg" width="450" alt="Bedrock chat ss"/></td>
  </tr>
</table>

### 3D Floating Holograms (Java Edition)
<table align="center">
  <tr>
    <th style="text-align:center">3D Billboard Hologram</th>
  </tr>
  <tr>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/913636a8fa6af0b70ed7965837fc83188da0f084_0.webp" width="550" alt="Sticker Hologram"/></td>
  </tr>
</table>

- Spawns a floating 3D `TextDisplay` entity above the player's head upon sending a sticker.
- **Billboard Orientation**: Automatically turns to face viewers from every angle.
- **Gentle Bobbing Animation**: Smooth vertical wave motion.
- **Sender Hiding (`hide-from-sender: true`)**: Keeps sender's field of view completely clean.

### Multi-Language Localization (16 Languages)
<table align="center">
  <tr>
    <th style="text-align:center">Supported Languages Catalog</th>
  </tr>
  <tr>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/1de8f576ac95c9aff6a00fca65795bc83e282ff6.png" width="550" alt="languages"/></td>
  </tr>
</table>

Auto-detects player client locale (`per-player-language: true`) or allows manual selection via `/sticker lang`:  
`en` (English), `tr` (Turkish), `de` (German), `es` (Spanish), `fr` (French), `pt` (Portuguese), `ru` (Russian), `zh` (Chinese), `ja` (Japanese), `ko` (Korean), `it` (Italian), `nl` (Dutch), `pl` (Polish), `ar` (Arabic), `hi` (Hindi), `uk` (Ukrainian).

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Administrative Operations & Dashboard (`/vsa`)

<table align="center">
  <tr>
    <th style="text-align:center">Admin Control Panel</th>
    <th style="text-align:center">Integrity Status Panel</th>
  </tr>
  <tr>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/7244059b0edb2e36fd510b3920e9ebf0f6866c27.png" width="50%" alt="Admin GUI 1"/></td>
    <td align="center"><img src="https://cdn.modrinth.com/data/cached_images/e572e91fb0adbd8ace9cb72aa9fc4356ecacfe22.png" width="50%" alt="Admin GUI 2"/></td>
  </tr>
</table>

- **Symmetrical 6-Row Layouts**: 15 administrative views featuring clean breadcrumbs, slate gray borders, persistent pagination arrows (`◀ First Page`, `Last Page ▶`), and the dedicated **Import & Migration Hub**.
- **Live Cache Purge (`/vsa remove-cache [all|<player>]`)**: Purges cached checksums, clears stored player choices, and immediately triggers the setup onboarding wizard.
- **Live URL Ingestion (`/stickeradmin add <id> <url>`)**: Adds new stickers live without server restarts.
- **Comprehensive Migration Hub (`/vsa` & `/vsa import`)**: Auto-detects `ItemsAdder`, `Oraxen`, `Nexo`, Vanilla `font/*.json`, and `imports/` packs with `--as auto|emoji|sticker`, `.mcmeta` / sprite-sheet slicing, `--dry-run`, `--overwrite`, and `/vsa import rollback`.
- **Bedrock Pack Sync (`/stickeradmin exportbedrock`)**: Pushes updated `.mcpack` archives directly to Geyser.
- **6-Point Integrity Audit (`/stickeradmin verify`)**: Validates textures, models, font providers, ZIP integrity, and SHA-1 checksums automatically.

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Commands & Permissions Reference

### Player Commands

| Command | Aliases | Description | Permission | Default |
|---|---|---|---|---|
| `/emoji` | `/e`, `/emojis`, `/emoteler`, `/ifadeler` | Opens the 54-slot interactive emoji picker GUI | `vebastickers.use` | Everyone |
| `/emoji search <query>` | — | Searches emojis by keyword | `vebastickers.use` | Everyone |
| `/emoji list` | — | Lists all available emojis in chat | `vebastickers.use` | Everyone |
| `/sticker` | `/s`, `/stickers`, `/emote`, `/cikartma` | Opens the interactive sticker catalog GUI | `sticker.gui` | Everyone |
| `/sticker send <id>` | — | Sends a specific sticker by identifier | `sticker.use` | Everyone |
| `/sticker search <query>` | — | Searches stickers by keyword | `sticker.gui` | Everyone |
| `/sticker favorites` | — | Opens personal favorited stickers | `sticker.gui` | Everyone |
| `/sticker lang [code]` | — | Opens language selector or sets language | `sticker.gui` | Everyone |
| `/sticker toggle` | — | Toggles sticker rendering visibility | `sticker.gui` | Everyone |
| `/sticker pack` | `/s rp`, `/s indir` | Re-opens interactive setup onboarding wizard | `sticker.gui` | Everyone |
| `/sticker remove-cache` | `/s clearcache` | Purges your pack cache and re-opens setup wizard | `sticker.admin` | OP |
| `/sticker help` | — | Displays command help menu | `sticker.gui` | Everyone |
| `/sbook` | `/stickerbook`, `/skitap` | Opens sticker collection as a Book GUI | `sticker.gui` | Everyone |

### Administrative Commands

| Command | Aliases | Description | Permission | Default |
|---|---|---|---|---|
| `/vsa` | `/stickeradmin gui` | Opens the overhauled administrative dashboard | `sticker.admin` | OP |
| `/vsa remove-cache [all\|<player>]` | `/sadmin purge-cache` | Purges cache, resets choice & prompts setup wizard | `sticker.admin` | OP |
| `/stickeradmin add <id> <url>` | — | Adds sticker from image URL and recompiles | `sticker.admin` | OP |
| `/stickeradmin remove <id>` | — | Deletes sticker and updates pack definitions | `sticker.admin` | OP |
| `/vsa import detect` | `/sadmin import detect` | **[BETA]** Auto-detects ItemsAdder, Oraxen, Nexo & local `imports/` packs | `sticker.admin` | OP |
| `/vsa import <itemsadder\|oraxen\|nexo\|resourcepack> [zip/url/path] [cat] [--as auto\|emoji\|sticker] [--dry-run] [--overwrite]` | `/sadmin import ...` | **[BETA]** Migrates plugin or Vanilla `font/*.json` packs with `.mcmeta`/grid slicing & backup | `sticker.admin` | OP |
| `/vsa import <auto\|url\|zip\|folder> [cat] [--as auto\|emoji\|sticker] [--dry-run] [--overwrite]` | `/stickeradmin import <zip>` | **[BETA]** Auto-migrates detected plugins or imports ZIP/GDrive/folder packs | `sticker.admin` | OP |
| `/vsa import rollback [id]` | `/vsa import backups` | **[BETA]** Lists import snapshots and rolls back to pre-import state | `sticker.admin` | OP |
| `/stickeradmin give <player> <pack>` | — | Grants sticker pack access to player | `sticker.admin` | OP |
| `/stickeradmin ban <player> [reason]` | — | Suspends a player from sending stickers | `sticker.admin` | OP |
| `/stickeradmin unban <player>` | — | Restores sticker privileges for a player | `sticker.admin` | OP |
| `/stickeradmin sync` | — | Forces full pack re-generation and SHA-1 update | `sticker.admin` | OP |
| `/stickeradmin exportbedrock` | — | Compiles and pushes Bedrock `.mcpack` to Geyser | `sticker.admin` | OP |
| `/stickeradmin status` | — | Displays web server and delivery diagnostics | `sticker.admin` | OP |
| `/stickeradmin verify` | — | Runs automated 6-point system verification | `sticker.admin` | OP |
| `/stickeradmin reload` | `/vsa rl` | Reloads configurations, stickers, and languages | `sticker.admin` | OP |

### Permission Hierarchy

| Permission Node | Description | Default |
|---|---|---|
| `vebastickers.use` | Universal permission to use stickers and emojis | Everyone (`true`) |
| `sticker.gui` | Access to sticker GUI catalogs and basic commands | Everyone (`true`) |
| `sticker.use` | Permission to send basic stickers in chat | Everyone (`true`) |
| `vebastickers.emoji.sign` | Allows using emojis on signs | Everyone (`true`) |
| `vebastickers.emoji.anvil` | Allows using emojis when renaming items on anvils | OP |
| `vebastickers.emoji.book` | Allows using emojis in books and quills | Everyone (`true`) |
| `vebastickers.emoji.command` | Allows using emojis in private messaging commands | Everyone (`true`) |
| `sticker.pack.<category>` | Grants access to a specific sticker category | OP |
| `sticker.category.*` | Grants access to all sticker categories | OP |
| `sticker.bypass.cooldown` | Bypasses chat sticker cooldown restrictions | OP |
| `sticker.bypass.limit` | Bypasses per-message sticker and emoji limits | OP |
| `sticker.admin` | Full access to all administrative tools and GUI | OP |

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## Frequently Asked Questions (FAQ)

**1. Does VebaStickers 2.0 require client-side mods or custom launchers?**  
No. VebaStickers runs 100% server-side. Vanilla Java Edition and Bedrock Edition clients receive the lightweight resource pack automatically upon joining without installing Fabric, Forge, or OptiFine.

**2. What happens if a player does not download the resource pack?**  
Thanks to the **Zero-Pack Fallback Engine**, players who decline the pack will see **native Minecraft UTF-8 emojis** (`🔥`, `💀`, `❤`, `⭐`, `⚔️`) or formatted text badges with hover tooltips. **They will NEVER see a broken square box (`□`)!**

**3. How does VebaStickers prevent overwriting standard Minecraft chests?**  
VebaStickers guarantees **Pure Vanilla Container Isolation**. Normal survival/creative chests, double chests, Ender chests, and admin menus retain their 100% authentic vanilla texture. Only the custom Mega Vitrin inventory renders custom backgrounds by utilizing invisible negative-space font glyphs (`\uF808\uEE01\uF8F0`), preventing any global texture leaks.

**4. Can I use emojis in TAB, scoreboards, and chat plugins?**  
Yes! VebaStickers 2.0 fully supports PlaceholderAPI (`%veba_emoji_<id>%`, `%veba_fallback_<id>%`, `%veba_code_<kod>%`). You can place emojis into TAB player lists, scoreboard sidebars, DeluxeMenus, DecentHolograms, and LuckPerms prefixes.

**5. How do I migrate my existing emojis and stickers from ItemsAdder, Oraxen, Nexo, or a Vanilla resource pack?**  
Open the **Import & Migration Hub `[BETA]`** inside `/vsa`, or run `/vsa import detect` to auto-scan installed plugins and local `imports/` archives. Because the migration importer is currently **BETA**, we strongly recommend **backing up your `plugins/VebaStickers/` folder** and previewing safely with `/vsa import <itemsadder|oraxen|nexo|resourcepack> [zip/url/path] [category] --dry-run` before committing a live import. You can control routing via `--as auto|emoji|sticker` (supporting `.mcmeta` animations and sprite-sheet slicing), update duplicates with `--overwrite`, or undo any migration anytime with `/vsa import rollback [id]`.

**6. Does VebaStickers integrate with Discord?**  
Yes. VebaStickers features native bi-directional integration with DiscordSRV (translating Minecraft stickers/emojis into Discord emojis/embeds and vice versa), as well as a high-speed standalone Discord Webhook system (`/vsa discord` GUI).

**7. How does VebaStickers support both 1.12.2 and modern 1.21.4 / 26.x+ Game Drops in one pack?**  
Through our Dual-Font Bridge and Universal metadata architecture:
- Modern clients (1.13+) parse `font/default.json` and modern item definitions.
- Legacy 1.12.x clients read the auto-generated 2048x2048 `unicode_page_e1.png` font sheet and OptiFine CIT definitions.
- The `pack.mcmeta` specifies `pack_format: 3` with `supported_formats: [3, 99]`, satisfying both old and new client parsers with zero warnings.

**8. What happens if port 8085 is blocked by my server host?**  
VebaStickers' 4-tier network delivery automatically scans ports 8085-8095. If all HTTP ports are restricted, it seamlessly falls back to updating `server.properties` native pack delivery or routes through an SSL reverse proxy (`http-server.public-url`) or external CDN.

**9. Are Bedrock Edition players supported?**  
Yes. With GeyserMC and Floodgate, VebaStickers generates a native `.mcpack`, delivers touch-friendly Bedrock Form GUIs, and maps the Bedrock Emote button directly to the sticker menu.

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

## License & Telemetry

Copyright (c) Veba. All Rights Reserved.  
Provided as an optimized, production-ready plugin binary. Telemetry metrics are gathered anonymously via [bStats](https://bstats.org) to monitor version adoption and delivery resilience.

<hr style="border: 0; height: 1px; background: linear-gradient(to right, transparent, rgba(59, 130, 246, 0.4), transparent); margin: 36px 0;" />

<div align="center">

[![GitHub](https://img.shields.io/badge/GitHub-Repository-181717?style=for-the-badge&logo=github&logoColor=white)](https://github.com/Veba-n/VebaStickers)
[![Modrinth](https://img.shields.io/badge/Modrinth-VebaStickers-00AF5C?style=for-the-badge&logo=modrinth&logoColor=white)](https://modrinth.com/plugin/vebastickers)
[![PaperMC](https://img.shields.io/badge/Platform-Paper%20%7C%20Purpur%20%7C%20Folia-1F2328?style=for-the-badge&logo=apache&logoColor=white)](https://papermc.io)

</div>
