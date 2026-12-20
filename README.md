# AdımSayar

Sade, reklamsız, hesapsız ve tamamen yerel çalışan bir Android adım sayar.

![Kotlin](https://img.shields.io/badge/Kotlin-2.1.10-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-API%2026%2B-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/Lisans-MIT-blue)
![Release](https://img.shields.io/badge/Release-v1.4.0-1F7A5C)
![APK Size](https://img.shields.io/badge/APK-1.31%20MB-2B6CB0)

<details>
<summary><b>English Summary</b></summary>

AdımSayar is a minimal, ad-free, account-free, fully offline step counter for Android (Kotlin, Jetpack Compose, minSdk 26, targetSdk 35).

- Uses only the phone's built-in step sensor. No watch, cloud or Google Fit needed.
- The app declares **no `INTERNET` permission**, and it sends no data over the network. Cloud backup is disabled (`allowBackup="false"`).
- Dual-layer goal ring: green up to 100%, then a blue second lap.
- History views: daily (24-hour slots), weekly (Mon-Sun), 30 days.
- Stride length and calories are estimated from height, weight, age and gender (Mifflin-St Jeor BMR, 3.5 MET walking at 4.8 km/h).
- Built for low-end phones: the signed release APK is 1.33 MiB, with batched sensor delivery and throttled notifications.
- MIT licensed. Download `AdimSayar-v1.4.0.apk` from the Releases page.
- v1.4.0 adds a step source selector (Auto, Hardware, Accelerometer), a 256-sample (1 KB) autocorrelation (ACF) periodicity filter with a gyroscope shake filter for the accelerometer mode, device sensor diagnostics in Settings, and an opt-in screen-off counting switch that holds a `WAKE_LOCK` only in accelerometer mode.
- v1.3.0 step engine: zero-latency `TYPE_STEP_COUNTER` registration, a 4-step cadence gate for `TYPE_STEP_DETECTOR`, and a 50 Hz accelerometer fallback with Low/Medium/High sensitivity. Zero-blip and physical-rate guards drop impossible jumps.

</details>

## Ne İşe Yarar? (Özellikler)

- **Sade ve yerel.** Reklam yok, hesap yok, bulut yok. Yalnız akıllı telefonun sensörünü kullanır. Akıllı saat, Google Fit veya internet gerekmez.
- **Çift katmanlı hedef halkası.** %100'e kadar sakin zümrüt yeşili (`#1F7A5C` açık tema, `#4CC39A` koyu tema). Hedef geçilince saat 12'den üstüne dönen mavi ikinci tur katmanı başlar (`#2B6CB0` / `#5BA8F7`).
- **Havai fişek kutlaması.** Hedef tamamlanınca günde bir kez çalışır. Animasyon bitince katman çizimi durur. Günlük hedef yükseltilirse tekrar tetiklenebilir.
- **Geçmiş ekranı.**
  - **Günlük:** 24 saatlik dilimler ve günler arasında `<` `>` ile gezinme.
  - **Hafta:** Pazartesi'den Pazar'a, haftalar arasında `<` `>` ile gezinme.
  - **30 Gün:** son 30 günün özeti.
- **Ayarlar.**
  - **Adım Ekle / Çıkar:** hızlı tuşlar ve özel değer. Sıfırın altına inmez, saatlik tablo tutarlı kalır.
  - **Kişisel Bilgiler** (açılır bölüm): Cinsiyet, Yaş, Boy, Kilo. Yalnız telefonun içinde DataStore'da saklanır.
- **Tema ve widget.** Açık, Koyu ve Sistem teması. Ana ekran widget'ı (`StepWidgetProvider`).

## Mesafe ve Kalori Nasıl Hesaplanıyor?

Sonuçlar **tahmindir**. Kişinin gerçek adım uzunluğu, yürüyüş hızı ve eğim gibi etkenler hesaba girmez. Kaynak kod: `domain/StepMetricsCalculator.kt`.

**Adım uzunluğu** (boy 120-220 cm aralığına sıkıştırılır):

| Cinsiyet | Faktör |
|---|---|
| Kadın | `0,413` |
| Erkek | `0,415` |

```
adım_uzunluğu_m = boy_cm × faktör / 100
mesafe_km = adım × adım_uzunluğu_m / 1000
```

**Kalori**, Mifflin-St Jeor BMR ve 3,5 MET yürüyüş modeli ile. Kilo 30-200 kg, boy 120-220 cm, yaş 10-100 aralığına sıkıştırılır:

```
Erkek : BMR = 10 × kilo + 6,25 × boy - 5 × yaş + 5
Kadın : BMR = 10 × kilo + 6,25 × boy - 5 × yaş - 161

BMR_saat = max(BMR, 800) / 24
süre_saat = mesafe_km / 4,8          (4,8 km/sa orta yürüyüş temposu)
kalori    = 3,5 × BMR_saat × süre_saat
```

`max(BMR, 800)` uç değerlerde saçma sonuç çıkmasını önler. Sonuç en yakın negatif olmayan tam sayı kcal'ye yuvarlanır.

## Pil, RAM ve Boyut Optimizasyonları

Uygulama yavaş ve eski telefonlarda rahat çalışsın diye tasarlandı.

**Release APK boyutu:**

| Aşama | Boyut |
|---|---|
| İlk sürüm | 16,66 MB |
| Ara aşama | 10,14 MB |
| Güncel (imzalı Release) | **1,33 MiB** |

**Sensör ve pil:**

- **v1.4.0 eklemeleri:**
  - **Sensör Kaynağı seçici:** Ayarlarda Otomatik, Donanım ve İvmeölçer arasında seçim yapılır.
  - **Periyodiklik ve sarsıntı filtresi:** İvmeölçer modunda 256 örneklik (1 KB) otokorelasyon (ACF) düzenli yürüyüş ritmini doğrular, jiroskop ise sallama gibi hareketleri eler.
  - **Sensör tanısı:** Ayarlar, cihazda Sayaç, Dedektör ve Jiroskop sensörlerinin olup olmadığını tek satırda gösterir.
- Adım motoru (v1.3.0), yedek zinciri: `TYPE_STEP_COUNTER` -> `TYPE_STEP_DETECTOR` -> `TYPE_ACCELEROMETER`. Sensör yoksa bir sonrakine geçilir. Ayarlar ekranı ve ana ekran etiketi hangi sensörün gerçekten aktif olduğunu gösterir.
  - **`TYPE_STEP_COUNTER`:** gecikmesiz kayıt (batching yok). `j4velin/Pedometer` ve `SecUSo` projelerindeki yaklaşımla aynıdır. Donanım sayacı doğrudan kullanılır.
  - **`TYPE_STEP_DETECTOR`:** 4 adımlık tempo kapısı. Tek tük sahte olaylar sayılmaz, düzenli bir yürüyüş başlayınca adımlar işlenir.
  - **İvmeölçer yedeği:** 50 Hz örnekleme, yerçekimine izdüşümlü tepe-vadi (peak-valley) tespiti ve 5 adımlık tempo kapısı. Ayarlardan Düşük, Orta, Yüksek hassasiyet seçilebilir. Seçenek yalnız bu mod aktifken görünür.
  - **Koruma kuralları:** sıfır sıçrama (zero-blip) ve fiziksel hız sınırı kontrolleri, insan yürüyüşüne sığmayan ani artışları eler.
- Uygulama açılırken `flush()` ile bekleyen adımlar hemen alınır.
- `ACTIVITY_RECOGNITION` izni Android 10+ üzerinde, `POST_NOTIFICATIONS` izni Android 13+ üzerinde istenir.
- Bildirim ve widget güncellemesi ekran açıkken en fazla 1,5 sn'de bir, ekran kapalıyken 15 sn'de bir (ya da 25 veya daha fazla adım birikince) yapılır.

**Veri:**

- Room WAL modu ve atomik `withTransaction` ile sensör kontrol noktası. Yeniden başlatma ve sayaç sıfırlama şöyle ele alınır:
  - `BOOT_COUNT` değişimi ve sayaç değerindeki düşüş yeniden başlatma olarak algılanır.
  - 1 günden uzun boşluklarda yeni bir temel değer (baseline) oluşturulur.
  - 25.000 üzerindeki tekil anormal artışlar atılır.
  - Bu kurallar kaybı azaltır ama her koşulda sıfır adım kaybı garantisi vermez.

**Boyut ve bellek:**

- `material-icons-extended` yerine 11 ikonluk özel `AppIcons.kt`.
- `AppContainer` içinde lazy başlatma.
- Gereksiz yeniden çizimi ve bildirimi önlemek için `distinctUntilChanged()`.
- R8 full mode ve resource shrinking (`isMinifyEnabled`, `isShrinkResources`).

## Nasıl Yapıldı? (Mimari ve Geliştirme Süreci)

Temiz, katmanlı bir yapı:

```
app/src/main/java/com/avenox/adimsayar/
├── domain/   saf iş mantığı (StepMetricsCalculator, özet modelleri)
├── data/     Room veritabanı, DataStore tercihleri, StepRepository
├── sensor/   StepSensorManager, StepTrackingService, BootReceiver
├── ui/       Compose ekranları, bileşenler, tema (Color.kt), AppIcons.kt
└── widget/   StepWidgetProvider
```

**Çoklu yapay zeka ajan iş akışı.** Proje tek bir araçla değil, birbirini denetleyen ajanlarla geliştirildi:

- **Antigravity** işi orkestre etti.
- **OpenAI Codex** çekirdek mantığı, veritabanını ve sensör katmanını yazdı.
- **Claude Code** Jetpack Compose arayüzünü ve widget'ı yazdı.
- Ajanlar 3 tur karşılıklı çapraz kod denetimi yaptı. Her ajan diğerinin kodundaki hataları ve gereksiz karmaşıklığı yakaladı.

İnsan yönlendirdi, ajanlar uyguladı ve birbirini kontrol etti.

## Kurulum (APK İndir)

1. [Releases](https://github.com/Ziyaure06/AdimSayar/releases) sayfasından `AdimSayar-v1.4.0.apk` dosyasını indirin.
2. Telefonda dosyayı açın. İstenirse "bilinmeyen kaynaklardan yüklemeye izin ver" seçeneğini bu kez için açın.
3. İlk açılışta **Fiziksel Aktivite** ve **Bildirim** izinlerini verin.
4. Bazı üreticiler (Xiaomi, Huawei, Oppo vb.) arka plan uygulamalarını agresif kapatır. Adımların kesintisiz sayılması için uygulamanın pil kısıtlamasını kaldırın ("Kısıtlama yok" veya "Arka planda çalışmasına izin ver").

Minimum Android sürümü: 8.0 (API 26).

## Kaynaktan Derleme

**Gereksinimler:** JDK 17, Android SDK 35, `build-tools 36.0.0`.

`local.properties` (git'e eklenmez):

```properties
sdk.dir=/path/to/your/Android/Sdk
```

```bash
./gradlew :app:testDebugUnitTest   # 53 birim testi
./gradlew :app:assembleDebug       # debug APK
```

**Kendi keystore'unuzla imzalı release:** proje kökünde `keystore.properties` dosyası oluşturun (git'e eklemeyin):

```properties
storeFile=keystore/my-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=YOUR_KEY_ALIAS
keyPassword=YOUR_KEY_PASSWORD
```

```bash
./gradlew :app:assembleRelease
```

`keystore.properties` yoksa release derlemesi imzasız çıkar.

## Gizlilik ve İzinler

**Uygulamanın `INTERNET` izni yoktur.** `AndroidManifest.xml` içinde bu izin bulunmaz. Uygulamanın `INTERNET` izni yoktur ve ağ üzerinden hiçbir veri göndermez.

| İzin | Neden |
|---|---|
| `ACTIVITY_RECOGNITION` | Adım sensörlerini okumak için |
| `FOREGROUND_SERVICE` | Adım takibini arka planda sürdüren servis için |
| `FOREGROUND_SERVICE_HEALTH` | Android 14+ için sağlık türünde ön plan servisi |
| `POST_NOTIFICATIONS` | Sabit adım bildirimini göstermek için (Android 13+) |
| `RECEIVE_BOOT_COMPLETED` | Telefon yeniden başlayınca takibi sürdürmek için |
| `WAKE_LOCK` | Yalnız kullanıcı, ivmeölçer modunda "Ekran kapalıyken say" seçeneğini açarsa alınır. Donanım adım sayacıyla hiç kullanılmaz |

`allowBackup="false"` ile bulut yedeği kapalıdır (bazı Android 12+ cihazlarda cihazdan cihaza yerel aktarım sistem tarafından ayrıca yönetilebilir).

## Lisans

[MIT](LICENSE) © 2026 Ziya Üre
