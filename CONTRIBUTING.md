# Katkıda Bulunma

AdımSayar'a katkı vermek istediğiniz için teşekkürler. Küçük düzeltmeler de değerlidir.

## Adımlar

1. Repoyu fork'layın.
2. `main` dalından yeni bir dal açın: `git checkout -b fix/kisa-aciklama`
3. Değişikliğinizi yapın. Küçük ve tek amaçlı tutun.
4. PR açmadan önce testleri çalıştırın:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
5. `main` dalına PR açın ve ne değiştiğini, neden değiştiğini kısaca yazın. Yerel birim testlerinin ve derlemenin geçtiğini doğrulayın.

## Proje Felsefesi

- **Sıfır internet.** `INTERNET` izni eklenmez. Analitik, reklam, bulut ve hesap sistemi kabul edilmez.
- **Önce gizlilik.** Uygulamanın `INTERNET` izni yoktur ve ağ üzerinden hiçbir veri göndermez. `allowBackup="false"` ile bulut yedeği kapalıdır (bazı Android 12+ cihazlarda cihazdan cihaza yerel aktarım sistem tarafından ayrıca yönetilebilir).
- **Düşük RAM, küçük APK.** Yavaş telefonlar hedeftir. Ağır kütüphane eklemeden önce gerekçesini PR'da yazın (örneğin `material-icons-extended` bilerek kullanılmıyor).
- **Pil dostu.** Sensör ve bildirim güncellemelerini gereksiz sıklaştırmayın.

## Gizli Bilgiler

`keystore.properties`, `local.properties`, `.jks` dosyaları ve şifreler **asla** commit edilmemelidir. PR'ınızda bunlar varsa kapatılır.

## English Note

Fork, branch from `main`, keep changes focused, and run `./gradlew :app:testDebugUnitTest` before opening a PR. Please respect the project's philosophy: no internet permission, privacy first, low RAM and a tiny APK. Never commit secrets such as `keystore.properties` or `local.properties`.
