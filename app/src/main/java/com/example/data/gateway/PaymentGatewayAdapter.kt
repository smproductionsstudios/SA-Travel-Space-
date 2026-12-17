package com.example.data.gateway

import android.net.Uri
import com.example.BuildConfig
import com.example.data.model.PaymentGateway
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path
import java.util.Locale
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class CreateCheckoutRequest(
    val paymentId: String,
    val bookingId: String,
    val bookingReference: String,
    val gateway: String,
    val paymentType: String,
    val amountCents: Long,
    val currency: String = "ZAR",
    val customerEmail: String,
    val customerName: String,
    val idempotencyKey: String
)

@JsonClass(generateAdapter = true)
data class CreateCheckoutResponse(
    val checkoutUrl: String? = null,
    val gatewayReference: String? = null,
    val status: String = "PENDING_VERIFICATION",
    val message: String? = null
)

@JsonClass(generateAdapter = true)
data class PaymentVerificationStatusResponse(
    val paymentId: String,
    val status: String,
    val gatewayReference: String? = null,
    val signatureVerified: Boolean = false
)

interface PaymentBackendApi {
    @POST("api/payments/create-checkout")
    suspend fun createCheckout(
        @Header("Authorization") bearerToken: String,
        @Body request: CreateCheckoutRequest
    ): CreateCheckoutResponse

    @GET("api/payments/status/{paymentId}")
    suspend fun getVerificationStatus(
        @Header("Authorization") bearerToken: String,
        @Path("paymentId") paymentId: String
    ): PaymentVerificationStatusResponse
}

data class GatewayConfigStatus(
    val backendWebhookConfigured: Boolean,
    val payFastConfigured: Boolean,
    val yocoConfigured: Boolean,
    val payFastSandbox: Boolean,
    val emailProviderConfigured: Boolean,
    val whatsappConfigured: Boolean
)

sealed interface CheckoutLaunchResult {
    data class ReadyToLaunchUrl(
        val checkoutUrl: String,
        val gatewayReference: String?,
        val usingSandbox: Boolean
    ) : CheckoutLaunchResult

    data class PendingConfiguration(
        val reason: String,
        val missingEnvVars: List<String>
    ) : CheckoutLaunchResult

    data class Error(val message: String) : CheckoutLaunchResult
}

class SouthAfricanPaymentGatewayAdapter {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    fun getConfigStatus(): GatewayConfigStatus {
        val backendUrl = BuildConfig.PAYMENT_BACKEND_BASE_URL
        val pfId = BuildConfig.PAYFAST_MERCHANT_ID
        val pfKey = BuildConfig.PAYFAST_MERCHANT_KEY
        val yocoPub = BuildConfig.YOCO_PUBLIC_KEY
        val emailUrl = BuildConfig.EMAIL_DISPATCH_API_URL
        val whatsapp = BuildConfig.SUPPORT_WHATSAPP_NUMBER

        return GatewayConfigStatus(
            backendWebhookConfigured = isConfiguredValue(backendUrl) && backendUrl.startsWith("https://"),
            payFastConfigured = isConfiguredValue(pfId) && isConfiguredValue(pfKey),
            yocoConfigured = isConfiguredValue(yocoPub),
            payFastSandbox = BuildConfig.PAYFAST_SANDBOX.equals("true", ignoreCase = true),
            emailProviderConfigured = isConfiguredValue(emailUrl) && emailUrl.startsWith("http"),
            whatsappConfigured = isConfiguredValue(whatsapp) && whatsapp != "+27000000000"
        )
    }

    suspend fun initiateCheckout(
        gateway: PaymentGateway,
        idToken: String,
        paymentId: String,
        bookingId: String,
        bookingReference: String,
        paymentType: String,
        amountCents: Long,
        customerName: String,
        customerEmail: String,
        idempotencyKey: String
    ): CheckoutLaunchResult {
        val status = getConfigStatus()
        val missing = mutableListOf<String>()

        if (!status.backendWebhookConfigured) {
            missing.add("PAYMENT_BACKEND_BASE_URL")
        }
        when (gateway) {
            PaymentGateway.PAYFAST -> {
                if (!status.payFastConfigured) {
                    missing.add("PAYFAST_MERCHANT_ID")
                    missing.add("PAYFAST_MERCHANT_KEY")
                }
            }
            PaymentGateway.YOCO -> {
                if (!status.yocoConfigured) {
                    missing.add("YOCO_PUBLIC_KEY")
                }
            }
        }

        if (missing.isNotEmpty()) {
            return CheckoutLaunchResult.PendingConfiguration(
                reason = "Payment confirmation requires authenticated server-side webhook verification and active ${gateway.name} merchant credentials. Your payment intent ($paymentId) has been safely recorded as PENDING_VERIFICATION with idempotency protection.",
                missingEnvVars = missing
            )
        }

        return try {
            val api = createBackendApi(BuildConfig.PAYMENT_BACKEND_BASE_URL)
            val response = api.createCheckout(
                bearerToken = "Bearer $idToken",
                request = CreateCheckoutRequest(
                    paymentId = paymentId,
                    bookingId = bookingId,
                    bookingReference = bookingReference,
                    gateway = gateway.name,
                    paymentType = paymentType,
                    amountCents = amountCents,
                    customerEmail = customerEmail,
                    customerName = customerName,
                    idempotencyKey = idempotencyKey
                )
            )
            val url = response.checkoutUrl ?: if (gateway == PaymentGateway.PAYFAST) {
                buildPayFastHostedUrl(
                    paymentId = paymentId,
                    bookingReference = bookingReference,
                    amountCents = amountCents,
                    customerName = customerName,
                    customerEmail = customerEmail,
                    backendBaseUrl = BuildConfig.PAYMENT_BACKEND_BASE_URL
                )
            } else null

            if (url.isNullOrBlank()) {
                CheckoutLaunchResult.Error(response.message ?: "Gateway did not return a checkout URL")
            } else {
                CheckoutLaunchResult.ReadyToLaunchUrl(
                    checkoutUrl = url,
                    gatewayReference = response.gatewayReference,
                    usingSandbox = status.payFastSandbox
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CheckoutLaunchResult.Error(
                "Unable to reach payment backend (${e.localizedMessage ?: "network error"}). Payment remains PENDING_VERIFICATION."
            )
        }
    }

    suspend fun pollServerVerification(
        idToken: String,
        paymentId: String
    ): Result<PaymentVerificationStatusResponse> {
        val status = getConfigStatus()
        if (!status.backendWebhookConfigured) {
            return Result.failure(IllegalStateException("Webhook backend URL not configured"))
        }
        return try {
            val api = createBackendApi(BuildConfig.PAYMENT_BACKEND_BASE_URL)
            Result.success(api.getVerificationStatus("Bearer $idToken", paymentId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildPayFastHostedUrl(
        paymentId: String,
        bookingReference: String,
        amountCents: Long,
        customerName: String,
        customerEmail: String,
        backendBaseUrl: String
    ): String {
        val baseHost = if (BuildConfig.PAYFAST_SANDBOX.equals("true", ignoreCase = true)) {
            "https://sandbox.payfast.co.za/eng/process"
        } else {
            "https://www.payfast.co.za/eng/process"
        }
        val zarAmount = String.format(Locale.US, "%.2f", amountCents / 100.0)
        val firstName = customerName.trim().split(" ").firstOrNull().orEmpty().ifBlank { "Traveller" }
        val cleanBackend = backendBaseUrl.trimEnd('/')

        return Uri.parse(baseHost).buildUpon()
            .appendQueryParameter("merchant_id", BuildConfig.PAYFAST_MERCHANT_ID)
            .appendQueryParameter("merchant_key", BuildConfig.PAYFAST_MERCHANT_KEY)
            .appendQueryParameter("notify_url", "$cleanBackend/api/webhooks/payfast-itn")
            .appendQueryParameter("m_payment_id", paymentId)
            .appendQueryParameter("amount", zarAmount)
            .appendQueryParameter("item_name", "SA Travel Space $bookingReference")
            .appendQueryParameter("name_first", firstName)
            .appendQueryParameter("email_address", customerEmail)
            .build()
            .toString()
    }

    private fun createBackendApi(baseUrl: String): PaymentBackendApi {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PaymentBackendApi::class.java)
    }

    private fun isConfiguredValue(value: String?): Boolean {
        return !value.isNullOrBlank() && !value.startsWith("PENDING_")
    }
}
