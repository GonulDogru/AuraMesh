# AuraMesh

AuraMesh, doğal afetler veya büyük çaplı altyapı çökmeleri gibi kritik durumlarda, merkezi internete erişim olmadan iletişimi mümkün kılan
**merkeziyetsiz (Ad-Hoc) bir acil durum mesajlaşma ağıdır.**

## 💡 Motivasyon
Deprem gibi felaketlerde baz istasyonlarının ve internetin devre dışı kalması, enkaz altındaki veya afet bölgesindeki kişilerin yardım çağrısında
bulunmasını zorlaştırır. AuraMesh, akıllı telefonların sahip olduğu donanımları kullanarak, cihazların birbirini bir "zincir" gibi görmesini sağlar.

## ⚙️ Teknik Mimari
Proje, verinin kaynaktan hedefe ulaşması için **"Multi-hop" (Zıplama)** yöntemini kullanır:
* **Bağlantı Katmanı:** Bluetooth LE ve Wi-Fi Direct protokolleri üzerinden P2P (eşler arası) bağlantı kurar.
* **Mesaj Yönlendirme:** Cihazlar, kapsama alanındaki diğer cihazlara mesajları "zıplatır". Bu süreç, internete bağlı bir terminale veya arama kurtarma
*  ekibinin cihazına ulaşana kadar devam eder.
* **Veri Yönetimi:** Mesajlar, bağlantı kurulana kadar cihazda **Room Database** üzerinde yerel olarak güvenle saklanır.


## 🛠 Kullanılan Teknolojiler
* **Dil:** Kotlin / Java
* **Veri Tabanı:** Room (Android Jetpack)
* **İletişim:** Bluetooth Low Energy (BLE) & Wi-Fi Direct

## 👥 Ekip (Contributors)
Bu proje, afet anlarında hayat kurtaracak merkeziyetsiz bir iletişim altyapısı geliştirmek amacıyla bir **grup projesi** olarak tasarlanmış ve hayata geçirilmiştir. 

