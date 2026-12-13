# Parmic – aktualizace v aplikaci (stav: připravený kód, nenasazeno)
## Co je hotové
- Android hledá kanál preview/stable ve zveřejněných GitHub Releases (včetně prereleases).
- Po potvrzení stáhne správné APK do soukromé cache a nabídne instalaci přes standardní Android dialog.
- Kanály jsou oddělené podle applicationId a názvu release assetu.
- GitHub Actions workflow `publish-apk.yml` umí ruční vydání podpisovaného APK přes GitHub Secrets.

## Podmínky prvního vydání – blokují opravdové aktualizace
**Nedávat žádný keystore/heslo do veřejného git repozitáře.**
Je nutné vytvořit a BEZPEČNĚ uchovat jeden podpisový keystore a nastavit tyto GitHub Actions repository secrets:
- `PARMIC_KEYSTORE_B64` – base64 původního .jks souboru (ne veřejný text).
- `PARMIC_STORE_PASSWORD`, `PARMIC_KEY_ALIAS`, `PARMIC_KEY_PASSWORD`.
Pak: Actions → Publish signed Parmic APK → Run workflow → channel=preview, version_name=0.6.0, version_code=6 (pro další vydání zvyšovat version_code i version_name).
První vydání doporučené nejprve zkontrolovat na čisté instalaci Preview a otestovat import směn/Health Connect.

**Důležité upozornění k migraci z CI debug:** Dosavadní `assemblePreview` v CI používal náhodný debug certifikát na novém GitHub runneru. Podepsaný Preview z nového keystore může Android odmítnout jako aktualizaci přes staré Preview. Před případnou přeinstalací je nutné vyřešit export/migraci uživatelských dat; bez toho může dojít ke ztrátě lokálních směn nebo jídel. NIKDY automaticky neodinstalovávat staré Preview. Jednou nasazený, stejným keystore podepsaný Preview lze pak postupně aktualizovat bez reinstalace.

## Co ověřit na Android zařízení
1. Oprávnění pro neznámé aplikace na aktualizaci z Parmic.
2. Stáhnutí správného APK a instalace až po potvrzení Androidu.
3. Vydání další verze se stejným certifikátem a vyšším versionCode (bez ztráty dat).
4. Chybový stav offline, stažení neúplného APK, zamítnutí instalace; aplikace nesmí tvrdit úspěch před Android instalací.
5. Otevření Preview a automatickou kontrolu při startu.
