# Ověření Preview 0.8.3 (32)

[Integrace #112](https://github.com/jiriparma89-ops/Parmic/pull/112) převzala změny #106, #107, #108, #110 a #111 na jeden profil. Jednotlivé PR nebyly sloučeny přímo. Integrace 7d8fdaa má stejný strom jako 4deec52. [CI](https://github.com/jiriparma89-ops/Parmic/actions/runs/52094607095) a [sestavení](https://github.com/jiriparma89-ops/Parmic/actions/runs/52094891898) prošly. [373 JVM testů](Testy-083.md) bez chyb a přeskočení. Veřejné příklady níže byly staženy. Vstupy ukázkového skriptu jsou nyní modelové, bez opětovného ověření.

[Čistá instalace](https://github.com/jiriparma89-ops/Parmic/actions/runs/52094947558/job/161082257996) prošla. V první kontrole upgradu test chybně hledal jogurt i ve výčtu výluk. [Nové ověření instalace](https://github.com/jiriparma89-ops/Parmic/actions/runs/52095677722) prošlo se stejným APK na emulátoru Android 14. Sestava 31 reprodukovala krátké délky. Přechod přes adb install -r zachoval původní hodnoty zkušebních záznamů, rozpis, profil a pět oprávnění. Přepnutí na automatiku, potvrzení výdrže a vlastní laktóza byly provedeny až po kontrole migrace. Snímek neprokazuje, jakou výdrž měl v telefonu skutečný uživatel.

Původní výpis plánu byl stažen kvůli ochraně soukromí.

[Vydané Preview](https://github.com/jiriparma89-ops/Parmic/releases/tag/preview-v0.8.3) cz.parma.fit.preview má SHA-256 b8ef6ab411dc7e33b37c2c119d9b3990b532c8644b6e6029357c73ea5e9a30fb. Podpis veřejného APK je stejný jako 31, původní logika aktualizátoru vybrala 32 a odmítla opakovaný přechod 32 na 32. Stabilní kanál zůstal mimo publikaci. Telefon, skutečné hodinky, individuální výdrž, ověření etiket a úplný rozpis uživatele nejsou doložené.
