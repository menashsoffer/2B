package com.menash.myself.feature.money.domain

import java.math.BigDecimal

/** How many charges had an energy price above [from] and up to [to]; null [from] is the lowest group, null [to] the highest. */
data class PriceGroup(val from: BigDecimal?, val to: BigDecimal?, val count: Int)

private val bounds = listOf("0.70", "1.00", "1.30", "1.60").map(::BigDecimal)

/** The price a charge counts as cheap up to: one shekel per kWh. */
val CHEAP_PER_KWH: BigDecimal = BigDecimal.ONE

/** Charges by the price of one kWh, cheapest group first. Free charges are in the first group. */
fun priceGroups(charges: List<CarCharge>): List<PriceGroup> {
    val edges = listOf(null) + bounds + null
    return edges.zipWithNext { from, to ->
        PriceGroup(from, to, charges.count { (from == null || it.pricePerKwh > from) && (to == null || it.pricePerKwh <= to) })
    }
}

fun cheapCharges(charges: List<CarCharge>): Int = charges.count { it.pricePerKwh <= CHEAP_PER_KWH }
