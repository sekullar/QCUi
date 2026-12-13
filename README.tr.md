# QCUi

**QCY kulaklıklar için daha hızlı, daha sade, resmî olmayan Android uygulaması.**

🇬🇧 [English](README.md)

QCUi, resmî QCY uygulamasının yerini alır. Kotlin + Jetpack Compose ile yazılmış hafif bir istemcidir ve kulaklıkla doğrudan Bluetooth LE üzerinden konuşur. Hesap gerekmez, reklam ve takip yoktur, anında açılır.

> ⚠️ QCY ile hiçbir bağlantısı yoktur ve QCY tarafından onaylanmamıştır. "QCY" sahibinin ticari markasıdır. Kullanım sorumluluğu size aittir.

## Özellikler

- **Tek model değil, tüm QCY modelleri:** Resmî uygulama her modelin ayar ekranını sunucudaki bir "kontrol paneli" tanımından oluşturur. QCUi aynı motoru uygular ve **176 modeli** doğrudan destekler. Paneller çevrimdışı kullanım için uygulamaya gömülüdür ve firmware sürümüne göre sunucudan güncellenir.
- **Gürültü kontrolü:** ANC / şeffaf / normal; moda göre sahneler de var (uyarlanabilir, iç mekân, dış mekân, yolculuk…).
- **Ekolayzır:** Hazır ayarlar ve canlı frekans eğrili, çok bantlı özel parametrik EQ.
- **Dokunmatik kontroller:** Tek, çift, üçlü dokunuş ve uzun basma her kulaklık için ayrı ayarlanır.
- **Pil:** Sol, sağ ve kutu, şarj durumuyla birlikte. Bağlanmadan önce de BLE yayınından okunur.
- **Modelin desteklediği diğer her şey:** Oyun / düşük gecikme modu, LDAC, çift cihaz, kulak algılama, uyku modu, otomatik kapanma, bekleme, uyarı sesi dili ve seviyesi, kanal dengesi, yeniden adlandırma, fabrika ayarları…
- **Kulaklığımı bul:** Sol ya da sağ kulaklıkta ses çalar.
- **Ana ekran widget'ları:** pil (sol / sağ / kutu; BLE yayınından okunur, bağlantı gerekmez) ve tek dokunuşla gürültü kontrolü (ANC / şeffaf / kapalı).
- Son kullanılan kulaklığa **otomatik yeniden bağlanır**.
- Sisteme uyan açık / koyu tema ve yaylı (spring) animasyonlar.

## Durum

| Alan | Durum |
|---|---|
| Protokol, panel motoru, BLE | ✅ yazıldı, 176 panelin hepsine karşı birim testli |
| Arayüz | ✅ |
| Canlı doğrulama | 🧪 QCY MeloBuds Pro üzerinde sürüyor |
| Henüz yok | kulak ucu uyum testi, LED ayarları, AI ANC, kafa hareketleri, alarm, firmware güncelleme (OTA) |
| Desteklenmiyor | JieLi çipli modeller (farklı protokol) |

## Derleme

Gerekenler: JDK 17+ ve Android SDK (platform 35, build-tools 35.0.0). Cihaz Android 10 veya üstü olmalı.

```sh
cd android
./gradlew assembleDebug          # APK: app/build/outputs/apk/debug/
./gradlew testDebugUnitTest      # protokol / panel testleri
```

Sahte veriyle açmak için (yalnızca arayüz, kulaklık gerekmez):

```sh
adb shell am start -n com.seku.qcy/.MainActivity --ez demo true
```

## Nasıl çalışır

BLE protokolü, sunucudan gelen panel biçimi ve yayın (advertisement) düzeni **[PROTOCOL.md](PROTOCOL.md)** dosyasında anlatılıyor. Kısaca:

- GATT servisi `0000A001-…`'dir. Ayarlar `FF len (cmd len data)*` çerçeveleriyle `1001`'e yazılır, durum `1002` bildirimleriyle döner.
- Pil, EQ ve tuş atamalarının kendi karakteristikleri vardır.
- Her modelin ayar ekranı `findControlPanels`'tan gelir. QCUi her layout tipini tipli bir `PanelItem`'a çevirir, arayüz de bunları genel olarak çizer.

```
android/app/src/main/java/com/seku/qcy/
├── core/       arayüz ↔ arka uç sözleşmesi (durum, panel öğeleri, eylemler)
├── protocol/   çerçeve kodlama, komutlar, yayın çözümleme
├── panel/      sunucu güdümlü panel motoru, katalog, EQ matematiği
├── ble/        GATT oturumu, tarayıcı, controller
└── ui/         Compose arayüzü
tools/          panelleri indirip gömülü dosyaları üreten betikler
```

## Lisans

Henüz seçilmedi. Bir lisans eklenene kadar tüm hakları saklıdır.
