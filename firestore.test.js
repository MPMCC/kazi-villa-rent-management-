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
