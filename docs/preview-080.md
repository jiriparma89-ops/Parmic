# Preview 0.8.0 • osobní kouč

## Tři návrhy k #23

1. **Vrátit poslední obnovu** (realizováno). Předchozí stav zůstane v soukromém prostoru aplikace. Náročnost střední. Snižuje riziko volby špatné zálohy. Ukázat rozdíly a vyžádat potvrzení i při návratu. Staré kopie zabírají místo, návrat nezachová nové změny v aktivním pohledu.
2. **Připomenout zálohu po větší změně** (návrh). Nízká náročnost. Po potvrzení nového rozpisu nabídnout místní zálohu jednou za týden. Bez potvrzení nesmí vzniknout export ani odejít data. Rizikem je příliš častá výzva.
3. **Připravit druhou porci na stejnou směnu** (návrh). Střední náročnost. U opakované směny nabídnout společné suroviny a dvě samostatné gramáže podle cíle. Zápis do deníku až po potvrzení každé porce. Při změně směny návrh přepočítat, zapsané jídlo ponechat.

## Použití zálohy

V nabídce Můj den → Zálohy nebo Zálohy a obnova vytvoř místní kopii. Použij silné unikátní heslo alespoň 12 znaků. Bez hesla obnovu nelze provést. Místní kopie bude při odinstalaci ztracena. Pro přenos vyber Exportovat kopii do souboru a ulož ji do důvěryhodného umístění mimo aplikaci. Exportuje se poslední vytvořená kopie. Při změně dat ji nejprve vytvoř znovu.

Do šifrovaného souboru patří deník, rozpis, cíle, ruční hmotnost, plán jídel, zásoby, historie trenéra a jeho nastavení. Limit je 16 MiB. Záloha neobsahuje binární fotografie ani originální soubory směn, pouze uložené odkazy, které na jiném zařízení nemusejí fungovat. Nepřenáší data a práva Health Connect, nastavení widgetu ani kontrolní otisky aktualizací. Před obnovou i vytvořením ukonči trénink. Obnovuj pouze vlastní soubory.

Heslo odemyká soubor chráněný AES-GCM s odvozením klíče PBKDF2-HMAC-SHA256. Při změně souboru nebo chybném hesle se data nenahrají. Obnova je náhrada celého stavu po potvrzení. Nemíchá dvě databáze. Aktivní deník se přepne až po zápisu všech pěti oddělených částí. Opětovné načtení shodné kopie nic nezapisuje.

## Omezení

Srovnání potřebuje aspoň tři měření stejného typu dne. Historie závisí na uděleném přístupu Health Connect. Souhrn rozlišuje objem pohybu od fyzické kondice. Při diktování fungují názvy místních surovin, receptů a známých porcí z deníku. Samostatný čárový kód lze ověřit v Open Food Facts po potvrzení. Rozpoznávání řeči může používat síť.
