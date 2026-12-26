package ma.sawt.bot

object Names {
    private val arabic = mapOf(
        'ا' to "", 'أ' to "", 'إ' to "", 'آ' to "", 'ب' to "b", 'ت' to "t", 'ث' to "t",
        'ج' to "j", 'ح' to "h", 'خ' to "kh", 'د' to "d", 'ذ' to "d", 'ر' to "r",
        'ز' to "z", 'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "d", 'ط' to "t",
        'ظ' to "d", 'ع' to "", 'غ' to "gh", 'ف' to "f", 'ق' to "q", 'ك' to "k",
        'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h", 'ة' to "h", 'و' to "w",
        'ؤ' to "w", 'ي' to "y", 'ى' to "y", 'ئ' to "y", 'ء' to "", 'پ' to "p",
        'ڤ' to "v", 'گ' to "g", 'چ' to "sh"
    )

    // كيحول السمية لحروف ساكنة، باش العربية واللاتينية يتلاقاو
    fun key(name: String): String {
        var s = name.lowercase().trim()
        s = s.replace("ch", "sh").replace("tch", "sh").replace("ou", "w")
            .replace("oo", "w").replace("ee", "y").replace("ph", "f")
            .replace("ck", "k").replace("qu", "q").replace("x", "ks")
        val out = StringBuilder()
        for (c in s) {
            when {
                arabic.containsKey(c) -> out.append(arabic[c])
                c in 'a'..'z' -> out.append(c)
                c.isDigit() -> out.append(c)
            }
        }
        return out.toString()
            .replace(Regex("[aeiou]"), "")
            .replace(Regex("(.)\\1+"), "$1")
    }
}
