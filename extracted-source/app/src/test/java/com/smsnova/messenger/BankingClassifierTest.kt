package com.smsnova.messenger

import com.smsnova.messenger.util.BankingClassifier
import org.junit.Assert.assertTrue
import org.junit.Test

class BankingClassifierTest {
    @Test
    fun detectsBanking() {
        assertTrue(BankingClassifier.isBanking("HDFC", "Your account balance is 1000. Transaction debit."))
    }
}