package com.menash.myself.feature.money

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.ChargeSource
import java.math.BigDecimal
import java.time.LocalDate

/** The charge sheet as typed. [year] is kept for a charge that has no date. */
data class ChargeDraft(
    val id: String? = null,
    val year: Int,
    val date: LocalDate?,
    val order: Long? = null,
    val price: String = "",
    val kwh: String = "",
    val parking: String = "",
    val place: String = "",
)

fun chargeDraftOf(charge: CarCharge) = ChargeDraft(
    id = charge.id,
    year = charge.year,
    date = charge.date,
    order = charge.order,
    price = charge.pricePerKwh.plain(),
    kwh = charge.kwh.plain(),
    parking = if (charge.parking.isZero()) "" else amountText(charge.parking),
    place = charge.place,
)

private fun BigDecimal.plain(): String = if (signum() == 0) "0" else stripTrailingZeros().toPlainString()

/** Limits of the stored text (firestore.rules): below 10,000 with up to 6 decimals. */
internal fun parseDecimal(text: String): BigDecimal? =
    text.trim().replace("₪", "").trim().toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 && it < BigDecimal(10_000) }
        ?.let { if (it.scale() > 6) it.setScale(6, java.math.RoundingMode.HALF_UP) else it }

/**
 * Null while the draft is not a charge yet: kWh above zero, a price (0 is a free charge) and a readable parking
 * cost, where empty means none. An edit by hand makes the charge the user's own, so [ChargeSource] becomes APP.
 */
fun buildCharge(draft: ChargeDraft, newId: () -> String, newOrder: () -> Long): CarCharge? {
    val kwh = parseDecimal(draft.kwh)?.takeIf { it.signum() > 0 } ?: return null
    val price = parseDecimal(draft.price) ?: return null
    val parking = if (draft.parking.isBlank()) Money.ZERO else parseAmount(draft.parking) ?: return null
    return CarCharge(
        id = draft.id ?: newId(),
        year = draft.date?.year ?: draft.year,
        date = draft.date,
        order = draft.order ?: newOrder(),
        pricePerKwh = price,
        kwh = kwh,
        parking = parking,
        place = draft.place.trim().take(100),
        source = ChargeSource.APP,
    )
}

/** What the sheet shows under the fields while typing; null until it can be calculated. */
fun chargePreview(draft: ChargeDraft): Money? = buildCharge(draft, { "preview" }, { 0 })?.total

/** The last places charged at, most recent first, for one-tap filling with their last price. */
data class ChargePlace(val name: String, val price: String)

fun recentPlaces(charges: List<CarCharge>, limit: Int = 4): List<ChargePlace> =
    charges.filter { it.place.isNotBlank() }
        .sortedWith(compareByDescending<CarCharge> { it.date ?: LocalDate.MIN }.thenByDescending { it.order })
        .distinctBy { it.place }
        .take(limit)
        .map { ChargePlace(it.place, chargeDraftOf(it).price) }
