package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.gateway.GatewayConfigStatus
import com.example.data.model.CatalogService
import com.example.data.model.PaymentOption
import com.example.data.model.PlatformSettings
import com.example.data.model.ServiceCategory
import com.example.data.model.UserProfile
import com.example.data.repository.BookingSubmissionInput
import com.example.domain.BookingPricingCalculator
import com.example.ui.components.DatePickerField
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.components.resolveTravelDrawable
import com.example.ui.theme.InfoIndigo
import com.example.ui.theme.InfoIndigoContainer
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberContainer
import com.example.ui.viewmodel.UiState

@Composable
fun ExploreHomeScreen(
    userProfile: UserProfile?,
    catalogState: UiState<List<CatalogService>>,
    settings: PlatformSettings,
    gatewayConfigStatus: GatewayConfigStatus,
    onSelectServiceToBook: (CatalogService) -> Unit,
    onStartCustomBooking: (ServiceCategory) -> Unit,
    onOpenWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf<ServiceCategory?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("explore_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            // Luxury Editorial Hero Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .clip(MaterialTheme.shapes.large)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_cape_town_1797459471500),
                    contentDescription = "South Africa luxury travel hero",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.15f),
                                    Color(0xFF0D3B3E).copy(alpha = 0.88f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(
                            label = "ZAR CONCIERGE",
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = Color.White
                        )
                        StatusBadge(
                            label = "${settings.depositPercent}% Deposit | ${settings.reservationExpiryHours}h Hold",
                            containerColor = Color.White.copy(alpha = 0.2f),
                            contentColor = Color.White
                        )
                    }
                    Text(
                        text = "Welcome, ${userProfile?.fullName?.split(" ")?.firstOrNull() ?: "Traveller"}",
                        style = MaterialTheme.typography.headlineLarge,
                        color = Color.White
                    )
                    Text(
                        text = "Curated domestic & international flights, boutique stays, fleet rentals, and executive conference spaces.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }
            }
        }

        item {
            // Quick Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onStartCustomBooking(selectedCategory ?: ServiceCategory.DOMESTIC_FLIGHT) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("custom_booking_cta")
                ) {
                    Icon(Icons.Default.Flight, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Custom Concierge Booking", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenWhatsApp,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("hero_whatsapp_button")
                ) {
                    Icon(Icons.Default.Chat, contentDescription = "WhatsApp Support", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }
        }

        item {
            // Gateway Transparency Strip
            Surface(
                color = if (gatewayConfigStatus.backendWebhookConfigured) InfoIndigoContainer else PendingAmberContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.Info,
                        contentDescription = null,
                        tint = if (gatewayConfigStatus.backendWebhookConfigured) InfoIndigo else PendingAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (gatewayConfigStatus.backendWebhookConfigured) {
                            "PayFast & Yoco webhook verification active (${settings.gatewayMode}). Supplier confirmation required before final ticketing."
                        } else {
                            "Supplier confirmation is required for all bookings. Gateway webhook credentials (PayFast / Yoco) can be configured in Secrets."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (gatewayConfigStatus.backendWebhookConfigured) InfoIndigo else PendingAmber
                    )
                }
            }
        }

        item {
            SectionHeaderRow(
                title = "8 Concierge Categories",
                subtitle = "Filter curated packages or request a custom itinerary"
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.testTag("explore_category_row")
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All 8 Services") },
                        modifier = Modifier.testTag("filter_all_services")
                    )
                }
                items(ServiceCategory.entries) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        label = { Text(category.shortLabel) },
                        modifier = Modifier.testTag("filter_${category.name.lowercase()}")
                    )
                }
            }
        }

        when (catalogState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = catalogState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                val filtered = catalogState.data.filter { svc ->
                    svc.active && (selectedCategory == null || svc.category == selectedCategory?.name)
                }
                if (filtered.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No pre-listed package in this filter",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Submit a bespoke concierge booking request for ${selectedCategory?.displayName ?: "your trip"} and our team will confirm supplier availability.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Button(
                                    onClick = { onStartCustomBooking(selectedCategory ?: ServiceCategory.HOTEL) },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Request Custom Booking")
                                }
                            }
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { service ->
                        CatalogServiceCard(
                            service = service,
                            onBookClick = { onSelectServiceToBook(service) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogServiceCard(
    service: CatalogService,
    onBookClick: () -> Unit
) {
    val category = ServiceCategory.fromRaw(service.category)
    val totalCents = BookingPricingCalculator.calculateGrandTotalCents(service.basePriceCents, service.serviceFeeCents)

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onBookClick() }
            .testTag("service_card_${service.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(155.dp)
            ) {
                Image(
                    painter = painterResource(id = resolveTravelDrawable(service.imageKey)),
                    contentDescription = service.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(
                        label = category.displayName,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    )
                    if (service.supplierConfirmationRequired) {
                        StatusBadge(
                            label = "Supplier Confirmed",
                            containerColor = Color.Black.copy(alpha = 0.65f),
                            contentColor = Color.White
                        )
                    }
                }
                Text(
                    text = service.location,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                )
            }

            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = service.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = service.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${service.providerName}  •  ${service.capacityLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${BookingPricingCalculator.formatZar(totalCents)} ${service.unitLabel}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Incl. ${BookingPricingCalculator.formatZar(service.serviceFeeCents)} concierge fee",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onBookClick,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("book_service_${service.id}")
                    ) {
                        Text("Book Now")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingFormScreen(
    initialCategory: ServiceCategory,
    selectedService: CatalogService?,
    userProfile: UserProfile?,
    settings: PlatformSettings,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmitBooking: (BookingSubmissionInput) -> Unit
) {
    BackHandler(onBack = onBack)

    var category by remember(selectedService, initialCategory) {
        mutableStateOf(selectedService?.let { ServiceCategory.fromRaw(it.category) } ?: initialCategory)
    }
    var serviceTitle by remember(selectedService) {
        mutableStateOf(selectedService?.title ?: "${initialCategory.displayName} Concierge Request")
    }
    var departureLocation by remember(selectedService) {
        mutableStateOf(if (category.requiresDeparture) "Johannesburg (JNB)" else "")
    }
    var destination by remember(selectedService) {
        mutableStateOf(selectedService?.location ?: "Cape Town, South Africa")
    }
    var checkInDate by remember { mutableStateOf("2026-12-24") }
    var checkOutDate by remember { mutableStateOf("2026-12-28") }
    var adults by remember { mutableLongStateOf(2L) }
    var children by remember { mutableLongStateOf(0L) }
    var requirements by remember { mutableStateOf("") }
    var specialRequests by remember { mutableStateOf("") }

    var customerName by remember(userProfile) { mutableStateOf(userProfile?.fullName.orEmpty()) }
    var customerEmail by remember(userProfile) { mutableStateOf(userProfile?.email.orEmpty()) }
    var customerPhone by remember(userProfile) { mutableStateOf(userProfile?.phoneNumber.orEmpty()) }
    var paymentOption by remember { mutableStateOf(PaymentOption.FULL_PAYMENT) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val baseAmountCents = selectedService?.basePriceCents ?: when (category) {
        ServiceCategory.DOMESTIC_FLIGHT -> 320_000L
        ServiceCategory.INTERNATIONAL_FLIGHT -> 1_450_000L
        ServiceCategory.HOTEL -> 380_000L
        ServiceCategory.GUESTHOUSE_BNB -> 195_000L
        ServiceCategory.CAR_RENTAL -> 135_000L
        ServiceCategory.CONFERENCE_VENUE -> 1_650_000L
        ServiceCategory.MEETING_SPACE -> 420_000L
        ServiceCategory.HOLIDAY_ACCOMMODATION -> 590_000L
    }
    val serviceFeeCents = selectedService?.serviceFeeCents ?: 20_000L
    val grandTotalCents = BookingPricingCalculator.calculateGrandTotalCents(baseAmountCents, serviceFeeCents)
    val depositCents = BookingPricingCalculator.calculateDepositCents(grandTotalCents, settings.depositPercent)
    val supplierRequired = selectedService?.supplierConfirmationRequired ?: category.defaultSupplierConfirmation

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Create Travel Booking") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("booking_form_back_button")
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
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Service Category",
                    style = MaterialTheme.typography.titleSmall
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ServiceCategory.entries) { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = {
                                category = item
                                if (selectedService == null) {
                                    serviceTitle = "${item.displayName} Concierge Booking"
                                }
                            },
                            label = { Text(item.shortLabel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = serviceTitle,
                    onValueChange = { serviceTitle = it },
                    label = { Text("Service / Package Name *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("booking_service_title")
                )

                if (category.requiresDeparture) {
                    OutlinedTextField(
                        value = departureLocation,
                        onValueChange = { departureLocation = it },
                        label = { Text("Departure / Pick-up Location *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("booking_departure_input")
                    )
                }

                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text("Travel Destination / Venue City *") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("booking_destination_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DatePickerField(
                        label = if (category == ServiceCategory.DOMESTIC_FLIGHT || category == ServiceCategory.INTERNATIONAL_FLIGHT) "Departure Date *" else "Check-in Date *",
                        value = checkInDate,
                        onDateSelected = { checkInDate = it },
                        modifier = Modifier.weight(1f)
                    )
                    DatePickerField(
                        label = if (category == ServiceCategory.DOMESTIC_FLIGHT || category == ServiceCategory.INTERNATIONAL_FLIGHT) "Return Date *" else "Check-out Date *",
                        value = checkOutDate,
                        onDateSelected = { checkOutDate = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Travellers / Delegates Stepper Row
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StepperControl(
                            label = "Adults",
                            count = adults,
                            min = 1L,
                            onChange = { adults = it }
                        )
                        StepperControl(
                            label = "Children",
                            count = children,
                            min = 0L,
                            onChange = { children = it }
                        )
                    }
                }

                OutlinedTextField(
                    value = requirements,
                    onValueChange = { requirements = it },
                    label = { Text("Room / Vehicle / Venue Requirements") },
                    placeholder = { Text(category.requirementPrompt) },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("booking_requirements_input")
                )

                OutlinedTextField(
                    value = specialRequests,
                    onValueChange = { specialRequests = it },
                    label = { Text("Special Requests (Dietary, Transfers, Accessibility)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Customer Contact Details",
                    style = MaterialTheme.typography.titleSmall
                )
                OutlinedTextField(
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = customerEmail,
                        onValueChange = { customerEmail = it },
                        label = { Text("Email *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = { customerPhone = it },
                        label = { Text("Phone *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.weight(1f)
                    )
                }

                // ZAR Pricing Summary
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "ZAR Pricing Breakdown",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        PriceRow("Base Service Estimate", BookingPricingCalculator.formatZar(baseAmountCents))
                        PriceRow("Concierge & Booking Fee", BookingPricingCalculator.formatZar(serviceFeeCents))
                        PriceRow("Grand Total (ZAR)", BookingPricingCalculator.formatZar(grandTotalCents), bold = true)
                        PriceRow(
                            "Required Deposit (${settings.depositPercent}%)",
                            BookingPricingCalculator.formatZar(depositCents)
                        )
                        if (supplierRequired) {
                            Text(
                                text = "Supplier Availability Notice: Booking status will remain Pending / Awaiting Supplier Confirmation until verified by an administrator.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PendingAmber
                            )
                        }
                    }
                }

                Text(
                    text = "Select Payment Option",
                    style = MaterialTheme.typography.titleSmall
                )
                PaymentOption.entries.forEach { option ->
                    val amountHighlight = when (option) {
                        PaymentOption.FULL_PAYMENT -> BookingPricingCalculator.formatZar(grandTotalCents)
                        PaymentOption.DEPOSIT_PAYMENT -> "${BookingPricingCalculator.formatZar(depositCents)} now"
                        PaymentOption.RESERVE_NOW_PAY_LATER -> "R 0.00 now (${settings.reservationExpiryHours}h hold)"
                    }
                    Surface(
                        color = if (paymentOption == option) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { paymentOption = option }
                            .testTag("payment_option_${option.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = paymentOption == option,
                                onClick = { paymentOption = option }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${option.label}  •  $amountHighlight",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (!validationError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        validationError = when {
                            serviceTitle.trim().length < 2 -> "Please enter a service title."
                            category.requiresDeparture && departureLocation.trim().length < 2 -> "Please specify departure location."
                            destination.trim().length < 2 -> "Please specify travel destination."
                            checkInDate.trim().length < 8 || checkOutDate.trim().length < 8 -> "Please enter valid dates (YYYY-MM-DD)."
                            customerName.trim().length < 2 -> "Please enter customer name."
                            !customerEmail.contains("@") -> "Please enter a valid customer email."
                            customerPhone.trim().length < 5 -> "Please enter a valid phone number."
                            else -> null
                        }
                        if (validationError == null) {
                            onSubmitBooking(
                                BookingSubmissionInput(
                                    serviceCategory = category,
                                    serviceId = selectedService?.id,
                                    serviceTitle = serviceTitle,
                                    customerName = customerName,
                                    customerEmail = customerEmail,
                                    customerPhone = customerPhone,
                                    departureLocation = departureLocation,
                                    destination = destination,
                                    checkInDate = checkInDate,
                                    checkOutDate = checkOutDate,
                                    adults = adults,
                                    children = children,
                                    roomOrVehicleRequirements = requirements,
                                    specialRequests = specialRequests,
                                    supplierConfirmationRequired = supplierRequired,
                                    paymentOption = paymentOption,
                                    baseAmountCents = baseAmountCents,
                                    serviceFeeCents = serviceFeeCents
                                )
                            )
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_booking_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Submit Booking & Generate Reference")
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun StepperControl(
    label: String,
    count: Long,
    min: Long,
    onChange: (Long) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = label, style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.width(8.dp))
        IconButton(onClick = { if (count > min) onChange(count - 1) }) {
            Icon(Icons.Default.Remove, contentDescription = "Decrease $label")
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = { onChange(count + 1) }) {
            Icon(Icons.Default.Add, contentDescription = "Increase $label")
        }
    }
}

@Composable
private fun PriceRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
            color = if (bold) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}
