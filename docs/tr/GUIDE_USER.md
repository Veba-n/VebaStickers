# 🎮 VebaStickers 2.0 - Oyuncu Kullanım Kılavuzu

Bu kılavuz, sunucudaki **HD Çıkartma (Sticker)** ve **Kompakt Emoji** sistemini nasıl kullanacağınızı, favorilerinizi nasıl yöneteceğinizi, arama yapacağınızı ve oyun içi entegrasyonları açıklar.

---

## 🌟 1. Çıkartma & Emoji Nasıl Gönderilir?

Çıkartmaları ve emojileri sohbette göndermenin **üç kolay yolu** vardır:

### Yöntem A: Emoji Menüsü (`/emoji` veya `/e`) — Yeni v2.0!
1. Sohbete `/emoji` (veya kısaca `/e`) yazın.
2. 54 slotluk, 6 kategorili hazır emoji kütüphanesi açılır.
3. Göndermek istediğiniz emojiye **Sol Tık** yaparak sohbete ekleyin veya gönderin.
4. Menüyü kapatmadan arka arkaya emoji göndermek için **Shift + Sol Tık** yapın (Burst Send).
5. Emojiyi sohbete yazma önerisi olarak kopyalamak için **Sağ Tık** yapın.

### Yöntem B: Çıkartma Galerisi (`/sticker` veya `/s`)
1. Sohbete `/sticker` yazın ve WhatsApp tarzı galeriyi açın.
2. Göndermek istediğiniz büyük HD çıkartmaya **Sol Tık** yapın.
3. Çıkartma anında sohbette dev Retina kalitesinde belirir ve başınızın üzerinde 3D hologramı uçar!

### Yöntem C: Doğrudan Chat Kodu ile
Sohbete çıkartmanın veya emojinin özel kodunu yazarak mesajınızın herhangi bir yerine ekleyebilirsiniz:
```text
Selam millet! :smile: :fire:
Çok iyi oyundu :gg:
Kılıcım hazır :sword:
```
*İpucu: Chat'e `:s` yazdığınızda otomatik tamamlama öneri listesi açılır!*

---

## 📖 2. Etkileşimli Kitap Kataloğu (`/sbook` veya `/skitap`)

Envanter menüsü yerine Minecraft'ın açılır kitap formatında çıkartmaları gezmek isterseniz:
```bash
/sbook
# veya
/sticker book
```
* Sayfaları çevirerek kategoriler arasında gezinebilir, çıkartmaların üzerine tıklayarak doğrudan sohbete gönderebilirsiniz.

---

## 🛡️ 3. Oyun İçi Evrensel Kullanım (Tabela, Örs, Kitap & /msg)

Emojileri yalnızca genel sohbette değil, oyunun her yerinde kullanabilirsiniz:

1. **Tabelalar:** Tabelaya `:fire:`, `:star:`, `:diamond:` yazarak renkli mağaza tabelaları oluşturun.
2. **Örs (Anvil) İsimlendirme:** Kılıç veya zırhınızı örste yeniden adlandırırken `:sword:`, `:crown:` ekleyin (Örn: `Excalibur :sword:`).
3. **Yazılı Kitaplar:** Görev kitaplarınızı veya kurallarınızı satır içi emojilerle resimlendirin.
4. **Özel Mesajlar:** `/msg <oyuncu>`, `/tell`, `/r` komutlarında emojiler otomatik dönüştürülür.

---

## 🚫 4. Paketsiz Mod (Zero-Pack Fallback)

Sunucu kaynak paketini yüklemediyseniz veya yükleyemiyorsanız **asla kırık kare kutu (`□`) görmezsiniz!**
* Kaynak paketi olan oyuncular kristal netliğinde 128x128 HD glifler görürken;
* Kaynak paketini reddeden oyuncular orijinal Minecraft UTF-8 emojilerini (`🔥`, `💀`, `❤`, `⭐`, `⚔️`) ve zengin hover bilgi kartlarını görür.

Paket ayarlarınızı değiştirmek veya kurulum sihirbazını yeniden açmak için:
```bash
/sticker pack
```

---

## ⭐ 5. Favoriler Sistemi

Sık kullandığınız çıkartmalara hızlıca erişmek için:
1. `/sticker` menüsünü açın.
2. Beğendiğiniz bir çıkartmaya **Sağ Tık** yapın.
3. Çıkartma favorilerinize eklenir (`⭐`).
4. Menünün üst kısmındaki **⭐ Favorilerim** sekmesine tıklayarak tüm favorilerinizi tek bir yerde görebilirsiniz.
5. Favorilerden çıkarmak için tekrar **Sağ Tık** yapmanız yeterlidir.

---

## 🕒 6. Son Kullanılanlar

* Menünün üst çubuğundaki **🕒 Son Kullanılanlar** sekmesine tıklayarak en son gönderdiğiniz çıkartmalara anında erişebilirsiniz.

---

## 🔍 7. Arama Motoru

Aramak istediğiniz emoji veya çıkartmanın adını biliyorsanız:
```bash
/emoji search elmas
/sticker search pepe
```
Filtrelenmiş tüm sonuçlar anında önünüze gelecektir.

---

## 🌐 8. Dil Değiştirme (16 Dil Desteği)

Sistem varsayılan olarak Minecraft istemci dilinizi otomatik tanır. Manuel olarak değiştirmek için:
```bash
/sticker lang
# veya doğrudan kod ile:
/sticker lang tr
/sticker lang en
```

---

## 🔊 9. Bildirim Seslerini Yönetme

Biri çıkartma attığında çalan sesleri kapatmak veya tekrar açmak için:
```bash
/sticker toggle
```

---

## 🔒 10. Kilitli Çıkartmalar

* Menüde kırmızı kilit (`🔒`) simgesiyle görünen çıkartmalar, özel bir rütbe (VIP, MVP vb.) veya etkinlik ödülü gerektirir.
* Kilitli çıkartmanın üzerine geldiğinizde hangi rütbenin gerektiği açıklama kutusunda görünür.
