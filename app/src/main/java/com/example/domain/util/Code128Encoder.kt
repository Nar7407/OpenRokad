package com.example.domain.util

/**
 * Pure-Kotlin ISO/IEC 15417 Code 128 (Code Set B) encoder.
 * Encodes printable ASCII characters (32..126) into binary bar/space modules
 * so both Compose Canvas previews and Android PdfDocument sheets render
 * crisp, scannable barcodes with zero external dependencies.
 */
object Code128Encoder {

    // Official Code 128 module width patterns (indices 0..106)
    // Each entry is 6 digits (bar, space, bar, space, bar, space); index 106 (STOP) has 7 digits.
    private val PATTERNS = arrayOf(
        "212222", "222122", "222221", "121223", "121322", "131222", "122213", "122312", "132212", "221213",
        "221312", "231212", "112232", "122132", "122231", "113222", "123122", "123221", "223211", "221132",
        "221231", "213212", "223112", "312131", "311222", "321122", "321221", "312212", "322112", "322211",
        "212123", "212321", "232121", "111323", "131123", "131321", "112313", "132113", "132311", "211313",
        "231113", "231311", "112133", "112331", "132131", "113123", "113321", "133121", "313121", "211331",
        "231131", "213113", "213311", "213131", "311123", "311321", "331121", "312113", "312311", "332111",
        "314111", "221411", "431111", "111224", "111422", "121124", "121421", "141122", "141221", "112214",
        "112412", "122114", "122411", "142112", "142211", "241211", "221114", "413111", "241112", "134111",
        "111242", "121142", "121241", "114212", "124112", "124211", "411212", "421112", "421211", "212141",
        "214121", "412121", "111143", "111341", "131141", "114113", "114311", "411113", "411311", "113141",
        "114131", "311141", "411131", "211412", "211214", "211232", "2331112"
    )

    private const val START_CODE_B = 104
    private const val STOP_CODE = 106

    /**
     * Sanitizes the input to printable ASCII (Code Set B) and returns a boolean array
     * where `true` = black bar module and `false` = white space module, including
     * quiet zones (4 modules on each side).
     */
    fun encodeCode128B(rawValue: String): BooleanArray {
        val clean = rawValue.trim()
            .filter { it.code in 32..126 }
            .ifBlank { "000000" }
            .take(32)

        val codes = mutableListOf(START_CODE_B)
        var checksum = START_CODE_B
        clean.forEachIndexed { idx, ch ->
            val codeVal = ch.code - 32
            codes.add(codeVal)
            checksum += codeVal * (idx + 1)
        }
        codes.add(checksum % 103)
        codes.add(STOP_CODE)

        val modules = ArrayList<Boolean>(codes.size * 12 + 12)
        repeat(4) { modules.add(false) } // Left quiet zone
        for (code in codes) {
            val pattern = PATTERNS[code]
            var isBar = true
            for (digitChar in pattern) {
                val width = digitChar - '0'
                repeat(width) { modules.add(isBar) }
                isBar = !isBar
            }
        }
        repeat(4) { modules.add(false) } // Right quiet zone
        return modules.toBooleanArray()
    }
}
