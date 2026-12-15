package com.clearpay.app.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.clearpay.app.data.db.PayPeriodEntity
import com.clearpay.app.data.db.TransactionEntity
import com.clearpay.app.data.db.TransactionStatus
import com.clearpay.app.data.db.TransactionType
import com.clearpay.app.data.prefs.UserSettings
import com.clearpay.app.data.repo.AppSnapshot
import com.clearpay.app.domain.statement.ParsedStatementEntry
import com.clearpay.app.domain.statement.ReceiptOcrParser
import com.clearpay.app.domain.statement.StatementOcrProcessor
import com.clearpay.app.domain.statement.StatementParseResult
import com.clearpay.app.ui.ClearPayViewModel
import com.clearpay.app.ui.components.CleanCard
import com.clearpay.app.ui.components.CleanEmptyState
import com.clearpay.app.ui.components.CleanGhostButton
import com.clearpay.app.ui.components.CleanPrimaryButton
import com.clearpay.app.ui.components.CleanTextField
import com.clearpay.app.ui.components.OverlineLabel
import com.clearpay.app.ui.components.StatusPill
import com.clearpay.app.ui.components.formatMoney
import com.clearpay.app.ui.icons.LucideIcons
import com.clearpay.app.ui.theme.LocalClearPayColors
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun ActivityScreen(
    snapshot: AppSnapshot,
    viewModel: ClearPayViewModel
) {
    val colors = LocalClearPayColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings = snapshot.settings
    val hidden = settings.hideBalances
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf<TransactionType?>(null) }
    var categoryFilter by remember { mutableStateOf("All") }
    var showEditor by remember { mutableStateOf(false) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var pendingStatement by remember { mutableStateOf<StatementParseResult?>(null) }
    var isProcessingStatement by remember { mutableStateOf(false) }

    val statementLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                isProcessingStatement = true
                try {
                    val parsed = StatementOcrProcessor.processUris(context, uris, snapshot.transactions)
                    if (parsed.isSuccess) {
                        val res = parsed.getOrThrow()
                        if (res.entries.isEmpty()) {
                            viewModel.showBanner(res.warningMessage ?: "No transactions found in ${res.fileName}.")
                        } else {
                            pendingStatement = res
                        }
                    } else {
                        viewModel.showBanner(parsed.exceptionOrNull()?.message ?: "Could not parse bank statement.")
                    }
                } finally {
                    isProcessingStatement = false
                }
            }
        }
    }

    val categories = remember(snapshot.transactions, snapshot.budgets) {
        (listOf("All") + snapshot.budgets.map { it.category } + snapshot.transactions.map { it.category }).distinct()
    }

    val filtered = remember(snapshot.transactions, query, typeFilter, categoryFilter) {
        snapshot.transactions.filter { tx ->
            val matchesQuery = query.isBlank() ||
                tx.title.contains(query, ignoreCase = true) ||
                tx.category.contains(query, ignoreCase = true) ||
                tx.paymentMethod.contains(query, ignoreCase = true) ||
                tx.notes.contains(query, ignoreCase = true)
            val matchesType = typeFilter == null || tx.type == typeFilter
            val matchesCat = categoryFilter == "All" || tx.category == categoryFilter
            matchesQuery && matchesType && matchesCat
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Transparent),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    OverlineLabel("ACTIVITY & PAYMENTS")
                    Spacer(Modifier.height(2.dp))
                    Text("Transactions", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                }
                CleanPrimaryButton(
                    text = "Record",
                    icon = LucideIcons.Plus,
                    onClick = {
                        editingTx = null
                        showEditor = true
                    }
                )
            }
        }

        // Monthly summary card
        item {
            CleanCard(subtle = true, padding = 16.dp) {
                OverlineLabel("MONTHLY CASH FLOW")
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Incoming", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        Text("+${formatMoney(snapshot.summary.monthlyIncome, settings.currency, hidden)}", style = MaterialTheme.typography.titleLarge, color = colors.positive)
                    }
                    Column {
                        Text("Outgoing", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        Text("-${formatMoney(snapshot.summary.monthlyExpenses, settings.currency, hidden)}", style = MaterialTheme.typography.titleLarge, color = colors.negative)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        val net = snapshot.summary.monthlyIncome - snapshot.summary.monthlyExpenses
                        Text("Net", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        Text(
                            formatMoney(net, settings.currency, hidden),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (net >= 0) colors.positive else colors.negative
                        )
                    }
                }
            }
        }

        // On-Device Bank Statement Upload Card
        item {
            CleanCard(padding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        OverlineLabel("ON-DEVICE IMPORT & OCR")
                        Spacer(Modifier.height(2.dp))
                        Text("Upload Bank Statement", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "CSV, OFX/QFX, multi-page PDF, or JPG/PNG screenshots processed locally on device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    CleanGhostButton(
                        text = if (isProcessingStatement) "Scanning..." else "Upload",
                        icon = LucideIcons.Download,
                        onClick = {
                            if (!isProcessingStatement) {
                                statementLauncher.launch(
                                    arrayOf(
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "application/csv",
                                        "application/vnd.ms-excel",
                                        "application/pdf",
                                        "application/x-ofx",
                                        "image/*",
                                        "image/jpeg",
                                        "image/png",
                                        "text/plain",
                                        "*/*"
                                    )
                                )
                            }
                        }
                    )
                }
                if (isProcessingStatement) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                        color = colors.accent,
                        trackColor = colors.bgSubtle
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Reading PDF pages / images on device...",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }
            }
        }

        // Search & Filters
        item {
            CleanTextField(
                value = query,
                onValueChange = { query = it },
                label = "SEARCH",
                placeholder = "Search title, category, or method..."
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip("All Types", typeFilter == null) { typeFilter = null }
                FilterChip("Income", typeFilter == TransactionType.INCOME) { typeFilter = TransactionType.INCOME }
                FilterChip("Expenses", typeFilter == TransactionType.EXPENSE) { typeFilter = TransactionType.EXPENSE }
                FilterChip("Savings", typeFilter == TransactionType.SAVINGS_TRANSFER) { typeFilter = TransactionType.SAVINGS_TRANSFER }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(cat, categoryFilter == cat) { categoryFilter = cat }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                CleanEmptyState(
                    icon = LucideIcons.CreditCard,
                    title = "No matching transactions",
                    subtitle = "Record cash, debit, Interac e-Transfer, or bank transfer activity locally.",
                    actionLabel = "Record Payment",
                    onAction = {
                        editingTx = null
                        showEditor = true
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    currency = settings.currency,
                    hidden = hidden,
                    onEdit = {
                        editingTx = tx
                        showEditor = true
                    },
                    onDelete = { viewModel.deleteTransaction(tx) }
                )
            }
        }

        item { Spacer(Modifier.height(108.dp)) }
    }

    if (showEditor) {
        TransactionEditorDialog(
            existing = editingTx,
            settings = settings,
            payPeriods = snapshot.payPeriods,
            categories = (snapshot.budgets.map { it.category } + settings.customExpenseCategories + settings.customIncomeCategories).distinct(),
            onDismiss = { showEditor = false },
            onSave = { tx ->
                viewModel.saveTransaction(tx)
                showEditor = false
            }
        )
    }

    pendingStatement?.let { result ->
        StatementImportReviewDialog(
            result = result,
            currency = settings.currency,
            onDismiss = { pendingStatement = null },
            onConfirmImport = { finalEntries ->
                viewModel.importStatementEntries(finalEntries)
                pendingStatement = null
            }
        )
    }
}

@Composable
fun TransactionRowCard(
    tx: TransactionEntity,
    currency: String,
    hidden: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalClearPayColors.current
    val isIncoming = tx.type == TransactionType.INCOME || tx.type == TransactionType.SAVINGS_WITHDRAWAL
    val sign = if (isIncoming) "+" else "-"
    val amtColor = when {
        tx.status == TransactionStatus.CANCELLED -> colors.textMuted
        isIncoming -> colors.positive
        else -> colors.textPrimary
    }
    val dateLabel = runCatching {
        LocalDate.parse(tx.dateIso).format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    }.getOrDefault(tx.dateIso)

    CleanCard(padding = 14.dp, onClick = onEdit) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isIncoming) colors.positiveSoft else colors.bgSubtle)
                        .border(1.dp, colors.border, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isIncoming) LucideIcons.ArrowDownLeft else LucideIcons.ArrowUpRight,
                        contentDescription = null,
                        tint = if (isIncoming) colors.positive else colors.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(tx.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Text(
                        "${tx.category} · ${tx.paymentMethod} · $dateLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                    if (tx.type == TransactionType.EXPENSE && tx.reimbursedAmount > 0.0) {
                        Text(
                            "Receipt ${formatMoney(tx.amount, currency, hidden)} · Split back -${formatMoney(tx.reimbursedAmount, currency, hidden)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent
                        )
                    }
                    if (tx.status != TransactionStatus.COMPLETED) {
                        Spacer(Modifier.height(4.dp))
                        StatusPill(
                            tx.status.name,
                            if (tx.status == TransactionStatus.PENDING) colors.warning else colors.negative,
                            if (tx.status == TransactionStatus.PENDING) colors.warningSoft else colors.negativeSoft
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                val displayAmount = if (tx.type == TransactionType.EXPENSE) {
                    kotlin.math.max(0.0, tx.amount - tx.reimbursedAmount)
                } else {
                    tx.amount
                }
                Text(
                    "$sign${formatMoney(displayAmount, currency, hidden)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = amtColor
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Remove",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    modifier = Modifier.clickable { onDelete() }
                )
            }
        }
    }
}

@Composable
fun TransactionEditorDialog(
    existing: TransactionEntity?,
    settings: UserSettings,
    payPeriods: List<PayPeriodEntity>,
    categories: List<String>,
    initialType: TransactionType = TransactionType.EXPENSE,
    onDismiss: () -> Unit,
    onSave: (TransactionEntity) -> Unit
) {
    val colors = LocalClearPayColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var type by remember { mutableStateOf(existing?.type ?: initialType) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountText by remember { mutableStateOf(existing?.let { String.format("%.2f", it.amount) } ?: "") }
    var reimbursedText by remember {
        mutableStateOf(
            if (existing != null && existing.reimbursedAmount > 0.0) String.format("%.2f", existing.reimbursedAmount)
            else ""
        )
    }
    var dateText by remember { mutableStateOf(existing?.dateIso ?: LocalDate.now().toString()) }
    var category by remember {
        mutableStateOf(
            existing?.category ?: if (type == TransactionType.INCOME) "Paycheque" else "Food"
        )
    }
    var paymentMethod by remember { mutableStateOf(existing?.paymentMethod ?: settings.customPaymentMethods.firstOrNull() ?: "Debit card") }
    var customMethodText by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(existing?.status ?: TransactionStatus.COMPLETED) }
    var linkedPeriodId by remember { mutableStateOf(existing?.linkedPayPeriodId) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var receiptStatusNote by remember { mutableStateOf<String?>(null) }
    var isScanningReceipt by remember { mutableStateOf(false) }

    val receiptLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isScanningReceipt = true
                try {
                    val fragRes = StatementOcrProcessor.extractFragmentsFromUris(context, listOf(uri))
                    val frags = fragRes.getOrNull()?.firstOrNull()?.second.orEmpty()
                    if (frags.isEmpty()) {
                        receiptStatusNote = "Could not read receipt text; try a brighter photo."
                    } else {
                        val parsed = ReceiptOcrParser.parseOcrFragments(frags)
                        title = parsed.merchant
                        parsed.totalAmount?.let { amountText = String.format("%.2f", it) }
                        dateText = parsed.dateIso
                        if (parsed.category in categories) category = parsed.category
                        if (parsed.paymentMethod in settings.customPaymentMethods) paymentMethod = parsed.paymentMethod
                        receiptStatusNote = parsed.confidenceNote
                    }
                } finally {
                    isScanningReceipt = false
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = {
            Text(
                if (existing == null) "Record Transaction" else "Edit Transaction",
                style = MaterialTheme.typography.headlineMedium,
                color = colors.textPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip("Expense", type == TransactionType.EXPENSE) {
                        type = TransactionType.EXPENSE
                        if (category == "Paycheque") category = "Food"
                    }
                    FilterChip("Income", type == TransactionType.INCOME) {
                        type = TransactionType.INCOME
                        if (category == "Food") category = "Paycheque"
                    }
                }
                if (type == TransactionType.EXPENSE) {
                    CleanGhostButton(
                        text = if (isScanningReceipt) "Scanning receipt..." else "Scan Receipt (Photo / PDF)",
                        icon = LucideIcons.Download,
                        onClick = {
                            if (!isScanningReceipt) {
                                receiptLauncher.launch(arrayOf("image/*", "application/pdf", "*/*"))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    receiptStatusNote?.let { note ->
                        Text(note, style = MaterialTheme.typography.labelSmall, color = colors.positive)
                    }
                }
                CleanTextField(title, { title = it }, "DESCRIPTION", placeholder = "e.g. Lunch or Bonus")
                CleanTextField(amountText, { amountText = it }, "AMOUNT (${settings.currency})", prefix = "$", keyboardType = KeyboardType.Decimal)

                if (type == TransactionType.EXPENSE) {
                    val rawAmt = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val paidBack = reimbursedText.toDoubleOrNull()?.coerceIn(0.0, rawAmt) ?: 0.0
                    val netOut = (rawAmt - paidBack).coerceAtLeast(0.0)
                    CleanTextField(
                        reimbursedText,
                        { reimbursedText = it },
                        "PAID BACK / SPLIT SHARE (${settings.currency})",
                        prefix = "$",
                        placeholder = "0.00",
                        keyboardType = KeyboardType.Decimal
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip("No split", paidBack == 0.0) { reimbursedText = "" }
                        FilterChip("Split 50/50", rawAmt > 0 && kotlin.math.abs(paidBack - rawAmt / 2.0) < 0.05) {
                            if (rawAmt > 0) reimbursedText = String.format("%.2f", rawAmt / 2.0)
                        }
                        FilterChip("Split 3 ways", rawAmt > 0 && kotlin.math.abs(paidBack - (rawAmt * 2.0 / 3.0)) < 0.05) {
                            if (rawAmt > 0) reimbursedText = String.format("%.2f", rawAmt * 2.0 / 3.0)
                        }
                    }
                    if (paidBack > 0.0) {
                        Text(
                            "Net spend counted in budgets: ${formatMoney(netOut, settings.currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent
                        )
                    }
                }

                CleanTextField(dateText, { dateText = it }, "DATE (YYYY-MM-DD)")

                OverlineLabel("CATEGORY")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { c ->
                        FilterChip(c, category == c) { category = c }
                    }
                }

                OverlineLabel("PAYMENT METHOD")
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (settings.customPaymentMethods + "Custom").distinct().forEach { m ->
                        FilterChip(m, paymentMethod == m) { paymentMethod = m }
                    }
                }
                if (paymentMethod == "Custom") {
                    CleanTextField(customMethodText, { customMethodText = it }, "CUSTOM PAYMENT METHOD", placeholder = "e.g. Gift Card")
                }

                OverlineLabel("STATUS")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TransactionStatus.entries.forEach { st ->
                        FilterChip(st.name.lowercase().replaceFirstChar { it.uppercase() }, status == st) { status = st }
                    }
                }

                if (type == TransactionType.INCOME && payPeriods.isNotEmpty()) {
                    OverlineLabel("LINK TO PAYCHEQUE (OPTIONAL)")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip("None", linkedPeriodId == null) { linkedPeriodId = null }
                        payPeriods.take(4).forEach { p ->
                            FilterChip("Payday ${p.paydayIso}", linkedPeriodId == p.id) { linkedPeriodId = p.id }
                        }
                    }
                }

                CleanTextField(notes, { notes = it }, "NOTES (OPTIONAL)")
            }
        },
        confirmButton = {
            CleanPrimaryButton(
                text = "Save",
                onClick = {
                    val amt = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val paidBack = if (type == TransactionType.EXPENSE) {
                        (reimbursedText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, amt)
                    } else 0.0
                    val finalMethod = if (paymentMethod == "Custom" && customMethodText.isNotBlank()) customMethodText.trim() else paymentMethod
                    val validDate = runCatching { LocalDate.parse(dateText.trim()).toString() }.getOrDefault(LocalDate.now().toString())
                    onSave(
                        TransactionEntity(
                            id = existing?.id ?: 0L,
                            title = title.ifBlank { category },
                            amount = amt,
                            type = type,
                            category = category,
                            paymentMethod = finalMethod,
                            dateIso = validDate,
                            status = status,
                            linkedPayPeriodId = linkedPeriodId,
                            notes = notes.trim(),
                            isDemo = existing?.isDemo ?: false,
                            reimbursedAmount = paidBack
                        )
                    )
                }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        }
    )
}

@Composable
fun StatementImportReviewDialog(
    result: StatementParseResult,
    currency: String,
    onDismiss: () -> Unit,
    onConfirmImport: (List<ParsedStatementEntry>) -> Unit
) {
    val colors = LocalClearPayColors.current
    var entries by remember(result) { mutableStateOf(result.entries) }
    val selectedCount = entries.count { it.selected }
    val selectedIn = entries.filter { it.selected && it.type == TransactionType.INCOME }.sumOf { it.amount }
    val selectedOut = entries.filter { it.selected && it.type == TransactionType.EXPENSE }.sumOf { it.amount }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.dialogBg,
        title = {
            Column {
                OverlineLabel("${result.format.label} · ON-DEVICE")
                Text("Review Statement", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CleanCard(subtle = true, padding = 12.dp) {
                    Text(result.fileName, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("In: +${formatMoney(selectedIn, currency)}", style = MaterialTheme.typography.labelMedium, color = colors.positive)
                        Text("Out: -${formatMoney(selectedOut, currency)}", style = MaterialTheme.typography.labelMedium, color = colors.negative)
                    }
                    if (result.duplicateCount > 0) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${result.duplicateCount} already-logged item(s) unchecked automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textMuted
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    entries.forEachIndexed { idx, item ->
                        val isIncome = item.type == TransactionType.INCOME
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.bgSubtle)
                                .border(1.dp, colors.border, RoundedCornerShape(8.dp))
                                .clickable {
                                    entries = entries.toMutableList().also {
                                        it[idx] = item.copy(selected = !item.selected)
                                    }
                                }
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { checked ->
                                    entries = entries.toMutableList().also {
                                        it[idx] = item.copy(selected = checked)
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                                Text(
                                    "${item.dateIso} · ${item.category} · ${item.paymentMethod}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                                if (item.isDuplicate) {
                                    Text("Already logged", style = MaterialTheme.typography.labelSmall, color = colors.warning)
                                }
                            }
                            Text(
                                "${if (isIncome) "+" else "-"}${formatMoney(item.amount, currency)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isIncome) colors.positive else colors.negative
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            CleanPrimaryButton(
                text = "Import ($selectedCount)",
                enabled = selectedCount > 0,
                onClick = { onConfirmImport(entries) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun FilterChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalClearPayColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(100.dp))
            .background(if (active) colors.buttonPrimaryBg else colors.bgSubtle)
            .border(1.dp, if (active) colors.buttonPrimaryBg else colors.border, RoundedCornerShape(100.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) colors.buttonPrimaryText else colors.textSecondary
        )
    }
}
