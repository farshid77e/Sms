package com.smsnova.messenger.util


object BankingClassifier {
    private val bankKeywords = listOf(
        "balance", "transaction", "debit", "credit", "account", "withdrawal", "deposit",
        "بانک", "موجودی", "تراکنش", "کارت", "حساب", "واریز", "برداشت", "رمز",
        "otp", "code", "password",
    )
    private val bankSenders = listOf(
        "bank", "bk", "axis", "hdfc", "sbi", "icici", "kotak", "pnb", "bob",
    )

    fun isBanking(address: String, body: String): Boolean {
        val lowerAddr = address.lowercase()
        val lowerBody = body.lowercase()
        if (bankSenders.any { lowerAddr.contains(it) }) return true
        val count = bankKeywords.count { lowerBody.contains(it) }
        return count >= 2
    }
}