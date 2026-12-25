package com.menash.myself.feature.money.data

import com.menash.myself.core.domain.model.Money
import com.menash.myself.feature.money.domain.CarCharge
import com.menash.myself.feature.money.domain.ChargeSource
import java.math.BigDecimal
import java.time.LocalDate

/** charges/{id}: decimals are plain text ("1.02", "55.671") so nothing is rounded on the way. */
internal object ChargeDocuments {
    fun encode(charge: CarCharge): Map<String, Any> = buildMap {
        put("year", charge.year.toLong())
        charge.date?.let { put("date", it.toString()) }
        put("order", charge.order)
        put("pricePerKwh", charge.pricePerKwh.toPlainString())
        put("kwh", charge.kwh.toPlainString())
        put("parking", charge.parking.agorot)
        put("place", charge.place)
        put("source", charge.source.name)
    }

    fun charge(id: String, doc: MoneyDoc): CarCharge = CarCharge(
        id = id,
        year = doc.int("year"),
        date = doc.stringOrNull("date")?.let(LocalDate::parse),
        order = doc.long("order"),
        pricePerKwh = BigDecimal(doc.string("pricePerKwh")),
        kwh = BigDecimal(doc.string("kwh")),
        parking = Money(doc.longOrNull("parking") ?: 0),
        place = doc.stringOrNull("place").orEmpty(),
        source = doc.enumOrNull("source", ChargeSource.entries) ?: ChargeSource.APP,
    )
}
