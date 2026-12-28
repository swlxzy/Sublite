# SubLite v6.1.0

### Türkçe
- **Modüler Mimari:** Dev tek parça dosyalar okunabilir ve bakımı kolay modüllere bölündü:
  - `MainActivity.kt` → `SubLiteApp.kt` + `OriginalTextMatcher.kt`
  - `SubtitleEditorTab.kt` → `SubtitleCueRow.kt`
  - `SubtitleCompareTab.kt` → `ComparePane.kt`
  - `SettingsTab.kt` → `SettingsOrderEditorSection.kt`
  - `SubtitleTimeline.kt` → `SubtitleTimelineMath.kt`
  - `i18n/AppLanguage.kt` → `AppStringsModel.kt`, `StringsTr.kt`, `StringsEn.kt`, `StringsFr.kt`, `StringsDe.kt`, `LocaleHelper.kt`
- **Çakışan Altyazı Orijinal Metin Düzeltmesi:** Aynı saniyede çakışan (örn. ASS efekt satırı + normal diyalog satırı veya aynı saniyede 5 satır) altyazılarda orijinal metnin diğer satırdan kopyalanması düzeltildi (`OriginalTextMatcher.kt`).
- **Ağır ASS Efekt / Typesetting Koruması & Kayıpsız Önizleme:**
  - Liste önizlemesinde `{...}` ve uzun `\iclip` blokları tek geçişli hızlı ayrıştırıcıyla gizlenip kompakt `FX` rozeti gösterilir; düzenleme penceresinde ve dosyada etiketler %100 korunur.
  - 14.000 satırlık ağır typesetting dosyalarında oynatmayı rahatlatan **Hafif ASS Önizleme** koruması eklendi.
- **Altyazı Listesi Kaydırma Optimizasyonu:** `LazyColumn` için `contentType` eklendi ve hızlı kaydırmada takılmaya yol açan satır başı yeniden animasyonları (`staggeredPyramidAppear`) kaldırıldı.
- **Ayarlar Düzenlemesi & Deneysel Bölüm:** Dalgalı tema ayarları ve **Hafif ASS Önizleme** seçeneği yeni **Deneysel** kartına taşındı; en çok kullanılan ayarlar varsayılan olarak üst sıraya alındı.
- **Çoklu Dil Altyapısı (İlk Adım):** `LocaleHelper.kt` ile `res/values-fr/strings.xml` ve `res/values-de/strings.xml` iskelet dosyaları eklendi.
- **CI Güncellemesi:** GitHub Actions iş akışına `full-redesign` branch tetikleyicisi eklendi.
- *Not: Bu sürümde video export özelliği yer almaz.*

### English
- **Modular Architecture:** Split monolithic source files into focused, maintainable modules (`SubLiteApp.kt`, `OriginalTextMatcher.kt`, `SubtitleCueRow.kt`, `ComparePane.kt`, `SettingsOrderEditorSection.kt`, `SubtitleTimelineMath.kt`, and split `i18n/*` files).
- **Overlapping Subtitle Original Text Fix:** Fixed duplicate/swapped original text when multiple cues overlap or share the same timestamp (e.g., ASS typesetting + normal dialogue).
- **Heavy ASS Relief & Lossless Preview:** Added single-pass `stripAssTagsForPreview` with a compact `FX` badge in list previews (100% lossless in editor/export) and a **Lightweight ASS Preview** layer cap to prevent lag on massive typesetting scripts.
- **Smooth Scrolling:** Added `contentType` to editor `LazyColumn` and removed per-row stagger re-animations during fast scrolling.
- **Settings Cleanup & Experimental Section:** Moved Wavy theme tuning and Lightweight ASS Preview toggle into a new **Experimental** section, with most-used settings ordered first by default.
- **i18n Foundation & CI:** Added `LocaleHelper.kt`, FR/DE `strings.xml` skeletons, and `full-redesign` branch trigger in GitHub Actions.
- *Note: Video export is intentionally excluded from v6.1.0.*

---

# SubLite v6.0.2 (Redesign)

## What's New & Fixed
- **True Liquid Glass on Settings Cards**: Applied the real Vitro AGSL `subliteGlassSurface` shader (same blur, refraction, dispersion, highlight, and dimming as the floating bottom bar) directly to Settings category cards without opaque fallback fills.
- **Unrestricted Glass Params Across Cards**: Removed the artificial dispersion/refraction caps in `subliteGlassSurface` so cards match the bottom bar visually.
- **Removed Unnecessary Interactive Glow Toggle**: Always keeps interactive touch feedback enabled on the Liquid Glass floating bottom bar and cleaned up the Settings toggle list.
- **Includes All v6.0.1 Fixes**: Ambient clean base background, ASS top-alignment preservation in live editor, shared `contentGlassBackdrop` crash fix outside `AnimatedContent`, timestamp-first `originalCues` matching, custom theme JSON improvements, faster local LibVLC resume, neutral FFmpeg studio warning text, and `ImportExportTab.kt` build fix.


""

""

""
