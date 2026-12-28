package cz.parma.fit

// The video is an external technique reference. The Czech instructions adapt some
// demonstrations to a chair and remove all added resistance. Never autoplay.
// Additional inspiration: NHS Sitting exercises and seated boxing from
// Senior Fitness With Meredith (YouTube aztHjP63SZw), without kicks or stepping.
internal data class Move(
    val id: String, val name: String, val muscle: String,
    val difficulty: String, val knee: String, val position: String,
    val how: String, val easier: String, val video: String,
    val focus: Int, val safe: Boolean
)

private const val DEMO = "https://www.physitrack.com/exercise-library/how-to-perform-"

// Safe means eligible only within a permitted position, never a medical clearance.
// Keep IDs stable for saved feedback and timer snapshots.
internal val moves = listOf(
    Move("shoulder-rolls", "Kroužení rameny", "trapézy", "lehká", "nízké", "vsedě",
        "Zvedni ramena, opisuj jimi pomalé kroužky dozadu a spusť je dolů. Zůstaň sedět.",
        "Jen zvedni a spusť ramena.", DEMO + "shoulder-rolls-exercise", 0, true),
    Move("elbow-arom", "Přítahy dlaní k ramenům", "bicepsy", "lehká", "nízké", "vsedě",
        "Lokty nech u těla, dlaně vpřed. Přibliž ruce k ramenům a pomalu je spusť.",
        "Ohýbej střídavě jeden loket.", DEMO + "elbow-arom", 0, true),
    Move("seated-lateral-raise", "Upažování", "ramena", "lehká", "nízké", "vsedě",
        "Bez činek zvedej střídavě paže do stran nejvýš k ramenům a pomalu je vrať.",
        "Pokrč lokty a zvedej je jen kousek.", DEMO + "the-seated-lateral-raise-exercise", 0, true),
    Move("eagle-arms", "Orlí paže", "horní záda", "lehká", "nízké", "vsedě",
        "Předpaž, překřiž paže a ohni lokty vzhůru. Povol a vystřídej strany. Dlaně nespojuj silou.",
        "Volně se obejmi.", DEMO + "the-eagle-arms-exercise", 0, true),
    Move("seated-pelvic-tilts", "Podsazení pánve", "břicho a bedra", "lehká", "nízké", "vsedě",
        "S chodidly na zemi jemně podsaď a narovnej pánev, ramena nech v klidu.",
        "Jen lehce zpevni břicho s výdechem.", DEMO + "the-seated-pelvic-tilts", 1, true),
    Move("dynamic-spine-twists", "Otáčení hrudníku", "šikmé břišní svaly", "lehká", "nízké", "vsedě",
        "Chodidla nech na místě. Pomalu otoč hrudník stranou a zpět. Střídej strany bez tahu za koleno.",
        "Otáčej jen rameny v malém rozsahu.", DEMO + "the-dynamic-spine-twists", 1, true),
    Move("clap-with-rotation", "Tlesknutí stranou", "trup a ramena", "lehká", "nízké", "vsedě",
        "Vsedě s pevnou pánví lehce otoč hrudník, tleskni stranou a vrať se. Střídej strany.",
        "Tleskni jen před hrudníkem.", DEMO + "the-clap-with-rotation", 1, true),
    Move("air-punching", "Boxování vsedě", "paže a ramena", "lehká", "nízké", "vsedě",
        "Vsedě střídavě natáhni paže před sebe a vrať k hrudi. Nedopínej lokty. Bez kroků a kopů.",
        "Zkrať dosah a zpomal.", DEMO + "the-air-punching-exercise", 2, true),
    Move("ankle-dorsiflexion-and-plantarflexion", "Střídání pat a špiček", "lýtka a holeně", "lehká", "nízké", "vsedě",
        "Chodidla na zemi, kolena v klidu. Střídavě zvedni paty a pak špičky, nekývej kotníky do stran.",
        "Jen malinko zvedej špičky.", DEMO + "the-ankle-dorsiflexion-and-plantarflexion-exercise", 2, true),
    Move("seated-dumbbell-press", "Střídavé vzpažení", "ramena a tricepsy", "lehká", "nízké", "vsedě",
        "Bez činek střídavě vytahuj jednu ruku od ramene nahoru a zpět. Neprohýbej záda.",
        "Zvedej ruce jen do výše očí.", DEMO + "the-seated-dumbbell-press-exercise", 2, true),
    Move("seated-rows", "Veslování vsedě", "záda, paže a střed těla", "lehká", "nízké", "vsedě",
        "Vsedě bez závaží táhni lokty podél žeber vzad. Stáhni lopatky a pomalu předpaž.",
        "Jen lehce přibliž lopatky.", DEMO + "the-seated-rows-exercise", 3, true),
    Move("cross-punch", "Dosah křížem", "paže, ramena a trup", "lehká", "nízké", "vsedě",
        "Vsedě bez gumy střídavě natáhni ruku šikmo před tělo a vrať zpět. Chodidla i pánev drž v klidu.",
        "Předpažuj bez překřížení.", DEMO + "the-cross-punch-exercise", 3, true),
    Move("ankle-alphabet", "Abeceda kotníkem", "kotníky a holeně", "lehká", "nízké", "vsedě",
        "Podepři lýtko. Špičkou chodidla napiš malé písmeno a povol. Vystřídej nohy.",
        "Nakresli krátkou čárku.", DEMO + "ankle-alphabet-exercise", 3, true),
    Move("forearm-pronation", "Otáčení předloktí", "předloktí", "lehká", "nízké", "vsedě",
        "Lokty drž u těla v pravém úhlu. Bez činek otáčej dlaně nahoru a dolů.",
        "Zkus jen půl pohybu.", DEMO + "the-forearm-pronation-exercise", 0, true),
    Move("wrist-rotation", "Kroužení zápěstím", "předloktí", "lehká", "nízké", "vsedě",
        "Volně podepři předloktí a opisuj rukama malé kruhy. Vystřídej oba směry.",
        "Jen pomalu ohýbej zápěstí.", DEMO + "the-wrist-rotation-exercise", 0, true),
    Move("heel-slides", "Posun paty", "stehna", "střední", "střední", "vsedě",
        "Pouze po schválení fyzioterapeutem posuň patu po podlaze k židli a zpět v povoleném rozsahu.",
        "Nech patu na místě a zvedej špičku.", DEMO + "the-heel-slides-exercise", 3, false),
    Move("wall-press", "Klik o stěnu", "prsa a tricepsy", "lehká", "nízké", "vestoje",
        "Opři dlaně o stěnu v úrovni ramen. S tělem v jedné linii pokrč lokty a pomalu se odtlač.",
        "Stoupni si blíž ke stěně.", DEMO + "the-wall-press-exercise", 0, true),
    Move("wall-angels", "Anděl u stěny", "ramena a lopatky", "lehká", "nízké", "vestoje",
        "Opři záda o stěnu. Pokrčené paže pomalu posouvej vzhůru a dolů bez prohnutí v bedrech.",
        "Posouvej jen jednu paži kousek vzhůru.", DEMO + "the-wall-angels-exercise", 0, true),
    Move("wall-posture", "Napřímení u stěny", "hluboké svaly trupu", "lehká", "nízké", "vestoje",
        "Opři pánev a horní záda o stěnu. Jemně vytáhni temeno vzhůru, vydechni a povol.",
        "Napřim se vsedě s oporou.", DEMO + "the-wall-posture-exercise", 1, true),
    Move("wall-plank-exercise", "Vzpor u stěny", "břicho a ramena", "lehká", "nízké", "vestoje",
        "Opři předloktí o stěnu a mírně se nakloň. Drž tělo rovně na jeden výdech, poté povol.",
        "Stůj blíž ke stěně.", DEMO + "the-wall-plank-exercise-exercise", 1, true),
    Move("side-stretch", "Úklon podél stěny", "boky a široký sval zádový", "lehká", "nízké", "vestoje",
        "Bokem ke stěně opři zvednutou paži o zeď. Jemně se ukloň od zdi a narovnej. Vystřídej strany.",
        "Ukloň se vsedě s rukama podél těla.", DEMO + "the-side-stretch-exercise", 3, true),
    Move("standing-march", "Pochod s oporou", "kyčle a stehna", "střední", "vyšší", "vestoje",
        "S pevnou oporou střídavě nadzvedávej chodidla bez odrazu. Jen po schválení došlapu na jednu nohu.",
        "Střídej paty vsedě.", DEMO + "the-standing-march-exercise", 2, false),
    Move("calf-raises", "Výpony u stěny", "lýtka", "střední", "střední", "vestoje",
        "Přidrž se stěny. Zvedni obě paty ze země a pomalu je vrať. Nepropínej kolena silou.",
        "Zvedej paty vsedě bez zátěže.", DEMO + "the-calf-raises-exercise", 2, false),
    Move("hip-extension", "Zanožení s oporou", "hýždě", "střední", "vyšší", "vestoje",
        "Přidrž se pevné opory. Bez záklonu pomalu posuň nohu dozadu a vrať ji. Vystřídej strany.",
        "Vsedě jemně zatni hýždě.", DEMO + "the-hip-extension-exercise", 3, false),
    Move("shoulder-flexion-in-supine", "Zvedání spojených paží", "ramena", "lehká", "nízké", "vleže",
        "Na zádech propleť prsty a zvedni spojené paže ke stropu. Pomalu je vrať k břichu.",
        "Pokrč lokty a zmenši rozsah.", DEMO + "shoulder-flexion-in-supine", 0, true),
    Move("deep-neck-flexor", "Jemné zasunutí brady", "hluboké svaly krku", "lehká", "nízké", "vleže",
        "Na zádech nech hlavu položenou. Jemně zasuň bradu a prodluž šíji, pak povol.",
        "Jen vytáhni temeno do dálky.", DEMO + "the-deep-neck-flexor-exercise", 1, true),
    Move("ankle-pumps", "Pumpování kotníky", "lýtka a holeně", "lehká", "nízké", "vleže",
        "Na zádech s podepřenými nohami střídavě přitáhni špičky k sobě a propni je od sebe.",
        "Pohybuj jen jedním kotníkem.", DEMO + "the-ankle-pumps-exercise", 2, true),
    Move("snow-angel-exercise", "Anděl vleže", "ramena, kyčle a trup", "střední", "střední", "vleže",
        "Na zádech pomalu posouvej paže a nohy po podložce kousek do stran a zpět. Kolena neotáčej.",
        "Nech nohy v klidu a pohybuj jen pažemi.", DEMO + "the-snow-angel-exercise-exercise", 3, false),
    Move("side-lying-thoracic-rotation", "Otevírání hrudníku", "hrudní páteř a trup", "střední", "střední", "vleže",
        "Na boku podepři horní nohu polštářem, dlaň dej na protější rameno. Pomalu otoč hrudník dozadu a zpět.",
        "Otoč jen rameno.", DEMO + "the-side-lying-thoracic-rotation-exercise", 1, false),
    Move("pelvic-tilting-supine", "Podsazení vleže", "břicho a bedra", "střední", "střední", "vleže",
        "Na zádech s pohodlně pokrčenými koleny při výdechu lehce přibliž bedra k podložce a povol.",
        "Zpevni břicho s podepřenými nohami.", DEMO + "the-pelvic-tilting-supine-exercise", 1, false),
    Move("glute-bridge", "Pánevní most", "hýždě a zadní stehna", "střední", "vyšší", "vleže",
        "Na zádech s pokrčenými koleny opři chodidla. Zpevni hýždě, mírně zvedni pánev a pomalu ji polož.",
        "Zatni hýždě bez zdvihu.", DEMO + "the-glute-bridge-exercise", 3, false),
    Move("straight-leg-raise", "Zvedání natažené nohy", "přední stehna a kyčle", "střední", "střední", "vleže",
        "Na zádech pokrč jednu nohu. Druhou napni, zvedni jen kousek a pomalu vrať. Jen po schválení fyzioterapeutem.",
        "Zatni stehno bez zdvihu.", DEMO + "the-straight-leg-raise-exercise", 3, false),
    Move("arm-crook", "Protilehlá ruka a noha", "břicho a kyčle", "střední", "střední", "vleže",
        "Na zádech s pokrčenými koleny pomalu natáhni jednu nohu a protější paži. Vrať a vystřídej strany.",
        "Pohybuj jen pažemi.", DEMO + "the-arm-crook-exercise", 1, false),
    Move("heel-dig", "Jemný tlak paty", "zadní stehna", "střední", "střední", "vleže",
        "Na zádech s nohou v povoleném úhlu přitáhni špičku a lehce zatlač patou do podložky. Povol.",
        "Jen přitahuj špičku.", DEMO + "the-heel-dig-exercise", 3, false)
)

// Technique references show unloaded movement. Resistance never requires a change
// of position and is only an option when the user has already mastered the motion.
internal val Move.optionalBand: String? get() = when (id) {
    "elbow-arom" -> "Volitelně po zvládnutí bez odporu zajisti lehkou gumu pod středy obou bot. Chodidla nech na zemi, kolena v klidu. Při bolesti skonči."
    "seated-rows" -> "Volitelně po zvládnutí bez odporu upevni lehkou gumu do pevné kotvy ve výši hrudi. Bez bezpečné kotvy cvič naprázdno. Při bolesti skonči."
    else -> null
}
