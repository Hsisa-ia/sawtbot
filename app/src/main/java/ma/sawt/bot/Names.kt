package ma.sawt.bot

object Names {
    private val arabic = mapOf(
        'ا' to "", 'أ' to "", 'إ' to "", 'آ' to "", 'ب' to "b", 'ت' to "t", 'ث' to "t",
        'ج' to "j", 'ح' to "h", 'خ' to "kh", 'د' to "d", 'ذ' to "d", 'ر' to "r",
        'ز' to "z", 'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "d", 'ط' to "t",
        'ظ' to "d", 'ع' to "", 'غ' to "gh", 'ف' to "f", 'ق' to "q", 'ك' to "k",
        'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h", 'ة' to "", 'و' to "w",
        'ؤ' to "w", 'ي' to "y", 'ى' to "", 'ئ' to "y", 'ء' to "", 'پ' to "p",
        'ڤ' to "v", 'گ' to "g", 'چ' to "sh"
    )

    // الأرقام اللي كنكتبو بيهم الدارجة: 7amza, 3ziz, 9asim
    private val darija = mapOf('2' to "", '3' to "", '5' to "kh", '7' to "h", '9' to "q")

    fun key(name: String): String {
        var s = name.lowercase().trim()
        // غير الرقم اللي لاصق مع الحروف
        s = s.split(" ").joinToString(" ") { word ->
            if (word.any { it in 'a'..'z' })
                word.map { darija[it] ?: it.toString() }.joinToString("")
            else word
        }
        s = s.replace("ch", "sh").replace("ou", "w").replace("oo", "w")
            .replace("ee", "y").replace("ph", "f").replace("ck", "k")
            .replace("qu", "q").replace("x", "ks")
        val out = StringBuilder()
        for (c in s) {
            when {
                arabic.containsKey(c) -> out.append(arabic[c])
                c in 'a'..'z' -> out.append(c)
                c.isDigit() -> out.append(c)
            }
        }
        var k = out.toString().replace(Regex("[aeiou]"), "")
        // و و ي وسط السمية غالبا حروف مد
        if (k.length > 1) k = k.take(1) + k.drop(1).replace("w", "").replace("y", "")
        if (k.length > 1) k = k.removeSuffix("h")
        return k.replace(Regex("(.)\\1+"), "$1")
    }
}
