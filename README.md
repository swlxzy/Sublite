# SubLite

Android (Kotlin + Jetpack Compose + LibVLC) tabanlı hafif, **kayıpsız** `.ass` / `.ssa` / `.srt` altyazı düzenleyici.

## Yenilikler (v2.2)
- **Önizleme Dürüstlüğü Rozeti (`ƒ`):** Önizleme katmanında tam render edilmeyen ASS etiketleri (`\clip`, `\iclip`, `\t`, `\p1`/`\p2`, `\fn`, `\fe`) tespit edildiğinde satır numarasının yanında küçük bir `ƒ` rozeti görünür. Dosya kaydedilirken tüm etiketler kayıpsız korunur.
- **Harici Oynatıcıda Aç:** Önizleme çubuğundan tek dokunuşla yüklü videoyu `mpv` veya `VLC` gibi harici bir oynatıcıda açıp karmaşık ASS efektlerini gerçek `libass` ile doğrulayabilirsiniz.
- **Uzun Oynatımda Ses Senkronu Güvenliği:** LibVLC `--clock-synchro=0` bayrağı kaldırıldı; `--file-caching=300`, `--clock-jitter=0` ve hızlı `setTime(..., true)` seek korunarak 30+ dakikalık oynatımlarda A/V drift riski önlendi.
- **Dinamik `PlayRes` (SRT → ASS):** SRT’den ASS’ye geçişte yüklü videonun gerçek çözünürlüğü (`videoWidth × videoHeight`) `PlayResX`/`PlayResY` olarak kullanılır (bilinmiyorsa `1920×1080`).
- **Genişletilmiş Regresyon Testleri:** `CpsAndAssTagTest.kt` içine ASS etiket maskeleme/geri yükleme round-trip, desteklenmeyen etiket algılama ve CPS uç durum testleri eklendi.
- **Lisans Dosyaları:** Repo köküne `LICENSE` (MIT) ve `LICENSE-LGPL` (LibVLC 3.6.0 LGPLv2.1+ bildirimi) eklendi.

## Önceki Özellikler (v2.1)
- **Sabit & Sürüklenebilir Altyazı Paneli:** Altyazı gelip gittiğinde video yukarı-aşağı zıplamaz. Varsayılan 2 satırlık sabit panel tutamağından sürüklenebilir; panel videoya değip yukarı çekilmeye devam edilirse video panele yapışık şekilde yukarı kayar.
- **MKV Ses & Altyazı Parçası + Bağımsız Senkron:** Gömülü ses/altyazı parçaları seçilebilir, ses ve altyazı gecikmesi (ms) ayrı ayrı düzenlenebilir.
- **CPS (Okuma Hızı) Sistemi:** ASS etiketleri hariç otomatik CPS hesabı, renkli uyarı rozetleri, `Yüksek CPS` filtresi ve düzenleme penceresinde canlı CPS göstergesi.
- **Genişletilebilir Dil Modülü:** `app/src/main/java/com/sublite/app/i18n/AppLanguage.kt` üzerinden Türkçe ve İngilizce desteklenir.
- **İsteğe Bağlı Yapay Zekâ Çeviri (Gemini):** Kendi API anahtarınız, modeliniz ve özel yönlendirmenizle tek satır, seçili satırlar veya tüm altyazıyı etiketleri maskeleyerek çevirebilirsiniz.
- **Varsayılan Dışa Aktarma Klasörü & Otomatik Kaydetme:** Bir kez klasör seçip otomatik dışa aktarmayı açabilir veya manuel klasör seçebilirsiniz.
- **GitHub Secrets Keystore İmzalı Release APK:** `.github/workflows/build-apk.yml` ve `app/build.gradle.kts` imzalı release derlemesi için hazırdır.

## ASS Etiket Destek Matrisi

SubLite’ın amacı **kayıpsız düzenleme**dir. Aşağıdaki tabloda hangi etiketlerin uygulama içi önizlemede çizildiği, hangilerinin ise dosyada birebir korunduğu özetlenmiştir:

| Etiket | Önizleme (`AssRenderer`) | Dosyada Korunur |
| --- | :---: | :---: |
| `\an1–9`, `\pos`, `\move`, `\fad` | ✅ | ✅ |
| `\b`, `\i`, `\u`, `\s`, `\r` | ✅ | ✅ |
| `\c` / `\1c`, `\alpha` / `\1a`, `\fs`, `\fscx`, `\fscy`, `\frz` | ✅ | ✅ |
| `\bord`, `\shad`, `\blur` / `\be`, `BorderStyle=3` | ✅ | ✅ |
| `\clip`, `\iclip`, `\t(...)` | ❌ | ✅ |
| `\p1` / `\p2` (vektör çizim) | ❌ | ✅ |
| `\fn`, `\fe` | ❌ | ✅ |

*Karmaşık animasyon ve maske etiketlerini gerçek `libass` ile görmek için önizleme çubuğundaki **Harici Oynatıcıda Aç** butonunu (`mpv` / `VLC`) kullanabilirsiniz.*

## GitHub Secrets ile Keystore Kurulumu

Keystore dosyanızı base64 formatına çevirin:

```bash
base64 -w 0 release.keystore > keystore_b64.txt
```

Ardından GitHub deponuzda **Settings → Secrets and variables → Actions → New repository secret** bölümüne aşağıdaki 4 secret'ı ekleyin:

| Secret Adı | Değer |
| --- | --- |
| `KEYSTORE_BASE64` | `keystore_b64.txt` içeriği |
| `KEYSTORE_PASSWORD` | Keystore şifresi |
| `KEY_ALIAS` | Anahtar alias adı |
| `KEY_PASSWORD` | Anahtar şifresi |

Secret'lar tanımlı olduğunda GitHub Actions otomatik olarak **imzalı release APK (`SubLite-release-apk`)** üretir; tanımlı değilse `SubLite-debug-apk` derlemesine düşer.

## Lisans

- **SubLite kaynak kodu:** [MIT License](LICENSE)
- **LibVLC 3.6.0 (`org.videolan.android:libvlc-all:3.6.0`):** GNU LGPLv2.1+ — ayrıntılar için [LICENSE-LGPL](LICENSE-LGPL) dosyasına ve [VideoLAN vlc-android deposuna](https://code.videolan.org/videolan/vlc-android) bakın.
- LibVLC native kütüphaneleri (`libvlc.so`, `libvlcjni.so`, `libc++_shared.so`) ABI başına (`arm64-v8a`, `armeabi-v7a`) dinamik paylaşımlı kütüphane olarak paketlenir ve değiştirilebilir.
