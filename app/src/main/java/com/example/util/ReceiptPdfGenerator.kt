package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.data.model.Booking
import com.example.data.model.BookingStatus
import com.example.data.model.PaymentRecord
import com.example.data.model.PaymentStatus
import com.example.data.model.ServiceCategory
import com.example.domain.BookingPricingCalculator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReceiptPdfGenerator {

    fun writeBookingReceiptPdf(
        context: Context,
        outputUri: Uri,
        booking: Booking,
        payments: List<PaymentRecord>
    ): Result<Unit> = runCatching {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply {
            color = Color.parseColor("#0D3B3E")
            style = Paint.Style.FILL
        }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 20f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#E6B16A")
            textSize = 11f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0D3B3E")
            textSize = 13f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#566364")
            textSize = 10.5f
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = Color.parseColor("#171C1C")
            textSize = 11f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E0D7C8")
            strokeWidth = 1f
        }

        // Top Banner
        canvas.drawRect(0f, 0f, 595f, 108f, headerBg)
        canvas.drawText("SA TRAVEL SPACE CONCIERGE", 40f, 44f, titlePaint)
        canvas.drawText("SM PRODUCTIONS STUDIOS  |  OFFICIAL BOOKING & TAX RECEIPT (ZAR)", 40f, 68f, subtitlePaint)
        val dateFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)
        canvas.drawText("Issued: ${dateFormat.format(Date())}", 40f, 88f, subtitlePaint)

        var y = 140f
        fun drawRow(label: String, value: String) {
            canvas.drawText(label, 40f, y, labelPaint)
            canvas.drawText(value, 220f, y, valuePaint)
            y += 22f
        }

        canvas.drawText("BOOKING SUMMARY", 40f, y, sectionPaint)
        y += 18f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 22f

        drawRow("Booking Reference:", booking.bookingReference)
        booking.reservationReference?.takeIf { it.isNotBlank() }?.let {
            drawRow("Reservation Reference:", it)
        }
        drawRow("Service Category:", ServiceCategory.fromRaw(booking.serviceCategory).displayName)
        drawRow("Service / Property:", booking.serviceTitle)
        drawRow("Route / Destination:", if (booking.departureLocation.isNotBlank()) "${booking.departureLocation} -> ${booking.destination}" else booking.destination)
        drawRow("Dates:", "${booking.checkInDate} to ${booking.checkOutDate}")
        drawRow("Guests / Travellers:", "${booking.adults} Adults, ${booking.children} Children")
        drawRow("Booking Status:", BookingStatus.fromRaw(booking.bookingStatus).label)
        drawRow("Payment Status:", PaymentStatus.fromRaw(booking.paymentStatus).label)

        y += 10f
        canvas.drawText("CUSTOMER DETAILS (POPIA PROTECTED)", 40f, y, sectionPaint)
        y += 18f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 22f
        drawRow("Traveller Name:", booking.customerName)
        drawRow("Email Address:", booking.customerEmail)
        drawRow("Phone Number:", booking.customerPhone)

        y += 10f
        canvas.drawText("FINANCIAL BREAKDOWN (SOUTH AFRICAN RAND)", 40f, y, sectionPaint)
        y += 18f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        y += 22f
        val grandTotal = BookingPricingCalculator.calculateGrandTotalCents(booking.totalAmountCents, booking.serviceFeeCents)
        drawRow("Base Travel Amount:", BookingPricingCalculator.formatZar(booking.totalAmountCents))
        drawRow("Concierge & Service Fee:", BookingPricingCalculator.formatZar(booking.serviceFeeCents))
        drawRow("Grand Total (ZAR):", BookingPricingCalculator.formatZar(grandTotal))
        drawRow("Required Deposit:", BookingPricingCalculator.formatZar(booking.depositRequiredCents))
        drawRow("Verified Amount Paid:", BookingPricingCalculator.formatZar(booking.amountPaidCents))
        drawRow("Remaining Balance Due:", BookingPricingCalculator.formatZar(booking.balanceDueCents))

        if (payments.isNotEmpty()) {
            y += 10f
            canvas.drawText("PAYMENT TRANSACTIONS", 40f, y, sectionPaint)
            y += 18f
            canvas.drawLine(40f, y, 555f, y, linePaint)
            y += 22f
            payments.take(6).forEach { p ->
                val ref = p.gatewayReference ?: p.id.take(10)
                drawRow("${p.gateway} (${p.status}):", "${BookingPricingCalculator.formatZar(p.amountCents)}  |  Ref: $ref")
            }
        }

        y = 788f
        canvas.drawLine(40f, y, 555f, y, linePaint)
        canvas.drawText(
            "Note: Supplier-dependent bookings remain pending confirmation until verified. Raw card data is never stored.",
            40f,
            808f,
            labelPaint
        )

        pdfDocument.finishPage(page)
        context.contentResolver.openOutputStream(outputUri)?.use { out ->
            pdfDocument.writeTo(out)
        } ?: error("Unable to open output stream for PDF receipt")
        pdfDocument.close()
    }
}
