# Preview 0.7.8 • praktická vylepšení k #23

1. **Výsledek pod dnešním plánem** (realizováno, malá náročnost). Po načtení jednoznačné shody ze dneška nebo včerejška uvidí uživatel dopad rovnou pod kartou. Záměnu starších výsledků omezuje datum. Při chybějících údajích o tepu se žádná hodnota nedoplní. Ověření zahrnuje opožděný import a stejný záznam dvakrát.
2. **Kontrola před odchodem na směnu** (návrh, střední náročnost). Jeden řádek s připravenou krabičkou a chybějící surovinou z aktuálního plánu. Rizikem je neaktuální zásoba. Při neznámém stavu se zobrazí dotaz, nic se neodepíše.
3. **Pokrytí tréninku tepem** (návrh, střední náročnost). Ukázat, kolik času skutečně pokrývají vzorky. Nepravidelné měření může zkreslit závěr. Dlouhé mezery musí zůstat bez zóny, duplicity nesmějí přidat čas.

## Co ověřit na skutečném zařízení

- Aktualizovat 25 na 26 bez odinstalace, srovnat konkrétní záznamy i oprávnění.
- V kontrole připojení ověřit chybějící službu, vypnutou službu a přijímač. Teprve aktuální vzorek potvrzuje živé měření. Čas poslední změny aktivity v Health Connect nemusí být časem synchronizace hodinek.
- Vybrat vlastní snímač, ověřit údaj proti Venu Sq, na chvíli vypnout vysílání. Číslo po pěti sekundách zmizí. Při návratu signálu se smí připojit pouze původní číslo. Vyzkoušet také pauzu, která vyhledávání ukončí.
- Po skončení synchronizovat Garmin dvakrát, zkontrolovat jeden výsledek, tep a délku. Otevřít jídelníček do tří hodin od skončení před dalším jídlem. Odhad výdeje nesmí navýšit cíl.
