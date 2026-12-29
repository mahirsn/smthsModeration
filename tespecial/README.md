# TESpecial 1.10.0

Java 25, Fabric API ve Minecraft 26.3 için proje kökünde `gradle build` iki ayrı JAR üretir. Önceki sürümleri mods klasöründen çıkar. TeModeration ile birlikte aynı yetkili kanalını kullanma.

## smthsModeration

Odak, Bilgi düğmesi, oyuncunun yerel sohbeti, konuşanların yönü ve son ses uyarıları ana moda dahildir. TESpecial gerekmez. Y ile görünür oyuncuya odaklan veya odağı bırak. K ile panelini aç. Ses verileri uyumlu bir Simple Voice Chat bağlantısı gerektirir.

Bilgi, son 200 mesajdan seçilen oyuncununkileri ve son 50 ses uyarısını bellekte tutar. Bağlantı kesilince temizler. Standart `<ad> mesaj` biçimindeki sistem iletilerinde gönderen adı doğrulanmaz.

## TE+

İsteğe bağlı TESpecial, oyuncu panelinde TE+ düğmesini açar. Yalnızca tesmp.net ve alt alanlarında sunucunun tesmp:staff kanalından verdiği kodla oturum açar. TE+ açılmadan bağlantı başlatılmaz. Oturum anahtarı yalnız bellektedir. Panel ve destek sitelerine yapılan HTTPS istekleri yönlendirme izlemez.

- Raporlar bekleyen kayıtları, seçilen raporun açıklamasını ve ilgili sohbeti gösterir.
- Destek, boştaki talepleri ve site okuma izni veriyorsa mesajlarını gösterir.
- Oyuncu, seçilen kişinin susturma durumunu ve cezalarını gösterir. Sunucudaki sohbet geçmişi ayrıca mesaj okuma yetkisi gerektirir.

Sekmeye tekrar basarak yenile. Eski kayıtlar düğmesi sunucunun sonraki sayfasına geçer. Sekmeye basınca ilk sayfaya dönersin. TE+ kayıtları salt okunur. Ceza verme, kayıt kapatma, yanıt gönderme veya kanıt yükleme yapmaz.
