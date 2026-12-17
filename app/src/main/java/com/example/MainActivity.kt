package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.findActivity
import com.example.auth.signOutUser
import com.example.data.gateway.NotificationDispatcher
import com.example.data.model.CatalogService
import com.example.data.model.ServiceCategory
import com.example.data.repository.AdminRepository
import com.example.data.repository.ConciergeRepository
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingDetailAndCheckoutScreen
import com.example.ui.screens.BookingFormScreen
import com.example.ui.screens.CustomerDashboardScreen
import com.example.ui.screens.CustomerRegistrationScreen
import com.example.ui.screens.ExploreHomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.theme.SaTravelConciergeTheme
import com.example.ui.viewmodel.AdminViewModel
import com.example.ui.viewmodel.ConciergeViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SaTravelConciergeTheme {
                AppContent()
            }
        }
    }
}

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    EXPLORE("Explore", Icons.Filled.Explore, Icons.Outlined.Explore),
    TRIPS("My Trips", Icons.Filled.Luggage, Icons.Outlined.Luggage),
    SUPPORT("Support", Icons.Filled.SupportAgent, Icons.Outlined.SupportAgent),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
    ADMIN("Admin", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
}

@Composable
fun AppContent() {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedConciergeShell(
                currentUserId = user.uid,
                currentUserName = user.displayName.orEmpty(),
                currentUserEmail = user.email.orEmpty(),
                currentUserEmailVerified = user.isEmailVerified
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedConciergeShell(
    currentUserId: String,
    currentUserName: String,
    currentUserEmail: String,
    currentUserEmailVerified: Boolean
) {
    val context = LocalContext.current
    val activityContext = remember(context) { context.findActivity() ?: context }
    val scope = rememberCoroutineScope()
    val credentialManager = remember(activityContext) { CredentialManager.create(activityContext) }

    val viewModel: ConciergeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                ConciergeViewModel(
                    repository = ConciergeRepository(db),
                    currentUserId = currentUserId,
                    currentUserEmail = currentUserEmail,
                    currentUserEmailVerified = currentUserEmailVerified
                )
            }
        }
    )

    val userProfileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val settings by viewModel.platformSettings.collectAsStateWithLifecycle()
    val catalogState by viewModel.catalogServices.collectAsStateWithLifecycle()
    val bookingsState by viewModel.bookings.collectAsStateWithLifecycle()
    val paymentsState by viewModel.payments.collectAsStateWithLifecycle()
    val refundsState by viewModel.refunds.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notifications.collectAsStateWithLifecycle()
    val enquiriesState by viewModel.enquiries.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val latestPaymentAttempt by viewModel.latestPaymentAttempt.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val handleSignOut: () -> Unit = {
        signOutUser(credentialManager = credentialManager, scope = scope)
    }

    var bypassProfileGate by remember { mutableStateOf(false) }

    if (!bypassProfileGate) {
        when (val profileState = userProfileState) {
            is UiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.widthIn(max = 400.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = "Loading your SA Travel Space profile...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = handleSignOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("loading_sign_out_button")
                        ) {
                            Text("Switch Google Account")
                        }
                    }
                }
                return
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.widthIn(max = 460.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Could not load customer profile",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = profileState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { bypassProfileGate = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("continue_explore_on_error")
                            ) {
                                Text("Continue to Concierge")
                            }
                            OutlinedButton(
                                onClick = handleSignOut,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("error_sign_out_button")
                            ) {
                                Text("Switch Google Account")
                            }
                        }
                    }
                }
                return
            }
            is UiState.Success -> {
                if (profileState.data == null) {
                    CustomerRegistrationScreen(
                        initialName = currentUserName,
                        initialEmail = currentUserEmail,
                        emailVerified = currentUserEmailVerified,
                        isBusy = isBusy,
                        feedbackMessage = feedbackMessage,
                        onSubmitProfile = { fullName, email, phone, contact, consent, hint ->
                            viewModel.saveProfile(fullName, email, phone, contact, consent, hint)
                        },
                        onSignOut = handleSignOut
                    )
                    return
                }
            }
        }
    }

    val profile = (userProfileState as? UiState.Success)?.data
    val adminViewModel: AdminViewModel? = if (isAdmin) {
        viewModel(
            key = "admin_$currentUserId",
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY])
                    val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                    AdminViewModel(
                        adminRepository = AdminRepository(db),
                        adminUid = currentUserId
                    )
                }
            }
        )
    } else {
        null
    }

    val adminFeedback by (adminViewModel?.adminFeedback?.collectAsStateWithLifecycle() ?: remember { mutableStateOf(null) })
    LaunchedEffect(adminFeedback) {
        adminFeedback?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            adminViewModel?.clearFeedback()
        }
    }

    var currentTab by remember { mutableStateOf(AppTab.EXPLORE) }
    LaunchedEffect(isAdmin) {
        if (!isAdmin && currentTab == AppTab.ADMIN) {
            currentTab = AppTab.EXPLORE
        }
    }
    var activeBookingFormCategory by remember { mutableStateOf<ServiceCategory?>(null) }
    var activeBookingFormService by remember { mutableStateOf<CatalogService?>(null) }
    var selectedBookingId by remember { mutableStateOf<String?>(null) }

    val openWhatsApp: (String) -> Unit = { prefill ->
        val number = NotificationDispatcher.resolveWhatsAppNumber(settings.whatsappNumber)
        val launched = NotificationDispatcher.openWhatsAppSupport(context, number, prefill)
        if (!launched) {
            android.widget.Toast.makeText(
                context,
                "WhatsApp number not yet configured ($number). Set SUPPORT_WHATSAPP_NUMBER in Secrets or Admin Policies.",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
    }

    // Sub-screen 1: Booking Creation Form
    val bookingCategory = activeBookingFormCategory
    if (bookingCategory != null) {
        BookingFormScreen(
            initialCategory = bookingCategory,
            selectedService = activeBookingFormService,
            userProfile = profile,
            settings = settings,
            isBusy = isBusy,
            onBack = {
                activeBookingFormCategory = null
                activeBookingFormService = null
            },
            onSubmitBooking = { input ->
                viewModel.submitBooking(input) { createdBooking ->
                    activeBookingFormCategory = null
                    activeBookingFormService = null
                    selectedBookingId = createdBooking.id
                    currentTab = AppTab.TRIPS
                }
            }
        )
        return
    }

    // Sub-screen 2: Booking Detail & Gateway Checkout
    val allMyBookings = (bookingsState as? UiState.Success)?.data.orEmpty()
    val detailBooking = selectedBookingId?.let { id -> allMyBookings.firstOrNull { it.id == id } }
    if (detailBooking != null) {
        val allMyPayments = (paymentsState as? UiState.Success)?.data.orEmpty()
        val bookingPayments = allMyPayments.filter { it.bookingId == detailBooking.id }
        BookingDetailAndCheckoutScreen(
            booking = detailBooking,
            bookingPayments = bookingPayments,
            settings = settings,
            gatewayConfigStatus = viewModel.gatewayConfigStatus,
            latestPaymentAttempt = latestPaymentAttempt,
            isBusy = isBusy,
            onBack = {
                viewModel.clearLatestPaymentAttempt()
                selectedBookingId = null
            },
            onInitiatePayment = { gw, pType, amt ->
                viewModel.initiatePayment(detailBooking, gw, pType, amt)
            },
            onClearLatestAttempt = { viewModel.clearLatestPaymentAttempt() },
            onCancelBooking = { reason ->
                viewModel.cancelBooking(detailBooking, reason)
            },
            onOpenWhatsAppForBooking = { b ->
                openWhatsApp("Hello SA Travel Space Concierge, I need assistance with booking ${b.bookingReference} (${b.serviceTitle}).")
            }
        )
        return
    }

    val visibleTabs = if (isAdmin) AppTab.entries else AppTab.entries.filter { it != AppTab.ADMIN }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = "SA Travel Space Concierge",
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        visibleTabs.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentMod = Modifier
                        .widthIn(max = 920.dp)
                        .fillMaxSize()

                    when (currentTab) {
                        AppTab.EXPLORE -> ExploreHomeScreen(
                            userProfile = profile,
                            catalogState = catalogState,
                            settings = settings,
                            gatewayConfigStatus = viewModel.gatewayConfigStatus,
                            onSelectServiceToBook = { svc ->
                                activeBookingFormService = svc
                                activeBookingFormCategory = ServiceCategory.fromRaw(svc.category)
                            },
                            onStartCustomBooking = { cat ->
                                activeBookingFormService = null
                                activeBookingFormCategory = cat
                            },
                            onOpenWhatsApp = {
                                openWhatsApp("Hello SA Travel Space Concierge, I would like to enquire about a travel booking.")
                            },
                            modifier = contentMod
                        )

                        AppTab.TRIPS -> CustomerDashboardScreen(
                            bookingsState = bookingsState,
                            onOpenBooking = { b -> selectedBookingId = b.id },
                            onNewBooking = { currentTab = AppTab.EXPLORE },
                            modifier = contentMod
                        )

                        AppTab.SUPPORT -> SupportScreen(
                            userProfile = profile,
                            settings = settings,
                            enquiriesState = enquiriesState,
                            notificationsState = notificationsState,
                            isBusy = isBusy,
                            onSubmitEnquiry = { ref, subj, msg, onDone ->
                                viewModel.submitEnquiry(
                                    customerName = profile?.fullName ?: currentUserName,
                                    customerEmail = profile?.email ?: currentUserEmail,
                                    bookingReference = ref,
                                    subject = subj,
                                    message = msg,
                                    onSubmitted = onDone
                                )
                            },
                            onOpenWhatsApp = {
                                openWhatsApp("Hello SA Travel Space Concierge support desk, I need assistance.")
                            },
                            modifier = contentMod
                        )

                        AppTab.PROFILE -> ProfileScreen(
                            userProfile = profile,
                            paymentsState = paymentsState,
                            refundsState = refundsState,
                            isBusy = isBusy,
                            onSaveProfile = { fullName, email, phone, contact, consent, hint ->
                                viewModel.saveProfile(fullName, email, phone, contact, consent, hint)
                            },
                            onSignOut = handleSignOut,
                            modifier = contentMod
                        )

                        AppTab.ADMIN -> {
                            if (isAdmin && adminViewModel != null) {
                                AdminDashboardScreen(
                                    adminViewModel = adminViewModel,
                                    catalogState = catalogState,
                                    currentSettings = settings,
                                    modifier = contentMod
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
