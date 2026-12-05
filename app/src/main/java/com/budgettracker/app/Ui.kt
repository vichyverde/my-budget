package com.budgettracker.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToLong

private val GREEN = Color(0xFF2E7D32)
private val RED = Color(0xFFC62828)
private val PIE_COLORS = listOf(Color(0xFF1F77B4), Color(0xFFE67E22), Color(0xFF2E9E5B))

// ------------------------------------------------------------------ shell
@Composable
fun BudgetApp(vm: AppViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Txn?>(null) }
    var adding by remember { mutableStateOf(false) }
    val tabs = listOf("📅" to "Month", "🧾" to "List", "📊" to "Year", "📥" to "Import")

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { i, (icon, label) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(icon) },
                        label = { Text(label) }
                    )
                }
            }
        },
        floatingActionButton = {
            if (tab == 0 || tab == 1) {
                ExtendedFloatingActionButton(onClick = { adding = true }) { Text("+ Add") }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> MonthScreen(vm)
                1 -> ListScreen(vm) { editing = it }
                2 -> YearScreen(vm)
                else -> ImportScreen(vm)
            }
        }
    }
    if (adding) TxnDialog(null, vm) { adding = false }
    editing?.let { TxnDialog(it, vm) { editing = null } }
}

// ------------------------------------------------------------------ month
@Composable
fun MonthBar(ym: YearMonth, onChange: (YearMonth) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        TextButton(onClick = { onChange(ym.minusMonths(1)) }) { Text("‹") }
        Text(ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)), style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = { onChange(ym.plusMonths(1)) }) { Text("›") }
    }
}

@Composable
fun MonthScreen(vm: AppViewModel) {
    val ym by vm.month.collectAsState()
    val txns by vm.monthTxns.collectAsState()
    val t = remember(txns) { txns.totals() }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { MonthBar(ym) { vm.month.value = it } }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("MONTH-END SUMMARY", fontWeight = FontWeight.Bold)
                    AmountRow("Total money in (income + loans)", t.moneyIn)
                    AmountRow("Basic expenses", t.expenses)
                    AmountRow("Loan payments", t.loanPay)
                    HorizontalDivider()
                    AmountRow("Total spent", t.spent, bold = true)
                    AmountRow("Remaining", t.remaining, bold = true, color = if (t.remaining < 0) RED else GREEN)
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("Where the money went", fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Pie(
                        listOf(
                            "Basic Expenses" to t.expenses,
                            "Loan Payments" to t.loanPay,
                            "Remaining" to maxOf(t.remaining, 0L)
                        )
                    )
                }
            }
        }
        Section.values().forEach { s ->
            item { SectionCard(s, txns.filter { it.section == s.name }) }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
fun AmountRow(label: String, cents: Long, bold: Boolean = false, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text("KSh ${fmt(cents)}", fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, color = color)
    }
}

@Composable
fun SectionCard(section: Section, items: List<Txn>) {
    val total = items.sumOf { it.effective() }
    val byCat = items.groupBy { it.category }
        .map { (cat, list) -> cat to list.sumOf { it.effective() } }
        .sortedByDescending { it.second }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(section.label.uppercase(), fontWeight = FontWeight.Bold)
                Text("KSh ${fmt(total)}", fontWeight = FontWeight.Bold)
            }
            if (byCat.isEmpty()) Text("Nothing recorded yet", style = MaterialTheme.typography.bodySmall)
            byCat.forEach { (cat, sum) -> AmountRow(cat, sum) }
        }
    }
}

@Composable
fun Pie(values: List<Pair<String, Long>>) {
    val total = values.sumOf { maxOf(it.second, 0L) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(140.dp)) {
            if (total <= 0L) {
                drawCircle(Color.LightGray)
            } else {
                var start = -90f
                values.forEachIndexed { i, pair ->
                    val sweep = 360f * maxOf(pair.second, 0L).toFloat() / total.toFloat()
                    drawArc(PIE_COLORS[i % PIE_COLORS.size], start, sweep, true)
                    start += sweep
                }
            }
        }
        Column(Modifier.padding(start = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            values.forEachIndexed { i, pair ->
                val pct = if (total > 0) (maxOf(pair.second, 0L) * 100.0 / total).roundToLong() else 0L
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(PIE_COLORS[i % PIE_COLORS.size]))
                    Spacer(Modifier.width(8.dp))
                    Text("${pair.first}: $pct%")
                }
            }
        }
    }
}

// ------------------------------------------------------------------ list
@Composable
fun ListScreen(vm: AppViewModel, onEdit: (Txn) -> Unit) {
    val ym by vm.month.collectAsState()
    val txns by vm.monthTxns.collectAsState()
    val dayFmt = remember { DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp)) {
        item { MonthBar(ym) { vm.month.value = it } }
        if (txns.isEmpty()) item { Text("No transactions this month. Import from the Import tab or tap + Add.") }
        items(txns, key = { it.id }) { t ->
            val positive = t.section == Section.INCOME.name || t.section == Section.LOAN_IN.name
            Row(
                Modifier.fillMaxWidth().clickable { onEdit(t) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(t.dateMillis.toLocalDate().format(dayFmt), Modifier.width(56.dp), style = MaterialTheme.typography.bodySmall)
                Column(Modifier.weight(1f)) {
                    Text(t.party.ifBlank { t.category }, fontWeight = FontWeight.Medium)
                    Text(
                        Section.valueOf(t.section).label + " · " + t.category,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text((if (positive) "+" else "−") + fmt2(t.amountCents), color = if (positive) GREEN else RED, fontWeight = FontWeight.Bold)
                    if (t.feeCents > 0) Text("fee ${fmt2(t.feeCents)}", style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider()
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

// ------------------------------------------------------------------ year
@Composable
fun YearScreen(vm: AppViewModel) {
    val y by vm.year.collectAsState()
    val all by vm.allTxns.collectAsState()
    val byMonth = remember(all, y) {
        all.filter { it.dateMillis.toLocalDate().year == y }.groupBy { it.dateMillis.toLocalDate().monthValue }
    }
    val yearTotals = remember(all, y) { all.filter { it.dateMillis.toLocalDate().year == y }.totals() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { vm.year.value = y - 1 }) { Text("‹") }
            Text("$y", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = { vm.year.value = y + 1 }) { Text("›") }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("YEAR TOTAL", fontWeight = FontWeight.Bold)
                AmountRow("Income", yearTotals.income)
                AmountRow("Loans received", yearTotals.loanIn)
                AmountRow("Basic expenses", yearTotals.expenses)
                AmountRow("Loan payments", yearTotals.loanPay)
                HorizontalDivider()
                AmountRow("Total spent", yearTotals.spent, bold = true)
                AmountRow("Remaining", yearTotals.remaining, bold = true, color = if (yearTotals.remaining < 0) RED else GREEN)
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text("Where the money went", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Pie(
                    listOf(
                        "Basic Expenses" to yearTotals.expenses,
                        "Loan Payments" to yearTotals.loanPay,
                        "Remaining" to maxOf(yearTotals.remaining, 0L)
                    )
                )
            }
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Text("Month", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text("In", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text("Spent", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text("Left", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                }
                for (m in 1..12) {
                    val t = (byMonth[m] ?: emptyList()).totals()
                    Row(Modifier.fillMaxWidth()) {
                        Text(Month.of(m).getDisplayName(TextStyle.SHORT, Locale.ENGLISH), Modifier.weight(1f))
                        Text(fmt(t.moneyIn), Modifier.weight(1f))
                        Text(fmt(t.spent), Modifier.weight(1f))
                        Text(fmt(t.remaining), Modifier.weight(1f), color = if (t.remaining < 0) RED else Color.Unspecified)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ------------------------------------------------------------------ import
@Composable
fun ImportScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val status by vm.status.collectAsState()
    fun hasPerm() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(hasPerm()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted = hasPerm() }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("M-Pesa messages", style = MaterialTheme.typography.titleLarge)
        Text(
            "The app reads messages from the sender “MPESA” on this phone only. Nothing is uploaded anywhere – " +
                "your data stays in the app’s private storage."
        )
        Text(if (granted) "✅ SMS access allowed" else "SMS access not allowed yet")
        if (!granted) {
            Button(onClick = { launcher.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)) }) {
                Text("Allow SMS access")
            }
            Text(
                "If Android blocks the permission (common for apps installed outside Google Play): Settings → Apps → My Budget → ⋮ menu → " +
                    "“Allow restricted settings”, then try again.",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Button(onClick = { vm.importInbox() }, enabled = granted) { Text("Import all M-Pesa messages now") }
        if (status.isNotBlank()) Text(status)
        HorizontalDivider()
        Text("Automatic capture", fontWeight = FontWeight.Bold)
        Text("Once SMS access is allowed, every new M-Pesa message is added to your budget automatically, even if the app is closed.")
        Text("Tip", fontWeight = FontWeight.Bold)
        Text(
            "Tap any transaction in the List tab to fix its category. Tick “Always use this for …” and the app " +
                "will remember that person or shop next time."
        )
    }
}

// ------------------------------------------------------------------ add / edit dialog
@Composable
fun Picker(label: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium)
        Box {
            OutlinedButton(onClick = { open = true }) { Text(selected) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { o ->
                    DropdownMenuItem(text = { Text(o) }, onClick = { onSelect(o); open = false })
                }
            }
        }
    }
}

@Composable
fun TxnDialog(txn: Txn?, vm: AppViewModel, onDismiss: () -> Unit) {
    val ym by vm.month.collectAsState()
    var amountText by remember { mutableStateOf(txn?.let { String.format(Locale.US, "%.2f", it.amountCents / 100.0) } ?: "") }
    var party by remember { mutableStateOf(txn?.party ?: "") }
    var section by remember { mutableStateOf(txn?.let { Section.valueOf(it.section) } ?: Section.EXPENSE) }
    var category by remember { mutableStateOf(txn?.category ?: CATEGORIES.getValue(Section.EXPENSE).first()) }
    var dateText by remember {
        mutableStateOf(
            (txn?.dateMillis?.toLocalDate()
                ?: if (ym == YearMonth.now()) LocalDate.now() else ym.atDay(1)).toString()
        )
    }
    var applyAll by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (txn == null) "Add transaction" else "Edit transaction") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(amountText, { amountText = it }, label = { Text("Amount (KSh)") }, singleLine = true)
                OutlinedTextField(party, { party = it }, label = { Text("Paid to / received from") }, singleLine = true)
                OutlinedTextField(dateText, { dateText = it }, label = { Text("Date (yyyy-mm-dd)") }, singleLine = true)
                Picker("Section", Section.values().map { it.label }, section.label) { l ->
                    section = Section.values().first { it.label == l }
                    category = CATEGORIES.getValue(section).first()
                }
                Picker("Category", CATEGORIES.getValue(section), category) { category = it }
                if (txn != null && party.isNotBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = applyAll, onCheckedChange = { applyAll = it })
                        Text("Always use this for “${party.trim()}”", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amount = amountText.replace(",", "").toDoubleOrNull()
                val date = runCatching { LocalDate.parse(dateText.trim()) }.getOrNull()
                if (amount != null && amount > 0 && date != null) {
                    val cents = (amount * 100).roundToLong()
                    val millis = if (txn != null && txn.dateMillis.toLocalDate() == date) txn.dateMillis
                    else date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val saved = txn?.copy(
                        section = section.name, category = category, party = party.trim(),
                        amountCents = cents, dateMillis = millis
                    ) ?: Txn(
                        section = section.name, category = category, party = party.trim(),
                        amountCents = cents, dateMillis = millis
                    )
                    vm.save(saved)
                    if (applyAll) vm.recategorizeParty(party, section, category)
                    onDismiss()
                }
            }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (txn != null) TextButton(onClick = { vm.delete(txn); onDismiss() }) { Text("Delete", color = RED) }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}
