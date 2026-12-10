# QCY Kulaklık Uygulaması — Tasarım Sistemi ve Mimari (`DESIGN.md`)

## 1. Tasarım Yönü ve Fiziksel Kullanım Sahnesi

**Fiziksel sahne:** Kullanıcı kulaklıklarını otobüste, masa başında ya da akşam yürüyüşünde çıkarır; Samsung Galaxy A36 ekranını açar ve 3–8 saniye içinde pil durumunu görmek, gürültü engellemeyi değiştirmek veya bası açmak ister. Arayüz bir vitrin değil, **hızlı ve güvenilir bir ses donanımı kumandasıdır** (*Operate* modu).

**Görsel kimlik — "Akustik Hassasiyet" (Acoustic Precision):**
- Resmi uygulamanın kalabalık, reklamlı, yavaş ve tutarsız yapısının tam tersi: **mat anotlanmış yüzeyler, yüksek okunurluklu tipografi, keskin tonal katmanlar ve yaylanan (spring) dokunsal geri bildirim.**
- Görsel ağırlık tek bir yerde toplanır: bağlı ekrandaki **kulaklık sahnesi + pil şeridi** ve doğrudan altındaki **yaylanan ANC kontrolü** ile **canlı EQ eğrisi**. Geri kalan tüm ayarlar sessiz, düzenli ve kolay taranır satırlarda durur.
- Ağır gölge zincirleri, dekoratif bulanıklık (blur), gradyan metinler ve gereksiz üst etiketler (ALL-CAPS eyebrow) kullanılmaz. Katman hiyerarşisi **tonal yüzey basamakları** ve ince 1dp çerçevelerle kurulur.
- Tema **sistem ayarını izler** (`isSystemInDarkTheme()`). Hem açık hem koyu tema sıfırdan, ayrı kontrast ve okunurluk hedefleriyle tasarlanmıştır (açık tema gün ışığında net; koyu tema AMOLED ekranda parlamasız mat obsidyen).

---

## 2. Renk Tokenları

Tüm renkler Material 3 `ColorScheme` + özel `QcyExtendedColors` CompositionLocal katmanı üzerinden çözülür. Gövde metinlerinde en az 4.5:1, büyük metin ve ikonlarda en az 3:1 kontrast sağlanır.

### Açık Tema ("Anotlanmış Porselen & Derin Arduvaz")
| Token | Hex | Kullanım |
|---|---|---|
| `background` | `#F3F5F7` | Sayfa zemini (serin mat mimari gri-beyaz) |
| `surface` / `surfaceContainerLowest` | `#FFFFFF` | Birincil kart ve kontrol yüzeyleri |
| `surfaceContainerLow` | `#F8FAFC` | İkincil bilgi kartları |
| `surfaceContainer` | `#E9EEF3` | Gömülü raylar (ANC seçici yuvası, pasif çipler, EQ yuvası) |
| `surfaceContainerHigh` | `#DFE6EE` | Bastırılmış/vurgulu ikincil yüzeyler |
| `onBackground` / `onSurface` | `#101720` | Ana metin ve başlıklar |
| `onSurfaceVariant` | `#4C5B6B` | İkincil açıklamalar, alt metinler |
| `primary` | `#0A6C74` | Ana vurgu (akustik petrol-teal): aktif ANC, aktif EQ, birincil aksiyonlar |
| `onPrimary` | `#FFFFFF` | Birincil dolgu üzerindeki metin/ikon |
| `primaryContainer` | `#D4EFF1` | Seçili çip/konteyner dolgusu |
| `onPrimaryContainer` | `#05383D` | `primaryContainer` üstü metin/ikon |
| `secondary` | `#2D4F82` | İkincil vurgu (stüdyo kobaltı): bağlantı/sinyal ve yardımcı rozetler |
| `secondaryContainer` | `#DCE7F7` | İkincil yumuşak vurgu zemini |
| `tertiary` (`chargingAccent`) | `#C56B14` | Şarj göstergesi, orta pil ve dikkat uyarıları (bakır-kehribar) |
| `tertiaryContainer` | `#FCEAD7` | Uyarı/şarj yumuşak rozeti |
| `error` (`destructive`) | `#C43435` | Hata, düşük pil (≤%15), yıkıcı eylemler (Sıfırla) |
| `errorContainer` | `#FCE3E3` | Yıkıcı eylem/hata kart zemini |
| `outline` | `#C7D2DE` | Belirgin kenarlıklar (butonlar, giriş alanları) |
| `outlineVariant` | `#E1E8F0` | Kart ve satır ayırıcı ince çizgiler |

### Koyu Tema ("Mat Obsidyen & Parlak Akustik Teal")
| Token | Hex | Kullanım |
|---|---|---|
| `background` | `#0E1115` | Ana zemin (AMOLED uyumlu, saf siyah halasyonu olmadan) |
| `surface` / `surfaceContainerLowest` | `#161B21` | Kart ve kontrol yüzeyleri |
| `surfaceContainerLow` | `#1B2129` | Hafif yükseltilmiş bilgi kartları |
| `surfaceContainer` | `#212933` | Gömülü raylar ve pasif seçici yuvaları |
| `surfaceContainerHigh` | `#2B3542` | Aktif/vurgulu ikincil yüzeyler |
| `onBackground` / `onSurface` | `#EEF2F6` | Ana metin |
| `onSurfaceVariant` | `#96A5B5` | İkincil metin |
| `primary` | `#46C6CE` | Parlak akustik teal |
| `onPrimary` | `#032A2D` | Birincil dolgu üstü metin |
| `primaryContainer` | `#123F44` | Seçili çip ve aktif kap |
| `onPrimaryContainer` | `#C5F3F6` | `primaryContainer` üstü metin |
| `secondary` | `#84ACE6` | İkincil vurgu |
| `secondaryContainer` | `#1D304D` | İkincil yumuşak vurgu |
| `tertiary` (`chargingAccent`) | `#F0A34D` | Şarj ve dikkat vurgusu |
| `tertiaryContainer` | `#3D2912` | Uyarı/şarj rozet zemini |
| `error` (`destructive`) | `#F06A6A` | Hata, düşük pil, yıkıcı eylemler |
| `errorContainer` | `#411B1C` | Hata/yıkıcı kap zemini |
| `outline` | `#3A4654` | Kenarlıklar |
| `outlineVariant` | `#242D38` | İnce ayırıcılar |

### Semantik Pil Renkleri
- `%31–%100`: `primary` (akustik teal)
- `%16–%30`: `tertiary` (kehribar)
- `%0–%15`: `error` (kırmızı)
- Şarjda (`charging == true`): Pil barı aktif dolum tonu + `tertiary` şimşek rozeti

---

## 3. Tipografi ve Ölçü Tokenları

Yavaş ağ koşulunda font indirme riski olmadan anında açılış ve One UI 8 / Android 16 yerel uyumu için sistem sans-serif (`FontFamily.SansSerif`) ailesi kullanılır. Tüm sayısal göstergelerde (pil yüzdesi, dB, Hz, kanal dengesi, RSSI) rakam sıçramasını önlemek için `fontFeatureSettings = "tnum"` (tabular numerals) uygulanır.

| Rol | Boyut / Satır | Ağırlık | Tracking | Kullanım |
|---|---|---|---|---|
| `displaySmall` | `30sp / 36sp` | Bold (700) | `-0.02em` | Büyük sayısal okumalar (denge, bağlanıyor başlığı) |
| `headlineMedium` | `24sp / 30sp` | SemiBold (600) | `-0.015em` | Cihaz adı (Hero), izin/tarama ekranı başlıkları |
| `titleLarge` | `20sp / 26sp` | SemiBold (600) | `-0.01em` | Üst bar ekran başlıkları, alt sayfa (sheet) başlıkları |
| `titleMedium` | `16sp / 22sp` | SemiBold (600) | `0em` | Kart başlıkları, grup başlıkları, cihaz satırı adı |
| `bodyLarge` | `15sp / 22sp` | Normal (400) | `0em` | Ayar satırı başlıkları, diyalog metinleri |
| `bodyMedium` | `13.5sp / 19sp` | Normal (400) | `0em` | İkincil açıklamalar (`info`), alt sahne açıklaması |
| `labelLarge` | `14sp / 20sp` | SemiBold (600) | `0.005em` | Butonlar, ANC sekme metinleri, seçili çipler |
| `labelMedium` | `12sp / 16sp` | Medium (500) | `0.01em` | Pil yüzdeleri (`tnum`), EQ bant/dB değerleri, rozetler |
| `labelSmall` | `11sp / 14sp` | Medium (500) | `0.015em` | Eksen çizgileri, küçük teknik etiketler |

### Boşluk ve Köşe Tokenları
- Yatay sayfa kenar boşluğu: `16.dp` (geniş ekranlarda merkezli `maxWidth = 640.dp`)
- Kartlar arası dikey boşluk: `12.dp`; bölüm grupları arası: `20.dp` (başlık üstü boşluk altından her zaman fazla)
- Kart içi dolgu: `16.dp`
- Köşe yarıçapları: Büyük kart `22.dp`, iç konteyner/ray `16.dp`, çip/buton `14.dp`, tam hap (pill) `CircleShape`
- Dokunma hedefleri: Tüm etkileşimli öğelerde minimum `48.dp × 48.dp`

---

## 4. Ekran Envanteri ve Gezinme Haritası

Uygulama tek `Activity`, kenardan kenara (`enableEdgeToEdge()`) çalışır. Üst ve alt sistem çubukları ile IME boşlukları `WindowInsets` ile tam yönetilir. Sistem geri tuşu/hareketi `BackHandler` ile desteklenir.

```
[Başlat]
   │
   ├─► 1. İzin Geçidi (PermissionsGateScreen)
   │      Android 12+: BLUETOOTH_SCAN + BLUETOOTH_CONNECT
   │      Android ≤11: ACCESS_FINE_LOCATION
   │      Reddedilirse açıklama + "İzin ver" + "Ayarları aç"
   │
   ├─► 2. Bluetooth Kapalı Geçidi (BluetoothOffScreen)
   │      Adapter mevcut ve kapalıysa → Bluetooth açma isteği
   │      (ACTION_REQUEST_ENABLE + BroadcastReceiver anlık takip)
   │
   └─► 3. Bağlantı Durumu Yönlendiricisi (AppState.status)
          ├─ Idle / Scanning ──► Cihaz Bulma Ekranı (DiscoveryScreen)
          │                      Canlı akustik tarama radarı, bulunan QCY listesi
          │                      (görsel/yedek, ad, pil özeti, sinyal gücü),
          │                      tıklayınca connect(id)
          │
          ├─ Connecting ───────► Bağlanıyor Ekranı (ConnectingScreen)
          │                      Yaylanan eşmerkezli akustik halkalar, cihaz adı
          │                      (otomatik yeniden bağlanma akışını da destekler),
          │                      "İptal" butonu
          │
          ├─ Disconnected / ───► Bağlantı Koptu / Hata Ekranı (DisconnectedScreen)
          │  Failed              Sorun açıklaması, "Yeniden bağlan" (son cihaz varsa)
          │                      ve "Cihazları tara" eylemleri
          │
          └─ Connected ────────► Bağlı Ana İskelet (ConnectedScaffold)
                                 • Kompakt ekran: Alt Material 3 NavigationBar
                                 • Geniş ekran (≥600dp): Sol NavigationRail
                                 • Üstte ince 2.5dp busy ilerleme çubuğu
                                 • Global Snackbar (state.error → clearError())
                                 • Dinamik sekmeler (DeviceState.panel içeriğine göre):
                                   1. Genel (HomeTab) — her zaman
                                   2. Ekolayzır (EqTab) — panelde EqItem varsa
                                   3. Kontroller (GesturesTab) — panelde GesturesItem varsa
                                   4. Ayarlar (SettingsTab) — her zaman
```

**Gezinme kuralları:**
- `Ekolayzır`, `Kontroller` veya `Ayarlar` sekmesindeyken sistem Geri hareketi kullanıcıyı `Genel` sekmesine döndürür.
- `Genel` ekranındaki "Ekolayzırı aç" kısayolu doğrudan `Ekolayzır` sekmesine, "Dokunmatik kontroller" özeti `Kontroller` sekmesine, "Kulaklığımı bul" kısayolu doğrudan `FindBudsBottomSheet` alt sayfasına (veya `Ayarlar`'daki karta) gider.
- Üst bardaki bağlantı menüsünden "Bağlantıyı kes" veya "Başka cihaz seç" tek dokunuşla çalışır.

---

## 5. Animasyon Dili (`QcyMotion`)

Tüm geçişlerde ve seçimlerde düz ease yerine **yaylanan (spring) fizik** kullanılır (`androidx.compose.animation.core.spring`):

| Sabit | `dampingRatio` | `stiffness` | Kullanım |
|---|---|---|---|
| `SnappySpring` | `0.74f` | `520f` | ANC kayan seçici başparmağı, çip seçimi, Sol/Sağ sekme geçişi |
| `BouncySpring` | `0.62f` | `360f` | EQ eğrisi hazır ayar geçişleri, pil dolum çubukları, genişleyen ANC sahne paneli |
| `GentleSpring` | `0.84f` | `300f` | Ekran/sekme içerik geçişleri (`AnimatedContent`), bağlantı durum geçişleri |
| `PressSpring` | `0.65f` | `650f` | Kart ve buton basma ölçeği (`0.97f` → `1.0f`) |

- Durum odaklı hareket: Yalnızca kullanıcı etkileşimini veya donanım durum değişimini (bağlanma halkası, çalan kulaklık akustik dalgası, kayan seçici) gösterir. Süs amaçlı rastgele açılış animasyonları yoktur.

---

## 6. Bileşen Listesi

### `ui/theme/`
- `Theme.kt`: `QcyTheme`, açık/koyu `ColorScheme`, `QcyExtendedColors`, `QcyTypography`, `QcyShapes`.
- `Motion.kt`: `QcyMotion` spring spesifikasyonları ve `pressableSpringScale()` modifier'ı.

### `ui/icons/`
- `QcyIcons.kt`: Tümü 24dp viewport ve tutarlı `1.8f` yuvarlatılmış çizgi kalınlığında özel `ImageVector` ikon seti (EarbudLeft, EarbudRight, ChargingCase, Bolt, AncNoiseCancelling, AncTransparency, AncOff, Equalizer, TouchGesture, Settings, Bluetooth, BluetoothOff, SignalBars, FindSound, VolumeHigh, Refresh, Disconnect, Check, ChevronRight, Warning, Reset, Rename, Info, Close, ShieldCheck). `material-icons-extended` kullanılmaz.

### `ui/components/`
- `EarbudVisual.kt`: Coil `AsyncImage` ile `leftImg`/`rightImg`/`boxImg` yükleyici; null veya yükleme hatası durumunda temiz, vektörel Canvas/ImageVector kulaklık çizimi yedek olarak gösterilir.
- `BatteryStrip.kt`: Sol, Sağ ve Kutu için yalnızca null olmayan parçaları çizen, `tnum` yüzdeli, yaylanan dolum barlı ve şarj şimşekli pil şeridi.
- `AncControlCard.kt`: `AncItem` için yaylanan kayan seçici + açılır sahne listesi + aktif sahne açıklaması.
- `EqCurveCanvas.kt`: 10 bantlı frekans yanıtını yumuşak kübik Bezier eğrisi olarak çizen etkileşimli/salt-okunur Canvas bileşeni (hem `Genel`'de mini önizleme hem `Ekolayzır`'da tam boyut etkileşimli grafik).
- `FindBudsPanel.kt`: `FindItem` için sol/sağ bağımsız akustik dalgalı çal/durdur pedleri ve kulak güvenlik uyarısı.
- `QcyDialogs.kt`: Uyarılı geçişler (`ToggleItem.warning`, `EqPreset.warning`), onaylı/yıkıcı aksiyonlar (`ActionItem.confirm`), yeniden adlandırma (`RenameItem` + UTF-8 bayt sayacı), seçenek seçici alt sayfası (`ChoiceItem` / `GestureSlot`).

### `ui/screens/`
- `PermissionsScreen.kt`: Android 12+ ve ≤30 izin akışı + Bluetooth kapalı geçidi.
- `DiscoveryScreen.kt`: Tarama radarı, bulunan cihaz kartları, bağlanıyor ve bağlantı koptu/hata ekranları.
- `HomeTab.kt`: Bağlı ana kontrol ekranı (`PullToRefreshBox`, Hero + pil, ANC, hızlı EQ, hızlı kısayollar).
- `EqTab.kt`: Tam ekolayzır stüdyosu (hazır ayarlar, canlı eğri, 48dp+ genişlikte kaydırılabilir 10 bant dikey sürgüleri, bırakınca `SetEqGains`).
- `GesturesTab.kt`: Sol/Sağ kulaklık seçici, hareket→işlev satırları, alt sayfa seçici ve salt-okunur çağrı hareketleri kartı.
- `SettingsTab.kt`: Kanal dengesi, anahtarlar (Toggle), seçimler (Choice), yeniden adlandırma, kulaklığımı bul, yazılım sürümü ve cihaz yönetimi aksiyonları.

---

## 7. `PanelItem` Sözleşme Eşleme Tablosu

Arayüz tamamen `DeviceState.panel: List<PanelItem>` listesinden üretilir. Herhangi bir öğenin yokluğunda ilgili blok/sekme sessizce gizlenir; birden fazla öğe gelirse tümü kararlı `id` anahtarıyla çizilir.

| `PanelItem` Tipi | Nerede Çizilir | Nasıl Çizilir ve Eylem |
|---|---|---|
| `AncItem` | `Genel` sekmesi (en üst kontrol) | Yaylanan kayan mod seçici (`AncMode`) + seçili modun sahneleri (`AncScene`) ve açıklaması. Tek dokunuşla `PanelAction.SetAnc(id, mode, scene)`. |
| `EqItem` | `Genel` (hızlı şerit + mini eğri) & `Ekolayzır` sekmesi (tam stüdyo) | Hazır ayar çipleri (`EqPreset.warning` varsa önce onay diyaloğu → `SelectEqPreset`), kübik Bezier eğri, 54dp genişlikli dikey 10 bant sürgüsü (sürüklerken yerel önizleme, bırakınca `SetEqGains`), "Sıfırla" butonu. |
| `GesturesItem` | `Genel` (kısa özet kartı) & `Kontroller` sekmesi | Sol/Sağ yaylanan sekme seçici, her `Gesture` için mevcut atamayı gösteren satır → `ModalBottomSheet` ile `SetGesture(id, slotId, value)`. Alt kısımda `callGestures` salt-okunur bilgi kartı. |
| `BalanceItem` | `Ayarlar` → "Ses ve denge" grubu | Merkez sıfırlı L–R kaydırıcı (`-range..+range`), anlık taraf/yüzde etiketi ve "Ortala" çipi. Bırakınca `SetBalance(id, value)`. |
| `ToggleItem` | `Ayarlar` → "Özellikler" grubu (ayrıca `Genel` sekmesinde hızlı erişim kartı yalnızca uyarısız ilk birkaç anahtar için opsiyonel kısayol yerine tüm anahtarlar tek tutarlı yerde: `Ayarlar`, + `Genel`'de "Hızlı anahtarlar" olarak uyarısızlar veya tümü uyarı kontrollü) | **Tutarlılık kararı:** `Genel` ekranında en sık kullanılan hızlı anahtarlar (`warning == null` olanlar, ör. Oyun modu, Uyku modu) kompakt çip olarak tek dokunuşla erişilebilir; **tüm** `ToggleItem`'lar eksiksiz açıklamalarıyla `Ayarlar` sekmesinde Switch satırı olarak yer alır. `warning != null` ise önce onay diyaloğu → `SetToggle(id, !on)`. `on == null` durumunda bilinmeyen rozeti gösterilir. |
| `ChoiceItem` | `Ayarlar` → "Tercihler" grubu | Başlık, `info` ve seçili `Option.label` gösteren satır → dokununca `ModalBottomSheet` seçenek listesi (`Option.description` dahil) → `SelectChoice(id, value)`. |
| `RenameItem` | `Ayarlar` → "Cihaz" grubu | Mevcut adı gösteren satır → dokununca `AlertDialog` + UTF-8 bayt sayacı (`<= maxBytes`) → `Rename(id, name)`. |
| `FindItem` | `Genel` (hızlı kısayol kartı + alt sayfa) & `Ayarlar` → "Cihaz" grubu | Sol ve Sağ bağımsız çal/durdur pedleri, çalarken akustik dalga animasyonu + kulak güvenlik uyarısı → `Ring(id, left, right)`. |
| `FirmwareItem` | `Ayarlar` → "Cihaz" grubu | `title`, `info` ve varsa `device.firmwareLeft` / `device.firmwareRight` sürümlerini gösteren salt-okunur bilgi satırı. |
| `ActionItem` | `Ayarlar` → "Cihaz yönetimi" grubu | Normal veya yıkıcı (`destructive = true` → kırmızı vurgu) aksiyon satırı. `confirm != null` ise onay diyaloğu → `RunAction(id)`. |
| `UnsupportedItem` | Gizli (çökmeye yol açmadan filtrelenir) | Kullanıcı arayüzünü teknik/çalışmayan öğelerle kirletmemek için güvenli biçimde atlanır. |
