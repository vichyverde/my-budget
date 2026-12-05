package com.budgettracker.app

/** Decides which section + category a parsed M-Pesa message belongs to. */
object Categorizer {
    // Loan apps / lenders: money received from them = loan, money sent to them = repayment.
    private val LENDERS = listOf(
        "TALA", "BRANCH INTERNATIONAL", "M-SHWARI", "MSHWARI", "KCB M-PESA",
        "HUSTLER FUND", "OKASH", "TIMIZA", "ZENKA"
    )

    private val RULES: List<Triple<String, Section, String>> = listOf(
        Triple("SALARY", Section.INCOME, "Salary"),
        Triple("PAYROLL", Section.INCOME, "Salary"),
        Triple("KENYA POWER", Section.EXPENSE, "Electricity"),
        Triple("KPLC", Section.EXPENSE, "Electricity"),
        Triple("NAIROBI CITY WATER", Section.EXPENSE, "Water"),
        Triple("NAIROBI WATER", Section.EXPENSE, "Water"),
        Triple("SAFARICOM HOME", Section.EXPENSE, "Internet"),
        Triple("ZUKU", Section.EXPENSE, "Internet"),
        Triple("FAIBA", Section.EXPENSE, "Internet"),
        Triple("NAIVAS", Section.EXPENSE, "Groceries"),
        Triple("QUICKMART", Section.EXPENSE, "Groceries"),
        Triple("CARREFOUR", Section.EXPENSE, "Groceries"),
        Triple("CHANDARANA", Section.EXPENSE, "Groceries"),
        Triple("TUSKYS", Section.EXPENSE, "Groceries"),
        Triple("EASTMATT", Section.EXPENSE, "Groceries"),
        Triple("MAMA MBOGA", Section.EXPENSE, "Groceries"),
        Triple("BUTCHERY", Section.EXPENSE, "Groceries"),
        Triple("SUPERMARKET", Section.EXPENSE, "Groceries"),
        Triple("UBER", Section.EXPENSE, "Transport"),
        Triple("BOLT", Section.EXPENSE, "Transport"),
        Triple("LITTLE CAB", Section.EXPENSE, "Transport"),
        Triple("SHELL", Section.EXPENSE, "Transport"),
        Triple("TOTALENERGIES", Section.EXPENSE, "Transport"),
        Triple("RUBIS", Section.EXPENSE, "Transport"),
        Triple("SCHOOL", Section.EXPENSE, "School Fees"),
        Triple("ACADEMY", Section.EXPENSE, "School Fees"),
        Triple("UNIVERSITY", Section.EXPENSE, "School Fees"),
        Triple("COLLEGE", Section.EXPENSE, "School Fees"),
        Triple("PHARMACY", Section.EXPENSE, "Health / Insurance"),
        Triple("CHEMIST", Section.EXPENSE, "Health / Insurance"),
        Triple("HOSPITAL", Section.EXPENSE, "Health / Insurance"),
        Triple("CLINIC", Section.EXPENSE, "Health / Insurance"),
        Triple("NHIF", Section.EXPENSE, "Health / Insurance"),
        Triple("SOCIAL HEALTH", Section.EXPENSE, "Health / Insurance"),
        Triple("KFC", Section.EXPENSE, "Dining Out"),
        Triple("JAVA HOUSE", Section.EXPENSE, "Dining Out"),
        Triple("PIZZA", Section.EXPENSE, "Dining Out"),
        Triple("CAFE", Section.EXPENSE, "Dining Out"),
        Triple("RESTAURANT", Section.EXPENSE, "Dining Out"),
        Triple("CHICKEN INN", Section.EXPENSE, "Dining Out"),
        Triple("NETFLIX", Section.EXPENSE, "Entertainment"),
        Triple("SHOWMAX", Section.EXPENSE, "Entertainment"),
        Triple("DSTV", Section.EXPENSE, "Entertainment"),
        Triple("GOTV", Section.EXPENSE, "Entertainment"),
        Triple("STARTIMES", Section.EXPENSE, "Entertainment"),
        Triple("SPOTIFY", Section.EXPENSE, "Entertainment"),
        Triple("BOUTIQUE", Section.EXPENSE, "Clothing"),
        Triple("FASHION", Section.EXPENSE, "Clothing"),
        Triple("LANDLORD", Section.EXPENSE, "Rent"),
        Triple("RENT", Section.EXPENSE, "Rent")
    )

    fun classify(p: Parsed, userRules: List<UserRule>): Pair<Section, String> {
        when (p.kind) {
            MKind.FULIZA_DRAW -> return Section.LOAN_IN to "Mobile Loan (Fuliza)"
            MKind.FULIZA_REPAY -> return Section.LOAN_PAYMENT to "Mobile Loan Repayment"
            MKind.WITHDRAW -> return Section.EXPENSE to "Cash Withdrawal"
            MKind.AIRTIME -> return Section.EXPENSE to "Airtime & Data"
            else -> {}
        }
        val party = p.party.uppercase()
        val incoming = p.kind == MKind.RECEIVED

        // 1. rules the user taught the app (by correcting a transaction)
        userRules.firstOrNull { party.contains(it.keyword) }?.let {
            return Section.valueOf(it.section) to it.category
        }
        // 2. loan apps
        if (LENDERS.any { party.contains(it) }) {
            return if (incoming) Section.LOAN_IN to "Mobile Loan"
            else Section.LOAN_PAYMENT to "Mobile Loan Repayment"
        }
        // 3. built-in keywords
        RULES.firstOrNull { (key, section, _) ->
            party.contains(key) && (section == Section.INCOME) == incoming
        }?.let { return it.second to it.third }

        // 4. defaults
        return when (p.kind) {
            MKind.RECEIVED -> Section.INCOME to "Other Income"
            MKind.SENT -> Section.EXPENSE to "Transfers to People"
            else -> Section.EXPENSE to "Other"
        }
    }
}
