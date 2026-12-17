package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.gateway.GatewayConfigStatus
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.PaymentOption
import com.example.data.model.PaymentStatus
import com.example.data.model.PlatformSettings
import com.example.data.model.PreferredContact
import com.example.data.model.ServiceCategory
import com.example.data.model.UserProfile
import com.example.data.repository.BookingSubmissionInput
import com.example.data.repository.CatalogDefaults
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BookingDetailAndCheckoutScreen
import com.example.ui.screens.BookingFormScreen
import com.example.ui.screens.CustomerDashboardScreen
import com.example.ui.screens.CustomerRegistrationScreen
import com.example.ui.screens.ExploreHomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SupportScreen
import com.example.ui.theme.SaTravelConciergeTheme
import com.example.ui.viewmodel.UiState
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-420dpi")
class ConciergeUiInteractionRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun defaultGatewayConfig() = GatewayConfigStatus(
        backendWebhookConfigured = false,
        payFastConfigured = false,
        yocoConfigured = false,
        payFastSandbox = true,
        emailProviderConfigured = false,
        whatsappConfigured = false
    )

    private fun sampleBooking() = Booking(
        id = "bk-1",
        userId = "uid-1",
        bookingReference = "SAT-2026-1001",
        serviceCategory = ServiceCategory.DOMESTIC_FLIGHT.name,
        serviceTitle = "JNB to Cape Town Return",
        customerName = "Thabo Mokoena",
        customerEmail = "thabo@example.co.za",
        customerPhone = "+27 82 555 0199",
        departureLocation = "Johannesburg (JNB)",
        destination = "Cape Town (CPT)",
        checkInDate = "2026-12-24",
        checkOutDate = "2026-12-28",
        bookingStatus = BookingStatus.AWAITING_PAYMENT.name,
        paymentStatus = PaymentStatus.UNPAID.name,
        totalAmountCents = 300_000L,
        serviceFeeCents = 20_000L,
        depositRequiredCents = 96_000L,
        balanceDueCents = 320_000L
    )

    @Test
    fun `auth screen buttons are enabled and respond to taps without overlay blocking`() {
        composeRule.setContent {
            SaTravelConciergeTheme {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()

        composeRule.onNodeWithTag("password_recovery_link")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()

        composeRule.waitForIdle()
    }

    @Test
    fun `customer registration inputs checkbox and submit respond to taps`() {
        var submittedName: String? = null
        var signedOutClicked = false

        composeRule.setContent {
            SaTravelConciergeTheme {
                CustomerRegistrationScreen(
                    initialName = "Thabo Mokoena",
                    initialEmail = "thabo@example.co.za",
                    emailVerified = true,
                    isBusy = false,
                    feedbackMessage = null,
                    onSubmitProfile = { fullName, _, _, _, _, _ ->
                        submittedName = fullName
                    },
                    onSignOut = { signedOutClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("reg_phone_input")
            .performScrollTo()
            .performTextInput("+27 82 555 0199")

        composeRule.onNodeWithTag("reg_popia_checkbox")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("reg_submit_button")
            .performScrollTo()
            .assertIsEnabled()
            .performClick()

        composeRule.waitForIdle()
        assertEquals("Thabo Mokoena", submittedName)

        composeRule.onNodeWithTag("reg_sign_out_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(signedOutClicked)
    }

    @Test
    fun `explore screen category filters custom cta whatsapp and service book buttons respond`() {
        var bookedServiceId: String? = null
        var customBookingCategory: ServiceCategory? = null
        var whatsappOpened = false

        composeRule.setContent {
            SaTravelConciergeTheme {
                ExploreHomeScreen(
                    userProfile = UserProfile(fullName = "Sandile Masuku"),
                    catalogState = UiState.Success(CatalogDefaults.defaultServices),
                    settings = PlatformSettings(),
                    gatewayConfigStatus = defaultGatewayConfig(),
                    onSelectServiceToBook = { bookedServiceId = it.id },
                    onStartCustomBooking = { customBookingCategory = it },
                    onOpenWhatsApp = { whatsappOpened = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("hero_whatsapp_button").performClick()
        composeRule.waitForIdle()
        assertTrue(whatsappOpened)

        composeRule.onNodeWithTag("explore_category_row")
            .performScrollToNode(hasTestTag("filter_hotel"))
        composeRule.onNodeWithTag("filter_hotel").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("custom_booking_cta").performClick()
        composeRule.waitForIdle()
        assertEquals(ServiceCategory.HOTEL, customBookingCategory)

        composeRule.onNodeWithTag("explore_category_row")
            .performScrollToNode(hasTestTag("filter_all_services"))
        composeRule.onNodeWithTag("filter_all_services").performClick()
        composeRule.waitForIdle()

        val firstService = CatalogDefaults.defaultServices.first()
        composeRule.onNodeWithTag("explore_list")
            .performScrollToNode(hasTestTag("book_service_${firstService.id}"))
        composeRule.onNodeWithTag("book_service_${firstService.id}").performClick()
        composeRule.waitForIdle()
        assertEquals(firstService.id, bookedServiceId)
    }

    @Test
    fun `booking form payment options submit and back button work`() {
        var submittedInput: BookingSubmissionInput? = null
        var navigatedBack = false

        composeRule.setContent {
            SaTravelConciergeTheme {
                BookingFormScreen(
                    initialCategory = ServiceCategory.HOTEL,
                    selectedService = CatalogDefaults.defaultServices.first { it.category == ServiceCategory.HOTEL.name },
                    userProfile = UserProfile(
                        fullName = "Thabo Mokoena",
                        email = "thabo@example.co.za",
                        phoneNumber = "+27 82 555 0199",
                        popiaConsent = true,
                        preferredContact = PreferredContact.EMAIL.name
                    ),
                    settings = PlatformSettings(depositPercent = 30L),
                    isBusy = false,
                    onBack = { navigatedBack = true },
                    onSubmitBooking = { submittedInput = it }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("payment_option_reserve_now_pay_later")
            .performScrollTo()
            .performClick()

        composeRule.onNodeWithTag("submit_booking_button")
            .performScrollTo()
            .performClick()

        composeRule.waitForIdle()
        assertNotNull(submittedInput)
        assertEquals(PaymentOption.RESERVE_NOW_PAY_LATER, submittedInput?.paymentOption)

        composeRule.onNodeWithTag("booking_form_back_button").performClick()
        composeRule.waitForIdle()
        assertTrue(navigatedBack)
    }

    @Test
    fun `customer dashboard booking card tap opens booking detail`() {
        val booking = sampleBooking()
        var openedBooking: Booking? = null

        composeRule.setContent {
            SaTravelConciergeTheme {
                CustomerDashboardScreen(
                    bookingsState = UiState.Success(listOf(booking)),
                    onOpenBooking = { openedBooking = it },
                    onNewBooking = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("booking_card_${booking.bookingReference}")
            .performClick()
        composeRule.waitForIdle()
        assertEquals(booking.id, openedBooking?.id)
    }

    @Test
    fun `booking detail checkout pay cancel button and back button respond to taps`() {
        val booking = sampleBooking()
        var paymentInitiatedAmount = 0L
        var backClicked = false

        composeRule.setContent {
            SaTravelConciergeTheme {
                BookingDetailAndCheckoutScreen(
                    booking = booking,
                    bookingPayments = emptyList(),
                    settings = PlatformSettings(),
                    gatewayConfigStatus = defaultGatewayConfig(),
                    latestPaymentAttempt = null,
                    isBusy = false,
                    onBack = { backClicked = true },
                    onInitiatePayment = { _, _, amt -> paymentInitiatedAmount = amt },
                    onClearLatestAttempt = {},
                    onCancelBooking = {},
                    onOpenWhatsAppForBooking = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("checkout_pay_button")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(paymentInitiatedAmount > 0L)

        composeRule.onNodeWithTag("cancel_booking_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()

        composeRule.onNodeWithTag("booking_detail_back_button").performClick()
        composeRule.waitForIdle()
        assertTrue(backClicked)
    }

    @Test
    fun `support screen whatsapp and enquiry form respond to taps`() {
        var enquirySubmitted = false
        var whatsappClicked = false

        composeRule.setContent {
            SaTravelConciergeTheme {
                SupportScreen(
                    userProfile = UserProfile(fullName = "Thabo Mokoena", email = "thabo@example.co.za"),
                    settings = PlatformSettings(),
                    enquiriesState = UiState.Success(emptyList()),
                    notificationsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onSubmitEnquiry = { _, _, _, onDone ->
                        enquirySubmitted = true
                        onDone()
                    },
                    onOpenWhatsApp = { whatsappClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("support_whatsapp_button").performClick()
        composeRule.waitForIdle()
        assertTrue(whatsappClicked)

        composeRule.onNodeWithTag("enquiry_subject_input")
            .performTextInput("Airport transfer request")
        composeRule.onNodeWithTag("enquiry_message_input")
            .performTextInput("Please arrange pickup from CPT terminal at 10:00.")
        composeRule.onNodeWithTag("submit_enquiry_button")
            .performClick()
        composeRule.waitForIdle()
        assertTrue(enquirySubmitted)
    }

    @Test
    fun `profile screen save and sign out buttons respond to taps`() {
        var profileSaved = false
        var signOutClicked = false

        composeRule.setContent {
            SaTravelConciergeTheme {
                ProfileScreen(
                    userProfile = UserProfile(
                        fullName = "Thabo Mokoena",
                        email = "thabo@example.co.za",
                        phoneNumber = "+27 82 555 0199"
                    ),
                    paymentsState = UiState.Success(emptyList()),
                    refundsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onSaveProfile = { _, _, _, _, _, _ -> profileSaved = true },
                    onSignOut = { signOutClicked = true }
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("save_profile_button")
            .performClick()
        composeRule.waitForIdle()
        assertTrue(profileSaved)

        composeRule.onNodeWithTag("sign_out_button")
            .performClick()
        composeRule.waitForIdle()
        assertTrue(signOutClicked)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-420dpi")
class MainActivityLaunchInteractionTest {

    @get:Rule(order = 0)
    val firebaseInitRule = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            if (FirebaseApp.getApps(context).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId("1:1234567890:android:testapp")
                    .setApiKey("AIzaSyTestKeyForRobolectricUiTests000000")
                    .setProjectId("gen-lang-client-0076289409")
                    .build()
                FirebaseApp.initializeApp(context, options)
            }
        }
    }

    @get:Rule(order = 1)
    val activityRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `cold launch displays responsive sign in controls with no blocking overlay`() {
        activityRule.waitForIdle()

        activityRule.onNodeWithTag("google_sign_in_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()

        activityRule.onNodeWithTag("password_recovery_link")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()

        activityRule.waitForIdle()
    }
}
