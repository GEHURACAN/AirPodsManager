package com.geo.airpodsmanager

data class AirPodsStatus(
    val modelName: String,
    val leftBattery: Int,      // 0..100, o -1 si no está disponible
    val rightBattery: Int,
    val caseBattery: Int,
    val isLeftCharging: Boolean,
    val isRightCharging: Boolean,
    val isCaseCharging: Boolean,
    val isFlipped: Boolean
)

object AirPodsParser {

    private val MODEL_MAP = mapOf(
        "0220" to "AirPods (1.ª gen.)",
        "0F20" to "AirPods (2.ª gen.)",
        "1320" to "AirPods (3.ª gen.)",
        "1920" to "AirPods (4.ª gen.)",
        "1B20" to "AirPods (4.ª gen. ANC)",
        "0E20" to "AirPods Pro (1.ª gen.)",
        "1420" to "AirPods Pro (2.ª gen. Lightning)",
        "2420" to "AirPods Pro (2.ª gen. USB-C)",
        "2720" to "AirPods Pro 3",
        "0A20" to "AirPods Max"
    )

    fun parse(data: ByteArray): AirPodsStatus? {
        // Solo usamos los primeros 8 bytes
        if (data.size < 8 || data[0].toInt() != 0x07 || data[2].toInt() != 0x01) return null

        val modelId = "%02X%02X".format(data[3], data[4])
        val modelName = MODEL_MAP[modelId] ?: "AirPods ($modelId)"

        val statusByte = data[5].toInt() and 0xFF
        val isFlipped = (statusByte and 0x20) == 0

        val bat1 = (data[6].toInt() and 0xF0) shr 4
        val bat2 = data[6].toInt() and 0x0F
        val caseRaw = data[7].toInt() and 0x0F

        val flags = (data[7].toInt() and 0xF0) shr 4
        val charge1 = (flags and 0x01) != 0
        val charge2 = (flags and 0x02) != 0

        fun toPercent(raw: Int): Int = if (raw in 0..10) raw * 10 else -1

        return AirPodsStatus(
            modelName = modelName,
            leftBattery = toPercent(if (isFlipped) bat1 else bat2),
            rightBattery = toPercent(if (isFlipped) bat2 else bat1),
            caseBattery = toPercent(caseRaw),
            isLeftCharging = if (isFlipped) charge2 else charge1,
            isRightCharging = if (isFlipped) charge1 else charge2,
            isCaseCharging = (flags and 0x04) != 0,
            isFlipped = isFlipped
        )
    }
}
