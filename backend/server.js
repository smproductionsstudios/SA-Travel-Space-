const crypto = require("node:crypto");
const express = require("express");
const admin = require("firebase-admin");

admin.initializeApp();

const DATABASE_ID = process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-satravel-3f371e4a-82e2-486a-9255-14573ac9b461";
const db = admin.firestore(DATABASE_ID);

const app = express();
app.use(express.json({
  verify: (req, _res, buf) => {
    req.rawBody = buf;
  }
}));
app.use(express.urlencoded({ extended: true }));

// Authenticate Firebase ID Token on client-initiated endpoints
async function requireFirebaseAuth(req, res, next) {
  try {
    const header = req.headers.authorization || "";
    const token = header.startsWith("Bearer ") ? header.slice(7) : "";
    if (!token) return res.status(401).json({ error: "Missing Bearer token" });
    req.auth = await admin.auth().verifyIdToken(token);
    return next();
  } catch (err) {
    return res.status(401).json({ error: "Invalid Firebase ID token" });
  }
}

function buildPayFastSignature(params, passPhrase) {
  const keys = Object.keys(params).filter((k) => k !== "signature" && params[k] !== undefined && params[k] !== "");
  const queryString = keys
    .map((k) => `${k}=${encodeURIComponent(String(params[k]).trim()).replace(/%20/g, "+")}`)
    .join("&");
  const finalStr = passPhrase
    ? `${queryString}&passphrase=${encodeURIComponent(passPhrase.trim()).replace(/%20/g, "+")}`
    : queryString;
  return crypto.createHash("md5").update(finalStr).digest("hex");
}

// 1. Create hosted checkout session (Yoco Checkout API or signed PayFast URL)
app.post("/api/payments/create-checkout", requireFirebaseAuth, async (req, res) => {
  const { paymentId, bookingId, bookingReference, gateway, amountCents, customerEmail, customerName } = req.body || {};
  if (!paymentId || !bookingId || !amountCents) {
    return res.status(400).json({ error: "Missing paymentId, bookingId, or amountCents" });
  }

  const paymentSnap = await db.collection("payments").doc(paymentId).get();
  if (!paymentSnap.exists || paymentSnap.data().userId !== req.auth.uid) {
    return res.status(403).json({ error: "Payment record not found or unauthorized" });
  }

  const baseUrl = (process.env.PUBLIC_BASE_URL || "").replace(/\/$/, "");

  if (gateway === "YOCO") {
    const yocoSecret = process.env.YOCO_SECRET_KEY;
    if (!yocoSecret) {
      return res.status(503).json({ error: "YOCO_SECRET_KEY not configured on server" });
    }
    const yocoRes = await fetch("https://payments.yoco.com/api/checkouts", {
      method: "POST",
      headers: {
        "Authorization": `Bearer ${yocoSecret}`,
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        amount: amountCents,
        currency: "ZAR",
        metadata: { paymentId, bookingId, bookingReference }
      })
    });
    const data = await yocoRes.json();
    if (!yocoRes.ok) {
      return res.status(502).json({ error: data.message || "Yoco checkout error" });
    }
    await paymentSnap.ref.update({
      checkoutUrl: data.redirectUrl,
      gatewayReference: data.id,
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    });
    return res.json({ checkoutUrl: data.redirectUrl, gatewayReference: data.id, status: "PENDING_VERIFICATION" });
  }

  // PayFast Checkout URL with MD5 signature
  const merchantId = process.env.PAYFAST_MERCHANT_ID;
  const merchantKey = process.env.PAYFAST_MERCHANT_KEY;
  if (!merchantId || !merchantKey) {
    return res.status(503).json({ error: "PayFast merchant credentials not configured on server" });
  }
  const host = process.env.PAYFAST_SANDBOX === "true"
    ? "https://sandbox.payfast.co.za/eng/process"
    : "https://www.payfast.co.za/eng/process";
  const payload = {
    merchant_id: merchantId,
    merchant_key: merchantKey,
    notify_url: `${baseUrl}/api/webhooks/payfast-itn`,
    name_first: String(customerName || "Traveller").split(" ")[0],
    email_address: customerEmail,
    m_payment_id: paymentId,
    amount: (amountCents / 100).toFixed(2),
    item_name: `SA Travel Space ${bookingReference}`
  };
  payload.signature = buildPayFastSignature(payload, process.env.PAYFAST_PASSPHRASE);
  const url = `${host}?${new URLSearchParams(payload).toString()}`;
  return res.json({ checkoutUrl: url, gatewayReference: paymentId, status: "PENDING_VERIFICATION" });
});

// 2. Server-side PayFast ITN Webhook Verification
app.post("/api/webhooks/payfast-itn", async (req, res) => {
  try {
    const pfData = { ...req.body };
    const receivedSig = pfData.signature;
    const expectedSig = buildPayFastSignature(pfData, process.env.PAYFAST_PASSPHRASE);
    if (!receivedSig || receivedSig !== expectedSig) {
      return res.status(403).send("Invalid PayFast ITN signature");
    }

    const paymentId = pfData.m_payment_id;
    const gatewayTxId = pfData.pf_payment_id;
    const status = pfData.payment_status;
    if (status !== "COMPLETE") {
      return res.status(200).send("Ignored non-complete status");
    }

    await applyVerifiedSettlement(paymentId, "PAYFAST", gatewayTxId, Math.round(parseFloat(pfData.amount_gross) * 100));
    return res.status(200).send("OK");
  } catch (err) {
    console.error("PayFast ITN error:", err);
    return res.status(500).send("Server error");
  }
});

// 3. Server-side Yoco Webhook Verification (HMAC-SHA256)
app.post("/api/webhooks/yoco", async (req, res) => {
  try {
    const secret = process.env.YOCO_WEBHOOK_SECRET;
    const signature = req.headers["webhook-signature"] || "";
    const webhookId = req.headers["webhook-id"] || "";
    const timestamp = req.headers["webhook-timestamp"] || "";
    if (!secret || !signature) return res.status(403).send("Missing Yoco webhook secret or signature");

    const signedContent = `${webhookId}.${timestamp}.${req.rawBody.toString("utf8")}`;
    const expectedHmac = crypto
      .createHmac("sha256", Buffer.from(secret.replace("whsec_", ""), "base64"))
      .update(signedContent)
      .digest("base64");
    const valid = signature.split(" ").some((part) => part.split(",")[1] === expectedHmac);
    if (!valid) return res.status(403).send("Invalid Yoco signature");

    const event = req.body;
    if (event.type === "payment.succeeded") {
      const meta = event.payload?.metadata || {};
      await applyVerifiedSettlement(meta.paymentId, "YOCO", event.payload.id, event.payload.amount);
    }
    return res.status(200).send("OK");
  } catch (err) {
    console.error("Yoco webhook error:", err);
    return res.status(500).send("Server error");
  }
});

async function applyVerifiedSettlement(paymentId, gateway, gatewayTxId, amountCents) {
  await db.runTransaction(async (tx) => {
    const payRef = db.collection("payments").doc(paymentId);
    const paySnap = await tx.get(payRef);
    if (!paySnap.exists) throw new Error("Payment not found");
    const payment = paySnap.data();
    if (payment.status === "VERIFIED") return; // Duplicate webhook idempotency guard

    const bookingRef = db.collection("bookings").doc(payment.bookingId);
    const bookingSnap = await tx.get(bookingRef);
    if (!bookingSnap.exists) throw new Error("Booking not found");
    const booking = bookingSnap.data();

    const grandTotal = booking.totalAmountCents + booking.serviceFeeCents;
    const newPaid = Math.min(grandTotal, booking.amountPaidCents + amountCents);
    const newBalance = Math.max(0, grandTotal - newPaid);

    const nextPayStatus = newPaid >= grandTotal
      ? "FULLY_PAID"
      : (newPaid >= booking.depositRequiredCents ? "DEPOSIT_PAID" : "PARTIALLY_PAID");
    const nextBookingStatus = (booking.supplierConfirmationRequired && !booking.supplierConfirmedBy)
      ? "AWAITING_SUPPLIER_CONFIRMATION"
      : (nextPayStatus === "FULLY_PAID" || nextPayStatus === "DEPOSIT_PAID" ? "CONFIRMED" : "AWAITING_PAYMENT");

    tx.update(payRef, {
      status: "VERIFIED",
      gatewayReference: gatewayTxId,
      verifiedBy: `${gateway}_WEBHOOK`,
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    });
    tx.update(bookingRef, {
      amountPaidCents: newPaid,
      balanceDueCents: newBalance,
      paymentStatus: nextPayStatus,
      bookingStatus: nextBookingStatus,
      updatedAt: admin.firestore.FieldValue.serverTimestamp()
    });
    tx.set(db.collection("paymentTransactions").doc(), {
      userId: booking.userId,
      bookingId: bookingSnap.id,
      paymentId,
      gateway,
      eventType: "WEBHOOK_VERIFIED_SETTLEMENT",
      gatewayTxId,
      amountCents,
      currency: "ZAR",
      signatureVerified: true,
      createdAt: admin.firestore.FieldValue.serverTimestamp()
    });
  });
}

// 4. Transactional Email Proxy (Resend)
app.post("/api/email/send", requireFirebaseAuth, async (req, res) => {
  const apiKey = process.env.RESEND_API_KEY;
  if (!apiKey) return res.status(503).json({ accepted: false, error: "RESEND_API_KEY not configured" });
  const { to, subject, textBody } = req.body || {};
  const r = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      "Authorization": `Bearer ${apiKey}`,
      "Content-Type": "application/json"
    },
    body: JSON.stringify({
      from: process.env.EMAIL_FROM || "concierge@satravelspace.co.za",
      to: [to],
      subject,
      text: textBody
    })
  });
  const data = await r.json();
  if (!r.ok) return res.status(502).json({ accepted: false, error: data.message });
  return res.json({ accepted: true, messageId: data.id });
});

const port = process.env.PORT || 8080;
app.listen(port, () => console.log(`Webhook backend listening on ${port}`));
