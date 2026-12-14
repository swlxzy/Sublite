# SubLite v2.0 — Stabilize Edilmiş Video (LibVLC) & 30.000+ Satır ASS/SRT Editörü

- **Veri Güvenliği & Çoklu Proje:** Debounce'lu atomik otomatik kayıt, orijinal dosya koruması, önceki yedek (`backup_prev`), `ON_STOP` acil kayıt ve proje yöneticisi.
- **Kayıpsız ASS/SSA & Sağlam SRT:** `Comment:` satırları, bilinmeyen event türleri, standart dışı sütun sıraları, orijinal satır sırası korunur; numarasız/bozuk SRT blokları raporlanır.
- **Gelişmiş ASS Önizleme:** Video gerçek görüntü alanı (letterbox/pillarbox) hesabı, `\an`-tabanlı `\pos`, `\move`, `\fad`, `\bord`, `\shad`, `\blur`, `\frz`, `\fscx`/`\fscy`, `\k` karaoke ve `Layer` sıralaması.
- **Editör Araçları:** Undo/Redo (delta tabanlı), çoklu seçim, toplu zaman kaydırma, toplu silme, Bul & Değiştir (büyük/küçük harf & tam kelime), hata/çakışma/boş satır tespiti.
- **Video Oynatma:** `LibVLC 3.6.0` + `ParcelFileDescriptor` + 10-bit H.265 otomatik yazılım fallback.
