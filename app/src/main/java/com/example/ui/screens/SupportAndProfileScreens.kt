package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.auth.openGoogleAccountSecurity
import com.example.data.gateway.NotificationDispatcher
import com.example.data.model.CustomerEnquiry
import com.example.data.model.NotificationRecord
import com.example.data.model.PaymentRecord
import com.example.data.model.PlatformSettings
import com.example.data.model.PreferredContact
import com.example.data.model.RefundRecord
import com.example.data.model.UserProfile
import com.example.domain.BookingPricingCalculator
import com.example.ui.components.SectionHeaderRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.ConfirmedGreen
import com.example.ui.theme.ConfirmedGreenContainer
import com.example.ui.theme.PendingAmber
import com.example.ui.theme.PendingAmberContainer
import com.example.ui.viewmodel.UiState

@Composable
fun SupportScreen(
    userProfile: UserProfile?,
    settings: PlatformSettings,
    enquiriesState: UiState<List<CustomerEnquiry>>,
    notificationsState: UiState<List<NotificationRecord>>,
    isBusy: Boolean,
    onSubmitEnquiry: (bookingRef: String?, subject: String, message: String, onDone: () -> Unit) -> Unit,
    onOpenWhatsApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var bookingRef by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val whatsappNumber = NotificationDispatcher.resolveWhatsAppNumber(settings.whatsappNumber)
    val whatsappReady = NotificationDispatcher.isWhatsAppConfigured(whatsappNumber)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Concierge Support & Notifications",
                subtitle = "Direct WhatsApp desk, enquiries, and email delivery audit"
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.SupportAgent, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("WhatsApp Travel Concierge", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        text = if (whatsappReady) {
                            "Speak directly with SM Productions Studios concierge on $whatsappNumber."
                        } else {
                            "WhatsApp concierge number is currently a placeholder (+27000000000). Configure SUPPORT_WHATSAPP_NUMBER in Secrets or Admin Settings."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = onOpenWhatsApp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("support_whatsapp_button")
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (whatsappReady) "Chat on WhatsApp" else "Check WhatsApp Configuration")
                    }
                }
            }
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Submit Support Enquiry", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = bookingRef,
                        onValueChange = { bookingRef = it },
                        label = { Text("Booking Reference (Optional, e.g. SAT-2026-...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("enquiry_subject_input")
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text("Message *") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("enquiry_message_input")
                    )
                    if (!formError.isNullOrBlank()) {
                        Text(formError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            formError = when {
                                subject.trim().length < 3 -> "Subject must be at least 3 characters."
                                message.trim().length < 5 -> "Message must be at least 5 characters."
                                else -> null
                            }
                            if (formError == null) {
                                onSubmitEnquiry(
                                    bookingRef.takeIf { it.isNotBlank() },
                                    subject,
                                    message
                                ) {
                                    bookingRef = ""
                                    subject = ""
                                    message = ""
                                }
                            }
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("submit_enquiry_button")
                    ) {
                        Text("Send Enquiry to Concierge")
                    }
                }
            }
        }

        item {
            Text("My Support Enquiries", style = MaterialTheme.typography.titleMedium)
        }

        when (enquiriesState) {
            is UiState.Loading -> item { CircularProgressIndicator() }
            is UiState.Error -> item { Text(enquiriesState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                if (enquiriesState.data.isEmpty()) {
                    item {
                        Text("No support enquiries submitted yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(enquiriesState.data, key = { it.id }) { enq ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(enq.subject, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    StatusBadge(
                                        label = enq.status,
                                        containerColor = if (enq.status == "RESOLVED") ConfirmedGreenContainer else PendingAmberContainer,
                                        contentColor = if (enq.status == "RESOLVED") ConfirmedGreen else PendingAmber
                                    )
                                }
                                Text(enq.message, style = MaterialTheme.typography.bodySmall)
                                if (!enq.adminResponse.isNullOrBlank()) {
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Text("Concierge Reply: ${enq.adminResponse}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Email Notification Dispatch Log", style = MaterialTheme.typography.titleMedium)
            Text(
                text = "Delivery statuses reflect genuine provider API confirmation (never simulated).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when (notificationsState) {
            is UiState.Loading -> item { CircularProgressIndicator() }
            is UiState.Error -> item { Text(notificationsState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                if (notificationsState.data.isEmpty()) {
                    item {
                        Text("No notifications logged yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    items(notificationsState.data, key = { it.id }) { note ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(note.eventType, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                    StatusBadge(
                                        label = note.deliveryStatus,
                                        containerColor = if (note.deliveryStatus == "DELIVERED") ConfirmedGreenContainer else PendingAmberContainer,
                                        contentColor = if (note.deliveryStatus == "DELIVERED") ConfirmedGreen else PendingAmber
                                    )
                                }
                                Text(note.subject, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                if (!note.errorMessage.isNullOrBlank()) {
                                    Text(note.errorMessage, style = MaterialTheme.typography.labelSmall, color = PendingAmber)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    paymentsState: UiState<List<PaymentRecord>>,
    refundsState: UiState<List<RefundRecord>>,
    isBusy: Boolean,
    onSaveProfile: (
        fullName: String,
        email: String,
        phoneNumber: String,
        preferredContact: PreferredContact,
        popiaConsent: Boolean,
        passportOrIdHint: String?
    ) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var fullName by remember(userProfile) { mutableStateOf(userProfile?.fullName.orEmpty()) }
    var email by remember(userProfile) { mutableStateOf(userProfile?.email.orEmpty()) }
    var phone by remember(userProfile) { mutableStateOf(userProfile?.phoneNumber.orEmpty()) }
    var passportHint by remember(userProfile) { mutableStateOf(userProfile?.passportOrIdHint.orEmpty()) }
    var preferredContact by remember(userProfile) {
        mutableStateOf(PreferredContact.fromRaw(userProfile?.preferredContact))
    }
    var popiaConsent by remember(userProfile) { mutableStateOf(userProfile?.popiaConsent ?: true) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeaderRow(
                title = "Traveller Profile & Payments",
                subtitle = "POPIA privacy settings, payment history & Google security"
            )
        }

        item {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Personal Information", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Mobile / WhatsApp Number") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = passportHint,
                        onValueChange = { passportHint = it },
                        label = { Text("Passport / ID Reference Hint") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreferredContact.entries.forEach { method ->
                            FilterChip(
                                selected = preferredContact == method,
                                onClick = { preferredContact = method },
                                label = { Text(method.label) }
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = popiaConsent, onCheckedChange = { popiaConsent = it })
                        Text("POPIA data processing consent active", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            onSaveProfile(
                                fullName,
                                email,
                                phone,
                                preferredContact,
                                popiaConsent,
                                passportHint.takeIf { it.isNotBlank() }
                            )
                        },
                        enabled = !isBusy,
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_profile_button")
                    ) {
                        Text("Save Profile Changes")
                    }
                }
            }
        }

        item {
            Text("Payment History", style = MaterialTheme.typography.titleMedium)
        }
        when (paymentsState) {
            is UiState.Loading -> item { CircularProgressIndicator() }
            is UiState.Error -> item { Text(paymentsState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                if (paymentsState.data.isEmpty()) {
                    item { Text("No payments recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    items(paymentsState.data, key = { it.id }) { pay ->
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
                                    Text("${pay.bookingReference} • ${pay.gateway}", style = MaterialTheme.typography.titleSmall)
                                    Text("${pay.paymentType} • ${pay.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(BookingPricingCalculator.formatZar(pay.amountCents), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }

        if (refundsState is UiState.Success && refundsState.data.isNotEmpty()) {
            item { Text("Refund Requests", style = MaterialTheme.typography.titleMedium) }
            items(refundsState.data, key = { it.id }) { ref ->
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${ref.bookingReference} • ${ref.status}", style = MaterialTheme.typography.titleSmall)
                            Text(ref.reason, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(BookingPricingCalculator.formatZar(ref.amountCents), style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { openGoogleAccountSecurity(context) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Google Password & Security Settings")
                }
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }
}
