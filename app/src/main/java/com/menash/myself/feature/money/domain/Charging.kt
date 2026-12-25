package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.YearMonth

/** Who wrote a charge: typed in the app, brought from the old spreadsheet, or written by Claude. */
enum class ChargeSource { APP, SHEET, CLAUDE }

/**
 * One charge of the electric car. [date] is null for charges from the old spreadsheet, which kept only the
 * year; it is never guessed. [order] keeps the entry order inside a day and among undated charges.
 */
data class CarCharge(
    val id: String,
    val year: Int,
    val date: LocalDate?,
    val order: Long,
    /** ₪ per kWh; prices such as 1.015 are not whole agorot, so this is not [Money]. */
    val pricePerKwh: BigDecimal,
    val kwh: BigDecimal,
    val parking: Money = Money.ZERO,
    val place: String = "",
    val source: ChargeSource = ChargeSource.APP,
) {
    init {
        requireId(id)
        require(date == null || date.year == year) { "Charge date is outside its year" }
        require(pricePerKwh.signum() >= 0 && kwh.signum() >= 0 && parking >= Money.ZERO) { "Negative charge" }
    }

    val energy: Money
        get() = Money(pricePerKwh.multiply(kwh).movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact())

    val total: Money get() = energy + parking
}

data class ChargeMonth(val month: YearMonth, val total: Money, val count: Int)

data class ChargeYear(
    val year: Int,
    /** Newest first; undated charges after the dated ones. */
    val charges: List<CarCharge>,
    val total: Money,
    val energy: Money,
    val parking: Money,
    val kwh: BigDecimal,
    /** Twelve months, only when the year has a dated charge. */
    val months: List<ChargeMonth>,
    val undated: Int,
) {
    /** What one kWh really cost, parking included. Null when nothing was charged. */
    val perKwh: BigDecimal?
        get() = if (kwh.signum() == 0) null else BigDecimal.valueOf(total.agorot, 2).divide(kwh, 2, RoundingMode.HALF_UP)

    val average: Money? get() = if (charges.isEmpty()) null else total / charges.size

    /** Electricity that cost nothing: a free charge still counts its kWh. */
    val freeKwh: BigDecimal
        get() = charges.filter { it.total.isZero() }.fold(BigDecimal.ZERO) { sum, charge -> sum + charge.kwh }
}

private val newestFirst = compareByDescending<CarCharge> { it.date ?: LocalDate.MIN }.thenByDescending { it.order }.thenBy { it.id }

/** One summary per year that has charges, newest year first. */
fun chargeYears(charges: List<CarCharge>): List<ChargeYear> =
    charges.groupBy { it.year }.toSortedMap(reverseOrder()).map { (year, all) ->
        val dated = all.filter { it.date != null }
        ChargeYear(
            year = year,
            charges = all.sortedWith(newestFirst),
            total = all.fold(Money.ZERO) { sum, charge -> sum + charge.total },
            energy = all.fold(Money.ZERO) { sum, charge -> sum + charge.energy },
            parking = all.fold(Money.ZERO) { sum, charge -> sum + charge.parking },
            kwh = all.fold(BigDecimal.ZERO) { sum, charge -> sum + charge.kwh },
            months = if (dated.isEmpty()) emptyList() else (1..12).map { number ->
                val month = YearMonth.of(year, number)
                val inMonth = dated.filter { YearMonth.from(it.date) == month }
                ChargeMonth(month, inMonth.fold(Money.ZERO) { sum, charge -> sum + charge.total }, inMonth.size)
            },
            undated = all.size - dated.size,
        )
    }
