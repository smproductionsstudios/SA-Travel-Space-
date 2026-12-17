package com.example.ui.screens

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.gateway.CheckoutLaunchResult
import com.example.data.gateway.GatewayConfigStatus
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.PaymentGateway
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentStatus
import com.example.data.model.PlatformSettings
import com.example.data.model.ServiceCategory
import com.example.data.repository.PaymentInitiationResult
import com.example.domain.BookingPricingCalculator
import com.example.ui.components.BookingStatusBadge
import com.example.ui.components.MetricCard
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.SectionHeaderRow
import com.example.ui.theme.ConfirmedGreen
import com.example.ui.theme.InfoIndigo
import com.example.ui.theme.InfoIndigoContainer
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberContainer
import com.example.ui.viewmodel.UiState
import com.example.util.ReceiptPdfGenerator
import java.text.SimpleDateFormat
import java.util.Locale

private enum class BookingDashboardFilter(val label: String) {
    ALL("All"),
    CONFIRMED("Confirmed"),
    PENDING_PAY("Pending & Pay Later"),
    CANCELLED_EXPIRED("Cancelled / Expired")
}

@Composable
fun CustomerDashboardScreen(
    bookingsState: UiState<List<Booking>>,
    onOpenBooking: (Booking) -> Unit,
    onNewBooking: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(BookingDashboardFilter.ALL) }

    when (bookingsState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(bookingsState.message, color = MaterialTheme.colorScheme.error)
            }
        }
        is UiState.Success -> {
            val all = bookingsState.data
            val totalPaid = all.sumOf { it.amountPaidCents }
            val totalBalance = all.filter {
                val st = BookingStatus.fromRaw(it.bookingStatus)
                st != BookingStatus.CANCELLED && st != BookingStatus.EXPIRED
            }.sumOf { it.balanceDueCents }
            val confirmedCount = all.count { BookingStatus.fromRaw(it.bookingStatus) == BookingStatus.CONFIRMED }
            val pendingCount = all.count {
                val st = BookingStatus.fromRaw(it.bookingStatus)
                st == BookingStatus.PENDING || st == BookingStatus.AWAITING_PAYMENT || st == BookingStatus.AWAITING_SUPPLIER_CONFIRMATION
            }

            val filtered = all.filter { b ->
                val st = BookingStatus.fromRaw(b.bookingStatus)
                when (filter) {
                    BookingDashboardFilter.ALL -> true
                    BookingDashboardFilter.CONFIRMED -> st == BookingStatus.CONFIRMED || st == BookingStatus.COMPLETED
                    BookingDashboardFilter.PENDING_PAY -> st == BookingStatus.PENDING || st == BookingStatus.AWAITING_PAYMENT || st == BookingStatus.AWAITING_SUPPLIER_CONFIRMATION
                    BookingDashboardFilter.CANCELLED_EXPIRED -> st == BookingStatus.CANCELLED || st == BookingStatus.EXPIRED
                }
            }

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SectionHeaderRow(
                        title = "My Trips & Reservations",
                        subtitle = "Track progress, complete balances & download ZAR receipts",
                        trailing = {
                            Button(
                                onClick = onNewBooking,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("New Booking")
                            }
                        }
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricCard(
                            title = "Upcoming / Confirmed",
                            value = confirmedCount.toString(),
                            subtitle = "$pendingCount pending action",
                            modifier = Modifier.weight(1f)
                        )
                        MetricCard(
                            title = "Balance Due (ZAR)",
                            value = BookingPricingCalculator.formatZar(totalBalance),
                            subtitle = "Paid: ${BookingPricingCalculator.formatZar(totalPaid)}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BookingDashboardFilter.entries) { f ->
                            FilterChip(
                                selected = filter == f,
                                onClick = { filter = f },
                                label = { Text(f.label) }
                            )
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No bookings in this view yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Explore flights, hotels, guesthouses, car rentals, or conference spaces to create your first booking reference.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = onNewBooking,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Explore Travel Services")
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { booking ->
                        BookingSummaryCard(
                            booking = booking,
                            onClick = { onOpenBooking(booking) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingSummaryCard(
    booking: Booking,
    onClick: () -> Unit
) {
    val bStatus = BookingStatus.fromRaw(booking.bookingStatus)
    val pStatus = PaymentStatus.fromRaw(booking.paymentStatus)
    val cat = ServiceCategory.fromRaw(booking.serviceCategory)
    val grandTotal = BookingPricingCalculator.calculateGrandTotalCents(booking.totalAmountCents, booking.serviceFeeCents)
    val progress = if (grandTotal > 0L) (booking.amountPaidCents.toFloat() / grandTotal.toFloat()).coerceIn(0f, 1f) else 0f

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("booking_card_${booking.bookingReference}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = booking.bookingReference,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = cat.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Text(
                text = booking.serviceTitle,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${if (booking.departureLocation.isNotBlank()) "${booking.departureLocation} -> " else ""}${booking.destination}  •  ${booking.checkInDate} to ${booking.checkOutDate}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookingStatusBadge(bStatus)
                PaymentStatusBadge(pStatus)
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total: ${BookingPricingCalculator.formatZar(grandTotal)}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Balance due: ${BookingPricingCalculator.formatZar(booking.balanceDueCents)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (booking.balanceDueCents > 0L) PendingAmber else ConfirmedGreen
                    )
                }
                OutlinedButton(
                    onClick = onClick,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(if (booking.balanceDueCents > 0L && BookingPricingCalculator.isBookingCancellable(booking)) "Pay / Manage" else "View Receipt")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingDetailAndCheckoutScreen(
    booking: Booking,
    bookingPayments: List<PaymentRecord>,
    settings: PlatformSettings,
    gatewayConfigStatus: GatewayConfigStatus,
    latestPaymentAttempt: PaymentInitiationResult?,
    isBusy: Boolean,
    onBack: () -> Unit,
    onInitiatePayment: (gateway: PaymentGateway, paymentType: String, amountCents: Long) -> Unit,
    onClearLatestAttempt: () -> Unit,
    onCancelBooking: (reason: String) -> Unit,
    onOpenWhatsAppForBooking: (Booking) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US) }

    val bStatus = BookingStatus.fromRaw(booking.bookingStatus)
    val pStatus = PaymentStatus.fromRaw(booking.paymentStatus)
    val grandTotal = BookingPricingCalculator.calculateGrandTotalCents(booking.totalAmountCents, booking.serviceFeeCents)
    val canPay = BookingPricingCalculator.isBookingCancellable(booking) && booking.balanceDueCents > 0L
    val canCancel = BookingPricingCalculator.isBookingCancellable(booking)

    var selectedGateway by remember { mutableStateOf(PaymentGateway.fromRaw(settings.defaultGateway)) }
    val paymentChoices = remember(booking.balanceDueCents, booking.depositRequiredCents, booking.amountPaidCents) {
        buildList {
            if (booking.amountPaidCents == 0L && booking.depositRequiredCents in 1L until booking.balanceDueCents) {
                add("DEPOSIT_PAYMENT" to booking.depositRequiredCents)
            }
            if (booking.balanceDueCents > 0L) {
                val label = if (booking.amountPaidCents > 0L) "BALANCE_SETTLEMENT" else "FULL_PAYMENT"
                add(label to booking.balanceDueCents)
            }
        }
    }
    var selectedChoiceIndex by remember(paymentChoices) { mutableStateOf(0) }

    var showCancelDialog by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf("") }

    val createPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        if (uri != null) {
            ReceiptPdfGenerator.writeBookingReceiptPdf(context, uri, booking, bookingPayments)
                .onSuccess {
                    Toast.makeText(context, "PDF receipt saved.", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "PDF export failed", Toast.LENGTH_LONG).show()
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(booking.bookingReference) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("booking_detail_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 660.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Status Card
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = ServiceCategory.fromRaw(booking.serviceCategory).displayName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = booking.serviceTitle,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BookingStatusBadge(bStatus)
                            PaymentStatusBadge(pStatus)
                        }
                        if (!booking.reservationReference.isNullOrBlank()) {
                            Text(
                                text = "Reservation Hold Reference: ${booking.reservationReference}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        booking.reservationExpiresAt?.let { exp ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = PendingAmber)
                                Text(
                                    text = "Reservation Expires: ${dateFmt.format(exp.toDate())}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PendingAmber
                                )
                            }
                        }
                        booking.paymentDeadlineAt?.let { dl ->
                            Text(
                                text = "Payment Deadline: ${dateFmt.format(dl.toDate())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Itinerary & Requirements
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("Itinerary & Traveller Details", style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider()
                        DetailPair("Route / Destination", if (booking.departureLocation.isNotBlank()) "${booking.departureLocation} -> ${booking.destination}" else booking.destination)
                        DetailPair("Dates", "${booking.checkInDate} to ${booking.checkOutDate}")
                        DetailPair("Travellers", "${booking.adults} Adults, ${booking.children} Children")
                        DetailPair("Contact", "${booking.customerName} (${booking.customerPhone})")
                        if (booking.roomOrVehicleRequirements.isNotBlank()) {
                            DetailPair("Requirements", booking.roomOrVehicleRequirements)
                        }
                        if (booking.specialRequests.isNotBlank()) {
                            DetailPair("Special Requests", booking.specialRequests)
                        }
                        if (!booking.adminNotes.isNullOrBlank()) {
                            DetailPair("Concierge Notes", booking.adminNotes)
                        }
                    }
                }

                // Financial Ledger
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("ZAR Financial Summary", style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider()
                        DetailPair("Base Amount", BookingPricingCalculator.formatZar(booking.totalAmountCents))
                        DetailPair("Concierge & Service Fee", BookingPricingCalculator.formatZar(booking.serviceFeeCents))
                        DetailPair("Grand Total", BookingPricingCalculator.formatZar(grandTotal), bold = true)
                        DetailPair("Deposit Requirement", BookingPricingCalculator.formatZar(booking.depositRequiredCents))
                        DetailPair("Verified Amount Paid", BookingPricingCalculator.formatZar(booking.amountPaidCents))
                        DetailPair("Outstanding Balance", BookingPricingCalculator.formatZar(booking.balanceDueCents), bold = true)
                    }
                }

                // Payment Gateway Checkout Section
                if (canPay && paymentChoices.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Secure South African Gateway Checkout", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "Payments are verified exclusively via authenticated server-side webhooks. Raw card details are never stored in this app.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Text("Select Amount to Pay", style = MaterialTheme.typography.titleSmall)
                            paymentChoices.forEachIndexed { idx, (type, amt) ->
                                val title = when (type) {
                                    "DEPOSIT_PAYMENT" -> "Pay Required Deposit (${BookingPricingCalculator.formatZar(amt)})"
                                    "BALANCE_SETTLEMENT" -> "Settle Remaining Balance (${BookingPricingCalculator.formatZar(amt)})"
                                    else -> "Pay Full Amount (${BookingPricingCalculator.formatZar(amt)})"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { selectedChoiceIndex = idx }
                                ) {
                                    RadioButton(
                                        selected = selectedChoiceIndex == idx,
                                        onClick = { selectedChoiceIndex = idx }
                                    )
                                    Text(title, style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            Text("Select Payment Gateway", style = MaterialTheme.typography.titleSmall)
                            PaymentGateway.entries.forEach { gw ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clickable { selectedGateway = gw }
                                ) {
                                    RadioButton(
                                        selected = selectedGateway == gw,
                                        onClick = { selectedGateway = gw }
                                    )
                                    Text(gw.displayName, style = MaterialTheme.typography.bodyMedium)
                                }
                            }

                            latestPaymentAttempt?.let { attempt ->
                                when (val launch = attempt.launchResult) {
                                    is CheckoutLaunchResult.ReadyToLaunchUrl -> {
                                        Surface(
                                            color = InfoIndigoContainer,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = "Checkout session ready (${if (launch.usingSandbox) "Sandbox" else "Live"}). Returning from gateway will NOT mark paid until webhook verification completes.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = InfoIndigo
                                                )
                                                Button(
                                                    onClick = {
                                                        try {
                                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(launch.checkoutUrl)))
                                                        } catch (_: ActivityNotFoundException) {
                                                            Toast.makeText(context, "No browser app available to open checkout URL.", Toast.LENGTH_LONG).show()
                                                        }
                                                        onClearLatestAttempt()
                                                    },
                                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                                ) {
                                                    Text("Open Gateway Checkout")
                                                }
                                            }
                                        }
                                    }
                                    is CheckoutLaunchResult.PendingConfiguration -> {
                                        Surface(
                                            color = PendingAmberContainer,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "Gateway Credentials Pending",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = PendingAmber
                                                )
                                                Text(
                                                    text = launch.reason,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = PendingAmber
                                                )
                                                Text(
                                                    text = "Required env vars: ${launch.missingEnvVars.joinToString(", ")}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = PendingAmber
                                                )
                                            }
                                        }
                                    }
                                    is CheckoutLaunchResult.Error -> {
                                        Surface(
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = launch.message,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = {
                                    val (pType, pAmt) = paymentChoices[selectedChoiceIndex.coerceIn(paymentChoices.indices)]
                                    onInitiatePayment(selectedGateway, pType, pAmt)
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("checkout_pay_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Default.Payment, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        if (gatewayConfigStatus.backendWebhookConfigured) {
                                            "Proceed to ${selectedGateway.name} Checkout"
                                        } else {
                                            "Record Payment Intent & Check Gateway"
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Payment Attempts / History for this booking
                if (bookingPayments.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Payment Records", style = MaterialTheme.typography.titleMedium)
                            bookingPayments.forEach { payment ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${payment.gateway} • ${payment.paymentType}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Status: ${payment.status}${payment.gatewayReference?.let { " | Ref: $it" } ?: ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = BookingPricingCalculator.formatZar(payment.amountCents),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (payment.status == "VERIFIED") ConfirmedGreen else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }

                // Document & Action Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            try {
                                createPdfLauncher.launch("${booking.bookingReference}_Receipt.pdf")
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, "Document picker unavailable on this device.", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("download_receipt_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onOpenWhatsAppForBooking(booking) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp", maxLines = 1)
                    }
                }

                if (canCancel) {
                    OutlinedButton(
                        onClick = { showCancelDialog = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cancel_booking_button")
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cancel Booking / Request Refund")
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showCancelDialog) {
        AlertDialog(
            onDismissRequest = { showCancelDialog = false },
            title = { Text("Cancel ${booking.bookingReference}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (booking.amountPaidCents > 0L) {
                            "Cancelling will mark payment status as REFUND_PENDING and submit a refund request for ${BookingPricingCalculator.formatZar(booking.amountPaidCents)}."
                        } else {
                            "Cancelling will release this reservation hold immediately."
                        }
                    )
                    OutlinedTextField(
                        value = cancelReason,
                        onValueChange = { cancelReason = it },
                        label = { Text("Reason for cancellation") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCancelDialog = false
                        onCancelBooking(cancelReason)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Confirm Cancellation")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text("Keep Booking")
                }
            }
        )
    }
}

@Composable
private fun DetailPair(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.weight(0.58f)
        )
    }
}
