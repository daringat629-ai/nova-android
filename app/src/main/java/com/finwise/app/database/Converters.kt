package com.finwise.app.database

import androidx.room.TypeConverter
import java.math.BigDecimal

/** Деньги храним строкой BigDecimal — без потерь точности. */
class Converters {
    @TypeConverter fun fromBigDecimal(v: BigDecimal?): String? = v?.toPlainString()
    @TypeConverter fun toBigDecimal(v: String?): BigDecimal? = v?.let { BigDecimal(it) }
}
