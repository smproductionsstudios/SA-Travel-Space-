package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.gateway.GatewayConfigStatus
import com.example.data.model.Booking
import com.example.data.model.CatalogService
import com.example.data.model.CustomerEnquiry
import com.example.data.model.NotificationRecord
import com.example.data.model.PaymentGateway
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentTransaction
import com.example.data.model.PlatformSettings
import com.example.data.model.PreferredContact
import com.example.data.model.RefundRecord
import com.example.data.model.UserProfile
import com.example.data.repository.BookingSubmissionInput
import com.example.data.repository.ConciergeRepository
import com.example.data.repository.PaymentInitiationResult
import com.example.domain.BookingPricingCalculator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class ConciergeViewModel(
    private val repository: ConciergeRepository,
    private val currentUserId: String,
    private val currentUserEmail: String?,
    private val currentUserEmailVerified: Boolean
) : ViewModel() {

    val gatewayConfigStatus: GatewayConfigStatus = repository.getGatewayConfigStatus()

    val isAdmin: StateFlow<Boolean> = repository.observeIsAdmin(
        userId = currentUserId,
        email = currentUserEmail,
        emailVerified = currentUserEmailVerified
    )
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(false)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toUiState("Failed to load profile")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val platformSettings: StateFlow<PlatformSettings> =
        repository.observePlatformSettings()
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(PlatformSettings(id = "config"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformSettings(id = "config"))

    val catalogServices: StateFlow<UiState<List<CatalogService>>> =
        repository.observeCatalogServices()
            .toUiState("Failed to load travel services")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val bookings: StateFlow<UiState<List<Booking>>> =
        repository.observeMyBookings(currentUserId)
            .onEach { list ->
                list.filter { BookingPricingCalculator.isReservationExpired(it) }
                    .forEach { expired ->
                        viewModelScope.launch { repository.expireUnpaidReservationIfDue(expired) }
                    }
            }
            .toUiState("Failed to load bookings")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val payments: StateFlow<UiState<List<PaymentRecord>>> =
        repository.observeMyPayments(currentUserId)
            .toUiState("Failed to load payments")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val transactions: StateFlow<UiState<List<PaymentTransaction>>> =
        repository.observeMyTransactions(currentUserId)
            .toUiState("Failed to load transactions")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val refunds: StateFlow<UiState<List<RefundRecord>>> =
        repository.observeMyRefunds(currentUserId)
            .toUiState("Failed to load refunds")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notifications: StateFlow<UiState<List<NotificationRecord>>> =
        repository.observeMyNotifications(currentUserId)
            .toUiState("Failed to load notifications")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val enquiries: StateFlow<UiState<List<CustomerEnquiry>>> =
        repository.observeMyEnquiries(currentUserId)
            .toUiState("Failed to load enquiries")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _latestPaymentAttempt = MutableStateFlow<PaymentInitiationResult?>(null)
    val latestPaymentAttempt: StateFlow<PaymentInitiationResult?> = _latestPaymentAttempt.asStateFlow()

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun clearLatestPaymentAttempt() {
        _latestPaymentAttempt.value = null
    }

    fun saveProfile(
        fullName: String,
        email: String,
        phoneNumber: String,
        preferredContact: PreferredContact,
        popiaConsent: Boolean,
        passportOrIdHint: String?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.saveUserProfile(
                    fullName = fullName,
                    email = email,
                    phoneNumber = phoneNumber,
                    preferredContact = preferredContact,
                    popiaConsent = popiaConsent,
                    passportOrIdHint = passportOrIdHint
                )
                _feedbackMessage.value = result.fold(
                    onSuccess = { "Customer profile saved securely." },
                    onFailure = { it.localizedMessage ?: "Failed to save profile" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitBooking(
        input: BookingSubmissionInput,
        onCreated: (Booking) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.submitBooking(input, platformSettings.value)
                result.fold(
                    onSuccess = { booking ->
                        _feedbackMessage.value = "Booking ${booking.bookingReference} created."
                        onCreated(booking)
                    },
                    onFailure = { err ->
                        _feedbackMessage.value = err.localizedMessage ?: "Booking submission failed"
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun initiatePayment(
        booking: Booking,
        gateway: PaymentGateway,
        paymentType: String,
        amountCents: Long
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.initiateGatewayPayment(booking, gateway, paymentType, amountCents)
                result.fold(
                    onSuccess = { res -> _latestPaymentAttempt.value = res },
                    onFailure = { err -> _feedbackMessage.value = err.localizedMessage ?: "Payment initiation failed" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun cancelBooking(booking: Booking, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.cancelEligibleBooking(booking, reason)
                _feedbackMessage.value = result.fold(
                    onSuccess = { "Booking ${booking.bookingReference} cancelled." },
                    onFailure = { it.localizedMessage ?: "Cancellation failed" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitEnquiry(
        customerName: String,
        customerEmail: String,
        bookingReference: String?,
        subject: String,
        message: String,
        onSubmitted: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = repository.submitEnquiry(customerName, customerEmail, bookingReference, subject, message)
                result.fold(
                    onSuccess = {
                        _feedbackMessage.value = "Concierge enquiry submitted."
                        onSubmitted()
                    },
                    onFailure = { err ->
                        _feedbackMessage.value = err.localizedMessage ?: "Enquiry submission failed"
                    }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("ConciergeVM", fallbackError, rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
}
