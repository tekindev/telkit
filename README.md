# Telkit

**Telkit**, ekran okuyucularla (TalkBack) %100 uyumlu çalışmayı hedefleyen, modern tasarımlı ve açık kaynaklı bir Android kitap okuma uygulamasıdır.

## Hedeflenen Özellikler

- **Geniş Format Desteği:** `EPUB`, `PDF`, `DOCX` ve `TXT` / `MD`
- **Erişilebilir Okuyucu Motoru:** Kitap içerikleri başlık ve paragraf yapısıyla yerel Compose bileşenlerinde sunulur; TalkBack başlık gezinmesini ve okuma sırasını doğal olarak takip eder.
- **Gerçek Tema Uygulaması:** **Açık**, **Koyu**, **Sepya** ve **Yüksek Kontrast** temaları hem arayüze hem de kitabın içine uygulanır.
- **Yer İmleri, Vurgular ve Notlar:** Kitap üzerinde not alma, vurgulama ve notlu kitabı **HTML / Markdown** olarak indirip paylaşma.
- **Düzenlenebilir Tipografik Kapaklar:** Kapak resmi olmayan PDF, DOCX ve TXT kitapları için kitabın adıyla şık ve sonradan düzenlenebilir kapak tasarımları *(sonraki fazlarda)*.
- **GitHub Üzerinden Güncelleme:** Ayarlar ekranından GitHub Releases kontrolü ve tek dokunuşla APK güncelleme.

## Terminalden Derleme ve Test

```powershell
# Birim testlerini çalıştır ve debug APK üret
.\gradlew.bat testDebugUnitTest assembleDebug

# Bağlı Android cihaza yükle ve başlat
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.tekindev.telkit/.MainActivity
```

## Yol Haritası

- [x] **Faz 1:** Proje iskeleti, erişilebilir Material 3 arayüzü (4 tema), GitHub reposu ve CI/Release workflow'ları
- [x] **Faz 2:** Room veri katmanı ve EPUB / PDF / DOCX / TXT ayrıştırıcıları
- [ ] **Faz 3:** Kütüphane ekranı, kapak tasarımları ve erişilebilir okuyucu ekranı
- [ ] **Faz 4:** Yer imleri, metin vurguları, notlar ve notlu kitabı dışa aktarma/paylaşma
- [ ] **Faz 5:** Ayarlar ekranında GitHub Releases üzerinden güncelleme kontrolü ve kurulumu

## Lisans

Bu proje [MIT Lisansı](LICENSE) ile lisanslanmıştır.
