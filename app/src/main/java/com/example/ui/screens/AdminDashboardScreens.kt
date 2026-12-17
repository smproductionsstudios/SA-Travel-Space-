package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.CatalogService
import com.example.data.model.CustomerEnquiry
import com.example.data.model.PaymentGateway
import com.example.data.model.PaymentRecord
import com.example.data.model.PlatformSettings
import com.example.data.model.RefundRecord
import com.example.data.model.ServiceCategory
import com.example.domain.BookingPricingCalculator
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.MetricCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ConfirmedGreen
import com.example.ui.theme.ConfirmedGreenContainer
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberContainer
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.UiState

private enum class AdminSection(val label: String) {
    OVERVIEW("Revenue & Export"),
    BOOKINGS("Bookings"),
    PAYMENTS_REFUNDS("Payments & Refunds"),
    CATALOG("Services & Pricing"),
    POLICIES("Policies & Gateways"),
    CUSTOMERS_AUDIT("Customers, Enquiries & Logs")
}

@Composable
fun AdminDashboardScreen(
    adminViewModel: AdminViewModel,
    catalogState: UiState<List<CatalogService>>,
    currentSettings: PlatformSettings,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val customersState by adminViewModel.customers.collectAsStateWithLifecycle()
    val bookingsState by adminViewModel.allBookings.collectAsStateWithLifecycle()
    val paymentsState by adminViewModel.allPayments.collectAsStateWithLifecycle()
    val refundsState by adminViewModel.allRefunds.collectAsStateWithLifecycle()
    val enquiriesState by adminViewModel.allEnquiries.collectAsStateWithLifecycle()
    val auditLogsState by adminViewModel.auditLogs.collectAsStateWithLifecycle()
    val isBusy by adminViewModel.isBusy.collectAsStateWithLifecycle()

    var section by remember { mutableStateOf(AdminSection.OVERVIEW) }
    var searchQuery by remember { mutableStateOf("") }

    val allBookings = (bookingsState as? UiState.Success)?.data.orEmpty()
    val allPayments = (paymentsState as? UiState.Success)?.data.orEmpty()
    val allCustomers = (customersState as? UiState.Success)?.data.orEmpty()
    val allRefunds = (refundsState as? UiState.Success)?.data.orEmpty()
    val allEnquiries = (enquiriesState as? UiState.Success)?.data.orEmpty()
    val allLogs = (auditLogsState as? UiState.Success)?.data.orEmpty()
    val catalogList = (catalogState as? UiState.Success)?.data.orEmpty()

    val csvExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val csv = adminViewModel.buildCsvReport(allBookings, allPayments)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open output stream")
            }.onSuccess {
                Toast.makeText(context, "Revenue & bookings CSV exported.", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.localizedMessage ?: "CSV export failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Dialog states
    var bookingForStatusUpdate by remember { mutableStateOf<Booking?>(null) }
    var paymentForVerification by remember { mutableStateOf<PaymentRecord?>(null) }
    var refundForAction by remember { mutableStateOf<RefundRecord?>(null) }
    var enquiryForReply by remember { mutableStateOf<CustomerEnquiry?>(null) }
    var editingService by remember { mutableStateOf<CatalogService?>(null) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Admin Operations Console",
                subtitle = "Role-protected management for SM Productions Studios"
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AdminSection.entries) { item ->
                    FilterChip(
                        selected = section == item,
                        onClick = { section = item },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag("admin_tab_${item.name.lowercase()}")
                    )
                }
            }
        }

        when (section) {
            AdminSection.OVERVIEW -> {
                val verifiedRevenueCents = allPayments.filter { it.status == "VERIFIED" }.sumOf { it.amountCents }
                val outstandingCents = allBookings.filter {
                    val st = BookingStatus.fromRaw(it.bookingStatus)
                    st != BookingStatus.CANCELLED && st != BookingStatus.EXPIRED
                }.sumOf { it.balanceDueCents }
                val awaitingConfirm = allBookings.count {
                    BookingStatus.fromRaw(it.bookingStatus) == BookingStatus.AWAITING_SUPPLIER_CONFIRMATION
                }
                val pendingVerifyPayments = allPayments.count { it.status == "PENDING_VERIFICATION" }
                val pendingRefunds = allRefunds.count { it.status == "REFUND_PENDING" }

                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Verified Revenue (ZAR)", BookingPricingCalculator.formatZar(verifiedRevenueCents), "${allPayments.count { it.status == "VERIFIED" }} verified tx", Modifier.weight(1f))
                        MetricCard("Outstanding Balances", BookingPricingCalculator.formatZar(outstandingCents), "${allBookings.size} total bookings", Modifier.weight(1f))
                    }
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricCard("Awaiting Confirm", awaitingConfirm.toString(), "$pendingVerifyPayments pending pay", Modifier.weight(1f))
                        MetricCard("Registered Clients", allCustomers.size.toString(), "$pendingRefunds pending refunds", Modifier.weight(1f))
                    }
                }
                item {
                    Button(
                        onClick = {
                            try {
                                csvExporter.launch("SA_Travel_Revenue_Report.csv")
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "Document picker unavailable on this device.", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_export_csv_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Export Booking & Payment Report (CSV)")
                    }
                }
            }

            AdminSection.BOOKINGS -> {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = { Text("Search reference, customer name or email") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("admin_search_bookings")
                    )
                }
                val filtered = allBookings.filter { b ->
                    val q = searchQuery.trim().lowercase()
                    q.isEmpty() ||
                        b.bookingReference.lowercase().contains(q) ||
                        b.customerName.lowercase().contains(q) ||
                        b.customerEmail.lowercase().contains(q) ||
                        b.destination.lowercase().contains(q)
                }
                items(filtered, key = { it.id }) { booking ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(booking.bookingReference, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(BookingPricingCalculator.formatZar(booking.balanceDueCents) + " due", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                            Text("${booking.serviceTitle} (${booking.customerName})", style = MaterialTheme.typography.titleSmall)
                            Text("${booking.checkInDate} -> ${booking.checkOutDate} • ${booking.destination}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BookingStatusBadge(BookingStatus.fromRaw(booking.bookingStatus))
                                PaymentStatusBadge(BookingStatus.fromRaw(booking.bookingStatus).let { com.example.data.model.PaymentStatus.fromRaw(booking.paymentStatus) })
                            }
                            OutlinedButton(
                                onClick = { bookingForStatusUpdate = booking },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Text("Confirm / Update Booking Status")
                            }
                        }
                    }
                }
            }

            AdminSection.PAYMENTS_REFUNDS -> {
                item { Text("Payment Intents & Webhook Reconciliation", style = MaterialTheme.typography.titleMedium) }
                items(allPayments, key = { it.id }) { pay ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${pay.bookingReference} • ${pay.gateway}", style = MaterialTheme.typography.titleSmall)
                                Text(BookingPricingCalculator.formatZar(pay.amountCents), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            Text("Type: ${pay.paymentType} • Status: ${pay.status}", style = MaterialTheme.typography.bodySmall)
                            Text("Idempotency: ${pay.idempotencyKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (pay.status == "PENDING_VERIFICATION") {
                                Button(
                                    onClick = { paymentForVerification = pay },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Reconcile & Verify Gateway Settlement")
                                }
                            }
                        }
                    }
                }

                item { Text("Refund Queue", style = MaterialTheme.typography.titleMedium) }
                items(allRefunds, key = { it.id }) { ref ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(ref.bookingReference, style = MaterialTheme.typography.titleSmall)
                                StatusBadge(
                                    label = ref.status,
                                    containerColor = if (ref.status == "REFUNDED") ConfirmedGreenContainer else PendingAmberContainer,
                                    contentColor = if (ref.status == "REFUNDED") ConfirmedGreen else PendingAmber
                                )
                            }
                            Text("${BookingPricingCalculator.formatZar(ref.amountCents)} — ${ref.reason}", style = MaterialTheme.typography.bodySmall)
                            if (ref.status == "REFUND_PENDING") {
                                Button(
                                    onClick = { refundForAction = ref },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Text("Process Gateway Refund")
                                }
                            }
                        }
                    }
                }
            }

            AdminSection.CATALOG -> {
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                editingService = CatalogService(
                                    category = ServiceCategory.HOTEL.name,
                                    basePriceCents = 250_000L,
                                    serviceFeeCents = 15_000L,
                                    unitLabel = "per night",
                                    supplierConfirmationRequired = true,
                                    active = true,
                                    imageKey = "stay"
                                )
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Service")
                        }
                        OutlinedButton(
                            onClick = { adminViewModel.publishDefaultCatalog() },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Seed Default 8")
                        }
                    }
                }
                items(catalogList, key = { it.id }) { svc ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(svc.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${ServiceCategory.fromRaw(svc.category).shortLabel} • ${BookingPricingCalculator.formatZar(svc.basePriceCents)} + ${BookingPricingCalculator.formatZar(svc.serviceFeeCents)} fee",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { editingService = svc },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Edit")
                            }
                        }
                    }
                }
            }

            AdminSection.POLICIES -> {
                item {
                    AdminPoliciesCard(
                        current = currentSettings,
                        isBusy = isBusy,
                        onSave = { adminViewModel.saveSettings(it) }
                    )
                }
            }

            AdminSection.CUSTOMERS_AUDIT -> {
                item { Text("Customer Enquiries (${allEnquiries.size})", style = MaterialTheme.typography.titleMedium) }
                items(allEnquiries, key = { it.id }) { enq ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("${enq.subject} (${enq.status})", style = MaterialTheme.typography.titleSmall)
                            Text("${enq.customerName} • ${enq.customerEmail}", style = MaterialTheme.typography.labelSmall)
                            Text(enq.message, style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = { enquiryForReply = enq },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Respond / Resolve")
                            }
                        }
                    }
                }

                item { Text("Registered Customers (${allCustomers.size})", style = MaterialTheme.typography.titleMedium) }
                items(allCustomers, key = { it.id }) { cust ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(cust.fullName, style = MaterialTheme.typography.titleSmall)
                            Text("${cust.email} • ${cust.phoneNumber}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                item { Text("Security & Operational Audit Logs", style = MaterialTheme.typography.titleMedium) }
                items(allLogs.take(25), key = { it.id }) { log ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("${log.action} (${log.actorRole})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    // --- ADMIN DIALOGS ---
    bookingForStatusUpdate?.let { booking ->
        var selectedStatus by remember(booking) { mutableStateOf(BookingStatus.fromRaw(booking.bookingStatus)) }
        var notes by remember(booking) { mutableStateOf(booking.adminNotes.orEmpty()) }
        AlertDialog(
            onDismissRequest = { bookingForStatusUpdate = null },
            title = { Text("Manage ${booking.bookingReference}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(BookingStatus.entries) { st ->
                            FilterChip(
                                selected = selectedStatus == st,
                                onClick = { selectedStatus = st },
                                label = { Text(st.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Supplier / Concierge Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    adminViewModel.updateBookingStatus(booking, selectedStatus, notes)
                    bookingForStatusUpdate = null
                }) { Text("Save Update") }
            },
            dismissButton = {
                TextButton(onClick = { bookingForStatusUpdate = null }) { Text("Close") }
            }
        )
    }

    paymentForVerification?.let { pay ->
        var txRef by remember { mutableStateOf("") }
        val matchingBooking = allBookings.firstOrNull { it.id == pay.bookingId }
        AlertDialog(
            onDismissRequest = { paymentForVerification = null },
            title = { Text("Verify ${pay.gateway} Settlement") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Booking: ${pay.bookingReference} (${BookingPricingCalculator.formatZar(pay.amountCents)})")
                    OutlinedTextField(
                        value = txRef,
                        onValueChange = { txRef = it },
                        label = { Text("Verified Gateway Tx Reference *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = matchingBooking != null && txRef.trim().length >= 3,
                    onClick = {
                        if (matchingBooking != null) {
                            adminViewModel.verifyPaymentSettlement(pay, matchingBooking, txRef)
                        }
                        paymentForVerification = null
                    }
                ) { Text("Verify & Apply") }
            },
            dismissButton = { TextButton(onClick = { paymentForVerification = null }) { Text("Cancel") } }
        )
    }

    refundForAction?.let { ref ->
        var gwRefundId by remember { mutableStateOf("") }
        val matchingBooking = allBookings.firstOrNull { it.id == ref.bookingId }
        AlertDialog(
            onDismissRequest = { refundForAction = null },
            title = { Text("Process Refund ${ref.bookingReference}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Amount: ${BookingPricingCalculator.formatZar(ref.amountCents)}")
                    OutlinedTextField(
                        value = gwRefundId,
                        onValueChange = { gwRefundId = it },
                        label = { Text("Gateway Refund Reference") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    adminViewModel.processRefund(ref, matchingBooking, approve = true, gatewayRefundId = gwRefundId)
                    refundForAction = null
                }) { Text("Approve Refund") }
            },
            dismissButton = {
                TextButton(onClick = {
                    adminViewModel.processRefund(ref, matchingBooking, approve = false, gatewayRefundId = gwRefundId)
                    refundForAction = null
                }) { Text("Reject") }
            }
        )
    }

    enquiryForReply?.let { enq ->
        var reply by remember(enq) { mutableStateOf(enq.adminResponse.orEmpty()) }
        var status by remember(enq) { mutableStateOf("RESOLVED") }
        AlertDialog(
            onDismissRequest = { enquiryForReply = null },
            title = { Text("Reply to ${enq.customerName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reply,
                        onValueChange = { reply = it },
                        label = { Text("Concierge Response *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("IN_PROGRESS", "RESOLVED").forEach { st ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    adminViewModel.respondToEnquiry(enq, reply, status)
                    enquiryForReply = null
                }) { Text("Send Reply") }
            },
            dismissButton = { TextButton(onClick = { enquiryForReply = null }) { Text("Cancel") } }
        )
    }

    editingService?.let { svc ->
        var title by remember(svc) { mutableStateOf(svc.title) }
        var subtitle by remember(svc) { mutableStateOf(svc.subtitle) }
        var location by remember(svc) { mutableStateOf(svc.location) }
        var provider by remember(svc) { mutableStateOf(svc.providerName) }
        var baseZar by remember(svc) { mutableStateOf((svc.basePriceCents / 100L).toString()) }
        var feeZar by remember(svc) { mutableStateOf((svc.serviceFeeCents / 100L).toString()) }
        var active by remember(svc) { mutableStateOf(svc.active) }
        var cat by remember(svc) { mutableStateOf(ServiceCategory.fromRaw(svc.category)) }

        AlertDialog(
            onDismissRequest = { editingService = null },
            title = { Text(if (svc.id.isBlank()) "Add Travel Service" else "Edit Travel Service") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ServiceCategory.entries) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.shortLabel) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Description *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Location *") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text("Supplier / Provider *") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = baseZar,
                            onValueChange = { baseZar = it },
                            label = { Text("Base ZAR") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = feeZar,
                            onValueChange = { feeZar = it },
                            label = { Text("Fee ZAR") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Active on Catalog")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val baseCents = (baseZar.toLongOrNull() ?: 1000L) * 100L
                    val feeCents = (feeZar.toLongOrNull() ?: 100L) * 100L
                    adminViewModel.upsertService(
                        svc.copy(
                            category = cat.name,
                            title = title,
                            subtitle = subtitle.ifBlank { cat.displayName },
                            location = location.ifBlank { "South Africa" },
                            providerName = provider.ifBlank { "SM Concierge Partner" },
                            basePriceCents = baseCents,
                            serviceFeeCents = feeCents,
                            capacityLabel = svc.capacityLabel.ifBlank { "Standard" },
                            imageKey = cat.imageKey,
                            active = active
                        )
                    )
                    editingService = null
                }) { Text("Save Service") }
            },
            dismissButton = { TextButton(onClick = { editingService = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminPoliciesCard(
    current: PlatformSettings,
    isBusy: Boolean,
    onSave: (PlatformSettings) -> Unit
) {
    var depositPct by remember(current) { mutableStateOf(current.depositPercent.toString()) }
    var expiryHours by remember(current) { mutableStateOf(current.reservationExpiryHours.toString()) }
    var deadlineHours by remember(current) { mutableStateOf(current.paymentDeadlineHours.toString()) }
    var cancelHours by remember(current) { mutableStateOf(current.cancellationWindowHours.toString()) }
    var gateway by remember(current) { mutableStateOf(PaymentGateway.fromRaw(current.defaultGateway)) }
    var mode by remember(current) { mutableStateOf(current.gatewayMode) }
    var whatsapp by remember(current) { mutableStateOf(current.whatsappNumber) }
    var supportEmail by remember(current) { mutableStateOf(current.supportEmail) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Deposit, Reservation & Gateway Policies", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = depositPct,
                    onValueChange = { depositPct = it },
                    label = { Text("Deposit % (10-90)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = expiryHours,
                    onValueChange = { expiryHours = it },
                    label = { Text("RNPL Expiry (hrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = deadlineHours,
                    onValueChange = { deadlineHours = it },
                    label = { Text("Pay Deadline (hrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = cancelHours,
                    onValueChange = { cancelHours = it },
                    label = { Text("Cancel Window (hrs)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentGateway.entries.forEach { gw ->
                    FilterChip(selected = gateway == gw, onClick = { gateway = gw }, label = { Text(gw.name) })
                }
                listOf("SANDBOX", "PRODUCTION").forEach { m ->
                    FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                }
            }
            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it },
                label = { Text("WhatsApp Support Number") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = supportEmail,
                onValueChange = { supportEmail = it },
                label = { Text("Concierge Support Email") },
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSave(
                        current.copy(
                            depositPercent = (depositPct.toLongOrNull() ?: 30L).coerceIn(10L, 90L),
                            reservationExpiryHours = (expiryHours.toLongOrNull() ?: 48L).coerceIn(1L, 720L),
                            paymentDeadlineHours = (deadlineHours.toLongOrNull() ?: 72L).coerceIn(1L, 720L),
                            cancellationWindowHours = (cancelHours.toLongOrNull() ?: 24L).coerceIn(0L, 720L),
                            defaultGateway = gateway.name,
                            gatewayMode = mode,
                            whatsappNumber = whatsapp,
                            supportEmail = supportEmail
                        )
                    )
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("admin_save_policies_button")
            ) {
                Text("Save Platform Policies")
            }
        }
    }
}
