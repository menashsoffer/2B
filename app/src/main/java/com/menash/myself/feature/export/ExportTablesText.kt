package com.menash.myself.feature.export

import com.menash.myself.feature.hours.domain.DayType
import com.menash.myself.feature.learning.domain.LessonSource
import com.menash.myself.feature.money.domain.AccountEventKind
import com.menash.myself.feature.money.domain.AssetKind
import com.menash.myself.feature.money.domain.Currency
import com.menash.myself.feature.money.domain.Frequency
import com.menash.myself.feature.money.domain.FundKind
import com.menash.myself.feature.money.domain.TradeKind
import com.menash.myself.feature.money.importer.MonthLine
import com.menash.myself.feature.money.importer.RowStatus
import com.menash.myself.feature.money.importer.Source

/** Hebrew words the screens already show. Each mapping names the string resource it copies. */

// money_kind_income, money_kind_fixed, money_kind_subscription, money_kind_variable, money_kind_periodic
internal const val KIND_INCOME = "הכנסה"
internal const val KIND_FIXED = "הוצאה קבועה"
internal const val KIND_SUBSCRIPTION = "מנוי"
internal const val KIND_VARIABLE = "תקציב שוטף"
internal const val KIND_PERIODIC = "תקציב תקופתי"

// money_kind_saving, money_kind_asset, money_liability
internal const val KIND_SAVING = "חיסכון"
internal const val KIND_ASSET = "נכס"
internal const val KIND_LIABILITY = "התחייבות"

// money_monthly, money_yearly
internal fun frequencyWord(frequency: Frequency): String = when (frequency) {
    Frequency.MONTHLY -> "כל חודש" // money_monthly
    Frequency.YEARLY -> "פעם בשנה" // money_yearly
}

/** Rule 2 writes USD in the currency column. ILS uses the same code form. */
internal fun currencyCode(currency: Currency): String = when (currency) {
    Currency.ILS -> "ILS"
    Currency.USD -> "USD"
}

internal fun assetKindWord(kind: AssetKind): String = when (kind) {
    AssetKind.ASSET -> KIND_ASSET // money_kind_asset
    AssetKind.LIABILITY -> KIND_LIABILITY // money_liability
}

// pension_kind_pension, pension_kind_hishtalmut, pension_kind_gemel
internal fun fundKindWord(kind: FundKind): String = when (kind) {
    FundKind.PENSION -> "פנסיה" // pension_kind_pension
    FundKind.HISHTALMUT -> "השתלמות" // pension_kind_hishtalmut
    FundKind.GEMEL -> "גמל" // pension_kind_gemel
}

// import_source_hapoalim, import_source_onezero, import_source_max, import_source_cal
internal fun sourceWord(source: Source): String = when (source) {
    Source.HAPOALIM -> "בנק הפועלים" // import_source_hapoalim
    Source.ONE_ZERO -> "וואן זירו" // import_source_onezero
    Source.MAX -> "מקס" // import_source_max
    Source.CAL -> "כאל" // import_source_cal
}

// hours_type_work, hours_type_vacation, hours_type_sick, hours_type_learning, hours_type_choice, hours_type_absent
internal fun dayTypeWord(type: DayType): String = when (type) {
    DayType.WORK -> "עבודה" // hours_type_work
    DayType.VACATION -> "חופש" // hours_type_vacation
    DayType.SICK -> "מחלה" // hours_type_sick
    DayType.LEARNING -> "השתלמות" // hours_type_learning
    DayType.CHOICE -> "יום בחירה" // hours_type_choice
    DayType.ABSENT -> "היעדרות" // hours_type_absent
}

// learning_source_instinct, learning_source_claude, learning_source_self
internal fun lessonSourceWord(source: LessonSource): String = when (source) {
    LessonSource.INSTINCT -> "אינסטינקט" // learning_source_instinct
    LessonSource.CLAUDE -> "Claude" // learning_source_claude
    LessonSource.SELF -> "מצאתי לבד" // learning_source_self
}

// tx_pending, tx_waiting_fx, tx_income_line, tx_not_counted
internal fun lineStateWord(line: MonthLine): String? = when {
    line.pending -> "ממתינה לחיוב" // tx_pending
    line.row.status == RowStatus.WAITING_FX -> "מחכה לשער" // tx_waiting_fx
    line.income -> "הכנסה" // tx_income_line
    line.counted -> null
    else -> "לא נספר בתקציב" // tx_not_counted
}

internal fun yesNo(value: Boolean): String = if (value) "כן" else "לא"

// The investments screen does not name these enums. Short words chosen for the export.
internal fun tradeKindWord(kind: TradeKind): String = when (kind) {
    TradeKind.TRADING -> "מסחר"
    TradeKind.LONG_TERM -> "לטווח ארוך"
}

internal fun accountEventKindWord(kind: AccountEventKind): String = when (kind) {
    AccountEventKind.SUBSCRIPTION_FEE -> "דמי מנוי"
    AccountEventKind.FEE_REFUND -> "החזר עמלה"
    AccountEventKind.INTEREST -> "ריבית"
    AccountEventKind.DIVIDEND -> "דיבידנד"
    AccountEventKind.DIVIDEND_TAX -> "מס דיבידנד"
    AccountEventKind.TAX_CREDIT -> "זיכוי מס"
    AccountEventKind.TRADE_TAX -> "מס עסקה"
}
