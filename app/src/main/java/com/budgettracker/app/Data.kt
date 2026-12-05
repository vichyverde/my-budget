package com.budgettracker.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

enum class Section(val label: String) {
    INCOME("Income"),
    EXPENSE("Basic Expenses"),
    LOAN_IN("Loans Received"),
    LOAN_PAYMENT("Loan Payments")
}

val CATEGORIES: Map<Section, List<String>> = mapOf(
    Section.INCOME to listOf("Salary", "Side Income / Business", "Other Income"),
    Section.EXPENSE to listOf(
        "Rent", "Groceries", "Electricity", "Water", "Internet", "Transport", "Airtime & Data",
        "School Fees", "Health / Insurance", "Dining Out", "Entertainment", "Clothing",
        "Cash Withdrawal", "Transfers to People", "Other"
    ),
    Section.LOAN_IN to listOf("Bank Loan", "Sacco Loan", "Mobile Loan", "Mobile Loan (Fuliza)", "Other Loan"),
    Section.LOAN_PAYMENT to listOf(
        "Bank Loan Repayment", "Sacco Loan Repayment", "Mobile Loan Repayment", "Other Loan Repayment"
    )
)

@Entity(tableName = "txn", indices = [Index(value = ["code", "kind"], unique = true)])
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String? = null,          // M-Pesa transaction code (null for manual entries)
    val kind: String = "MANUAL",
    val section: String,               // Section.name
    val category: String,
    val party: String = "",
    val amountCents: Long,
    val feeCents: Long = 0,
    val dateMillis: Long,
    val source: String = "MANUAL"      // MPESA or MANUAL
)

@Entity(tableName = "user_rule")
data class UserRule(
    @PrimaryKey val keyword: String,   // upper-case text to look for in the other party's name
    val section: String,
    val category: String
)

@Dao
interface TxnDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(t: Txn): Long

    @Update
    suspend fun update(t: Txn)

    @Delete
    suspend fun delete(t: Txn)

    @Query("SELECT * FROM txn WHERE dateMillis >= :from AND dateMillis < :to ORDER BY dateMillis DESC")
    fun between(from: Long, to: Long): Flow<List<Txn>>

    @Query("SELECT * FROM txn ORDER BY dateMillis DESC")
    fun all(): Flow<List<Txn>>

    @Query("SELECT * FROM user_rule")
    suspend fun rules(): List<UserRule>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRule(r: UserRule)

    @Query("UPDATE txn SET section = :section, category = :category WHERE UPPER(party) = UPPER(:party)")
    suspend fun recategorizeParty(party: String, section: String, category: String)
}

@Database(entities = [Txn::class, UserRule::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun dao(): TxnDao

    companion object {
        @Volatile private var instance: AppDb? = null
        fun get(ctx: Context): AppDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(ctx.applicationContext, AppDb::class.java, "budget.db")
                .build().also { instance = it }
        }
    }
}

// ---------- totals ----------
/** Amount that counts toward totals: money out includes the M-Pesa transaction cost. */
fun Txn.effective(): Long =
    if (section == Section.INCOME.name || section == Section.LOAN_IN.name) amountCents else amountCents + feeCents

data class Totals(val income: Long, val loanIn: Long, val expenses: Long, val loanPay: Long) {
    val moneyIn: Long get() = income + loanIn
    val spent: Long get() = expenses + loanPay
    val remaining: Long get() = moneyIn - spent
}

fun List<Txn>.totals(): Totals {
    var i = 0L; var l = 0L; var e = 0L; var p = 0L
    for (t in this) when (t.section) {
        Section.INCOME.name -> i += t.effective()
        Section.LOAN_IN.name -> l += t.effective()
        Section.EXPENSE.name -> e += t.effective()
        Section.LOAN_PAYMENT.name -> p += t.effective()
    }
    return Totals(i, l, e, p)
}

fun fmt(cents: Long): String = String.format(Locale.US, "%,.0f", cents / 100.0)
fun fmt2(cents: Long): String = String.format(Locale.US, "%,.2f", cents / 100.0)
fun Long.toLocalDate(): java.time.LocalDate = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()).toLocalDate()
