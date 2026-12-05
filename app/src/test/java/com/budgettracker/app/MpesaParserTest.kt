package com.budgettracker.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MpesaParserTest {
    @Test fun received() {
        val p = MpesaParser.parse("SBK1ABC2DE Confirmed. You have received Ksh1,500.00 from JOHN DOE 0712345678 on 5/12/26 at 2:30 PM. New M-PESA balance is Ksh3,200.00.", 0)!!
        assertEquals(MKind.RECEIVED, p.kind); assertEquals(150000L, p.amountCents); assertEquals("JOHN DOE", p.party)
    }
    @Test fun sentWithFee() {
        val p = MpesaParser.parse("SBK1ABC2DG Confirmed. Ksh500.00 sent to JANE DOE 0722123456 on 5/12/26 at 2:30 PM. New M-PESA balance is Ksh2,700.00. Transaction cost, Ksh7.00.", 0)!!
        assertEquals(MKind.SENT, p.kind); assertEquals(50000L, p.amountCents); assertEquals(700L, p.feeCents)
    }
    @Test fun paybill() {
        val p = MpesaParser.parse("SBK1ABC2DH Confirmed. Ksh2,000.00 sent to KENYA POWER for account 123456 on 5/12/26 at 2:30 PM New M-PESA balance is Ksh700.00.", 0)!!
        assertEquals(MKind.PAYBILL, p.kind); assertEquals("KENYA POWER", p.party)
        assertEquals(Section.EXPENSE to "Electricity", Categorizer.classify(p, emptyList()))
    }
    @Test fun till() {
        val p = MpesaParser.parse("SBK1ABC2DI Confirmed. Ksh350.00 paid to NAIVAS SUPERMARKET. on 5/12/26 at 2:30 PM.New M-PESA balance is Ksh350.00.", 0)!!
        assertEquals("NAIVAS SUPERMARKET", p.party)
        assertEquals(Section.EXPENSE to "Groceries", Categorizer.classify(p, emptyList()))
    }
    @Test fun fulizaRepay() {
        val p = MpesaParser.parse("SBK1ABC2DM Confirmed. Ksh 101.00 from your M-PESA has been used to fully pay your outstanding Fuliza M-PESA.", 0)!!
        assertEquals(Section.LOAN_PAYMENT to "Mobile Loan Repayment", Categorizer.classify(p, emptyList()))
    }
    @Test fun ignoresOtherMessages() {
        assertNull(MpesaParser.parse("Dear customer, your M-PESA PIN was changed.", 0))
    }
}
