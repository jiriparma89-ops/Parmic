package cz.parma.fit

// Original vector diagrams in a 120 × 116 coordinate space. Each line is a
// connected sequence of x,y points. Arrows trace the motion, not its extent.
internal enum class Ink { SUPPORT, BODY, HEAD, ACTIVE, ARROW }
internal data class Stroke(val ink: Ink, val points: List<Int>, val optionalBand: Boolean = false)

internal fun exercisePose(id: String): List<Stroke> {
    val lines = mutableListOf<Stroke>()
    fun line(ink: Ink, vararg points: Int) { lines.add(Stroke(ink, points.toList())) }
    fun body(vararg p: Int) = line(Ink.BODY,*p)
    fun active(vararg p: Int) = line(Ink.ACTIVE,*p)
    fun support(vararg p: Int) = line(Ink.SUPPORT,*p)
    fun arrow(vararg p: Int) = line(Ink.ARROW,*p)
    fun head(x: Int,y: Int) = line(Ink.HEAD,x,y)
    fun band(vararg points: Int) { lines.add(Stroke(Ink.SUPPORT,points.toList(),optionalBand=true)) }
    fun seated() {
        support(34,104,34,73,86,73,86,104)
        body(45,34,75,34)
        body(60,31,60,65)
        body(37,103,46,103,46,73,53,66,67,66,74,73,74,103,83,103)
        head(60,19)
    }
    fun seatedSide() {
        support(28,38,28,103)
        support(28,69,69,69,69,103)
        body(44,30,44,63,79,63)
        head(44,18)
    }
    fun seatedProfile() {
        seatedSide()
        body(79,63,79,103,91,103)
    }
    fun standingWall() {
        support(95,11,95,107,13,107)
    }
    fun standing() {
        support(26,107,94,107)
        body(45,34,75,34)
        body(60,30,60,62)
        body(37,102,46,102,52,62,68,62,74,102,83,102)
        head(60,19)
    }
    fun lying(hipY: Int = 76) {
        support(6,84,114,84)
        head(14,74)
        body(26,76,55,hipY)
    }
    fun bentLeg() = body(55,76,79,52,95,76,105,76)
    fun straightLeg() = body(55,76,108,76,108,66)
    fun rolling(x: Int,y: Int) =
        arrow(x+9,y,x+7,y-7,x,y-10,x-7,y-7,x-10,y,x-7,y+7,x,y+10)

    when (id) {
        "shoulder-rolls" -> {
            seatedProfile()
            body(44,34,48,53,68,57)
            active(42,34,47,34)
            rolling(44,34)
        }
        "elbow-arom" -> {
            seatedProfile()
            band(59,35,86,105,79,105)
            active(44,34,49,53,59,35)
            arrow(74,54,74,44,68,34)
        }
        "seated-lateral-raise" -> {
            seated()
            body(75,34,82,63)
            active(45,34,13,34)
            arrow(28,60,18,53,14,42)
        }
        "eagle-arms" -> {
            seated()
            body(45,34,66,49,66,27)
            active(75,34,54,49,54,27)
            arrow(39,51,34,42,37,32)
        }
        "seated-pelvic-tilts" -> {
            seatedProfile()
            body(44,34,51,54,70,58)
            active(44,53,44,63,55,63)
            arrow(54,80,40,81,33,74)
        }
        "dynamic-spine-twists" -> {
            seated()
            active(45,34,40,49,70,39)
            active(75,34,80,49,51,39)
            arrow(29,53,47,59,72,59,91,53)
        }
        "clap-with-rotation" -> {
            seated()
            active(45,34,63,41,88,45)
            active(75,34,87,33,91,44)
            arrow(63,57,79,57,92,51)
        }
        "air-punching" -> {
            seatedProfile()
            body(44,34,58,47,65,35)
            active(44,34,64,32,86,34)
            arrow(69,23,94,23)
        }
        "ankle-dorsiflexion-and-plantarflexion" -> {
            seatedSide()
            body(44,34,50,53,69,58)
            body(79,63,79,103)
            active(79,103,91,96)
            arrow(98,102,101,93,98,84)
        }
        "seated-dumbbell-press" -> {
            seated()
            body(45,34,32,46,34,29)
            active(75,34,82,21,82,7)
            arrow(95,34,95,10)
        }
        "seated-rows" -> {
            seatedProfile()
            support(108,30,108,62)
            band(59,49,108,43)
            active(44,34,35,51,59,49)
            arrow(81,43,60,43)
        }
        "cross-punch" -> {
            seated()
            body(75,34,84,51,69,45)
            active(45,34,63,39,85,32)
            arrow(66,27,90,20)
        }
        "ankle-alphabet" -> {
            seatedSide()
            body(44,34,51,53,70,57)
            support(86,103,86,77,100,77,100,103)
            body(79,63,103,72)
            active(103,72,109,61)
            arrow(89,54,96,39,103,53)
        }
        "forearm-pronation" -> {
            seatedProfile()
            body(44,34,46,54)
            active(46,54,76,54)
            rolling(74,54)
        }
        "wrist-rotation" -> {
            seatedProfile()
            support(51,58,96,58,96,103)
            body(44,34,49,53,73,53)
            active(73,53,82,47)
            rolling(87,45)
        }
        "heel-slides" -> {
            seatedSide()
            body(44,34,50,54,69,58)
            active(79,63,91,103,103,103)
            arrow(75,91,56,91)
        }
        "wall-press" -> {
            standingWall()
            body(28,102,39,102,63,33)
            head(67,21)
            active(63,33,76,44,90,34,90,26)
            arrow(78,57,52,57)
        }
        "wall-angels" -> {
            support(18,9,18,107,102,107,102,9)
            standing()
            active(45,34,27,34,27,17)
            active(75,34,93,34,93,17)
            arrow(35,25,41,10)
            arrow(85,25,79,10)
        }
        "wall-posture" -> {
            standingWall()
            body(68,102,79,102,88,63,88,32)
            head(85,20)
            body(88,34,78,59)
            active(88,32,88,45)
            arrow(65,49,65,15)
        }
        "wall-plank-exercise" -> {
            standingWall()
            body(30,102,41,102,70,32)
            head(74,20)
            active(70,32,90,34,90,15)
            arrow(55,44,66,48)
        }
        "side-stretch" -> {
            support(94,8,94,107)
            body(38,102,46,102,53,63,67,63,75,102,82,102)
            body(60,63,49,36,35,60)
            head(44,23)
            active(49,36,71,22,90,14)
            arrow(39,42,24,49)
        }
        "standing-march" -> {
            standingWall()
            head(54,18)
            body(54,30,54,63,54,102,65,102)
            body(54,34,73,42,91,33)
            active(54,63,77,72,73,92,83,92)
            arrow(83,67,83,49)
        }
        "calf-raises" -> {
            standingWall()
            head(51,16)
            body(51,28,51,59,51,95)
            body(51,32,71,38,91,32)
            active(51,95,60,103,67,103)
            arrow(38,99,38,77)
        }
        "hip-extension" -> {
            standingWall()
            head(57,18)
            body(57,30,57,62,57,102,67,102)
            body(57,34,75,40,91,33)
            active(57,62,37,98,46,101)
            arrow(41,81,24,74)
        }
        "shoulder-flexion-in-supine" -> {
            lying()
            straightLeg()
            active(26,76,26,34)
            arrow(66,64,58,45,38,33)
        }
        "deep-neck-flexor" -> {
            lying()
            straightLeg()
            active(14,74,21,71)
            arrow(17,48,17,60)
        }
        "ankle-pumps" -> {
            lying()
            support(65,79,95,79)
            body(55,76,103,72)
            active(103,72,99,59)
            arrow(84,58,90,49,102,48,111,55)
        }
        "snow-angel-exercise" -> {
            support(28,5,92,5,92,111,28,111,28,5)
            standing()
            active(45,34,14,48)
            active(75,34,106,48)
            active(52,62,46,102)
            active(68,62,74,102)
            arrow(28,66,14,57)
            arrow(92,66,106,57)
            arrow(58,88,42,88)
            arrow(62,88,78,88)
        }
        "side-lying-thoracic-rotation" -> {
            lying()
            bentLeg()
            support(75,83,75,69,90,69,90,83)
            active(26,76,42,52,26,64)
            arrow(55,54,42,38,23,37)
        }
        "pelvic-tilting-supine" -> {
            lying()
            bentLeg()
            active(44,76,55,76)
            arrow(45,50,45,65)
        }
        "glute-bridge" -> {
            lying(52)
            active(26,76,55,52,81,52)
            body(81,52,95,76,105,76)
            arrow(54,43,54,26)
        }
        "straight-leg-raise" -> {
            lying()
            bentLeg()
            active(55,76,98,39,93,31)
            arrow(104,62,105,55,102,47)
        }
        "arm-crook" -> {
            lying()
            bentLeg()
            active(26,76,11,38)
            active(55,76,105,55)
            arrow(43,33,24,27)
            arrow(81,38,104,45)
        }
        "seated-external-rotation" -> {
            seated()
            body(45,34,45,53)
            body(75,34,75,53)
            active(45,53,23,48)
            active(75,53,97,48)
            arrow(43,65,30,62,20,55)
            arrow(77,65,90,62,100,55)
        }
        "seated-chin-glide" -> {
            seatedProfile()
            body(44,34,49,53,69,57)
            active(44,32,44,27,51,24)
            arrow(79,24,58,24)
        }
        "seated-neck-side" -> {
            support(34,104,34,73,86,73,86,104)
            body(38,63,45,34,75,34,82,63)
            body(60,34,60,65)
            body(37,103,46,103,46,73,53,66,67,66,74,73,74,103,83,103)
            active(60,34,54,24)
            head(51,17)
            arrow(38,10,32,16,30,24)
        }
        "heel-dig" -> {
            lying()
            bentLeg()
            active(79,52,95,76,97,62)
            arrow(102,89,85,89)
        }
        else -> return emptyList()
    }
    return lines
}
