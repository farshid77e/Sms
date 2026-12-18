package com.smsnova.messenger

import com.smsnova.messenger.bank.BankMessageParser
import com.smsnova.messenger.bank.Direction
import org.junit.Assert.assertEquals
import org.junit.Test

class BankMessageParserTest {
    data class Case(val input: String, val dir: Direction, val amount: Long?, val balance: Long? = null, val card: String? = null, val currency: String? = null, val merchant: String? = null)

    @Test
    fun corpus() {
        val cases = listOf(
            Case("بانک ملی\nبرداشت:2,000,000\nمانده:15,320,400\n1405/09/16-13:04", Direction.DEBIT, 2000000, 15320400),
            Case("برداشت:۲,۰۰۰,۰۰۰", Direction.DEBIT, 2000000),
            Case("-2000000\nمانده: 3,500,000 ریال\nکارت 6037****1234", Direction.DEBIT, 2000000, 3500000, "1234"),
            Case("2,000,000-", Direction.DEBIT, 2000000),
            Case("واریز 1,500,000 ریال به حساب شما\nمانده 4,100,000", Direction.CREDIT, 1500000, 4100000),
            Case("+1,500,000\nمانده: 4,100,000", Direction.CREDIT, 1500000, 4100000),
            Case("خرید 450,000 ریال از فروشگاه X\nموجودی: 2,900,000", Direction.DEBIT, 450000, 2900000, merchant = "X"),
            Case("انتقال از کارت 6037****1234 مبلغ 800,000 ریال", Direction.DEBIT, 800000),
            Case("پرداخت قبض 350,000 ریال موفق", Direction.DEBIT, 350000),
            Case("کارمزد 3,000 ریال", Direction.DEBIT, 3000),
            Case("مبلغ 250,000 تومان برداشت شد", Direction.DEBIT, 250000, currency = "تومان"),
            Case("سود سپرده 120,000 ریال واریز شد", Direction.CREDIT, 120000),
            Case("مانده حساب: 3,000,000", Direction.INFO, null, 3000000),
        )
        for (c in cases) {
            val tx = BankMessageParser.parse(c.input)
            assertEquals(c.input, c.dir, tx?.direction)
            assertEquals(c.input, c.amount, tx?.amount)
            if (c.balance != null) assertEquals(c.input, c.balance, tx?.balance)
            if (c.card != null) assertEquals(c.input, c.card, tx?.card)
            if (c.currency != null) assertEquals(c.input, c.currency, tx?.currency)
            if (c.merchant != null) assertEquals(c.input, c.merchant, tx?.merchant)
        }
    }
}
