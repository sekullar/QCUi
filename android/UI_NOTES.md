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
