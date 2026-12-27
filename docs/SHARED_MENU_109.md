# Jídelníček ze společného profilu #109

Výstup testu `SharedMenuTest.compareSameMonth` pro 1.–30. ledna 2027. Vždy stejný modelový muž, 40 let, 180 cm, 95 kg, aktivita 1, termín za 200 dní. Vejce jsou vyloučena. Pole ručního příjmu v profilu je prázdné. Starý záznam 1 900 kcal je přítomen záměrně pro kontrolu migrace.

Výpočet `energyPlan` dává výdej 2 585 kcal. Při cíli 85 kg odečítá 385 kcal a při cíli 90 kg odečítá 192 kcal. Směna ani sklad tento rozpočet nemění. Mění výběr jídel a nákup.

Ve všech variantách zůstává snídaně 1. ledna v 06:35 za 450 kcal a svačina 2. ledna v 02:05 za 210 kcal v deníku. Tabulka uvádí zvlášť skutečný příjem a součet dosud nesnědených návrhů. Hmotnost nákupu se vztahuje k uvedeným surovinám včetně vařených hmotností.

| Změna | Rozpočet | Krabička 1. ledna | Návrhy 1. ledna | Nákup na 30 dní |
|---|---:|---|---:|---:|
| A • cíl 85 kg | 2 200 kcal | oběd 771 g | 1 750 kcal | 72 617 g |
| B • cíl 90 kg | 2 393 kcal | oběd 856 g | 1 941 kcal | 76 866 g |
| C • dvě noční | 2 393 kcal | večeře 747 g | 1 939 kcal | 76 755 g |
| D • doplněné zásoby | 2 393 kcal | večeře 920 g | 1 913 kcal | 71 631 g |

V testu `swapsCopiesAndShoppingUseDestinationProfile` se zkouší všechny dostupné výměny večeře, kopie na další den a nákup. Přímá náhrada salátem s vejcem je odmítnuta. Kopie dříve povoleného salátu je zablokována i při výluce účinné až od druhého dne. Test kontroluje ingredience katalogu. U konkrétního výrobku je nutná kontrola složení a možných stop na obalu.

## A • 85 kg, ranní a krátká směna, prázdný sklad

Porce 1. ledna

- Žitný chléb s čočkovou pomazánkou – Vařená čočka 109 g, Bílý plnotučný jogurt (mléko) 45 g, Rajčata 64 g, Žitný chléb (lepek) 70 g
- Bramborová krabička s čočkou – Vařené brambory 295 g, Okurka 131 g, Vařená čočka 197 g, Vařená cizrna 148 g
- Rýžová miska – Vařená bílá rýže 248 g, Vařená cizrna 186 g, Rajčata 155 g

| Datum | Cíl kcal | Zapsáno kcal | Návrh kcal | Jídla |
|---|---:|---:|---:|---|
| 2027-01-01 | 2200 | 450 | 1750 | Svačina – Žitný chléb s čočkovou pomazánkou 288 g (347 kcal) • Oběd – Bramborová krabička s čočkou 771 g (748 kcal) • Večeře – Rýžová miska 589 g (655 kcal) |
| 2027-01-02 | 2200 | 210 | 1989 | Snídaně – Vločky s jogurtem a banánem 500 g (663 kcal) • Oběd – Bramborové placičky s jogurtem 603 g (662 kcal) • Večeře – Bramborové placičky s jogurtem 606 g (664 kcal) |
| 2027-01-03 | 2200 | 0 | 2199 | Snídaně – Jablečná ovesná kaše 463 g (550 kcal) • Svačina – Ovocná rýže s jablkem 343 g (330 kcal) • Oběd – Hustá čočková polévka s bramborem 665 g (702 kcal) • Večeře – Hustá čočková polévka s bramborem 585 g (617 kcal) |
| 2027-01-04 | 2200 | 0 | 2199 | Snídaně – Banánová rýže 572 g (549 kcal) • Svačina – Banánový kelímek s vločkami 359 g (329 kcal) • Oběd – Brambory s okurkovým dipem 850 g (704 kcal) • Večeře – Brambory s okurkovým dipem 745 g (617 kcal) |
| 2027-01-05 | 2200 | 0 | 2198 | Snídaně – Jablečná rýže s jogurtem 616 g (547 kcal) • Svačina – Cizrnový dip s okurkou 374 g (329 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 828 g (626 kcal) |
| 2027-01-06 | 2200 | 0 | 2145 | Snídaně – Vločky s jogurtem a banánem 413 g (549 kcal) • Svačina – Jogurt s jablkem do skleničky 403 g (330 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Bramborový salát na směnu 880 g (564 kcal) |
| 2027-01-07 | 2200 | 0 | 2199 | Snídaně – Jablečná ovesná kaše 463 g (550 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 273 g (330 kcal) • Oběd – Rýžová miska 631 g (702 kcal) • Večeře – Rýžová miska 555 g (617 kcal) |
| 2027-01-08 | 2200 | 0 | 2200 | Snídaně – Ovocná rýže s jablkem 571 g (549 kcal) • Svačina – Ovocná rýže s jablkem 343 g (330 kcal) • Oběd – Bramborová krabička s čočkou 724 g (702 kcal) • Večeře – Bramborová krabička s čočkou 639 g (619 kcal) |
| 2027-01-09 | 2200 | 0 | 2144 | Snídaně – Banánová rýže 572 g (549 kcal) • Svačina – Banánový kelímek s vločkami 359 g (329 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Bramborový salát na směnu 880 g (564 kcal) |
| 2027-01-10 | 2200 | 0 | 2199 | Snídaně – Jablečná rýže s jogurtem 616 g (547 kcal) • Svačina – Cizrnový dip s okurkou 374 g (329 kcal) • Oběd – Bramborové placičky s jogurtem 643 g (705 kcal) • Večeře – Bramborové placičky s jogurtem 563 g (618 kcal) |
| 2027-01-11 | 2200 | 0 | 2198 | Snídaně – Vločky s jogurtem a banánem 413 g (549 kcal) • Svačina – Jogurt s jablkem do skleničky 403 g (330 kcal) • Oběd – Hustá čočková polévka s bramborem 665 g (702 kcal) • Večeře – Hustá čočková polévka s bramborem 585 g (617 kcal) |
| 2027-01-12 | 2200 | 0 | 2197 | Snídaně – Jablečná ovesná kaše 463 g (550 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 273 g (330 kcal) • Oběd – Brambory s okurkovým dipem 850 g (704 kcal) • Večeře – Brambory s okurkovým dipem 740 g (613 kcal) |
| 2027-01-13 | 2200 | 0 | 2200 | Snídaně – Banánová rýže 572 g (549 kcal) • Svačina – Banánový kelímek s vločkami 359 g (329 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 828 g (626 kcal) |
| 2027-01-14 | 2200 | 0 | 2142 | Snídaně – Jablečná rýže s jogurtem 616 g (547 kcal) • Svačina – Cizrnový dip s okurkou 374 g (329 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Bramborový salát na směnu 880 g (564 kcal) |
| 2027-01-15 | 2200 | 0 | 2198 | Snídaně – Vločky s jogurtem a banánem 413 g (549 kcal) • Svačina – Jogurt s jablkem do skleničky 403 g (330 kcal) • Oběd – Rýžová miska 631 g (702 kcal) • Večeře – Rýžová miska 555 g (617 kcal) |
| 2027-01-16 | 2200 | 0 | 2198 | Snídaně – Jablečná ovesná kaše 463 g (550 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 273 g (330 kcal) • Oběd – Bramborová krabička s čočkou 724 g (702 kcal) • Večeře – Bramborová krabička s čočkou 635 g (616 kcal) |
| 2027-01-17 | 2200 | 0 | 2145 | Snídaně – Ovocná rýže s jablkem 571 g (549 kcal) • Svačina – Ovocná rýže s jablkem 343 g (330 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Bramborový salát na směnu 880 g (564 kcal) |
| 2027-01-18 | 2200 | 0 | 2195 | Snídaně – Banánová rýže 572 g (549 kcal) • Svačina – Banánový kelímek s vločkami 359 g (329 kcal) • Oběd – Bramborové placičky s jogurtem 643 g (705 kcal) • Večeře – Bramborové placičky s jogurtem 559 g (612 kcal) |
| 2027-01-19 | 2200 | 0 | 2195 | Snídaně – Jablečná rýže s jogurtem 616 g (547 kcal) • Svačina – Cizrnový dip s okurkou 374 g (329 kcal) • Oběd – Hustá čočková polévka s bramborem 665 g (702 kcal) • Večeře – Hustá čočková polévka s bramborem 585 g (617 kcal) |
| 2027-01-20 | 2200 | 0 | 2200 | Snídaně – Vločky s jogurtem a banánem 413 g (549 kcal) • Svačina – Jogurt s jablkem do skleničky 403 g (330 kcal) • Oběd – Brambory s okurkovým dipem 850 g (704 kcal) • Večeře – Brambory s okurkovým dipem 745 g (617 kcal) |
| 2027-01-21 | 2200 | 0 | 2198 | Snídaně – Jablečná ovesná kaše 463 g (550 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 273 g (330 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 823 g (622 kcal) |
| 2027-01-22 | 2200 | 0 | 2144 | Snídaně – Banánová rýže 572 g (549 kcal) • Svačina – Banánový kelímek s vločkami 359 g (329 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Bramborový salát na směnu 880 g (564 kcal) |
| 2027-01-23 | 2200 | 0 | 2198 | Snídaně – Jablečná rýže s jogurtem 616 g (547 kcal) • Svačina – Cizrnový dip s okurkou 374 g (329 kcal) • Oběd – Rýžová miska 634 g (705 kcal) • Večeře – Rýžová miska 555 g (617 kcal) |
| 2027-01-24 | 2200 | 0 | 2200 | Snídaně – Vločky s jogurtem a banánem 413 g (549 kcal) • Svačina – Jogurt s jablkem do skleničky 403 g (330 kcal) • Oběd – Bramborová krabička s čočkou 724 g (702 kcal) • Večeře – Bramborová krabička s čočkou 639 g (619 kcal) |
| 2027-01-25 | 2200 | 0 | 2146 | Snídaně – Jablečná ovesná kaše 463 g (550 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 273 g (330 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Bramborový salát na směnu 880 g (564 kcal) |
| 2027-01-26 | 2200 | 0 | 2200 | Snídaně – Ovocná rýže s jablkem 571 g (549 kcal) • Svačina – Ovocná rýže s jablkem 343 g (330 kcal) • Oběd – Bramborové placičky s jogurtem 640 g (703 kcal) • Večeře – Bramborové placičky s jogurtem 563 g (618 kcal) |
| 2027-01-27 | 2200 | 0 | 2197 | Snídaně – Banánová rýže 572 g (549 kcal) • Svačina – Banánový kelímek s vločkami 359 g (329 kcal) • Oběd – Hustá čočková polévka s bramborem 665 g (702 kcal) • Večeře – Hustá čočková polévka s bramborem 585 g (617 kcal) |
| 2027-01-28 | 2200 | 0 | 2197 | Snídaně – Jablečná rýže s jogurtem 616 g (547 kcal) • Svačina – Cizrnový dip s okurkou 374 g (329 kcal) • Oběd – Brambory s okurkovým dipem 850 g (704 kcal) • Večeře – Brambory s okurkovým dipem 745 g (617 kcal) |
| 2027-01-29 | 2200 | 0 | 2197 | Snídaně – Vločky s jogurtem a banánem 413 g (549 kcal) • Svačina – Jogurt s jablkem do skleničky 403 g (330 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 823 g (622 kcal) |
| 2027-01-30 | 2200 | 0 | 2146 | Snídaně – Jablečná ovesná kaše 463 g (550 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 273 g (330 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Bramborový salát na směnu 880 g (564 kcal) |

## B • změna cíle na 90 kg

Porce 1. ledna

- Žitný chléb s čočkovou pomazánkou – Vařená čočka 121 g, Bílý plnotučný jogurt (mléko) 50 g, Rajčata 71 g, Žitný chléb (lepek) 78 g
- Bramborová krabička s čočkou – Vařené brambory 328 g, Okurka 146 g, Vařená čočka 218 g, Vařená cizrna 164 g
- Rýžová miska – Vařená bílá rýže 275 g, Vařená cizrna 206 g, Rajčata 172 g

| Datum | Cíl kcal | Zapsáno kcal | Návrh kcal | Jídla |
|---|---:|---:|---:|---|
| 2027-01-01 | 2393 | 450 | 1941 | Svačina – Žitný chléb s čočkovou pomazánkou 320 g (386 kcal) • Oběd – Bramborová krabička s čočkou 856 g (829 kcal) • Večeře – Rýžová miska 653 g (726 kcal) |
| 2027-01-02 | 2393 | 210 | 2183 | Snídaně – Vločky s jogurtem a banánem 546 g (723 kcal) • Oběd – Bramborové placičky s jogurtem 663 g (727 kcal) • Večeře – Bramborové placičky s jogurtem 667 g (733 kcal) |
| 2027-01-03 | 2393 | 0 | 2392 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 635 g (670 kcal) |
| 2027-01-04 | 2393 | 0 | 2392 | Snídaně – Banánový kelímek s vločkami 614 g (562 kcal) • Svačina – Banánový kelímek s vločkami 396 g (361 kcal) • Oběd – Brambory s okurkovým dipem 945 g (782 kcal) • Večeře – Brambory s okurkovým dipem 830 g (687 kcal) |
| 2027-01-05 | 2393 | 0 | 2347 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-06 | 2393 | 0 | 2356 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-07 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Rýžová miska 688 g (765 kcal) • Večeře – Rýžová miska 604 g (672 kcal) |
| 2027-01-08 | 2393 | 0 | 2391 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-09 | 2393 | 0 | 2393 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Bramborové placičky s jogurtem 640 g (703 kcal) |
| 2027-01-10 | 2393 | 0 | 2392 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 640 g (675 kcal) |
| 2027-01-11 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Brambory s okurkovým dipem 895 g (741 kcal) |
| 2027-01-12 | 2393 | 0 | 2361 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-13 | 2393 | 0 | 2389 | Snídaně – Banánový kelímek s vločkami 614 g (562 kcal) • Svačina – Banánový kelímek s vločkami 396 g (361 kcal) • Oběd – Rýžová miska 703 g (782 kcal) • Večeře – Rýžová miska 615 g (684 kcal) |
| 2027-01-14 | 2393 | 0 | 2389 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-15 | 2393 | 0 | 2393 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Brambory s okurkovým dipem 900 g (745 kcal) |
| 2027-01-16 | 2393 | 0 | 2391 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Bramborové placičky s jogurtem 637 g (700 kcal) |
| 2027-01-17 | 2393 | 0 | 2392 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 635 g (670 kcal) |
| 2027-01-18 | 2393 | 0 | 2392 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Brambory s okurkovým dipem 895 g (741 kcal) |
| 2027-01-19 | 2393 | 0 | 2356 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-20 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Rýžová miska 688 g (765 kcal) • Večeře – Rýžová miska 604 g (672 kcal) |
| 2027-01-21 | 2393 | 0 | 2391 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-22 | 2393 | 0 | 2392 | Snídaně – Banánový kelímek s vločkami 614 g (562 kcal) • Svačina – Banánový kelímek s vločkami 396 g (361 kcal) • Oběd – Brambory s okurkovým dipem 945 g (782 kcal) • Večeře – Brambory s okurkovým dipem 830 g (687 kcal) |
| 2027-01-23 | 2393 | 0 | 2347 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-24 | 2393 | 0 | 2392 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Bramborové placičky s jogurtem 643 g (705 kcal) |
| 2027-01-25 | 2393 | 0 | 2391 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 635 g (670 kcal) |
| 2027-01-26 | 2393 | 0 | 2361 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-27 | 2393 | 0 | 2392 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Rýžová miska 688 g (765 kcal) • Večeře – Rýžová miska 604 g (672 kcal) |
| 2027-01-28 | 2393 | 0 | 2391 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 695 g (674 kcal) |
| 2027-01-29 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Brambory s okurkovým dipem 895 g (741 kcal) |
| 2027-01-30 | 2393 | 0 | 2392 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Bramborové placičky s jogurtem 637 g (700 kcal) |

## C • 1. a 2. ledna noční směny

Porce 1. ledna

- Žitný chléb s čočkovou pomazánkou – Vařená čočka 121 g, Bílý plnotučný jogurt (mléko) 50 g, Rajčata 71 g, Žitný chléb (lepek) 78 g
- Rýžová miska – Vařená bílá rýže 314 g, Vařená cizrna 235 g, Rajčata 196 g
- Bramborová krabička s čočkou – Vařené brambory 286 g, Okurka 127 g, Vařená čočka 191 g, Vařená cizrna 143 g

| Datum | Cíl kcal | Zapsáno kcal | Návrh kcal | Jídla |
|---|---:|---:|---:|---|
| 2027-01-01 | 2393 | 450 | 1939 | Svačina – Žitný chléb s čočkovou pomazánkou 320 g (386 kcal) • Oběd – Rýžová miska 745 g (829 kcal) • Večeře – Bramborová krabička s čočkou 747 g (724 kcal) |
| 2027-01-02 | 2393 | 210 | 2146 | Snídaně – Vločky s jogurtem a banánem 546 g (723 kcal) • Oběd – Bramborové placičky s jogurtem 663 g (727 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-03 | 2393 | 0 | 2392 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 635 g (670 kcal) |
| 2027-01-04 | 2393 | 0 | 2392 | Snídaně – Banánový kelímek s vločkami 614 g (562 kcal) • Svačina – Banánový kelímek s vločkami 396 g (361 kcal) • Oběd – Brambory s okurkovým dipem 945 g (782 kcal) • Večeře – Brambory s okurkovým dipem 830 g (687 kcal) |
| 2027-01-05 | 2393 | 0 | 2359 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-06 | 2393 | 0 | 2392 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Rýžová miska 634 g (705 kcal) |
| 2027-01-07 | 2393 | 0 | 2390 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-08 | 2393 | 0 | 2349 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-09 | 2393 | 0 | 2392 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Rýžová miska 631 g (702 kcal) |
| 2027-01-10 | 2393 | 0 | 2392 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 640 g (675 kcal) |
| 2027-01-11 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Brambory s okurkovým dipem 925 g (766 kcal) • Večeře – Brambory s okurkovým dipem 810 g (671 kcal) |
| 2027-01-12 | 2393 | 0 | 2361 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-13 | 2393 | 0 | 2393 | Snídaně – Banánový kelímek s vločkami 614 g (562 kcal) • Svačina – Banánový kelímek s vločkami 396 g (361 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Rýžová miska 661 g (735 kcal) |
| 2027-01-14 | 2393 | 0 | 2389 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-15 | 2393 | 0 | 2344 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-16 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Rýžová miska 631 g (702 kcal) |
| 2027-01-17 | 2393 | 0 | 2392 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 635 g (670 kcal) |
| 2027-01-18 | 2393 | 0 | 2392 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Brambory s okurkovým dipem 925 g (766 kcal) • Večeře – Brambory s okurkovým dipem 810 g (671 kcal) |
| 2027-01-19 | 2393 | 0 | 2356 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-20 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Rýžová miska 631 g (702 kcal) |
| 2027-01-21 | 2393 | 0 | 2391 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-22 | 2393 | 0 | 2354 | Snídaně – Banánový kelímek s vločkami 614 g (562 kcal) • Svačina – Banánový kelímek s vločkami 396 g (361 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-23 | 2393 | 0 | 2392 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Rýžová miska 688 g (765 kcal) • Večeře – Rýžová miska 604 g (672 kcal) |
| 2027-01-24 | 2393 | 0 | 2392 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 640 g (675 kcal) |
| 2027-01-25 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Brambory s okurkovým dipem 895 g (741 kcal) |
| 2027-01-26 | 2393 | 0 | 2361 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-27 | 2393 | 0 | 2393 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Bramborové placičky s jogurtem 640 g (703 kcal) |
| 2027-01-28 | 2393 | 0 | 2391 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 695 g (674 kcal) |
| 2027-01-29 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Brambory s okurkovým dipem 895 g (741 kcal) |
| 2027-01-30 | 2393 | 0 | 2391 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Rýžová miska 688 g (765 kcal) • Večeře – Rýžová miska 601 g (669 kcal) |

## D • navíc 2 500 g vařené rýže, 1 800 g vařené cizrny a 1 500 g rajčat

Porce 1. ledna

- Ovocná rýže s jablkem – Vařená bílá rýže 186 g, Jablko se slupkou bez jádřince 127 g, Banán bez slupky 90 g
- Rýžová miska – Vařená bílá rýže 314 g, Vařená cizrna 235 g, Rajčata 196 g
- Cizrnový salát – Vařená cizrna 320 g, Rajčata 240 g, Okurka 200 g, Bílý plnotučný jogurt (mléko) 160 g

| Datum | Cíl kcal | Zapsáno kcal | Návrh kcal | Jídla |
|---|---:|---:|---:|---|
| 2027-01-01 | 2393 | 450 | 1913 | Svačina – Ovocná rýže s jablkem 403 g (388 kcal) • Oběd – Rýžová miska 745 g (829 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-02 | 2393 | 210 | 2180 | Snídaně – Jablečná rýže s jogurtem 790 g (702 kcal) • Oběd – Rýžová miska 665 g (740 kcal) • Večeře – Bramborová krabička s čočkou 762 g (738 kcal) |
| 2027-01-03 | 2393 | 0 | 2392 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Rýžová miska 688 g (765 kcal) • Večeře – Rýžová miska 604 g (672 kcal) |
| 2027-01-04 | 2393 | 0 | 2391 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Rýžová miska 688 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 635 g (670 kcal) |
| 2027-01-05 | 2393 | 0 | 2392 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Banánový kelímek s vločkami 393 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Bramborové placičky s jogurtem 637 g (700 kcal) |
| 2027-01-06 | 2393 | 0 | 2392 | Snídaně – Ovocná rýže s jablkem 620 g (596 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Brambory s okurkovým dipem 925 g (766 kcal) • Večeře – Brambory s okurkovým dipem 815 g (675 kcal) |
| 2027-01-07 | 2393 | 0 | 2360 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-08 | 2393 | 0 | 2392 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Banánový kelímek s vločkami 393 g (359 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 635 g (670 kcal) |
| 2027-01-09 | 2393 | 0 | 2389 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-10 | 2393 | 0 | 2344 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-11 | 2393 | 0 | 2391 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Bramborové placičky s jogurtem 637 g (700 kcal) |
| 2027-01-12 | 2393 | 0 | 2390 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Brambory s okurkovým dipem 920 g (762 kcal) • Večeře – Brambory s okurkovým dipem 810 g (671 kcal) |
| 2027-01-13 | 2393 | 0 | 2392 | Snídaně – Banánový kelímek s vločkami 614 g (562 kcal) • Svačina – Banánový kelímek s vločkami 396 g (361 kcal) • Oběd – Hustá čočková polévka s bramborem 743 g (784 kcal) • Večeře – Brambory s rajčaty a jogurtem 1269 g (685 kcal) |
| 2027-01-14 | 2393 | 0 | 2389 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-15 | 2393 | 0 | 2344 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-16 | 2393 | 0 | 2360 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-17 | 2393 | 0 | 2392 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Bramborové placičky s jogurtem 637 g (700 kcal) |
| 2027-01-18 | 2393 | 0 | 2390 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 635 g (670 kcal) |
| 2027-01-19 | 2393 | 0 | 2393 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Brambory s okurkovým dipem 925 g (766 kcal) • Večeře – Brambory s okurkovým dipem 815 g (675 kcal) |
| 2027-01-20 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Rýžová miska 688 g (765 kcal) • Večeře – Rýžová miska 604 g (672 kcal) |
| 2027-01-21 | 2393 | 0 | 2391 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-22 | 2393 | 0 | 2354 | Snídaně – Banánový kelímek s vločkami 614 g (562 kcal) • Svačina – Banánový kelímek s vločkami 396 g (361 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Cizrnový salát 920 g (696 kcal) |
| 2027-01-23 | 2393 | 0 | 2359 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-24 | 2393 | 0 | 2392 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Hustá čočková polévka s bramborem 725 g (765 kcal) • Večeře – Hustá čočková polévka s bramborem 640 g (675 kcal) |
| 2027-01-25 | 2393 | 0 | 2393 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Brambory s okurkovým dipem 895 g (741 kcal) |
| 2027-01-26 | 2393 | 0 | 2390 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Rýžová miska 627 g (698 kcal) |
| 2027-01-27 | 2393 | 0 | 2389 | Snídaně – Banánová rýže 621 g (596 kcal) • Svačina – Cizrnový dip s okurkou 409 g (359 kcal) • Oběd – Bramborová krabička s čočkou 789 g (765 kcal) • Večeře – Bramborová krabička s čočkou 691 g (669 kcal) |
| 2027-01-28 | 2393 | 0 | 2393 | Snídaně – Jablečná rýže s jogurtem 672 g (597 kcal) • Svačina – Jogurt s jablkem do skleničky 434 g (355 kcal) • Oběd – Cizrnový salát 920 g (696 kcal) • Večeře – Brambory s okurkovým dipem 900 g (745 kcal) |
| 2027-01-29 | 2393 | 0 | 2360 | Snídaně – Vločky s jogurtem a banánem 451 g (597 kcal) • Svačina – Žitný chléb s čočkovou pomazánkou 297 g (359 kcal) • Oběd – Brambory s rajčaty a jogurtem 1300 g (702 kcal) • Večeře – Brambory s rajčaty a jogurtem 1300 g (702 kcal) |
| 2027-01-30 | 2393 | 0 | 2390 | Snídaně – Jablečná ovesná kaše 503 g (598 kcal) • Svačina – Ovocná rýže s jablkem 373 g (359 kcal) • Oběd – Bramborové placičky s jogurtem 670 g (735 kcal) • Večeře – Rýžová miska 627 g (698 kcal) |
