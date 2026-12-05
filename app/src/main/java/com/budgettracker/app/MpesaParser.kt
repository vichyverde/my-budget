package com.budgettracker.app

import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToLong

enum class MKind { RECEIVED, SENT, PAYBILL, PAID, WITHDRAW, AIRTIME, FULIZA_DRAW, FULIZA_REPAY }

data class Parsed(
    val code: String,
    val kind: MKind,
    val party: String,
    val amountCents: Long,
    val feeCents: Long,
    val dateMillis: Long?
)

/** Turns one M-Pesa SMS into a [Parsed] record, or null if it is not a money-movement message. */
object MpesaParser {
    private const val N = """([\d,]+(?:\.\d{1,2})?)"""

    private val CODE = Regex("""^\s*([A-Z0-9]{10})\s+[Cc]onfirmed""")
    private val RECEIVED = Regex("""(?i)received\s+Ksh\s?${N}\s+from\s+(.+?)(?:\s+[\d*]{7,14})?\s+on\s+\d""")
    private val SENT = Regex("""(?i)Ksh\s?${N}\s+sent to\s+(.+?)(?:\s+for account\s+(\S+))?(?:\s+[\d*]{7,14})?\s+on\s+\d""")
    private val PAID = Regex("""(?i)Ksh\s?${N}\s+paid to\s+(.+?)\.?\s+on\s+\d""")
    private val WITHDRAW = Regex("""(?i)Withdraw\s+Ksh\s?${N}\s+from\s+(.+?)\s+New M-PESA""")
    private val AIRTIME = Regex("""(?i)bought\s+Ksh\s?${N}\s+of\s+(airtime|data)""")
    private val FULIZA_DRAW = Regex("""(?i)Fuliza M-PESA amount is Ksh\s?${N}""")
    private val FULIZA_REPAY = Regex("""(?i)Ksh\s?${N}\s+from your M-PESA has been used to""")
    private val DATE = Regex("""(?i)on\s+(\d{1,2})/(\d{1,2})/(\d{2,4})\s+at\s+(\d{1,2}):(\d{2})\s*([AP]M)""")
    private val FEE = Regex("""(?i)Transaction cost,?\s*Ksh\s?${N}""")

    fun parse(body: String, smsMillis: Long): Parsed? {
        val text = body.replace(Regex("\\s+"), " ").trim()
        val code = CODE.find(text)?.groupValues?.get(1) ?: return null
        val fee = FEE.find(text)?.groupValues?.get(1)?.let { cents(it) } ?: 0L
        val date = parseDate(text) ?: smsMillis

        if (text.contains("fuliza", ignoreCase = true)) {
            FULIZA_REPAY.find(text)?.let {
                return Parsed(code, MKind.FULIZA_REPAY, "Fuliza", cents(it.groupValues[1]), 0, date)
            }
            FULIZA_DRAW.find(text)?.let {
                return Parsed(code, MKind.FULIZA_DRAW, "Fuliza", cents(it.groupValues[1]), 0, date)
            }
        }
        RECEIVED.find(text)?.let {
            return Parsed(code, MKind.RECEIVED, clean(it.groupValues[2]), cents(it.groupValues[1]), 0, date)
        }
        SENT.find(text)?.let {
            val kind = if (it.groupValues[3].isNotEmpty()) MKind.PAYBILL else MKind.SENT
            return Parsed(code, kind, clean(it.groupValues[2]), cents(it.groupValues[1]), fee, date)
        }
        PAID.find(text)?.let {
            return Parsed(code, MKind.PAID, clean(it.groupValues[2]), cents(it.groupValues[1]), fee, date)
        }
        WITHDRAW.find(text)?.let {
            return Parsed(code, MKind.WITHDRAW, clean(it.groupValues[2]), cents(it.groupValues[1]), fee, date)
        }
        AIRTIME.find(text)?.let {
            return Parsed(code, MKind.AIRTIME, "Safaricom " + it.groupValues[2], cents(it.groupValues[1]), fee, date)
        }
        return null
    }

    private fun clean(s: String) = s.trim().trimEnd('.', ',').trim()

    private fun cents(s: String): Long = (s.replace(",", "").toDouble() * 100).roundToLong()

    private fun parseDate(text: String): Long? {
        val m = DATE.find(text) ?: return null
        val (d, mo, y, h, mi, ap) = m.destructured
        var year = y.toInt()
        if (year < 100) year += 2000
        var hour = h.toInt() % 12
        if (ap.equals("PM", ignoreCase = true)) hour += 12
        return try {
            LocalDateTime.of(year, mo.toInt(), d.toInt(), hour, mi.toInt())
                .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        } catch (e: Exception) {
            null
        }
    }
}
