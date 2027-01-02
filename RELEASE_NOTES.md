# SubLite v6.1.4

- **ASS-Tag-Preserving Bulk Find & Replace:** Searching and replacing now matches visible subtitle text (ignoring `{...}` override blocks and collapsing `\N`/`\n`/`\h` line breaks to spaces), so frame-by-frame signs with different per-frame tags (such as `\pos`, `\fscx`, `\blur`) can all be replaced in one pass while keeping every line's original ASS tags intact. Searching directly for `{`, `}`, or `\` still uses raw mode.
- **Range AI Translate:** Added a **Range AI** button next to the AI Translate button in the subtitle editor. Enter 1-based start and end line numbers to translate only that slice while keeping full surrounding dialogue context (`prevContext`/`nextContext`) and Undo/Resume rollback support.
- **Undo Cache Eviction Fix:** Normalized whitespace in AI cache keys during undo rollback so multi-space lines are evicted cleanly and re-translated fresh.
- **Video Engine:** Left completely untouched to preserve current smooth playback and seeking.

---

# SubLite v6.1.3

### Türkçe
- **Timeline Kesin Sarma (`setTime(safe, false)`):** Video zaman çizelgesinde `4:07`'ye sarıp başlatınca LibVLC'nin önceki keyframe'e (`4:02` / `3:57`) geri atlama sorunu düzeltildi; oynat tuşuna basınca artık tam sardığın yerden devam ediyor.
- **Timeline Zoom İyileştirmesi:** Minimum zoom `0.8 → 4 dp/sn` seviyesine çekilerek aşırı sıkışma ve yüzde sıçramaları engellendi; zoom artık oynatma imlecini (`playhead`) merkez alarak akıcı büyüyor/küçülüyor.
- **Deneysel Sekmesi Toparlandı:** `MediaSession RPC Yayını` ve `Yazılım Kod Çözücü (10-bit Düzeltme)` ayarları `Sözlük & Editör` kartından **Deneysel** kartına taşındı.

### English
- **Accurate Timeline Seek:** Switched LibVLC `setTime` to accurate mode (`fast=false`) and extended seek guard window to `2s`, preventing jumps back to prior keyframes on seek/play.
- **Smooth Timeline Zoom:** Raised minimum `dpPerSecond` from `0.8` to `4.0` and anchored zoom on the playhead when following playback.
- **Experimental Settings Cleanup:** Moved `MediaSession RPC` and `Software Video Decode` toggles into the **Experimental** section.

---

# SubLite v6.1.2

### Türkçe
- **Yapay Zeka Geri Al + Devam Et Düzeltmesi:** AI çevirisini geri aldığında (`UndoAction.BatchSnapshot`) artık `lastAiTranslatedIndex` geri alınan ilk satıra çekiliyor, geri alınan satırların eski önbellek (`aiTranslationCache`) kayıtları temizleniyor ve yeni durum diske kaydediliyor. Böylece devam ettiğinde eski çevirinin kaldığı yerden değil, **geri aldığın yerden** temizce yeniden çeviriyor.
- **Güçlendirilmiş AI Bağlam Sınırları:**
  - Normal paketlerde önceki bağlam: **10 → 25 diyalog**
  - Duraklatıp devam ederken ilk pakette: **20 → 50 diyalog**
  - İleriye bakış (`nextContext`): **3 → 10 diyalog**
  - Bağlam satırları artık **`Orijinal => Çeviri`** çifti halinde gönderiliyor; İngilizce `"you"` tekil/çoğul ipucu ve `sen/siz` hitap tutarlılığı korunuyor.

### English
- **AI Translate Undo + Resume Fix:** Undoing an AI Translate batch now rolls back `lastAiTranslatedIndex` to the first undone cue, evicts undone entries from `aiTranslationCache`, and persists the updated checkpoint so resuming re-translates from the undone position.
- **Expanded AI Context & Paired `SRC => TR` Memory:** Increased previous context from 10/20 to **25/50** lines, upcoming lookahead from 3 to **10** lines, and paired original source text with translated lines to preserve tone and pronoun consistency.

---

# SubLite v6.1.1

### Türkçe
- **Bağlı Klasör Otomatik Listeleme:** Video veya altyazı klasörü bağlandığında (`setFolderVideoTree` / `setFolderSubtitleTree`) klasör içindeki videolar (`.mp4/.mkv/.webm/.avi/.mov/.m4v/.ts`) ve altyazılar (`.ass/.ssa/.srt/.vtt`) artık otomatik taranıp listeleniyor; elle tek tek dosya seçme zorunluluğu kalktı.
- **ASS `\alpha` + `\t(\1a/\3a/\4a)` Düzeltmesi:** Kara Effector ve benzeri efekt satırlarında `\alpha&HFF&` değerinin genel çarpanı sıfırda kilitlemesi düzeltildi; artık kanal bazlı animasyonlar (`\1a`, `\3a`, `\4a`) düzgün çalışıyor.
- **Ayarlanabilir ASS Katman Sınırı (Deneysel):** Sabit 24 katman sınırı yerine **Deneysel** kartından 8–120 arası ayarlanabilir **Maks. Eşzamanlı ASS Katmanı** kaydırıcısı eklendi.
- **Export Aracını Göster/Gizle (Deneysel):** Projeler sekmesindeki FFmpeg export aracı varsayılan olarak gizlendi; isteyenler **Deneysel** sekmesinden açıp kapatabiliyor. Ayrıca CRF şablonu seçilen codec'e (`{VCODEC}`) göre dinamik hale getirildi.
- **Temizlik:** `SettingsTab.kt` içindeki deprecated `HelpOutline` ikonu `Icons.AutoMirrored.Outlined.HelpOutline` ile güncellendi.

### English
- **Auto-List Linked Folders:** Linking a video or subtitle folder now automatically scans and lists supported media/subtitle files inside it via `DocumentsContract`.
- **ASS `\alpha` + Transform Fix:** Distributed `\alpha` across primary/outline/shadow channels so `\t(\1a/\3a/\4a)` animations render properly instead of staying locked at 0 opacity.
- **Configurable ASS Layer Limit:** Added a 8–120 layer cap slider inside **Experimental** settings.
- **Export Toggle & Dynamic Codec:** Added `showExportSection` toggle (default off) in **Experimental** and made the CRF preset use `{VCODEC}` dynamically.
- **Cleanup:** Replaced deprecated `Icons.Outlined.HelpOutline` with `Icons.AutoMirrored.Outlined.HelpOutline`.

---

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
