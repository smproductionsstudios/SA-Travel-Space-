const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_traveller_1";
const BOB_UID = "bob_traveller_2";
const ADMIN_UID = "admin_owner_1";
const ADMIN_EMAIL = "sandilemasukuproductions@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function buildValidBookingPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    bookingReference: "SAT-2026-AB12CD",
    serviceCategory: "HOTEL",
    serviceTitle: "V&A Waterfront Harbour Suite",
    customerName: "Alice Mokoena",
    customerEmail: "alice@example.co.za",
    customerPhone: "+27825550101",
    departureLocation: "",
    destination: "Cape Town, Western Cape",
    checkInDate: "2026-12-24",
    checkOutDate: "2026-12-28",
    adults: 2,
    children: 0,
    roomOrVehicleRequirements: "Harbour view king suite",
    specialRequests: "Late check-in",
    supplierConfirmationRequired: true,
    bookingStatus: "AWAITING_PAYMENT",
    paymentStatus: "UNPAID",
    paymentOption: "DEPOSIT_PAYMENT",
    totalAmountCents: 420000,
    serviceFeeCents: 18000,
    depositRequiredCents: 131400,
    amountPaidCents: 0,
    balanceDueCents: 438000,
    currency: "ZAR",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("bookings").get());
  await assertFails(unauthDb.collection("payments").get());
  await assertFails(unauthDb.collection("auditLogs").get());
});

test("Customer registration and PII isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.co.za", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.co.za", email_verified: true }).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "Alice Mokoena",
      email: "alice@example.co.za",
      phoneNumber: "+27825550101",
      emailVerified: true,
      popiaConsent: true,
      preferredContact: "WHATSAPP",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob cannot read Alice's PII or list users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Alice cannot inject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Alice Tampered",
      updatedAt: new Date(Date.now() + 120000),
    })
  );
});

test("Customer booking create, filtered query, and anti-spoofing guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid customer booking create succeeds
  await assertSucceeds(
    aliceDb.collection("bookings").doc("bk_1").set(buildValidBookingPayload(ALICE_UID))
  );

  // Customer CANNOT create a booking pre-marked CONFIRMED or FULLY_PAID
  await assertFails(
    aliceDb.collection("bookings").doc("bk_spoof").set(
      buildValidBookingPayload(ALICE_UID, {
        bookingStatus: "CONFIRMED",
        paymentStatus: "FULLY_PAID",
        amountPaidCents: 438000,
      })
    )
  );

  // Filtered query succeeds for owner; unfiltered list fails for non-admin
  await assertSucceeds(aliceDb.collection("bookings").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("bookings").get());

  // Cross-user read/update denied
  await assertFails(bobDb.collection("bookings").doc("bk_1").get());
  await assertFails(bobDb.collection("bookings").doc("bk_1").update({ bookingStatus: "CANCELLED", updatedAt: new Date(Date.now() - 500) }));
});

test("Customer payment intent cannot self-verify; only verified Admin can reconcile", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("bookings").doc("bk_pay").set(buildValidBookingPayload(ALICE_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const past = new Date(Date.now() - 2000);

  // Customer creates PENDING_VERIFICATION payment intent
  await assertSucceeds(
    aliceDb.collection("payments").doc("pay_1").set({
      userId: ALICE_UID,
      bookingId: "bk_pay",
      bookingReference: "SAT-2026-AB12CD",
      gateway: "PAYFAST",
      paymentType: "DEPOSIT_PAYMENT",
      amountCents: 131400,
      currency: "ZAR",
      status: "PENDING_VERIFICATION",
      idempotencyKey: "IDEM-bk_pay-DEPOSIT-131400",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Customer CANNOT self-verify payment
  await assertFails(
    aliceDb.collection("payments").doc("pay_1").update({
      status: "VERIFIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Spoofed unverified admin email MUST FAIL
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  await assertFails(spoofAdminDb.collection("bookings").get());
  await assertFails(
    spoofAdminDb.collection("payments").doc("pay_1").update({
      status: "VERIFIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified Admin email succeeds in verifying settlement and listing all bookings
  const verifiedAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  await assertSucceeds(verifiedAdminDb.collection("bookings").get());
  await assertSucceeds(
    verifiedAdminDb.collection("payments").doc("pay_1").update({
      status: "VERIFIED",
      gatewayReference: "PF-TX-998877",
      verifiedBy: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Customer cancellation transitions unpaid or paid bookings safely", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("bookings").doc("bk_paid").set(
      buildValidBookingPayload(ALICE_UID, {
        amountPaidCents: 131400,
        balanceDueCents: 306600,
        paymentStatus: "DEPOSIT_PAID",
        bookingStatus: "CONFIRMED",
      })
    );
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("bookings").doc("bk_paid").update({
      bookingStatus: "CANCELLED",
      paymentStatus: "REFUND_PENDING",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
