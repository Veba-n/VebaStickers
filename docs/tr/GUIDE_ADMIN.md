# 🛠️ VebaStickers 2.0 - Sunucu Yöneticisi & Moderatör Kılavuzu

Bu rehber, sunucu yöneticileri için **VebaStickers 2.0** sisteminin yönetimi, **ItemsAdder & Oraxen'den tek komutla içe aktarma**, **DiscordSRV ve Webhook entegrasyonu**, **Bedrock Geyser eşitlemesi**, **LuckPerms yetkilendirme** ve **önbellek yönetimi** süreçlerini açıklar.

---

## 🧭 1. Yönetici Kontrol Paneli (`/vsa`)

VebaStickers 2.0, 14 farklı görünümden oluşan simetrik, modern bir yönetici paneli sunar:
```bash
/vsa
# veya
/stickeradmin gui
```
Panel üzerinden çıkartma ve emojileri listeleyebilir, oyuncu yasaklarını yönetebilir, web sunucusu durumunu inceleyebilir ve Discord ayarlarını oyun içinden yapılandırabilirsiniz.

---

## 🚀 2. ItemsAdder & Oraxen'den Tek Komutla Geçiş

Eski eklentinizdeki yüzlerce emojiyi tek tek eklemekle uğraşmayın:

### ItemsAdder İçe Aktarma:
```bash
/stickeradmin import itemsadder <dosya_yolu_veya_zip>
```
* `font_images` tanımlarını otomatik okur, PNG dokularını çıkartır, `emojis.yml` içine ekler ve kaynak paketini anında derler.

### Oraxen İçe Aktarma:
```bash
/stickeradmin import oraxen <dosya_yolu_veya_zip>
```
* `glyphs.yml` gliflerini ve dokularını sisteme entegre eder, sıfır kesintiyle canlı eşitleme yapar.

---

## 🗑️ 3. Canlı Önbellek Temizleme & Tercih Sıfırlama (`remove-cache`)

Oyuncuların kaynak paketi önbelleğini sıfırlamak ve kurulum sihirbazını (`PackPromptMenu`) yeniden tetiklemek için:

```bash
# Sadece kendi önbelleğinizi temizleyip menüyü açma:
/vsa remove-cache

# Sunucudaki TÜM oyuncuların önbellek ve seçimlerini sıfırlama:
/vsa remove-cache all

# Belirli bir oyuncunun seçimini sıfırlama:
/vsa remove-cache OyuncuAdi
```

---

## 📱 4. Bedrock Edition (GeyserMC) Eşitlemesi

Bedrock oyuncularının emojileri ve çıkartmaları sorunsuz görmesi için:
```bash
/stickeradmin exportbedrock
```
* Dinamik Bedrock font atlaslarını (`glyph_E0.png` - `glyph_F0.png`) derler ve `VebaStickers_Bedrock.mcpack` dosyasını otomatik olarak `Geyser-Spigot/packs` klasörüne aktarır.

---

## 💬 5. Discord Entegrasyonu (DiscordSRV & Webhook)

### Discord Webhook Yönetim Menüsü:
```bash
/vsa discord
```
* Bot tokeni gerektirmeden, asenkron ve sıfır TPS yüküyle çalışan bağımsız webhook motorunu açar.
* Oyuncuların 3D kafa avatarlarıyla Minecraft chat'ini Discord'a aktarır ve çıkartmaları zengin embed olarak yansıtır.

---

## 💎 6. Yüksek Çözünürlüklü (HD) Çıkartma Ekleme

Minecraft'ta 500x500 veya 1080p bir görseli eklerken görseli 16x16'ya küçültmek zorunda **değilsiniz**.

VebaStickers, görseli **256x256 veya 512x512 HD doku** olarak saklar ve Minecraft font motoruna yüksek DPI ile çizdirir.

### Komut Sözdizimi:
```bash
/stickeradmin add <id> <url_veya_dosya> <kod> <kategori> [yetki] [boyut: compact/medium/large/jumbo]
```

### 📐 Boyut Profilleri Tablosu:
| Profil Adı | Doku Çözünürlüğü | Font Boyutu | Kullanım Senaryosu |
| :--- | :--- | :--- | :--- |
| `compact` | **256x256 HD** | Tek Satır (12) | Cümle içinde pırıl pırıl kristal netliğinde emoji. Metin satırını bozmaz. |
| `medium` | **256x256 HD** | 2 Satır (24) | Standart çıkartma, belirgin ve okunaklı. |
| `large` | **512x512 Ultra-HD** | 4 Satır (44) | Discord / Telegram tarzı büyük çıkartma. Altına otomatik boşluk bırakır. |
| `jumbo` | **512x512 Ultra-HD** | 6 Satır (60) | Rütbelere veya VIP'lere özel dev gösteri çıkartması. |

---

## 🔐 7. LuckPerms Yetkilendirme Rehberi

```bash
# Oyuncuya tek bir çıkartma verme:
/stickeradmin give OyuncuAdi pepe_kek

# VIP grubuna tüm VIP kategorisini açma:
/lp group vip permission set sticker.category.vip true

# Tabelalarda emoji kullanım izni verme:
/lp group default permission set vebastickers.emoji.sign true

# Örste eşya isimlendirmede emoji izni verme:
/lp group vip permission set vebastickers.emoji.anvil true

# Kitaplarda emoji kullanım izni verme:
/lp group default permission set vebastickers.emoji.book true

# Özel mesajlarda (/msg) emoji kullanım izni verme:
/lp group default permission set vebastickers.emoji.command true

# Yetkililere bekleme süresini (cooldown) atlama izni:
/lp group admin permission set sticker.bypass.cooldown true
```

---

## 🛡️ 8. Moderasyon & 6 Aşamalı Sistem Denetimi

```bash
# Oyuncuyu 30 dakika banlama:
/stickeradmin ban Ahmet 30 Uygunsuz çıkartma kullanımı

# Yasağı kaldırma:
/stickeradmin unban Ahmet

# 6 noktalı sistem bütünlük doğrulaması (Doku, model, font ve SHA-1 testi):
/stickeradmin verify

# Web sunucusu ve teslimat durumu:
/stickeradmin status

# Eklenti ayarlarını ve dilleri yeniden yükleme:
/stickeradmin reload
```
