# Av.Mizgin

Avukatlar için cepte mevzuat ve içtihat uygulaması (Android, Kotlin + Compose, Room FTS).

- Paket: `com.umutyasa.avmizgin`
- Görünüm: ortak parçalar `Gorunum.kt` ve `Theme.kt` içinde (kart `Kutu`, `LacivertKart`, `AltinDugme`, başlıklar, `belir` hareketi). Yazılardaki emojiler üç boyutlu resme çevrilir; yeni emoji eklenince `tools/gorsel/resimler.py` çalıştırılır.
- Derleme: GitHub Actions > Build APK > artifact `av-mizgin-debug`
- Veri: `app/src/main/assets/mevzuat.json` (şimdilik örnek veri)
