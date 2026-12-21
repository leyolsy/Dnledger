package com.dnledger.dnledger.domain.model

import kotlin.math.abs

data class PaiseBalance(
    val paise: Int,
) {
    val isNegative: Boolean
        get() = paise < 0

    val isZero: Boolean
        get() = paise == 0

    val absPaise: Int
        get() = abs(paise)
}
