# QCY kulaklık BLE protokolü (resmi uygulama v4.0.7'den çıkarıldı)

Kaynak: `com.qcymall.googleearphonesetup` 4.0.7 (720), paket `com.qcymall.qcylibrary` (QCYHeadsetClient, DataAnalyse, DataBean*).
Decompile: jadx 1.5.7.

## 1. Keşif (BLE reklamı)

Kulaklık, ses (Classic) adresinin yanında ayrı bir LE adresi yayınlar (`<ad>-APP`, MAC genelde +1).
Manufacturer Specific Data, şirket ID **21020 (0x521C)**, yoksa **21036 (0x522C)**. JieLi çipli modeller **1494 (0x05D6)** ile gelir → ayrı protokol (RCSP), kapsam dışı/sonra.

Payload (`Devicebind.refreshInfoFromAVData`, 24 byte'a tamamlanır):

| byte | anlam |
|---|---|
| 0..1 | vendorID = `b0<<8 | b1` (büyük-endian). Ürün kataloğundaki `vendorID` ile eşleşir (MeloBuds Pro = 19786 = 0x4D4A) |
| 3 | renk indeksi = `(b3 & 0x0E) >> 1` |
| 5 / 6 / 7 | sol / sağ / kutu pil: bit7 = şarj oluyor, bit0-6 = yüzde |
| 11..16 | Classic MAC, sıra: `12,11,13,16,15,14` |
| 18..23 | diğer kulaklığın MAC'i, sıra: `19,18,20,23,22,21` (00.. ise = classMac) |

`setVendorID(x)`: `x & 0xFF00 == 0` ise `x + 19712 (0x4D00)`.

## 2. GATT

Servis **`0000A001-0000-1000-8000-00805f9b34fb`**

| Karakteristik | Rol |
|---|---|
| `00001001` | **Ayar yazma** (QCY çerçevesi) |
| `00001002` | **Bildirim + okuma** (QCY çerçevesi, ayar durumları) |
| `00000007` | Sürüm okuma: `[L.maj L.min L.patch R.maj R.min R.patch]` |
| `00000008` | Pil (okuma + bildirim): 3 byte sol/sağ/kutu, bit7 şarj |
| `0000000B` | EQ (okuma/yazma/bildirim): `[eqType, g0..g9, (gameEQ, mode)]` |
| `0000000D` | Tuş fonksiyonları: `[eventId, func]*` çiftleri |

Bağlanınca: servis içindeki NOTIFY özelliği olan TÜM karakteristiklere notify açılır, MTU büyütülür (payload = MTU-3, min 20).
Yazmalar seri kuyrukla (WorkerDispatcher) tek tek gönderilir.

## 3. Çerçeve (`DataAnalyse`)

```
FF <len> (<cmdId> <dlen> <data...>)*      len = toplam - 2
```
Gelen bildirimde de aynı: `len+2 == paket uzunluğu` ise TLV'ler sırayla çözülür.

## 4. Komutlar (cmdId)

| id | ad | yazma | not |
|---|---|---|---|
| 1 | RESET_DEFAULT | `01 00` | varsayılan ayarlar |
| 2 | CLEAR_PAIR | `02 00` | |
| 3 | FACTORY_RESET | `03 00` | |
| 4 | MUSICACTION | | |
| 5 | LIGHT (bul/ışık) | `05 01 01/00` | |
| 6 | RUER (kulak algılama) | `06 01 01/02` | 1=açık 2=kapalı |
| 7 | NOISE değer | `07 01 v` | `v=FF` → okuma isteği |
| 8 | VOICE (ses seviyesi) | `08 03 L R 00` | yanıt `[L R max]` |
| 9 | DIYANSHI (düşük gecikme/oyun) | | panel: `FF03090101/02` |
| 10 | JIANTING (şeffaf/dinleme) | | |
| 12 | NOISEMODE | `0C 01 m` | eski ANC |
| 13 | TESTMODE | | |
| 16 | SLEEPMODE | panel `FF03100101/02` | |
| 17 | COMPACTNESS (kulak ucu uyumu) | | |
| 18 | LEDMODE | | |
| 20 | POWERMANAGER (otomatik kapanma) | `14 04 lo hi 00 00` | dakika LE16, FFFF=kapalı |
| 22 | BALANCE | `16 01 v` | |
| 23 | **ANCSETTING** | `17 03 mode sub val` | panel `cmdid` int = `mode<<16 | sub<<8 | val`; özel: (3,1,0)→(3,2,0) |
| 24 | PAIRNAME | `18 n utf8...` | |
| 25 | VOICENAME (uyarı sesi dili) | `19 n ascii` | panel itemKey hex → ASCII ("57513030"="WQ00") |
| 29 | TONEVOLUME (bip seviyesi) | tekil değer | |
| 31 | STANDBY (bağlantı kesilince kapanma) | bytes | itemName anahtarları hex (`0500`=5 dk, `FFFF`=kapalı) |
| 32 | MULTIEQ | `20 len eqType mgLo mgHi (fLo fHi gLo gHi qLo qHi)*` | gain/q ×100 LE16, gain ±1270 |
| 34 | MULTIEQ2 | aynı + bant başına `eqType(filtre tipi)` byte'ı (7 byte/bant) | |
| 35 | LDAC | panel `FF03230101/02` | |
| 36 | MOREDEVICE (çift cihaz) | panel `FF03240101/02` | |
| 43 | KEYFUN | (0x0D karakteristiği) | |
| 44 | PEIDAI (takma algılama) | `2C 03 en music anc [tone]` | |
| 45 | SPACE_AUDIO | | |
| 47 | BATTERY | | |
| 48 | VERSION | | |
| 62 | SYNC_TIME | `3E 07 yy mm dd hh mi ss wdBit` | |
| 63 | ALARM | | |
| 70/71 | MULTIEQ_LEFT/RIGHT | MULTIEQ2 formatı | |
| 84..86,90 | AI ANC | | |
| 0xFE | REQUESTDATA | `FE 01 cmdId` | ilgili ayarın durumunu bildirime ister |

Genel kalıplar: `setSingleValue(id,v)` → `id 01 v`; `setBytesValue(id,bytes)` → `id n bytes...`.
Bilinmeyen gelen id: `len<=2` → SingleDataBean, değilse ham hex.

## 5. Sunucu tarafı (kimlik doğrulama YOK)

- Katalog: `POST https://api.watch.qcy.com/product/findProductList` (header `lang: tr`) → `data.product` = zip URL.
  Zip şifresi: `Qcy2019RdAPPGroup` (olmazsa şifresiz). İçinde `qcy_products_<lang>.json`: `earphones[]` (189), `speaker[]`, `wactchInfos[]`; her birinde `vendorID`, `title`, görseller (`leftImg/rightImg/boxImg/colors[]`).
- Model paneli: `POST https://api.watch.qcy.com/product/findControlPanels` form `modelId=<vendorID>&firmwareVersion=<x.y.z>` → `data.controlPanel.layouts[]`.
  Ortak header'lar: `lang`, `country`, `sys_: android`, `appVersion: 4.0.7_720`.
- Yedek paneller APK'da `res/raw/controlpan_default`, `controlpan_jl` + `localJsonMap` (vendorID→raw).

### Panel layout tipleri (MeloBuds Pro'dan)
| type | bileşen |
|---|---|
| 10 | Tuş fonksiyonları (music/voice; eventID 1..6 = sol/sağ × tek/çift/üçlü; `list[].cmd` fonksiyon) |
| 9 | ANC modları (`modes[]`, `startcmdid..endcmdid`, `items[]` alt sahneler, `viewtype`) |
| 2 | EQ (10 bant, `sys_eq[]` hazır ayarlar q/freq/gain/iitType, mindb/maxdb) |
| 8 | Kanal dengesi |
| 1001 | Uyarı sesi dili (cmdid 25) |
| 103 | Bip seviyesi (cmdid 29) |
| 101 | Cihazı adlandır |
| 102 | Planlanmış kapatma (cmdid 20) |
| 104 | Takma algılama (cmdid 44, subItem cid) |
| 1000 | Bağlantı kesilince kapanma (cmdid 31) |
| 4 | Liste: 200/203 = bool anahtar (`sub_items[].cmd` hazır hex), 3/100 = tek komut (sıfırla), 1 = OTA |
| 3 | Kulaklığımı bul |
