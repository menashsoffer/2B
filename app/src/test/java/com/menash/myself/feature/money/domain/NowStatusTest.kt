package com.menash.myself.feature.money.domain

import com.menash.myself.core.domain.model.Money
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NowStatusTest {
    private val day = LocalDate.of(2026, 3, 10)
    private val older = LocalDate.of(2026, 3, 1)

    private fun account(
        id: String,
        name: String = id,
        balance: Long,
        asOf: LocalDate = day,
        creditLine: Long = 0,
        overdraftRate: String = "0",
        creditRate: String = "0",
    ) = BankAccount(
        id, name, Money(balance), asOf, Money(creditLine), BigDecimal(overdraftRate), BigDecimal(creditRate),
    )

    private fun debt(
        id: String,
        creditor: String = id,
        balance: Long,
        rate: String = "12",
    ) = Debt(id, creditor, Money(balance), day, BigDecimal(rate), 6, Money(1000))

    private fun status(
        accounts: List<BankAccount>,
        debts: List<Debt> = emptyList(),
        incomeLeft: Money? = Money(10_000),
        outLeft: Money? = Money(4_000),
    ) = nowStatus(accounts, debts, incomeLeft, outLeft)!!

    @Test fun monthlyInterestRoundsOnceHalfUpFromAgorot() {
        // 10_000 agorot × 12% / 100 / 12 = 100 agorot exactly.
        val line = status(listOf(account("a", balance = -10_000, overdraftRate = "12"))).rates.single()
        assertEquals(Money(100), line.monthly)
        assertEquals(Money(10_000), line.balance)
        assertEquals(BigDecimal("12"), line.annualPercent)
        // 1 agora × 12% / 1200 = 0.01 → 0 after one HALF_UP to agora.
        assertEquals(Money.ZERO, status(listOf(account("tiny", balance = -1, overdraftRate = "12"))).rates.single().monthly)
    }

    @Test fun roundingAtExactlyHalfAnAgoraGoesUp() {
        // 600 × 1 / 100 / 12 = 0.5 agora → 1.
        val overdraft = status(listOf(account("half", balance = -600, overdraftRate = "1"))).rates.single()
        assertEquals(Money(1), overdraft.monthly)
        val credit = status(listOf(account("earn", balance = 600, creditRate = "1"))).rates.single()
        assertEquals(Money(-1), credit.monthly)
        val owed = status(listOf(account("keep", balance = 1)), listOf(debt("d", balance = 600, rate = "1")))
        assertEquals(Money(1), owed.rates.single { it.source == RateSource.DEBT }.monthly)
    }

    @Test fun overdraftIsACostCreditBalanceIsEarnedZeroAccountHasNoLine() {
        val overdraft = status(listOf(account("minus", "מינוס", balance = -12_000, overdraftRate = "12"))).rates.single()
        assertEquals(RateSource.OVERDRAFT, overdraft.source)
        assertEquals(Money(120), overdraft.monthly)
        assertTrue(overdraft.monthly > Money.ZERO)

        val credit = status(listOf(account("plus", "זכות", balance = 12_000, creditRate = "12"))).rates.single()
        assertEquals(RateSource.CREDIT_BALANCE, credit.source)
        assertEquals(Money(-120), credit.monthly)
        assertTrue(credit.monthly < Money.ZERO)

        assertTrue(status(listOf(account("zero", balance = 0, overdraftRate = "12", creditRate = "12"))).rates.isEmpty())
        assertTrue(status(listOf(account("plain", balance = 5_000, creditRate = "0"))).rates.isEmpty())
    }

    @Test fun zeroPercentOverdraftStillAppearsWithMonthlyZero() {
        val line = status(listOf(account("free-minus", balance = -8_000, overdraftRate = "0"))).rates.single()
        assertEquals(RateSource.OVERDRAFT, line.source)
        assertEquals(Money(8_000), line.balance)
        assertEquals(Money.ZERO, line.monthly)
        assertEquals(BigDecimal.ZERO, line.annualPercent)
    }

    @Test fun debtWithPositiveBalanceUsesCreditorName() {
        val result = status(
            listOf(account("acc", balance = 1)),
            listOf(debt("loan", creditor = "דנה", balance = 12_000, rate = "12"), debt("paid", balance = 0, rate = "12")),
        )
        val line = result.rates.single()
        assertEquals(RateSource.DEBT, line.source)
        assertEquals("loan", line.id)
        assertEquals("דנה", line.name)
        assertEquals(Money(12_000), line.balance)
        assertEquals(Money(120), line.monthly)
    }

    @Test fun negativeIncomeLeftOrOutLeftIsRejected() {
        val accounts = listOf(account("a", balance = 100))
        assertThrows(IllegalArgumentException::class.java) {
            nowStatus(accounts, emptyList(), Money(-1), Money.ZERO)
        }
        assertThrows(IllegalArgumentException::class.java) {
            nowStatus(accounts, emptyList(), Money.ZERO, Money(-1))
        }
        val ok = status(accounts, incomeLeft = Money.ZERO, outLeft = Money.ZERO)
        assertEquals(Money(100), ok.expectedEnd)
    }

    @Test fun twoAccountsOnePositiveOneNegative() {
        val result = status(
            listOf(
                account("plus", "חיוב", balance = 20_000, asOf = day, creditLine = 5_000, creditRate = "6"),
                account("minus", "חובה", balance = -8_000, asOf = older, creditLine = 10_000, overdraftRate = "12"),
            ),
        )
        assertEquals(Money(12_000), result.balance)
        assertEquals(older, result.oldestAsOf)
        assertEquals(Money(8_000), result.overdraft)
        // plus: full 5_000; minus: 10_000 + (-8_000) = 2_000.
        assertEquals(Money(7_000), result.creditLeft)
        assertTrue(result.overLimit.isEmpty())
        assertEquals(listOf(RateSource.OVERDRAFT, RateSource.CREDIT_BALANCE), result.rates.map { it.source })
        assertEquals(Money(80), result.rates[0].monthly)
        assertEquals(Money(-100), result.rates[1].monthly)
        assertEquals(Money(-20), result.monthlyInterest)
        assertEquals(Money(18_000), result.expectedEnd)
    }

    @Test fun overLimitWhenOverdraftExceedsCreditLine() {
        val result = status(listOf(account("deep", balance = -15_000, creditLine = 10_000, overdraftRate = "10")))
        assertEquals(listOf("deep"), result.overLimit)
        assertEquals(Money(15_000), result.overdraft)
        assertEquals(Money.ZERO, result.creditLeft)
    }

    @Test fun noCreditLineMeansZeroCreditLeftAndOverLimitOnAnyOverdraft() {
        val result = status(listOf(account("bare", balance = -100, creditLine = 0, overdraftRate = "8")))
        assertEquals(Money.ZERO, result.creditLeft)
        assertEquals(listOf("bare"), result.overLimit)
        val funded = status(listOf(account("cash", balance = 500, creditLine = 0)))
        assertEquals(Money.ZERO, funded.creditLeft)
        assertTrue(funded.overLimit.isEmpty())
    }

    @Test fun emptyAccountsReturnNullEvenWhenDebtsExist() {
        assertNull(nowStatus(emptyList(), listOf(debt("d", balance = 1000)), Money(1), Money(1)))
        assertNull(nowStatus(emptyList(), emptyList(), null, null))
    }

    @Test fun rateTiesBreakByName() {
        val result = status(
            listOf(
                account("z", "זהב", balance = -12_000, overdraftRate = "12"),
                account("a", "אלון", balance = -12_000, overdraftRate = "12"),
            ),
        )
        assertEquals(listOf("אלון", "זהב"), result.rates.map { it.name })
        assertEquals(listOf(Money(120), Money(120)), result.rates.map { it.monthly })
    }

    @Test fun overLimitKeepsInputOrder() {
        val result = status(
            listOf(
                account("second", balance = -300, creditLine = 100),
                account("ok", balance = -50, creditLine = 100),
                account("first", balance = -400, creditLine = 0),
            ),
        )
        assertEquals(listOf("second", "first"), result.overLimit)
    }

    @Test fun expectedEndIsNullWhenEitherInputIsNull() {
        val accounts = listOf(account("a", balance = 1_000))
        assertNull(nowStatus(accounts, emptyList(), null, Money(10))!!.expectedEnd)
        assertNull(nowStatus(accounts, emptyList(), Money(10), null)!!.expectedEnd)
        assertNull(nowStatus(accounts, emptyList(), null, null)!!.expectedEnd)
        assertEquals(Money(1_050), nowStatus(accounts, emptyList(), Money(100), Money(50))!!.expectedEnd)
    }

    @Test fun overflowThrowsArithmeticException() {
        assertThrows(ArithmeticException::class.java) {
            nowStatus(
                listOf(account("a", balance = Long.MAX_VALUE), account("b", balance = 1)),
                emptyList(), null, null,
            )
        }
        assertThrows(ArithmeticException::class.java) {
            nowStatus(
                listOf(account("deep", balance = Long.MIN_VALUE, creditLine = 0)),
                emptyList(), null, null,
            )
        }
        assertThrows(ArithmeticException::class.java) {
            nowStatus(
                listOf(account("a", balance = Long.MAX_VALUE)),
                emptyList(), Money(1), Money.ZERO,
            )
        }
        assertThrows(ArithmeticException::class.java) {
            nowStatus(
                listOf(
                    account("a", balance = -Long.MAX_VALUE, creditLine = 0),
                    account("b", balance = -2, creditLine = 0),
                ),
                emptyList(), null, null,
            )
        }
    }

    @Test fun ratesAreSortedMostExpensiveFirst() {
        val result = status(
            listOf(
                account("cheap", "זול", balance = -12_000, overdraftRate = "6"),
                account("earn", "רווח", balance = 12_000, creditRate = "12"),
            ),
            listOf(debt("loan", creditor = "יקר", balance = 24_000, rate = "12")),
        )
        assertEquals(listOf("יקר", "זול", "רווח"), result.rates.map { it.name })
        assertEquals(listOf(Money(240), Money(60), Money(-120)), result.rates.map { it.monthly })
        assertEquals(Money(180), result.monthlyInterest)
    }
}
