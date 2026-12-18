# SubLite

Android (Kotlin + Jetpack Compose + LibVLC) tabanlı hafif, kayıpsız ASS/SSA/SRT altyazı düzenleyici.

## Yenilikler (v2.1)
- **Sabit & Sürüklenebilir Altyazı Paneli**: Altyazı gelip gittiğinde video artık yukarı-aşağı zıplamaz. Varsayılan 2 satırlık sabit paneli tutup yukarı/aşağı sürükleyebilirsiniz; video siyah arka plan üzerinde ortada durur, bağımsız dikey sürüklenebilir ve panel videoya değip yukarı çekilmeye devam edilirse video panele yapışık olarak yukarı kayar.
- **Seek Sonrası Ses Düzeltmesi**: LibVLC önbellek ve senkron bayrakları (`--file-caching=300`, `--clock-jitter=0`, `--clock-synchro=0`, `--audio-time-stretch` ve hızlı `setTime(..., true)`) güncellenerek ileri/geri sarmadan sonraki 2-3 saniyelik ses kaybı giderildi.
- **MKV Ses & Altyazı Parçası + Bağımsız Senkron**: Önizleme sekmesindeki ayar simgesinden MKV ses kanalını ve gömülü altyazıyı seçebilir, ses ve altyazı gecikmesini (ms) ayrı ayrı ayarlayabilirsiniz.
- **CPS (Okuma Hızı) Sistemi**: Her satırda otomatik CPS hesabı (ASS etiketleri hariç), renkli görsel uyarılar (yeşil/sarı/kırmızı), `Yüksek CPS` filtresi ve düzenleme penceresinde canlı CPS göstergesi.
- **Genişletilebilir Dil Modülü**: `app/src/main/java/com/sublite/app/i18n/AppLanguage.kt` üzerinden Türkçe ve İngilizce desteklenir; yeni diller tek blokta eklenebilir.
- **İsteğe Bağlı Yapay Zekâ Çeviri (Gemini)**: Ayarlar'dan kendi Gemini API anahtarınızı, modelinizi ve özel yönlendirmenizi (System Prompt) girerek tek satır, seçili satırlar veya tüm altyazıyı ASS etiketlerini koruyarak çevirebilirsiniz.
- **Varsayılan Dışa Aktarma Klasörü & Otomatik Kaydetme**: Ayarlar'dan bir kez klasör seçip otomatik dışa aktarmayı açabilir veya tek dokunuşla kaydedebilirsiniz. İsterseniz her dışa aktarmada manuel klasör seçimi de kullanılabilir.
- **GitHub Secrets Keystore İmzalı Release APK**: `.github/workflows/build-apk.yml` ve `app/build.gradle.kts` imzalı release derlemesi için hazırlandı.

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

Secret'lar tanımlı olduğunda GitHub Actions otomatik olarak **imzalı release APK (`SubLite-release-apk`)** üretir. Secret'lar henüz tanımlı değilse (ör. fork/PR), derleme otomatik olarak debug APK'ya (`SubLite-debug-apk`) düşer.
