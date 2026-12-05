package com.budgettracker.app

import android.content.Context
import android.provider.Telephony

object SmsImporter {
    data class Result(val scanned: Int, val added: Int, val duplicates: Int, val unrecognized: Int)

    /** 1 = saved, 0 = already saved, -1 = not a recognised money message. */
    suspend fun save(dao: TxnDao, body: String, smsMillis: Long, rules: List<UserRule>): Int {
        val p = MpesaParser.parse(body, smsMillis) ?: return -1
        val (section, category) = Categorizer.classify(p, rules)
        val id = dao.insert(
            Txn(
                code = p.code, kind = p.kind.name, section = section.name, category = category,
                party = p.party, amountCents = p.amountCents, feeCents = p.feeCents,
                dateMillis = p.dateMillis ?: smsMillis, source = "MPESA"
            )
        )
        return if (id == -1L) 0 else 1
    }

    suspend fun importInbox(ctx: Context, dao: TxnDao): Result {
        val rules = dao.rules()
        var scanned = 0; var added = 0; var dup = 0; var unknown = 0
        ctx.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.BODY, Telephony.Sms.DATE),
            "address LIKE ?", arrayOf("MPESA"), "date ASC"
        )?.use { c ->
            val bodyIdx = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
            while (c.moveToNext()) {
                scanned++
                when (save(dao, c.getString(bodyIdx) ?: "", c.getLong(dateIdx), rules)) {
                    1 -> added++
                    0 -> dup++
                    else -> unknown++
                }
            }
        }
        return Result(scanned, added, dup, unknown)
    }
}
