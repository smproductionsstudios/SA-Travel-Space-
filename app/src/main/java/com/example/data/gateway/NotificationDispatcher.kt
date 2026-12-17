package com.example.data.gateway

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class EmailDispatchPayload(
    val to: String,
    val subject: String,
    val textBody: String,
    val eventType: String,
    val bookingReference: String? = null
)

@JsonClass(generateAdapter = true)
data class EmailDispatchResponse(
    val accepted: Boolean = false,
    val messageId: String? = null,
    val error: String? = null
)

interface EmailProviderApi {
    @POST("send")
    suspend fun sendEmail(
        @Header("Authorization") bearerToken: String,
        @Body payload: EmailDispatchPayload
    ): EmailDispatchResponse
}

data class EmailDispatchOutcome(
    val deliveryStatus: String,
    val providerMessageId: String?,
    val errorMessage: String?
)

class NotificationDispatcher {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun dispatchEmailIfConfigured(
        idToken: String?,
        recipient: String,
        subject: String,
        body: String,
        eventType: String,
        bookingReference: String? = null
    ): EmailDispatchOutcome {
        val url = BuildConfig.EMAIL_DISPATCH_API_URL
        if (url.isBlank() || url.startsWith("PENDING_") || !url.startsWith("http")) {
            return EmailDispatchOutcome(
                deliveryStatus = "PROVIDER_UNCONFIGURED",
                providerMessageId = null,
                errorMessage = "Email provider webhook (EMAIL_DISPATCH_API_URL) not yet configured."
            )
        }
        return try {
            val normalized = if (url.endsWith("/")) url else "$url/"
            val api = Retrofit.Builder()
                .baseUrl(normalized)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(EmailProviderApi::class.java)
            val resp = api.sendEmail(
                bearerToken = "Bearer ${idToken.orEmpty()}",
                payload = EmailDispatchPayload(
                    to = recipient,
                    subject = subject,
                    textBody = body,
                    eventType = eventType,
                    bookingReference = bookingReference
                )
            )
            if (resp.accepted && !resp.messageId.isNullOrBlank()) {
                EmailDispatchOutcome("QUEUED_PENDING_PROVIDER", resp.messageId, null)
            } else {
                EmailDispatchOutcome(
                    deliveryStatus = "QUEUED_PENDING_PROVIDER",
                    providerMessageId = null,
                    errorMessage = resp.error ?: "Awaiting email provider delivery webhook confirmation."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EmailDispatchOutcome(
                deliveryStatus = "QUEUED_PENDING_PROVIDER",
                providerMessageId = null,
                errorMessage = "Provider dispatch pending: ${e.localizedMessage ?: "network error"}"
            )
        }
    }

    companion object {
        fun resolveWhatsAppNumber(overrideNumber: String?): String {
            val candidate = overrideNumber?.trim().orEmpty()
            return if (candidate.isNotBlank() && candidate != "+27000000000") {
                candidate
            } else {
                BuildConfig.SUPPORT_WHATSAPP_NUMBER
            }
        }

        fun isWhatsAppConfigured(number: String): Boolean {
            val digits = number.filter { it.isDigit() }
            return digits.length >= 9 && number != "+27000000000"
        }

        fun openWhatsAppSupport(
            context: Context,
            whatsappNumber: String,
            prefilledText: String
        ): Boolean {
            val digits = whatsappNumber.filter { it.isDigit() }
            if (digits.length < 9 || whatsappNumber == "+27000000000") {
                return false
            }
            val encoded = URLEncoder.encode(prefilledText, "UTF-8")
            val uri = Uri.parse("https://wa.me/$digits?text=$encoded")
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            return try {
                context.startActivity(intent)
                true
            } catch (_: android.content.ActivityNotFoundException) {
                false
            }
        }
    }
}
