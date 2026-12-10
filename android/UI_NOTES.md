# QCY Kulaklık Uygulaması — Arayüz Teslim Notları (`UI_NOTES.md`)

## 1. Yapılanlar

Bağımsız QCY kulaklık uygulamasının tüm kullanıcı arayüzü katmanı (`com.seku.qcy.ui`), tasarım planı (`DESIGN.md`) ve `MainActivity.kt` bağlantısı sıfırdan tasarlanıp uygulandı.

- **Tasarım yönü:** Sistem koyu/açık temasını izleyen "Akustik Hassasiyet" görsel dili (`Theme.kt`). Ağır gölge/blur zinciri olmadan tonal yüzey katmanları, ince 1dp çerçeveler, yüksek kontrast ve sayısal alanlarda sabit genişlikli rakamlar (`tnum`).
- **Yaylanan (spring) hareket dili:** Tüm seçimler, kayan ANC başparmağı, genişleyen sahne paneli, EQ eğrisi geçişleri, pil dolum çubukları ve ekran geçişleri `QcyMotion` içindeki yay (`spring`) spesifikasyonlarıyla kuruldu.
- **Sıfır yeni bağımlılık:** `build.gradle.kts` dosyalarına, `core/`, `ble/`, `protocol/`, `panel/` paketlerine dokunulmadı. `material-icons-extended` yerine tek çizgi ağırlığında 24dp özel `ImageVector` ikon seti (`QcyIcons.kt`) çizildi.
- **Tamamen veri güdümlü panel:** Tüm kontroller `DeviceState.panel: List<PanelItem>` üzerinden dinamik çizilir. Herhangi bir öğe (ör. `AncItem`, `EqItem`, `GesturesItem`) modelde yoksa ilgili blok/sekme sessizce gizlenir; `UnsupportedItem` çökmeden atlanır.
- **Offline derleme doğrulaması:** `gradle.bat --offline assembleDebug` komutuyla derlendi ve debug APK üretildi.

---

## 2. Ekranlar ve Dosya Envanteri

| Dosya | Rol |
|---|---|
| `DESIGN.md` | Tasarım yönü, açık/koyu renk ve tipografi tokenları, gezinme haritası, animasyon dili ve `PanelItem` eşleme tablosu. |
| `MainActivity.kt` | `enableEdgeToEdge()`, `QcyTheme` ve `QcyApp(controller = FakeEarbudsController())` giriş noktası. |
| `ui/QcyApp.kt` | Kök Composable: izin geçidi, Bluetooth kapalı geçidi (`BroadcastReceiver` + `ON_RESUME` yenileme), `AppState.status` yönlendiricisi, uyarlanabilir `NavigationBar`/`NavigationRail`, `BackHandler`, engellemeyen `busy` üst çubuğu ve global `Snackbar` (`state.error` → `clearError()`). |
| `ui/theme/Theme.kt` | Açık ve koyu Material 3 `ColorScheme`, `QcyExtendedColors`, `QcyTypography` (`tnum` destekli) ve `QcyShapes`. |
| `ui/theme/Motion.kt` | `QcyMotion` yay sabitleri (`snappySpring`, `bouncySpring`, `gentleSpring`, `pressSpring`) ve `springPressScale()` modifier'ı. |
| `ui/icons/QcyIcons.kt` | 25+ özel vektör ikon (`ImageVector`, 24dp, `1.85f` yuvarlatılmış çizgi). |
| `ui/components/QcyCards.kt` | `QcyCard`, `QcySectionHeader`, `QcyRowDivider`, 4 çubuklu RSSI `SignalStrengthBars`. |
| `ui/components/EarbudVisual.kt` | Coil 2.7 `AsyncImage` yükleyici + URL null/hata durumunda özel Canvas vektör kulaklık ve kutu yedeği (`EarbudsHeroVisual`, `DeviceThumbnail`). |
| `ui/components/BatteryStrip.kt` | Sol, Sağ, Kutu pil kartları (null parçaları gizler, yaylanan dolum çubuğu, şarj şimşek rozeti) ve tarama listesi için `CompactBatteryRow`. |
| `ui/components/AncControlCard.kt` | `AncItem`: yaylanan kayan mod seçici + açılır `AncScene` listesi ve aktif sahne açıklaması. |
| `ui/components/EqCurveCanvas.kt` | Kübik Bezier frekans yanıt eğrisi, 0 dB referans çizgisi, yaylanan bant noktaları ve sürüklenebilir düzenleme desteği. |
| `ui/components/FindBudsPanel.kt` | `FindItem`: Sol/Sağ bağımsız çal/durdur pedleri, çalarken eşmerkezli akustik dalga animasyonu ve kulak güvenlik uyarısı. |
| `ui/components/QcyDialogs.kt` | `QcyConfirmDialog` (normal/yıkıcı), `RenameDeviceDialog` (canlı UTF-8 bayt sayacı `<= maxBytes`), `OptionPickerSheet` (`ModalBottomSheet`). |
| `ui/screens/PermissionsScreen.kt` | Android 12+ (`BLUETOOTH_SCAN` + `BLUETOOTH_CONNECT`) ve Android ≤11 (`ACCESS_FINE_LOCATION`) izin geçidi + `BluetoothOffScreen`. |
| `ui/screens/DiscoveryScreen.kt` | `DiscoveryScreen` (tarama radarı, bulunan cihaz listesi), `ConnectingScreen` (yaylanan bağlanıyor halkaları, otomatik bağlanma destekli), `DisconnectedScreen` (yeniden bağlan / tara). |
| `ui/screens/HomeTab.kt` | Bağlı ana kontrol ekranı: `PullToRefreshBox` (`refresh()`), Hero + pil şeridi, `AncControlCard`, hızlı EQ şeridi + mini eğri, uyarısız hızlı modlar, Dokunmatik / Kulaklığımı bul (alt sayfa) / Tüm ayarlar kısayolları. |
| `ui/screens/EqTab.kt` | Tam ekolayzır stüdyosu: uyarılı hazır ayar onaylı seçici, canlı sürüklenebilir eğri, 54dp genişlikli (≥48dp erişilebilirlik) kaydırılabilir 10 bant dikey sürgüleri (sürükleme bitince `SetEqGains`), çift dokunuşla tek bant sıfırlama ve "Düzle (0 dB)". |
| `ui/screens/GesturesTab.kt` | Sol/Sağ yaylanan sekme seçici, hareket satırları + `OptionPickerSheet`, salt-okunur "Çağrı sırasında" (`callGestures`) bilgi kartı. |
| `ui/screens/SettingsTab.kt` | `BalanceItem` (bırakınca `SetBalance`, "Ortala"), `ToggleItem` (`warning` varsa onay), `ChoiceItem` (alt sayfa seçici), `FindItem`, `RenameItem`, `FirmwareItem`, `ActionItem` (yıkıcı olanlar kırmızı belirgin ve onaylı), ve "Bağlantıyı kes". |

Tüm ana ekranlar ve durumlar için açık/koyu `@Preview` fonksiyonları eklendi (`PermissionsScreen`, `DiscoveryScreen`, `HomeTab`, `EqTab`, `GesturesTab`, `SettingsTab`, `QcyApp`).

---

## 3. Bilinen Eksikler ve Notlar

- **Görsel doğrulama (cihaz/emülatör):** Talimat gereği `adb` ve telefona kurulum yapılmadı; ekran yerleşimleri kod düzeyinde (1080×2340 kompakt + ≥600dp geniş ekranlar, `safeDrawingPadding`, ≥48dp dokunma hedefleri, `fontScale` uyumlu esnek yükseklikler) denetlendi ve `@Preview` ile doğrulamaya hazır bırakıldı.
- **Gerçek BLE bağlantısı:** `MainActivity.kt` şu an talimat gereği `FakeEarbudsController` ile bağlıdır. Gerçek controller (`RealEarbudsController`) hazır olduğunda yalnızca `MainActivity` içindeki tek satırda değiştirilmesi yeterlidir.
- **HTTP görseller:** `FakeEarbudsController` içindeki model görsel URL'leri `http://img.qcymall.com/...` şemasını kullanıyor. Android 9+ varsayılan olarak şifresiz HTTP (cleartext) trafiğini engellediği için gerçek cihazda bu URL'ler HTTPS'e çevrilmezse veya manifest'te ağ güvenlik yapılandırması yapılmazsa Coil görseli yükleyemeyebilir; bu durumda arayüz sorunsuz şekilde yerleşik vektör kulaklık çizimini gösterir.
- **`UnsupportedItem`:** Arayüzde bilinmeyen öğeler sessizce gizlenir; çökme riski yoktur.

---

## 4. Sözleşme İstekleri (`core/Model.kt` / `EarbudsController`)

Mevcut sözleşme tüm gerekli özellikleri sorunsuz karşılıyor; aşağıdaki küçük eklemeler gerçek BLE entegrasyonunda kullanıcı deneyimini daha da pürüzsüz hale getirecektir:

1. **Otomatik yeniden bağlanmada hedef cihaz bilgisi (`AppState`):**
   - Arka uç uygulama açılışında daha önce bağlanılan cihaza otomatik bağlanırken `status == ConnectionStatus.Connecting` ama `device == null` ve `found` boş olacaktır.
   - `AppState`'e opsiyonel `val targetDeviceName: String? = null` (veya `val lastDevice: FoundDevice? = null`) eklenirse, `ConnectingScreen` ve `DisconnectedScreen` ilk andan itibaren gerçek cihaz adını ve görselini gösterebilir, "Yeniden bağlan" düğmesi de soğuk açılış sonrası kopmalarda hemen çalışır.
2. **Görsel URL'lerinde HTTPS:**
   - `ModelInfo.leftImg/rightImg/boxImg/iconImg` URL'leri arka uçta mümkünse `https://` olarak normalize edilirse, Android'de cleartext trafik izni açmadan Coil doğrudan ürün PNG'lerini yükleyebilir.

---

## 5. Animasyonlar

"Akustik Hassasiyet" görsel diline sadık kalarak tüm 3B hareketler yalnızca Jetpack Compose (`animation`, `graphicsLayer`, `Canvas`, `SharedTransitionLayout`) ile uygulandı; kare başı dönüşümler yeniden oluşturma (recomposition) ve yeniden yerleşim (relayout) tetiklemeden doğrudan GPU katmanında (`graphicsLayer` / `Canvas`) çalıştırılır. Coil görselleri yüklenemediğinde veya URL `null` olduğunda yedek vektör çizimleri (`VectorSingleEarbud`, `VectorCaseSilhouette`) aynı 3B katman içinde uçuş, yörünge, eğilme ve titreşim hareketlerini eksiksiz yapar.

### Eklenenler, Dosya Konumları ve Parametreler

1. **Hareket Tokenları, 3B Basma Eğilmesi ve Erişilebilirlik (`ui/theme/Motion.kt`, `ui/theme/Theme.kt`)**
   - **Erişilebilirlik (`LocalAnimationsEnabled` / `rememberSystemAnimationsEnabled`):** `Settings.Global.ANIMATOR_DURATION_SCALE` değeri `ON_RESUME` ile canlı izlenir ve `QcyTheme` üzerinden tüm ağaca sağlanır. Değer `0f` ise tüm uçuş, yörünge, süzülme, titreşim ve paralaks animasyonları atlanır; bileşenler anlık `snap()` ile doğrudan nihai durumda gösterilir.
   - **Kamera derinliği:** `QcyMotion.CameraDistanceFactor = 14f` (`cameraDistance = 14f * density`).
   - **Yeni yay (spring) sabitleri:**
     - `flyInSpring`: `dampingRatio = 0.68f`, `stiffness = 210f` (kulaklıkların iki yandan 3B uçuş yerleşimi)
     - `caseRiseSpring`: `dampingRatio = 0.72f`, `stiffness = 240f` (şarj kutusunun alttan yükselişi)
     - `tilt3dSpring`: `dampingRatio = 0.62f`, `stiffness = 420f` (kart/taraf basma 3B eğilme tepkisi)
     - `parallaxSpring`: `dampingRatio = 0.78f`, `stiffness = 280f` (ANC mod değişimi 3B paralaksı)
     - `boundsSpring`: `dampingRatio = 0.78f`, `stiffness = 260f` (`SharedTransitionLayout` sınır geçişi)
   - **`Modifier.press3dTilt` ve optimize `Modifier.springPressScale`:** Animasyon durumları yalnızca `graphicsLayer { ... }` bloğunda okunur (`pressedScale = 0.96f–0.98f`, `tiltX = 2.5°–4°`, taraf yönlü `tiltY = ±2°–±6°`).

2. **Bağlı Ana Ekran 3B Kulaklık Uçuşu ve Süzülmesi (`ui/components/EarbudVisual.kt`, `ui/screens/HomeTab.kt`)**
   - **İki yandan 3B uçuş (`EarbudsHeroVisual`):**
     - Doğrudan girişte: Sol/Sağ kulaklıklar `translationX = ∓154.dp`, `translationY = -28.dp`, `rotationY = ∓64°`, `rotationX = 26°`, `rotationZ = ∓20°`, `scale = 0.54f`, `alpha = 0f → 1f` (`240ms`, `FastOutSlowInEasing`) başlangıç durumundan `flyInSpring` ile sahneye yerleşir (Sağ kulaklık `58ms` gecikmeli).
     - `Connecting → Connected` paylaşılan öğe geçişinden geldiğinde: `translationX = ∓76.dp`, `translationY = -16.dp`, `rotationY = ∓50°`, `rotationX = 20°`, `rotationZ = ∓14°`, `scale = 0.80f` kanat kavisiyle akıcı yerleşir.
     - **Şarj kutusu (`boxImg` mevcut ve `showCase = true` ise):** `110ms` gecikmeyle alttan `translationY = +92.dp`, `rotationX = -40°`, `scale = 0.68f → 1f` (`caseRiseSpring`) ile yükselir.
     - Uçuş yalnızca ilk bağlantı/cihaz değişiminde oynatılır (`heroFlyInConsumed`); alt sekmeler arası gidip gelirken tekrar etmez.
   - **Yerleşim sonrası hafif süzülme:** `3800ms` periyotlu tek `InfiniteTransition` fazı (`0..2π`, `LinearEasing`). Sol/Sağ kulaklıklar `1.15 rad` faz farkıyla `±4.5.dp` dikey salınım, `rotationY = ±6.5°`, `rotationX = ±3.2°`, `rotationZ = ±2.0°` yapar; kutu `±2.2.dp` ve `rotationX = ±2.2°` ile daha oturaklı süzülür. Altlarında uçuş ve süzülme yüksekliğine tepki veren radyal temas gölgeleri `Canvas` ile çizilir.

3. **Tarama, Bağlanıyor ve Paylaşılan Öğe Geçişi (`ui/screens/DiscoveryScreen.kt`, `ui/components/EarbudVisual.kt`, `ui/QcyApp.kt`)**
   - **Tarama ekranı (`DiscoveryScreen`):** Cihaz aranırken boş durumda `ScanningEarbudsStage` (`3600ms` 3B salınım, `rotationY = ±26°`, `rotationX = ±10°`, `translationY = ±4.5.dp`) ve `rotationX = 60°` eğimli akustik radar halkaları (`2000ms`) gösterilir. Bulunan cihaz satırlarındaki `DeviceThumbnail` tarama aktifken hafifçe canlı süzülür (`3200ms`, `rotationY = ±11°`, `translationY = ±1.6.dp`).
   - **Bağlanıyor ekranı (`ConnectingScreen` / `ConnectingEarbudsOrbit`):** Sol ve sağ kulaklıklar `3400ms` periyotla `180°` karşı fazda 3B eliptik yörüngede döner (`orbitRx = 38.dp`, `orbitRy = 10.dp`, derinlik ölçeği `0.85f–1.05f`, `alpha = 0.72f–1.0f`, `rotationY = ±34°`, `rotationX = ±12°`, ön/arka `zIndex` geçişi). Altında `rotationX = 56°` eğimli 3B akustik dalga düzlemi (`1900ms`, 3 eşmerkezli halka) bulunur.
   - **Bağlanıyor → Ana Ekran geçişi (`QcyApp.kt`):** `SharedTransitionLayout` + `updateTransition(stage).AnimatedContent` ile sol kulaklık (`qcy_hero_bud_left`), sağ kulaklık (`qcy_hero_bud_right`) ve cihaz başlığı (`qcy_hero_title`) `boundsSpring` ile ana ekrana taşınır; içerik `slideInVertically + fadeIn` ile yükselir.

4. **İnce 3B Dokunuşlar (`BatteryStrip.kt`, `AncControlCard.kt`, `FindBudsPanel.kt`, `HomeTab.kt`, `SettingsTab.kt`)**
   - **Pil dolum animasyonu (`BatteryStrip.kt`):** İlk açılışta `0 → %hedef` kademeli (`0ms / 70ms / 140ms`) `bouncySpring` dolum çubuğu ve sabit genişlikli (`tnum`) canlı yüzde sayacı; çubuk relayout olmadan `Canvas` üzerinde çizilir. Şarj olan parçalarda `1800ms` yatay parıltı akışı ve şimşek rozetinde hafif nabız (`±%8`) bulunur.
   - **Kart basıldığında ilgili taraf kulaklığı eğme (`BatteryStrip.kt`, `HomeTab.kt`, `EarbudVisual.kt`):** Sol, Sağ veya Kutu pil kartına (ya da doğrudan sahnedeki kulaklığa) basıldığında hem kart kendi tarafına eğilir (`press3dTilt`) hem de sahnedeki ilgili kulaklık `tilt3dSpring` ile öne doğru 3B eğilir (`rotationY = ±19°`, `rotationX = -11°`, `translationY = -5.dp`, `scale = +0.08f`; kutu `rotationX = +15°`).
   - **ANC mod geçişi 3B paralaksı (`HomeTab.kt`, `EarbudVisual.kt`, `AncControlCard.kt`):** Mod değiştirildiğinde arka akustik alan halkası (`+14.dp`) ile ön kulaklıklar (`-4.5.dp`) ters yönlü derinlik paralaksı yapar; `NoiseCancelling` modunda kulaklıklar içe odaklanır (`rotationY = ±10.5°`, `scale = +0.032f`), `Transparency` modunda dışa açılır (`rotationY = ∓10.5°`, `translationX = ±4.dp`). `AncControlCard` aktif mod ikonunda seçim anında `-22° → 0°` 3B dönüş impulsu verir.
   - **Kulaklığımı bul (`FindBudsPanel.kt`, `HomeTab.kt`, `SettingsTab.kt`):** Sol/Sağ pedlerde gerçek kulaklık görseli (`SingleBudVisual`, `50.dp` + vektör yedek) gösterilir. Çalan kulaklık `340ms` periyotlu 3B akustik titreşim ve nabız yapar (`rotationZ = ±11°`, `rotationY = ±16°`, `translationX = ±2.5.dp`, `scale = 1.04f–1.12f`) ve etrafında `1150ms` çift akustik dalga halkası yayar; aynı anda ana ekran sahnesindeki ilgili kulaklık da titreşir.

---

## 6. Animasyonlar v2 ve performans

120 Hz ekranda UI iş parçacığı takılmalarını (`slow UI thread` / janky frame) ortadan kaldırmak ve "Akustik Hassasiyet" dili içinde hem 3B hem 2B premium animasyon katmanı eklemek için kapsamlı performans ve görsel yükseltme yapıldı. Yeni bağımlılık eklenmedi; yalnızca Jetpack Compose + Android SDK (`SensorManager`, `RuntimeShader`, `HapticFeedbackConstants`, `PredictiveBackHandler`) kullanıldı.

> **Manifest notu (elle eklenmesi gereken):** Android 14+ (API 34+) üzerinde sistem öngörülü geri hareketinin (`PredictiveBackHandler`) canlı önizleme ile çalışması için `app/src/main/AndroidManifest.xml` içindeki `<application ...>` etiketine `android:enableOnBackInvokedCallback="true"` eklenmesi önerilir (kural gereği manifest dosyasına dokunulmadı).

### Eklenen Animasyonlar ve Parametreler

1. **Açılış İntrosu (`ui/components/LaunchIntroOverlay.kt`, `ui/QcyApp.kt`)**
   - İlk soğuk açılışta **`840 ms`** sürer (`SharedPreferences` `qcy_ui_intro_prefs` ile izlenir): launcher logosundaki **Q halkası + kuyruk + `#F2A65A` kehribar nokta** kısa bir akustik nabız sonrası ikiye ayrılıp sol/sağ kulaklık siluetine dönüşür ve canlı uygulamaya çözünür.
   - Sonraki açılışlarda **`280 ms`** kısa logo nefesiyle hızla geçer.
   - Ekrana dokunarak her an atlanabilir (`120 ms` hızlandırılmış çıkış); `LocalAnimationsEnabled == false` iken tamamen atlanır (`0 ms`).
   - Tüm çizim tek `drawWithCache` bloğunda yapılır (`0 allocation/frame`).

2. **Jiroskop Paralaksı (`ui/theme/GyroParallax.kt`, `ui/screens/HomeTab.kt`, `ui/components/EarbudVisual.kt`)**
   - `Sensor.TYPE_GAME_ROTATION_VECTOR` (`SensorManager.SENSOR_DELAY_GAME`), düşük geçişli filtre (`LOW_PASS_ALPHA = 0.14f`), yavaş merkez uyumu (`RECENTER_DRIFT = 0.008f`) ve sert **`±8°`** eğim sınırı (`MAX_TILT_DEG = 8f`).
   - Kulaklıklar (`rotationY += tiltY`, `rotationX += -tiltX * 0.75f`, `translationX += -tiltY * 0.85.dp`), şarj kutusu (`0.55×`), temas gölgeleri ve arka ANC atmosferi ters yönlü çok katmanlı derinlik paralaksı yapar.
   - Sensör `ON_PAUSE` (`LocalAppResumed == false`), sekme değişimi (`LocalScreenActive == false`), Hero kartı ekran dışına kaydırıldığında (`heroVisible == false`) veya animasyonlar kapalıyken anında kapatılır.

3. **Speküler / Parıltı Yansıması — Sheen (`ui/components/EarbudVisual.kt:1206-1255`)**
   - `Modifier.specularSheen`: `CompositingStrategy.Offscreen` + `BlendMode.SrcAtop` ile diyagonal ışık şeridi yalnızca kulaklığın/kutunun opak pikselleri üzerinde gezer.
   - Uçuş dönüşü + süzülme + ANC açısı + basma eğilmesi + jiroskop eğimi açısına doğrudan bağlıdır (`±28°` normalize, opaklık `0.34–0.90`).
   - Hem Coil PNG görsellerinde hem vektör yedeklerde (`VectorSingleEarbud`, `VectorCaseSilhouette`) ve `ConnectingEarbudsOrbit` / `ScanningEarbudsStage` sahnelerinde eksiksiz çalışır.

4. **Canlı ANC Atmosferi (`ui/components/AncAtmosphereBackground.kt`, `ui/screens/HomeTab.kt`)**
   - **API 33+ (Android 13+):** AGSL `RuntimeShader` (`ANC_ATMOSPHERE_AGSL`) + önbellekli `android.graphics.Paint` (`drawIntoCanvas`), kare başına 0 tahsis.
   - **API 29–32 yedeği:** `drawWithCache` içinde önceden oluşturulmuş birim radyal gradyan fırçaları + önbellekli `Stroke` halkaları.
   - Modlar `floatParallax` yayıyla pürüzsüz morph yapar: **ANC** = sakin, yoğun, nefes alan akustik ses balonu + koruyucu kabuk halkası; **Şeffaf** = merkezden dışa yayılan 3 eşmerkezli ortam dalgası; **Normal** = nötr mat yüzey. Jiroskop eğimi atmosfer odağını kaydırır.

5. **Sekme Geçişleri ve Kart Kademeli Girişi (`ui/QcyApp.kt`, `ui/theme/Motion.kt`)**
   - Sekmeler arası **ortak eksenli (shared-axis)** yatay kayma (`±%8` giriş / `∓%6` çıkış, `210ms` / `150ms` fade + `intOffsetGentle`, `SizeTransform(clip = false)`).
   - `Modifier.staggeredCardEntry`: sekme kartları `48 ms` kademeli gecikmeyle (`staggerSpring`: `dampingRatio = 0.82f`, `stiffness = 340f`, `20.dp` yükselme + `0.975 → 1f` ölçek) yalnızca `graphicsLayer` içinde girer.

6. **EQ Eğrisi Işıltısı ve Dokunulan Bant Vurgusu (`ui/components/EqCurveCanvas.kt`, `ui/screens/EqTab.kt`)**
   - Hazır ayar geçişlerinde tüm bantlar `floatBouncy` yayıyla pürüzsüz morph yapar (`LocalAnimationsEnabled` uyumlu).
   - Eğri altı çok duraklı dikey gradyanla parlar; eğrinin arkasında `Modifier.blur` olmadan çift katmanlı ışıltılı çizgi (`9.5.dp @ 11%` + `5.dp @ 24%` + `2.8.dp` ana çizgi) bulunur.
   - Eğride veya 10 bant dikey sürgülerde dokunulan bant iki yönlü senkronize (`activeBandIndex`) olarak dikey ışık sütunu + radyal düğüm halesi ile parlar.

7. **Sıvı Pil Dolumu ve Şarjda Elektrik Akışı (`ui/components/BatteryStrip.kt`)**
   - `10.dp` kapsül içinde dalgalanan sıvı ön menisküsü + üst yüzey sıvı dalga ışıltısı (`Path.reset()`, 0 tahsis).
   - Şarj sırasında önbellekli yatay elektrik parıltısı (`withTransform` kaydırmalı) ve 3 akan kıvılcım noktası.
   - Sayı artışı (`BatteryPercentCountText`) tek yaprak Composable'a izole edildi.

8. **Bağlantı Başarı Anı ("Yerine Oturdu") (`ui/components/EarbudVisual.kt:150-177, 349-384`, `ui/screens/HomeTab.kt:419-429`)**
   - Kulaklıklar uçuşta yerine oturduğu anda (`235 ms`): genişleyen eşmerkezli akustik kilit halkası + radyal parıltı (`440 ms`), "Bağlı" rozetinde mikro ölçek darbesi (`1.0 → 1.10 → 1.0`) ve `HapticFeedbackConstants.CONFIRM` onayı.

9. **Mikro Etkileşimler ve Dokunsal Geri Bildirim (`ui/theme/Motion.kt:116-152`, tüm sekmeler)**
   - `QcyHaptics`: `tick()` (`CLOCK_TICK` — EQ 1 dB adımları, kanal dengesi adımları, sekme/satır seçimi), `click()` (`CONTEXT_CLICK` — ANC modu, EQ hazır ayar, anahtar/seçim), `confirm()` (`CONFIRM` API 30+ — 0 dB / Merkez çentiği, düzleme, bağlantı başarısı), `emphasis()` (`GESTURE_START` — Kulaklığımı bul çalma, yıkıcı eylem).

10. **Öngörülü Geri Hareketi — Predictive Back (`ui/QcyApp.kt:466-493, 623-637`)**
    - İkincil sekmelerde (`Eq`, `Gestures`, `Settings`) `PredictiveBackHandler` ile kaydırma ilerlemesi canlı okunur; içerik `graphicsLayer` üzerinde ölçeklenir (`1f → 0.92f`), kaydırma yönüne kayar (`±26.dp`), köşeleri yuvarlanır (`24.dp`) ve bırakınca `Genel` sekmesine döner (iptal edilirse `floatSnappy` ile geri yaylanır).

### Performans Düzeltmeleri (`dosya:satır`)

1. **Kompozisyonda animasyon değeri okuma eliminasyonu (Kural #1):**
   - `ui/components/MotionPrimitives.kt:33-139`: `AnimatedColorBox` (`drawWithCache`/`onDrawBehind`), `AnimatedColorText` (`BasicText` + `ColorProducer`), `AnimatedTintIcon` (`rememberVectorPainter` + önbellekli `ColorFilter`) eklendi.
   - `ui/components/AncControlCard.kt:117-143`: `animateDpAsState` + `.offset(x = ...)` kaldırıldı; `animateFloatAsState` + `graphicsLayer { translationX = ... }` ile sıfır relayout/recomposition'a geçirildi. Tüm `animateColorAsState` okumaları `AnimatedColorBox` / `AnimatedColorText` / `AnimatedTintIcon`'a taşındı (`AncControlCard.kt:148-286`).
   - `ui/screens/GesturesTab.kt:252-330`: `SideSegmentedBar` içindeki `animateDpAsState` + `.offset` ve `by animateColorAsState` kaldırılıp `graphicsLayer { translationX }` + `AnimatedTintIcon` / `AnimatedColorText`'e geçirildi.
   - `ui/screens/HomeTab.kt:621-775`, `ui/screens/EqTab.kt:421-493`, `ui/components/FindBudsPanel.kt:174-335`: tüm `by animateColorAsState` okumaları çizim fazına taşındı.
   - `ui/components/BatteryStrip.kt:401-421`: count-up yüzde metni `BatteryPercentCountText` yaprağına izole edilerek `BatteryTile`'ın sayı artışı boyunca yeniden oluşturulması engellendi.
   - `ui/QcyApp.kt:338-346`: `stageTransition.currentState` kompozisyon okuması kaldırıldı; `latchedFromConnecting` geçiş anında kilitlenir.

2. **Kare başına bellek tahsisinin sıfırlanması (Kural #2):**
   - `ui/components/EarbudVisual.kt:305-451`: Her karede 3 kez oluşturulan `Brush.radialGradient(listOf(...))`, yerel `fun drawGroundShadow` ve `Stroke(...)` tahsisleri kaldırıldı; tek birim radyal fırça + `withTransform` ve önbellekli `Stroke` ile `drawWithCache` kullanıldı. Aynı düzeltme `ConnectingEarbudsOrbit` (`:761-790`), `ScanningEarbudsStage` (`:934-962`), `VectorSingleEarbud` (`:1260-1337`), `VectorCaseSilhouette` (`:1344-1384`) için de uygulandı.
   - `ui/components/BatteryStrip.kt:287-395`: `Path` ve `Brush.horizontalGradient` `drawWithCache` içinde bir kez oluşturulur (`Path.reset()` + `withTransform`).
   - `ui/components/EqCurveCanvas.kt:170-369`: Her karede oluşturulan `Path()`, `List(count)`, `PathEffect.dashPathEffect`, `Brush.verticalGradient`, `Stroke` tahsisleri kaldırılıp `FloatArray` + `Path.reset()` + `drawWithCache` yapısına alındı.
   - `ui/screens/EqTab.kt:611-698`, `ui/components/FindBudsPanel.kt:272-298`, `ui/screens/DiscoveryScreen.kt:667-686`: tüm `Brush` / `Stroke` nesneleri `drawWithCache` içinde önbelleklendi.

3. **Görünmeyen / arka plandaki sonsuz animasyonların duraklatılması ve konsolidasyonu (Kural #3):**
   - `ui/theme/Motion.kt:54-114` & `ui/theme/Theme.kt:249-256`: `LocalAppResumed` (`ON_RESUME`/`ON_PAUSE`), `LocalScreenActive` ve `shouldRunAmbientAnimations()` eklendi.
   - `ui/QcyApp.kt:378, 640`: Yalnızca aktif aşama ve aktif sekme için `LocalScreenActive = true` sağlanır; sekmeler arası geçişte arka plandaki sekmelerin sonsuz animasyonları ve jiroskop sensörü anında durur.
   - `ui/screens/HomeTab.kt:141-162`: `LazyListState` üzerinden `heroVisible` izlenir; `HomeTab` genelinde **tek** paylaşılan `InfiniteTransition` (`homeSharedAmbient`) Hero + ANC atmosferi + Pil şeridini birlikte sürer (ekran dışına kaydırılınca 0 aktif).
   - `ui/screens/DiscoveryScreen.kt:96-123`: Radar rozeti ve tüm `FoundDeviceRow` thumbnail'leri N yerine **tek** paylaşılan `InfiniteTransition` (`discoveryShared`) kullanır.
   - `ui/components/EarbudVisual.kt:713-736, 896-918`, `ui/components/FindBudsPanel.kt:79-101`, `ui/components/BatteryStrip.kt:100-115`: Çoklu `InfiniteTransition`'lar bileşen başına tek örneğe indirildi.

4. **Blur yasağı ve Coil görsel optimizasyonu (Kural #4, #5):**
   - Uygulama genelinde `Modifier.blur` / `RenderEffect` bulanıklığı hiç kullanılmadı; tüm ışıltı ve gölgeler önbellekli radyal gradyan ve katmanlı çizgilerle üretildi.
   - `ui/components/EarbudVisual.kt:1049-1068, 1110-1135, 1170-1195`: Tüm Coil `ImageRequest` çağrılarına ekran piksel boyutuna eşit `.size(sizePx, sizePx)` + `.precision(Precision.INEXACT)` + `.crossfade(true)` eklendi. Yedek vektör görünürlüğü `if (!loaded.value)` yerine `Modifier.drawWithContent { if (showFallback.value) drawContent() }` ile çizim fazına alınarak görsel yükleme anındaki recomposition duraksaması ortadan kaldırıldı.

5. **Liste kararlılığı ve geçişlerde sıfır relayout (Kural #6, #7):**
   - Tüm `LazyColumn` ve `LazyRow` öğelerine (`HomeTab.kt`, `EqTab.kt`, `GesturesTab.kt`, `SettingsTab.kt`, `DiscoveryScreen.kt`, `QcyDialogs.kt`) `key` yanında `contentType` eklendi.
   - `SharedTransitionLayout` içindeki cihaz başlığı `sharedBounds` çağrılarına (`HomeTab.kt:452-460`, `DiscoveryScreen.kt:475-483`) `ResizeMode.ScaleToBounds(...)` verilerek metnin her karede yeniden ölçülmesi engellendi; `AnimatedContent` geçişlerine `SizeTransform(clip = false)` eklendi.

### Derleme Doğrulaması
- `gradlew.bat --offline -q assembleDebug assembleRelease testDebugUnitTest` komutuyla debug APK, R8 açık release APK ve birim testler doğrulandı.
