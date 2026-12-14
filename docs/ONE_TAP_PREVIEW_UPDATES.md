# Parmic – aktualizace v aplikaci

## Ověřené vydání ze 14. 12. 2026

[Preview 0.6.0](https://github.com/jiriparma89-ops/Parmic/releases/tag/preview-v0.6.0) z commitu `619b4e4` obsahuje balíček `cz.parma.fit.preview`, verzi `0.6.0-preview` a kód 6. Kontrola staženého souboru pomocí aapt, apksigner a sha256sum potvrdila následující hodnoty.

- SHA-256 souboru APK `60bd04ec0ad4f8401f9348e36786cb436c333201d1d1344243ca27583c57ec79`
- SHA-256 podpisového certifikátu `54ba8f16ad5971052e65e86ba3c3a76366e381341b961316d082362af21b2872`

## Další vydání

Zachovat původní podpisový klíč. V repozitáři nesmí být keystore ani hesla. Workflow `publish-apk.yml` používá GitHub Secrets `PARMIC_KEYSTORE_B64`, `PARMIC_STORE_PASSWORD`, `PARMIC_KEY_ALIAS` a `PARMIC_KEY_PASSWORD`. Pro další Preview zvýšit číslo verze i versionCode vůči poslednímu vydání a ověřit shodu certifikátu. Tag 0.6.0 už je použitý.

Nové kontroly v této větvi před předáním instalace Androidu vyžadují součet pro konkrétní jméno APK, odpovídající verzi a kanál, vyšší versionCode a shodné podpisové certifikáty. Ve vydaném 0.6.0 ještě tyto změny nejsou. Ověřit i přechod mezi dvěma verzemi obsahujícími nové kontroly.

**Důležité upozornění k migraci z CI debug:** Dosavadní `assemblePreview` v CI používal náhodný debug certifikát na novém GitHub runneru. Podepsaný Preview z nového keystore může Android odmítnout jako aktualizaci přes staré Preview. Před případnou přeinstalací je nutné vyřešit export/migraci uživatelských dat; bez toho může dojít ke ztrátě lokálních směn nebo jídel. NIKDY automaticky neodinstalovávat staré Preview. Jednou nasazený, stejným keystore podepsaný Preview lze pak postupně aktualizovat bez reinstalace.

## Co ověřit na Android zařízení
1. Oprávnění pro neznámé aplikace na aktualizaci z Parmic.
2. Stáhnutí správného APK a instalace až po potvrzení Androidu.
3. Vydání další verze se stejným certifikátem a vyšším versionCode (bez ztráty dat).
4. Chybový stav offline, stažení neúplného APK, zamítnutí instalace; aplikace nesmí tvrdit úspěch před Android instalací.
5. Otevření Preview a automatickou kontrolu při startu.
