package ma.sawt.bot

// Consonant skeleton, so that محمد and Mohamed give the same key
object Names {
    private val arabic = mapOf(
        'ب' to "b", 'پ' to "p", 'ت' to "t", 'ث' to "t", 'ج' to "j", 'ح' to "h", 'خ' to "x",
        'د' to "d", 'ذ' to "d", 'ر' to "r", 'ز' to "z", 'س' to "s", 'ش' to "S", 'ص' to "s",
        'ض' to "d", 'ط' to "t", 'ظ' to "d", 'غ' to "g", 'ف' to "f", 'ڤ' to "v", 'ق' to "k",
        'ك' to "k", 'ڭ' to "g", 'گ' to "g", 'ل' to "l", 'م' to "m", 'ن' to "n", 'ه' to "h")

    fun key(name: String): String {
        var s = name.lowercase()
            .replace("ch", "S").replace("sh", "S").replace("kh", "x").replace("gh", "g")
        s = s.map { c ->
            arabic[c] ?: when (c) {
                '7' -> "h"
                '9', 'q', 'c' -> "k"
                '5' -> "x"
                in 'a'..'z', 'S' -> if (c in "aeiouyw") "" else c.toString()
                else -> ""
            }
        }.joinToString("")
        return s.replace(Regex("(.)\\1+"), "$1").removeSuffix("h")
    }
}
