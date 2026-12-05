package com.budgettracker.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = AppDb.get(app).dao()

    val month = MutableStateFlow(YearMonth.now())
    val year = MutableStateFlow(YearMonth.now().year)
    val status = MutableStateFlow("")

    val monthTxns: StateFlow<List<Txn>> = month
        .flatMapLatest { ym -> dao.between(startOf(ym), startOf(ym.plusMonths(1))) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTxns: StateFlow<List<Txn>> = dao.all()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun startOf(ym: YearMonth): Long =
        ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    fun save(t: Txn) {
        viewModelScope.launch(Dispatchers.IO) {
            if (t.id == 0L) dao.insert(t) else dao.update(t)
        }
    }

    fun delete(t: Txn) {
        viewModelScope.launch(Dispatchers.IO) { dao.delete(t) }
    }

    /** Remember "everything from this party goes in this category" and apply it to past transactions. */
    fun recategorizeParty(party: String, section: Section, category: String) {
        if (party.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertRule(UserRule(party.trim().uppercase(), section.name, category))
            dao.recategorizeParty(party.trim(), section.name, category)
        }
    }

    fun importInbox() {
        viewModelScope.launch(Dispatchers.IO) {
            status.value = "Importing…"
            status.value = try {
                val r = SmsImporter.importInbox(getApplication(), dao)
                "Scanned ${r.scanned} M-Pesa messages: ${r.added} new, ${r.duplicates} already saved, " +
                    "${r.unrecognized} not recognised (balance checks, reversals, etc.)."
            } catch (e: SecurityException) {
                "Permission needed – tap “Allow SMS access” first."
            } catch (e: Exception) {
                "Import failed: ${e.message}"
            }
        }
    }
}
