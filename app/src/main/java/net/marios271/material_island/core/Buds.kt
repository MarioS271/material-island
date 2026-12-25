package net.marios271.material_island.core

import net.marios271.material_island.R
import androidx.annotation.StringRes
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.DataInputStream
import java.io.InputStream

/** Colors of the earbuds to draw. The earbuds do not tell theirs, so the user picks it. */
enum class BudsColor(@StringRes val label: Int, val argb: Long) {
    Coral(R.string.color_coral, 0xFFFF7A5C),
    Charcoal(R.string.color_charcoal, 0xFF4A4D52),
    Fog(R.string.color_fog, 0xFFBCC8D1),
    Lemongrass(R.string.color_lemongrass, 0xFFCBD67A),
    Porcelain(R.string.color_porcelain, 0xFFEFE9DF),
    Hazel(R.string.color_hazel, 0xFF8F9486),
    Wintergreen(R.string.color_wintergreen, 0xFF8FD9B6),
    Peony(R.string.color_peony, 0xFFF27FA5),
}

/** Battery of one part of a set of earbuds. [level] is null if the part does not report it. */
data class BudPart(val level: Int?, val charging: Boolean)

data class BudsBattery(val left: BudPart, val right: BudPart, val case: BudPart) {
    /** The case only reports while a bud is in it, so its last known level stays. */
    fun keepingCase(previous: BudsBattery?): BudsBattery =
        if (case.level == null && previous != null) copy(case = previous.case.copy(charging = false)) else this

    /** The bud that runs out first. */
    val lowest: Int? get() = listOfNotNull(left.level, right.level).minOrNull()
}

/** The connected earbuds, null if there are none that report their parts. */
object BudsRepository {
    val state = MutableStateFlow<BudsItem?>(null)
}

// The message stream of Google Fast Pair:
// https://developers.google.com/nearby/fast-pair/specifications/extensions/deviceinformation
private const val GROUP_DEVICE_INFORMATION = 3
private const val CODE_BATTERY = 3

/** Every message is a group, a code, the length of the data and the data. */
fun InputStream.readBudsBattery(maxMessages: Int = 32): BudsBattery? {
    val input = DataInputStream(this)
    repeat(maxMessages) {
        val group = input.readUnsignedByte()
        val code = input.readUnsignedByte()
        val data = ByteArray(input.readUnsignedShort()).also(input::readFully)
        if (group == GROUP_DEVICE_INFORMATION && code == CODE_BATTERY && data.size >= 3) {
            return BudsBattery(budPart(data[0]), budPart(data[1]), budPart(data[2]))
        }
    }
    return null
}

/** The highest bit tells whether the part is charging, the others are the level in percent. */
private fun budPart(value: Byte): BudPart {
    val bits = value.toInt() and 0xFF
    val level = (bits and 0x7F).takeIf { it <= 100 }
    return BudPart(level, charging = level != null && bits and 0x80 != 0)
}
