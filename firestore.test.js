const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_landlord_1";
const BOB_UID = "bob_landlord_2";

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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(
    db.collection("users").doc(ALICE_UID).collection("units").doc("unit_1").set({
      userId: ALICE_UID,
      unitNumber: "A-101",
      monthlyRent: 1200,
      serviceCharge: 100,
      securityDeposit: 2400,
      dueDay: 5,
      status: "OCCUPIED",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("Landlord profile create, partial update, and security bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      propertyName: "Greenwood Residency",
      landlordName: "Alice Rahman",
      currencySymbol: "$",
      reminderEnabled: true,
      reminderDayOfMonth: 3,
      reminderHour: 9,
      reminderMinute: 0,
      defaultChannel: "BOTH",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      propertyName: "Greenwood Heights",
      reminderDayOfMonth: 5,
      updatedAt: pastDate(1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      propertyName: "Tampered",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid day of month
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      reminderDayOfMonth: 31,
      updatedAt: pastDate(1000),
    })
  );

  // Reject cross-user read & write
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      propertyName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
});

test("Units CRUD, @DocumentId exclusion, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_4b").set({
      userId: ALICE_UID,
      unitNumber: "Apt 4B",
      buildingName: "Greenwood Residency",
      floor: "4th",
      unitType: "2 Bed • 2 Bath",
      monthlyRent: 1450.0,
      serviceCharge: 120.0,
      securityDeposit: 2900.0,
      dueDay: 5,
      status: "OCCUPIED",
      tenantName: "Farhan Ahmed",
      tenantPhone: "+15550192834",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject shadow field (`id`) when @DocumentId is used
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_bad").set({
      id: "unit_bad",
      userId: ALICE_UID,
      unitNumber: "Apt 5A",
      monthlyRent: 1000,
      serviceCharge: 0,
      securityDeposit: 1000,
      dueDay: 1,
      status: "VACANT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // List subcollection succeeds for owner even without doc-field filter
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").get()
  );

  // Partial update preserves createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_4b").update({
      monthlyRent: 1500.0,
      updatedAt: pastDate(1000),
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_4b").update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Bob cannot list or read Alice's units
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_4b").get());
});

test("Bills, Ledger Transactions, Maintenance, and Reminders match Kotlin schemas", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = pastDate(8000);

  // Rent Bill
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_2026_12_4b").set({
      userId: ALICE_UID,
      unitId: "unit_4b",
      unitNumber: "Apt 4B",
      tenantName: "Farhan Ahmed",
      tenantPhone: "+15550192834",
      billingMonth: "2026-12",
      invoiceNumber: "INV-202612-4B",
      baseRent: 1450.0,
      utilityCharge: 85.0,
      serviceCharge: 120.0,
      otherCharges: 0.0,
      previousArrears: 0.0,
      discount: 0.0,
      totalAmount: 1655.0,
      paidAmount: 0.0,
      dueDate: "2026-12-05",
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Mark Paid partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_2026_12_4b").update({
      paidAmount: 1655.0,
      paidDate: "2026-12-04",
      paymentMethod: "BANK",
      status: "PAID",
      updatedAt: pastDate(1000),
    })
  );

  // Reject changing immutable unitId on bill update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("bill_2026_12_4b").update({
      unitId: "unit_other",
      updatedAt: pastDate(1000),
    })
  );

  // Financial transaction
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_1").set({
      userId: ALICE_UID,
      type: "INCOME",
      category: "Rent",
      title: "Rent - Apt 4B (Dec 2026)",
      amount: 1655.0,
      date: "2026-12-04",
      monthKey: "2026-12",
      unitId: "unit_4b",
      unitNumber: "Apt 4B",
      billId: "bill_2026_12_4b",
      paymentMethod: "BANK",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject zero or negative amount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("tx_bad").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      category: "Repairs",
      title: "Invalid",
      amount: 0,
      date: "2026-12-04",
      monthKey: "2026-12",
      paymentMethod: "CASH",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Maintenance ticket
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("maintenance").doc("mnt_1").set({
      userId: ALICE_UID,
      unitId: "unit_4b",
      unitNumber: "Apt 4B",
      title: "Kitchen faucet leak",
      description: "Minor drip under sink trap",
      priority: "HIGH",
      status: "OPEN",
      estimatedCost: 120.0,
      actualCost: 0.0,
      reportedDate: "2026-12-06",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reminder audit log (create works, update denied)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").set({
      userId: ALICE_UID,
      unitId: "unit_4b",
      unitNumber: "Apt 4B",
      tenantName: "Farhan Ahmed",
      tenantPhone: "+15550192834",
      billingMonth: "2026-12",
      channel: "WHATSAPP",
      reminderType: "MONTHLY_DUE",
      messageBody: "Hello Farhan Ahmed, your rent is due.",
      status: "SENT",
      createdAt: created,
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("rem_1").update({
      status: "SCHEDULED",
    })
  );
});

test("Shared workspace invites allow verified collaborator access and enforce instant revocation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "Bob@Example.com",
    email_verified: true,
  }).firestore();
  const unverifiedBobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: false,
  }).firestore();
  const eveDb = testEnv.authenticatedContext("eve_intruder", {
    email: "eve@example.com",
    email_verified: true,
  }).firestore();

  const created = pastDate(10000);
  const inviteId = `${ALICE_UID}_bob@example.com`;

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      propertyName: "Kazi Villa",
      landlordName: "Alice",
      currencySymbol: "৳",
      reminderEnabled: true,
      reminderDayOfMonth: 1,
      reminderHour: 9,
      reminderMinute: 0,
      defaultChannel: "BOTH",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Non-owner cannot forge an invite for Alice's workspace
  await assertFails(
    bobDb.collection("workspace_invites").doc(inviteId).set({
      ownerId: ALICE_UID,
      ownerName: "Kazi Villa",
      memberEmail: "bob@example.com",
      role: "MANAGER",
      createdAt: created,
    })
  );

  // Alice invites bob@example.com using deterministic ID
  await assertSucceeds(
    aliceDb.collection("workspace_invites").doc(inviteId).set({
      ownerId: ALICE_UID,
      ownerName: "Kazi Villa",
      ownerEmail: "alice@example.com",
      memberEmail: "bob@example.com",
      role: "MANAGER",
      createdAt: created,
    })
  );

  // Unfiltered workspace_invites query is rejected; scoped queries succeed
  await assertFails(bobDb.collection("workspace_invites").get());
  await assertSucceeds(
    bobDb.collection("workspace_invites").where("memberEmail", "==", "bob@example.com").get()
  );
  await assertSucceeds(
    aliceDb.collection("workspace_invites").where("ownerId", "==", ALICE_UID).get()
  );

  // Verified Bob can read Alice's profile & create/edit units and bills inside Alice's workspace
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("units").doc("flat_2a").set({
      userId: ALICE_UID,
      unitNumber: "Flat 2A",
      monthlyRent: 18000,
      serviceCharge: 1500,
      securityDeposit: 36000,
      dueDay: 10,
      status: "OCCUPIED",
      tenantName: "Karim Uddin",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("units").get()
  );

  // Unverified email & Eve are strictly denied
  await assertFails(unverifiedBobDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(eveDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(
    eveDb.collection("workspace_invites").where("memberEmail", "==", "bob@example.com").get()
  );

  // Alice revokes Bob's invite -> instant synchronous loss of access
  await assertSucceeds(
    aliceDb.collection("workspace_invites").doc(inviteId).delete()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("units").get());
});

test("House rent agreements validate bilingual schema, NID/signature fields, and shared collaborator access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const eveDb = testEnv.authenticatedContext("eve_intruder", {
    email: "eve@example.com",
    email_verified: true,
  }).firestore();

  const created = pastDate(8000);
  await assertSucceeds(
    aliceDb.collection("workspace_invites").doc(`${ALICE_UID}_bob@example.com`).set({
      ownerId: ALICE_UID,
      ownerName: "Kazi Villa",
      ownerEmail: "alice@example.com",
      memberEmail: "bob@example.com",
      role: "MANAGER",
      createdAt: created,
    })
  );

  // Alice creates a Bangla rent agreement with signatures and NID payloads
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("agreements").doc("agr_2a").set({
      userId: ALICE_UID,
      unitId: "unit_2a",
      unitNumber: "Flat 2A",
      floor: "2nd",
      propertyName: "Kazi Villa",
      propertyAddress: "Dhaka, Bangladesh",
      language: "BN",
      agreementDate: "2026-12-28",
      startDate: "2027-01-01",
      endDate: "2027-11-30",
      durationMonths: 11,
      noticeDays: 30,
      monthlyRent: 18000,
      serviceCharge: 1500,
      securityDeposit: 36000,
      landlordName: "Mahadi Hasan",
      landlordPhone: "+8801700000000",
      tenantName: "Karim Uddin",
      tenantNid: "1990123456789",
      tenantSignatureBase64: "data:image/png;base64,iVBORw0KGgo=",
      tenantNidFrontBase64: "data:image/jpeg;base64,/9j/4AAQ",
      tenantNidBackBase64: "data:image/jpeg;base64,/9j/4AAQ",
      status: "SIGNED",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Invalid language is rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("agreements").doc("agr_bad").set({
      userId: ALICE_UID,
      unitNumber: "Flat 2B",
      propertyName: "Kazi Villa",
      language: "FR",
      agreementDate: "2026-12-28",
      startDate: "2027-01-01",
      durationMonths: 11,
      noticeDays: 30,
      monthlyRent: 18000,
      serviceCharge: 0,
      securityDeposit: 36000,
      landlordName: "Mahadi Hasan",
      tenantName: "Rahim",
      status: "DRAFT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Shared collaborator Bob can read and update the agreement; Eve is denied
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).collection("agreements").get());
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("agreements").doc("agr_2a").update({
      landlordSignatureBase64: "data:image/png;base64,iVBORw0KGgo=",
      landlordSignedAt: "2026-12-28",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(eveDb.collection("users").doc(ALICE_UID).collection("agreements").get());
});

test("Activity logs enforce actorUid authenticity, append-only immutability, and owner-only delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, {
    email: "bob@example.com",
    email_verified: true,
  }).firestore();
  const eveDb = testEnv.authenticatedContext("eve_intruder", {
    email: "eve@example.com",
    email_verified: true,
  }).firestore();

  const created = pastDate(4000);
  await assertSucceeds(
    aliceDb.collection("workspace_invites").doc(`${ALICE_UID}_bob@example.com`).set({
      ownerId: ALICE_UID,
      ownerName: "Kazi Villa",
      ownerEmail: "alice@example.com",
      memberEmail: "bob@example.com",
      role: "MANAGER",
      createdAt: created,
    })
  );

  // Verified collaborator Bob can log his own edit
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").set({
      userId: ALICE_UID,
      actorUid: BOB_UID,
      actorEmail: "bob@example.com",
      actorName: "Bob Manager",
      action: "UPDATE",
      entityType: "UNIT",
      entityId: "flat_2a",
      entityLabel: "Flat 2A",
      summary: "Updated monthly rent for Flat 2A",
      changes: "monthlyRent: 18000 → 19000",
      source: "WEB",
      createdAt: created,
    })
  );

  // Bob CANNOT spoof Alice's actorUid
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_spoof").set({
      userId: ALICE_UID,
      actorUid: ALICE_UID,
      actorEmail: "alice@example.com",
      action: "DELETE",
      entityType: "UNIT",
      entityId: "flat_2a",
      entityLabel: "Flat 2A",
      summary: "Spoofed log",
      source: "WEB",
      createdAt: created,
    })
  );

  // Neither Alice nor Bob can mutate an existing history entry
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").update({
      summary: "Tampered history",
    })
  );

  // Bob cannot delete history; Eve cannot read history; Owner Alice can read and delete
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").delete()
  );
  await assertFails(
    eveDb.collection("users").doc(ALICE_UID).collection("activity_logs").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("activity_logs").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("log_1").delete()
  );
});

test("Public To-Let listings and house profile: public read, owner/manager write only, VACANT-only enforced", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const eveDb = testEnv.authenticatedContext("eve_intruder", {
    email: "eve@example.com",
    email_verified: true,
  }).firestore();
  const created = pastDate(5000);

  // Owner publishes public building profile
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      ownerId: ALICE_UID,
      propertyName: "Kazi Villa",
      landlordName: "Kazi Bashir Ahmed",
      contactPhone: "+8801820642875",
      propertyAddress: "Dhaka, Bangladesh",
      description: "Family-friendly residential building with 24/7 security.",
      currencySymbol: "৳",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner publishes VACANT unit listing with deterministic ID `${ownerId}_${unitId}`
  const listingId = `${ALICE_UID}_unit_2a`;
  await assertSucceeds(
    aliceDb.collection("public_listings").doc(listingId).set({
      ownerId: ALICE_UID,
      unitId: "unit_2a",
      propertyName: "Kazi Villa",
      propertyAddress: "Dhaka, Bangladesh",
      contactPhone: "+8801820642875",
      unitNumber: "2-A",
      floor: "2nd",
      unitType: "3 Bed • Family",
      monthlyRent: 16000,
      serviceCharge: 1000,
      securityDeposit: 32000,
      description: "South-facing bright apartment.",
      status: "VACANT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject OCCUPIED listing or leaked tenant PII fields
  await assertFails(
    aliceDb.collection("public_listings").doc(`${ALICE_UID}_unit_bad`).set({
      ownerId: ALICE_UID,
      unitId: "unit_bad",
      propertyName: "Kazi Villa",
      contactPhone: "+8801820642875",
      unitNumber: "3-B",
      monthlyRent: 15000,
      serviceCharge: 500,
      securityDeposit: 30000,
      status: "OCCUPIED",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("public_listings").doc(`${ALICE_UID}_unit_pii`).set({
      ownerId: ALICE_UID,
      unitId: "unit_pii",
      propertyName: "Kazi Villa",
      contactPhone: "+8801820642875",
      unitNumber: "3-C",
      monthlyRent: 15000,
      serviceCharge: 500,
      securityDeposit: 30000,
      tenantName: "Should Not Be Public",
      status: "VACANT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Unauthenticated public visitors CAN read profiles and listings, CANNOT write or delete
  await assertSucceeds(unauthDb.collection("public_profiles").get());
  await assertSucceeds(unauthDb.collection("public_listings").get());
  await assertSucceeds(unauthDb.collection("public_listings").doc(listingId).get());
  await assertFails(unauthDb.collection("public_listings").doc(listingId).delete());
  await assertFails(
    unauthDb.collection("public_listings").doc(`${ALICE_UID}_unit_fake`).set({
      ownerId: ALICE_UID,
      unitId: "unit_fake",
      propertyName: "Hijacked",
      contactPhone: "+8801000000000",
      unitNumber: "X-1",
      monthlyRent: 1,
      serviceCharge: 0,
      securityDeposit: 0,
      status: "VACANT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user Eve cannot hijack or delete Alice's public profile or listing
  await assertFails(
    eveDb.collection("public_profiles").doc(ALICE_UID).update({
      contactPhone: "+8801999999999",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(eveDb.collection("public_listings").doc(listingId).delete());

  // Owner Alice can update listing and delete it when unit becomes occupied
  await assertSucceeds(
    aliceDb.collection("public_listings").doc(listingId).update({
      monthlyRent: 17000,
      updatedAt: pastDate(1000),
    })
  );

  // Owner Alice can publish an UPCOMING To-Let listing for an occupied unit leaving next month
  await assertSucceeds(
    aliceDb.collection("public_listings").doc(`${ALICE_UID}_unit_upcoming`).set({
      ownerId: ALICE_UID,
      unitId: "unit_upcoming",
      propertyName: "Kazi Villa",
      contactPhone: "+8801820642875",
      unitNumber: "4-A",
      monthlyRent: 18000,
      serviceCharge: 1000,
      securityDeposit: 36000,
      description: "Family flat available from next month.",
      status: "UPCOMING",
      availableFrom: "2027-02-01",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("unit_upcoming").set({
      userId: ALICE_UID,
      unitNumber: "4-A",
      monthlyRent: 18000,
      serviceCharge: 1000,
      securityDeposit: 36000,
      dueDay: 10,
      status: "OCCUPIED",
      tenantName: "Current Tenant",
      toLetEnabled: true,
      availableFrom: "2027-02-01",
      publicNote: "Family flat available from next month.",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection("public_listings").doc(listingId).delete());
});

test("Shared access RBAC: VIEWER is read-only, MANAGER can edit, and owner can toggle roles live", async () => {
  const viewerEmail = "viewer@gmail.com";
  const managerEmail = "manager@gmail.com";
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@gmail.com", email_verified: true }).firestore();
  const viewerDb = testEnv.authenticatedContext("viewer_uid", { email: viewerEmail, email_verified: true }).firestore();
  const managerDb = testEnv.authenticatedContext("manager_uid", { email: managerEmail, email_verified: true }).firestore();
  const created = pastDate(5000);

  // Seed owner profile and workspace documents
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      propertyName: "Kazi Villa",
      landlordName: "Alice",
      currencySymbol: "৳",
      reminderEnabled: true,
      reminderDayOfMonth: 1,
      reminderHour: 9,
      reminderMinute: 0,
      defaultChannel: "BOTH",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("units").doc("u1").set({
      userId: ALICE_UID,
      unitNumber: "1-A",
      monthlyRent: 10000,
      serviceCharge: 500,
      securityDeposit: 20000,
      dueDay: 10,
      status: "VACANT",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("bills").doc("b1").set({
      userId: ALICE_UID,
      unitId: "u1",
      unitNumber: "1-A",
      tenantName: "Test Tenant",
      invoiceNumber: "INV-001",
      billingMonth: "2027-01",
      dueDate: "2027-02-10",
      baseRent: 10000,
      utilityCharge: 0,
      serviceCharge: 500,
      otherCharges: 0,
      previousArrears: 0,
      discount: 0,
      totalAmount: 10500,
      paidAmount: 0,
      status: "PENDING",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t1").set({
      userId: ALICE_UID,
      type: "EXPENSE",
      category: "Utilities",
      title: "Water Bill",
      amount: 1000,
      date: "2027-01-05",
      monthKey: "2027-01",
      paymentMethod: "CASH",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("maintenance").doc("m1").set({
      userId: ALICE_UID,
      unitId: "u1",
      unitNumber: "1-A",
      title: "Tap Fix",
      priority: "LOW",
      status: "OPEN",
      estimatedCost: 500,
      actualCost: 0,
      reportedDate: "2027-01-05",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("reminders").doc("r1").set({
      userId: ALICE_UID,
      unitId: "u1",
      unitNumber: "1-A",
      tenantName: "Test Tenant",
      billingMonth: "2027-01",
      channel: "WHATSAPP",
      reminderType: "MONTHLY_DUE",
      messageBody: "Reminder body",
      status: "SENT",
      createdAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("agreements").doc("a1").set({
      userId: ALICE_UID,
      unitId: "u1",
      unitNumber: "1-A",
      propertyName: "Kazi Villa",
      landlordName: "Alice",
      tenantName: "Test Tenant",
      language: "BN",
      monthlyRent: 10000,
      serviceCharge: 500,
      securityDeposit: 20000,
      durationMonths: 12,
      noticeDays: 30,
      status: "DRAFT",
      agreementDate: "2027-01-01",
      startDate: "2027-01-01",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("l1").set({
      userId: ALICE_UID,
      action: "CREATE",
      entityType: "UNIT",
      entityId: "u1",
      entityLabel: "1-A",
      summary: "Created unit 1-A",
      actorUid: ALICE_UID,
      actorEmail: "alice@gmail.com",
      actorName: "Alice",
      source: "WEB",
      createdAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE_UID).set({
      ownerId: ALICE_UID,
      propertyName: "Kazi Villa",
      contactPhone: "+8801820642875",
      currencySymbol: "৳",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("public_listings").doc(`${ALICE_UID}_u1`).set({
      ownerId: ALICE_UID,
      unitId: "u1",
      propertyName: "Kazi Villa",
      contactPhone: "+8801820642875",
      unitNumber: "1-A",
      monthlyRent: 10000,
      serviceCharge: 500,
      securityDeposit: 20000,
      status: "VACANT",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Owner invites VIEWER and MANAGER
  const viewerInviteId = `${ALICE_UID}_${viewerEmail}`;
  const managerInviteId = `${ALICE_UID}_${managerEmail}`;
  await assertSucceeds(
    aliceDb.collection("workspace_invites").doc(viewerInviteId).set({
      ownerId: ALICE_UID,
      ownerName: "Kazi Villa",
      ownerEmail: "alice@gmail.com",
      memberEmail: viewerEmail,
      role: "VIEWER",
      createdAt: created,
    })
  );
  await assertSucceeds(
    aliceDb.collection("workspace_invites").doc(managerInviteId).set({
      ownerId: ALICE_UID,
      ownerName: "Kazi Villa",
      ownerEmail: "alice@gmail.com",
      memberEmail: managerEmail,
      role: "MANAGER",
      createdAt: created,
    })
  );

  // Invalid role rejected
  await assertFails(
    aliceDb.collection("workspace_invites").doc(`${ALICE_UID}_bad@gmail.com`).set({
      ownerId: ALICE_UID,
      ownerName: "Kazi Villa",
      ownerEmail: "alice@gmail.com",
      memberEmail: "bad@gmail.com",
      role: "ADMIN",
      createdAt: created,
    })
  );

  // VIEWER can read everything in the workspace
  await assertSucceeds(viewerDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(viewerDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertSucceeds(viewerDb.collection("users").doc(ALICE_UID).collection("bills").get());
  await assertSucceeds(viewerDb.collection("users").doc(ALICE_UID).collection("transactions").get());
  await assertSucceeds(viewerDb.collection("users").doc(ALICE_UID).collection("maintenance").get());
  await assertSucceeds(viewerDb.collection("users").doc(ALICE_UID).collection("reminders").get());
  await assertSucceeds(viewerDb.collection("users").doc(ALICE_UID).collection("agreements").get());
  await assertSucceeds(viewerDb.collection("users").doc(ALICE_UID).collection("activity_logs").get());

  // VIEWER CANNOT write, update, or delete anything (including public To-Let)
  await assertFails(
    viewerDb.collection("users").doc(ALICE_UID).update({
      propertyName: "Hacked",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    viewerDb.collection("users").doc(ALICE_UID).collection("units").doc("u1").update({
      monthlyRent: 99999,
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    viewerDb.collection("users").doc(ALICE_UID).collection("units").doc("u_new").set({
      userId: ALICE_UID,
      unitNumber: "9-Z",
      monthlyRent: 5000,
      serviceCharge: 0,
      securityDeposit: 0,
      dueDay: 10,
      status: "VACANT",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(viewerDb.collection("users").doc(ALICE_UID).collection("units").doc("u1").delete());
  await assertFails(viewerDb.collection("users").doc(ALICE_UID).collection("bills").doc("b1").update({ paidAmount: 10500, status: "PAID", updatedAt: pastDate(1000) }));
  await assertFails(viewerDb.collection("users").doc(ALICE_UID).collection("transactions").doc("t1").delete());
  await assertFails(viewerDb.collection("users").doc(ALICE_UID).collection("maintenance").doc("m1").delete());
  await assertFails(viewerDb.collection("users").doc(ALICE_UID).collection("reminders").doc("r1").delete());
  await assertFails(viewerDb.collection("users").doc(ALICE_UID).collection("agreements").doc("a1").delete());
  await assertFails(viewerDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("l1").delete());
  await assertFails(viewerDb.collection("public_profiles").doc(ALICE_UID).update({ propertyName: "Hacked", updatedAt: pastDate(1000) }));
  await assertFails(viewerDb.collection("public_listings").doc(`${ALICE_UID}_u1`).update({ monthlyRent: 1, updatedAt: pastDate(1000) }));
  await assertFails(viewerDb.collection("public_listings").doc(`${ALICE_UID}_u1`).delete());

  // Non-owner (VIEWER or MANAGER) CANNOT update their own or another member's role
  await assertFails(
    viewerDb.collection("workspace_invites").doc(viewerInviteId).update({ role: "MANAGER" })
  );
  await assertFails(
    managerDb.collection("workspace_invites").doc(viewerInviteId).update({ role: "MANAGER" })
  );

  // MANAGER can read and edit workspace & public listings, but still cannot delete activity logs
  await assertSucceeds(managerDb.collection("users").doc(ALICE_UID).collection("units").doc("u1").update({
    monthlyRent: 12000,
    updatedAt: pastDate(1000),
  }));
  await assertSucceeds(managerDb.collection("public_listings").doc(`${ALICE_UID}_u1`).update({
    monthlyRent: 12000,
    updatedAt: pastDate(1000),
  }));
  await assertFails(managerDb.collection("users").doc(ALICE_UID).collection("activity_logs").doc("l1").delete());

  // Owner toggles MANAGER -> VIEWER in place; subsequent edits must FAIL immediately
  await assertSucceeds(
    aliceDb.collection("workspace_invites").doc(managerInviteId).update({
      role: "VIEWER",
      ownerName: "Kazi Villa",
      ownerEmail: "alice@gmail.com",
    })
  );
  await assertSucceeds(managerDb.collection("users").doc(ALICE_UID).collection("units").get());
  await assertFails(
    managerDb.collection("users").doc(ALICE_UID).collection("units").doc("u1").update({
      monthlyRent: 15000,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    managerDb.collection("public_listings").doc(`${ALICE_UID}_u1`).update({
      monthlyRent: 15000,
      updatedAt: pastDate(500),
    })
  );
});




