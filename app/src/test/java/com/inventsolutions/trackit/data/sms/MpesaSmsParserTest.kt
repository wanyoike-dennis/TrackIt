package com.inventsolutions.trackit.data.sms

import com.inventsolutions.trackit.data.local.MoneyTransaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.TimeZone

class MpesaSmsParserTest {
    private val kenyaTime = TimeZone.getTimeZone("Africa/Nairobi")

    @Test
    fun parsesMoneySentAndIgnoresTransactionCostAndBalance() {
        val result = MpesaSmsParser.parse(
            "UKAMF0YJDM Confirmed. Ksh120.00 sent to Peter  Kirumbu on 10/11/26 at 6:52 AM. " +
                "New M-PESA balance is Ksh0.00. Transaction cost, Ksh5.00. " +
                "Amount you can transact within the day is 499,880.00.",
            kenyaTime
        )

        assertNotNull(result)
        assertEquals("UKAMF0YJDM", result!!.reference)
        assertEquals(MoneyTransaction.EXPENSE, result.type)
        assertEquals(12_000L, result.amountMinor)
        assertEquals("Sent to Peter Kirumbu", result.description)
    }

    @Test
    fun parsesMoneyReceived() {
        val result = MpesaSmsParser.parse(
            "UK9A81I2UH Confirmed.You have received Ksh30.00 from SALOME  NUNGARI 0726***006 " +
                "on 9/11/26 at 11:30 AM New M-PESA balance is Ksh30.00.",
            kenyaTime
        )

        assertNotNull(result)
        assertEquals(MoneyTransaction.INCOME, result!!.type)
        assertEquals(3_000L, result.amountMinor)
        assertEquals("Received from SALOME NUNGARI", result.description)
    }

    @Test
    fun parsesMerchantPayment() {
        val result = MpesaSmsParser.parse(
            "UKAMF0YWDR Confirmed. Ksh20.00 paid to KIDERO SHOP. on 10/11/26 at 7:58 AM." +
                "New M-PESA balance is Ksh0.00. Transaction cost, Ksh0.00.",
            kenyaTime
        )

        assertNotNull(result)
        assertEquals(MoneyTransaction.EXPENSE, result!!.type)
        assertEquals(2_000L, result.amountMinor)
        assertEquals("Paid to KIDERO SHOP", result.description)
    }

    @Test
    fun parsesAirtimePurchaseAndIgnoresBalanceFeesAndDailyLimit() {
        val result = MpesaSmsParser.parse(
            "UKAMF0Z6GP confirmed.You bought Ksh5.00 of airtime on 10/11/26 at 10:02 AM." +
                "New M-PESA balance is Ksh0.00. Transaction cost, Ksh0.00. " +
                "Amount you can transact within the day is 499,855.00. See all your balances now https://saf.cx/3wAmy-",
            kenyaTime
        )

        assertNotNull(result)
        assertEquals("UKAMF0Z6GP", result!!.reference)
        assertEquals(MoneyTransaction.EXPENSE, result.type)
        assertEquals(500L, result.amountMinor)
        assertEquals("Airtime purchase", result.description)
        assertEquals("Airtime", result.counterparty)
    }

    @Test
    fun parsesFourDigitYearMpesaPayBillConfirmationWithTrailingReference() {
        val result = MpesaSmsParser.parse(
            "Ksh 10.00 sent to KCB Pay Bill 522522 for account 120***0929 DENNIS NJOROGE WANYOIKE " +
                "has been received on 07/11/2026 at 07:25 AM. M-PESA ref UK7MF0L01F. " +
                "To reverse this transaction, SMS this message to 16120.",
            kenyaTime
        )
        assertNotNull(result)
        assertEquals("UK7MF0L01F", result!!.reference)
        assertEquals(MoneyTransaction.EXPENSE, result.type)
        assertEquals(1_000L, result.amountMinor)
        assertEquals("Sent to KCB Pay Bill 522522 for account 120***0929 DENNIS NJOROGE WANYOIKE", result.description)
    }

    @Test
    fun normalMpesaConfirmationIsNotParsedAsFulizaDebt() {
        val message = "UKAMF0YJDM Confirmed. Ksh120.00 paid to KIDERO SHOP. " +
            "on 10/11/26 at 7:58 AM. New M-PESA balance is Ksh0.00."

        assertNotNull(MpesaSmsParser.parse(message, kenyaTime))
        assertNull(FulizaSmsParser.parse(message, timeZone = kenyaTime))
    }

    @Test
    fun rejectsMessagesWithoutSupportedConfirmationFormat() {
        assertNull(MpesaSmsParser.parse("Your M-PESA balance is Ksh500.00", kenyaTime))
    }
}
