# SA Travel Space Concierge — Production Deployment & Operations Guide
**Owner:** SM PRODUCTIONS STUDIOS  
**Package:** `com.aistudio.satravelspace.xkmqpw`  
**Firestore Database ID:** `ai-studio-android-satravel-3f371e4a-82e2-486a-9255-14573ac9b461`

---

## 1. Database & Security Rules Setup
- **Firestore Enterprise Edition** is provisioned via `google-services.json` and `app/src/main/res/values/firebase_applet_config.xml`.
- Deploy security rules from the project root:
  ```bash
  firebase deploy --only firestore:rules
  ```
- Verify security rules locally before any change:
  ```bash
  FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
  ```

## 2. Environment Variable Checklist
### Android App (AI Studio Secrets Panel -> `.env`)
| Variable | Purpose | Where Set |
|---|---|---|
| `PAYMENT_BACKEND_BASE_URL` | HTTPS URL of the Cloud Run webhook backend | Secrets Panel |
| `PAYFAST_MERCHANT_ID` | PayFast Merchant ID (public) | Secrets Panel |
| `PAYFAST_MERCHANT_KEY` | PayFast Merchant Key (public) | Secrets Panel |
| `PAYFAST_SANDBOX` | `"true"` for sandbox, `"false"` for live | Secrets Panel |
| `YOCO_PUBLIC_KEY` | Yoco Public Key (`pk_live_...` or `pk_test_...`) | Secrets Panel |
| `EMAIL_DISPATCH_API_URL` | Email proxy base URL (`${PAYMENT_BACKEND_BASE_URL}/api/email`) | Secrets Panel |
| `SUPPORT_WHATSAPP_NUMBER` | E.164 WhatsApp number (e.g. `+2782...`) | Secrets Panel |

### Backend Webhook Server (`/backend/.env` — NEVER ship in Android APK)
| Variable | Purpose |
|---|---|
| `FIRESTORE_DATABASE_ID` | `ai-studio-android-satravel-3f371e4a-82e2-486a-9255-14573ac9b461` |
| `PAYFAST_MERCHANT_ID` / `PAYFAST_MERCHANT_KEY` / `PAYFAST_PASSPHRASE` | PayFast ITN MD5 signature verification |
| `YOCO_SECRET_KEY` / `YOCO_WEBHOOK_SECRET` | Yoco Checkout API + HMAC-SHA256 webhook verification |
| `RESEND_API_KEY` / `EMAIL_FROM` | Verified transactional email delivery |
| `PUBLIC_BASE_URL` | Cloud Run HTTPS URL for `notify_url` |

## 3. Payment Gateway Setup (PayFast & Yoco)
1. **PayFast South Africa:** Register a PayFast merchant account, enable ITN webhooks, set a passphrase, and point `notify_url` to `${PUBLIC_BASE_URL}/api/webhooks/payfast-itn`.
2. **Yoco Online:** Create a Yoco business account, obtain `YOCO_PUBLIC_KEY` and `YOCO_SECRET_KEY`, register a webhook endpoint for `payment.succeeded` pointing to `${PUBLIC_BASE_URL}/api/webhooks/yoco`, and store `YOCO_WEBHOOK_SECRET` on the backend.
3. **Zero-Trust Verification:** The Android client cannot mark a booking or payment as `VERIFIED` or `FULLY_PAID` in Firestore rules—settlement occurs solely via authenticated server webhooks or verified Admin reconciliation.

## 4. Production Backend Deployment (Cloud Run)
```bash
cd backend
npm install
gcloud run deploy sa-travel-webhooks \
  --source . \
  --region europe-west2 \
  --allow-unauthenticated
```
Attach a Service Account with `roles/datastore.user` so `firebase-admin` can execute transactional settlements on `ai-studio-android-satravel-3f371e4a-82e2-486a-9255-14573ac9b461`.

## 5. Administrator Account Setup
- The verified Google account `sandilemasukuproductions@gmail.com` (`email_verified == true`) has bootstrap administrator privileges enforced directly in `firestore.rules`.
- To add additional administrators without changing rules, add a document in Firestore `/admins/{uid}` containing `adminUid`, `email`, `displayName`, `grantedBy`, and `createdAt`.

## 6. Backup & Recovery
- Enable scheduled Firestore exports to a dedicated Cloud Storage bucket (`gcloud firestore backups schedules create`) in `europe-west2` for daily automated point-in-time recovery.
- Export booking and financial CSV reports directly from the in-app **Admin -> Revenue & Export** console.
