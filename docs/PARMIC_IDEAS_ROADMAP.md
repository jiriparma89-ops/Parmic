# Parmic – inovace a vývojová roadmapa
Aktualizováno: 2026-12-13. **Nové koncepty jsou návrhy, nikoli implementované funkce.**
Primární specifikace: [PARMIC_DEVELOPMENT_SKILL.md](PARMIC_DEVELOPMENT_SKILL.md).
Pro realizaci vyžaduj vždy určení vhodného zdroje dat, souhlas a test v aplikaci.

## Uživatelem výslovně vyžádané – nesmí se ztratit
- [ ] Garmin Connect/Health Connect: aktuální kroky a aktivity, včetně vysvětlení rozdílů Garmin vs Parmic.
- [ ] Hodinový graf kroků a denní/týdenní/měsíční přehledy.
- [ ] Tmavá jednoduchá grafika podobná Garmin, okamžité zobrazení bez stahování siluety.
- [ ] Variabilní uživatelské cíle (ne jen -10 kg), změny kalorického a tréninkového cíle.
- [ ] Trénink kolo/rotoped/pás s doporučením pro KAŽDÝ naplánovaný trénink a využitím tepových dat.
- [ ] Párování skutečně zaznamenaných aktivit z Garminu k plánu.
- [ ] Import rozpisu směn z fotek do kalendáře, úpravy po OCR, plán dle směn a regenerace.
- [ ] Jednoduché aktualizace a žádný nutný počítač.
- [ ] Přehled vývoje a nových nápadů uvnitř aplikace.
Zaškrtnutí zde znamená OVĚŘENO PRO UŽIVATELE, nikoli pouze CI build.

## Návrhy nových vývojových funkcí (čekají na produktové schválení)
| ID | Novinka | Přínos | Priorita | Podmínka / kritérium úspěchu |
|---|---|---|---|---|
| N01 | Ranní karta „Co dnes dělat?“ | Jediným pohledem: doporučený trénink, čas, tep a důvod | P1 | Zohlední směnu, poslední aktivitu, dostupná data; ukáže proč |
| N02 | Skóre připravenosti s důvěryhodností | Doporučí trénink vs regeneraci a přizná chybějící data | P1 | Zatížení, spánek a tep jen tam, kde existují; žádná smyšlená přesnost |
| N03 | Inteligentní přesun tréninku při změně směny | Minimalizuje ruční přepis rozvrhu | P1 | Před změnou nabídne náhled; zachová historii |
| N04 | Centrum synchronizace / původu dat | Diagnostika Garmin vs Health Connect, zpoždění a duplicit | P0 | Zobrazuje poslední aktualizaci a zdroj každé klíčové metriky |
| N05 | Tréninkové zóny podle dostupných parametrů | Efektivnější rotoped/kolo/pás, ne jen odhad dle věku | P1 | Nastavení a kalibrace zón; bezpečný fallback, žádné zdravotní tvrzení |
| N06 | Záznam plán vs skutečnost | Dává aplikaci zpětnou vazbu | P1 | Přiřazení záznamu Garmin k plánu bez dvojího započítání |
| N07 | Týdenní souhrn: cíl, trend, bariéry | Srozumitelné pokroky i při nočních směnách | P2 | Srovnání týdnů bez nátlaku na nerealistické cíle |
| N08 | Offline režim a fronta synchronizace | Aplikace čitelná i bez signálu | P2 | Zobrazí poslední platná data a jejich stáří |
| N09 | Kontextová zpětná vazba „jak náročné to bylo“ | Adaptace i při nedostupných tepech | P2 | RPE 1–10 po aktivitě, dobrovolné, do pár klepnutí |
| N10 | Rozpoznání a kontrola směn s mírou jistoty OCR | Méně chybných nočních a volna | P1 | Označit nejisté položky a přechody přes půlnoc |
| N11 | Bezpečný režim nízké zátěže | Alternativy při bolesti/únavě | P1 | Uživatel nastaví omezení; vždy nabídne méně zatěžující variantu |
| N12 | Přehled verzí a „Co je nového“ v aplikaci | Jasná orientace bez GitHubu | P1 | Ověřit skutečnou dostupnost podepsaného APK, ne jen novější commit |
| N13 | Vlastní schránka nápadů s prioritou | Nápady se neztrácejí | P2 | V aplikaci přidat, označit, filtrovat podle stavu |
| N14 | Soukromí a export dat | Přenositelnost a důvěra | P2 | Možnost exportu plánu/historie a přehled datových oprávnění |
| N15 | Volitelná připomenutí podle směn | Připomenutí vhodné aktivity, bez rušení po noční | P3 | Uživatel řídí notifikace a tichá období |
| N16 | Upozornění na neúplná data | Zabraňuje falešným závěrům o výdeji/kaloriích | P0 | Při chybějících datových typech neschová chybu za nulu |

## Doporučené pořadí realizace
1. Sloučit a otestovat PR #6 → #7 → #8, ověřit aktualizační kanál a data v telefonu.
2. N04 + N16: centrum synchronizace, původ dat a jejich stáří.
3. N01 + N03 + N05 + N06: denní doporučení propojené se směnami a realitou Garminu.
4. N02 + N09 + N11: bezpečnější personalizace a zpětná vazba.
5. N07 + N08 + N12–N15: historie, spolehlivost, produktové pohodlí.

## Registr rozhodnutí
- 2026-12-13: N01–N16 navrhl asistent jako možnosti; uživatel zatím nevybral jednotlivé novinky.
- Otevřené PR #6-8 byly úspěšně sestaveny, ale při poslední kontrole nebyly sloučené.
- Neoznačovat žádnou z novinek jako implementovanou bez důkazu.
