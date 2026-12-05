package com.budgettracker.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Captures new M-Pesa messages the moment they arrive. */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (msgs.isNullOrEmpty()) return
        val from = msgs[0].originatingAddress ?: return
        if (!from.equals("MPESA", ignoreCase = true)) return
        val body = msgs.joinToString("") { it.messageBody ?: "" }
        val time = msgs[0].timestampMillis

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = AppDb.get(context).dao()
                SmsImporter.save(dao, body, time, dao.rules())
            } finally {
                pending.finish()
            }
        }
    }
}
