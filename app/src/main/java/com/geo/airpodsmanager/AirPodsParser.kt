package com.geo.airpodsmanager

data class AirPodsStatus(
    val modelName: String,
    val leftBattery: Int,      // 0..100, o -1 si no está disponible
    val rightBattery: Int,     // 0..100, o -1 si no está disponible
    val caseBattery: Int,      // 0..100, o -1 si no está disponible
    val isLeftCharging: Boolean,
    val isRightCharging: Boolean,
    val isCaseCharging: Boolean,
    val isFlipped: Boolean
)

object AirPodsParser {

    // Mapa de IDs de modelo de Apple (bytes 3 y 4 en hex)
    private val MODEL_MAP = mapOf(
        "0220" to "AirPods (1.ª gen.)",
        "0F20" to "AirPods (2.ª gen.)",
        "1320" to "AirPods (3.ª gen.)",
        "1920" to "AirPods (4.ª gen.)",
        "1B20" to "AirPods (4.ª gen. ANC)",
        "0E20" to "AirPods Pro (1.ª gen.)",
        "1420" to "AirPods Pro (2.ª gen. Lightning)",
        "2420" to "AirPods Pro (2.ª gen. USB-C)",
        "0A20" to "AirPods Max"
    )

    fun parse(data: ByteArray): AirPodsStatus? {
        if (data.size < 27 || data[0].toInt() != 0x07) return null

        val hex = data.joinToString("") { "%02X".format(it) }
        val modelId = hex.substring(6, 10)
        val modelName = MODEL_MAP[modelId] ?: "AirPods ($modelId)"

        val statusByte = data[5].toInt() and 0xFF
        val isFlipped = (statusByte and 0x02) == 0

        val bat1 = ((data[6].toInt() and 0xF0) shr 4)
        val bat2 = (data[6].toInt() and 0x0F)
        val caseBatRaw = (data[7].toInt() and 0x0F)

        val chargeFlags = (data[7].toInt() and 0xF0) shr 4
        val isCaseCharging = (chargeFlags and 0x04) != 0
        val isCharge1 = (chargeFlags and 0x01) != 0
        val isCharge2 = (chargeFlags and 0x02) != 0

        fun toPercent(raw: Int): Int = if (raw in 0..10) raw * 10 else -1

        val leftBat = if (isFlipped) toPercent(bat1) else toPercent(bat2)
        val rightBat = if (isFlipped) toPercent(bat2) else toPercent(bat1)
        val leftChg = if (isFlipped) isCharge1 else isCharge2
        val rightChg = if (isFlipped) isCharge2 else isCharge1

        return AirPodsStatus(
            modelName = modelName,
            leftBattery = leftBat,
            rightBattery = rightBat,
            caseBattery = toPercent(caseBatRaw),
            isLeftCharging = leftChg,
            isRightCharging = rightChg,
            isCaseCharging = isCaseCharging,
            isFlipped = isFlipped
        )
    }
}
