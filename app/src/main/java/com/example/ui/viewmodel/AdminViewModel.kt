package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AuditLog
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.CatalogService
import com.example.data.model.CustomerEnquiry
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentTransaction
import com.example.data.model.PlatformSettings
import com.example.data.model.RefundRecord
import com.example.data.model.UserProfile
import com.example.data.repository.AdminRepository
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminViewModel(
    private val adminRepository: AdminRepository,
    private val adminUid: String
) : ViewModel() {

    val customers: StateFlow<UiState<List<UserProfile>>> =
        adminRepository.observeAllCustomers()
            .toUiState("Failed to load customers")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allBookings: StateFlow<UiState<List<Booking>>> =
        adminRepository.observeAllBookings()
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .toUiState("Failed to load bookings")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allPayments: StateFlow<UiState<List<PaymentRecord>>> =
        adminRepository.observeAllPayments()
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .toUiState("Failed to load payments")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allTransactions: StateFlow<UiState<List<PaymentTransaction>>> =
        adminRepository.observeAllTransactions()
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .toUiState("Failed to load transactions")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allRefunds: StateFlow<UiState<List<RefundRecord>>> =
        adminRepository.observeAllRefunds()
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .toUiState("Failed to load refunds")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val allEnquiries: StateFlow<UiState<List<CustomerEnquiry>>> =
        adminRepository.observeAllEnquiries()
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .toUiState("Failed to load enquiries")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val auditLogs: StateFlow<UiState<List<AuditLog>>> =
        adminRepository.observeAuditLogs()
            .map { list -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L } }
            .toUiState("Failed to load audit logs")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _adminFeedback = MutableStateFlow<String?>(null)
    val adminFeedback: StateFlow<String?> = _adminFeedback.asStateFlow()

    fun clearFeedback() {
        _adminFeedback.value = null
    }

    fun updateBookingStatus(booking: Booking, status: BookingStatus, notes: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = adminRepository.updateBookingStatusByAdmin(booking, status, notes)
                _adminFeedback.value = res.fold(
                    onSuccess = { "${booking.bookingReference} updated to ${status.label}." },
                    onFailure = { it.localizedMessage ?: "Failed to update booking" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun verifyPaymentSettlement(payment: PaymentRecord, booking: Booking, gatewayTxRef: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = adminRepository.verifyPaymentSettlementByAdmin(payment, booking, gatewayTxRef)
                _adminFeedback.value = res.fold(
                    onSuccess = { "Verified ${BookingPricingCalculator.formatZar(payment.amountCents)} for ${booking.bookingReference}." },
                    onFailure = { it.localizedMessage ?: "Verification failed" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun processRefund(refund: RefundRecord, booking: Booking?, approve: Boolean, gatewayRefundId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = adminRepository.processRefundByAdmin(refund, booking, approve, gatewayRefundId)
                _adminFeedback.value = res.fold(
                    onSuccess = { "Refund ${if (approve) "marked REFUNDED" else "REJECTED"} for ${refund.bookingReference}." },
                    onFailure = { it.localizedMessage ?: "Refund processing failed" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun saveSettings(settings: PlatformSettings) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = adminRepository.savePlatformSettings(settings)
                _adminFeedback.value = res.fold(
                    onSuccess = { "Platform policies & gateway settings saved." },
                    onFailure = { it.localizedMessage ?: "Failed to save settings" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun publishDefaultCatalog() {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = adminRepository.publishDefaultCatalogIfEmpty()
                _adminFeedback.value = res.fold(
                    onSuccess = { count -> if (count > 0) "Published $count SA catalog listings." else "Catalog already populated." },
                    onFailure = { it.localizedMessage ?: "Failed to publish catalog" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun upsertService(service: CatalogService) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = adminRepository.upsertCatalogService(service)
                _adminFeedback.value = res.fold(
                    onSuccess = { "Saved catalog listing '${service.title}'." },
                    onFailure = { it.localizedMessage ?: "Failed to save listing" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun respondToEnquiry(enquiry: CustomerEnquiry, response: String, status: String) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = adminRepository.respondToEnquiry(enquiry, response, status)
                _adminFeedback.value = res.fold(
                    onSuccess = { "Enquiry updated ($status)." },
                    onFailure = { it.localizedMessage ?: "Failed to update enquiry" }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun buildCsvReport(bookings: List<Booking>, payments: List<PaymentRecord>): String {
        val sb = StringBuilder()
        sb.appendLine("BOOKING_REF,CUSTOMER_NAME,EMAIL,CATEGORY,DESTINATION,CHECK_IN,CHECK_OUT,BOOKING_STATUS,PAYMENT_STATUS,TOTAL_ZAR,PAID_ZAR,BALANCE_ZAR")
        bookings.forEach { b ->
            val total = BookingPricingCalculator.calculateGrandTotalCents(b.totalAmountCents, b.serviceFeeCents)
            sb.appendLine(
                listOf(
                    b.bookingReference,
                    escapeCsv(b.customerName),
                    escapeCsv(b.customerEmail),
                    b.serviceCategory,
                    escapeCsv(b.destination),
                    b.checkInDate,
                    b.checkOutDate,
                    b.bookingStatus,
                    b.paymentStatus,
                    String.format(java.util.Locale.US, "%.2f", total / 100.0),
                    String.format(java.util.Locale.US, "%.2f", b.amountPaidCents / 100.0),
                    String.format(java.util.Locale.US, "%.2f", b.balanceDueCents / 100.0)
                ).joinToString(",")
            )
        }
        sb.appendLine()
        sb.appendLine("PAYMENT_ID,BOOKING_REF,GATEWAY,TYPE,STATUS,AMOUNT_ZAR,GATEWAY_REF")
        payments.forEach { p ->
            sb.appendLine(
                listOf(
                    p.id,
                    p.bookingReference,
                    p.gateway,
                    p.paymentType,
                    p.status,
                    String.format(java.util.Locale.US, "%.2f", p.amountCents / 100.0),
                    escapeCsv(p.gatewayReference ?: "")
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String =
        "\"${value.replace("\"", "\"\"")}\""

    private fun <T> Flow<T>.toUiState(fallbackError: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w("AdminVM", "$fallbackError ($adminUid)", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
}
