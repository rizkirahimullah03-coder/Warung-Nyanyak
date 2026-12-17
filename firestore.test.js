const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const OWNER_EMAIL = "rizkirahimullah03@gmail.com";
const WIFE_UID = "wife_uid_2";
const WIFE_EMAIL = "istri.nyanyak@gmail.com";
const STRANGER_UID = "stranger_uid_3";
const STRANGER_EMAIL = "orang.asing@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function ownerDb() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
}

function wifeDb() {
  return testEnv.authenticatedContext(WIFE_UID, {
    email: WIFE_EMAIL,
    email_verified: true,
  }).firestore();
}

function strangerDb() {
  return testEnv.authenticatedContext(STRANGER_UID, {
    email: STRANGER_EMAIL,
    email_verified: true,
  }).firestore();
}

async function seedConfig(emails = [OWNER_EMAIL, WIFE_EMAIL]) {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const past = new Date(Date.now() - 10000);
    await context.firestore().collection("warung_config").doc("main").set({
      ownerEmail: OWNER_EMAIL,
      allowedEmails: emails,
      warungName: "Warung Nyanyak",
      updatedByUid: OWNER_UID,
      createdAt: past,
      updatedAt: past,
    });
  });
}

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

test("Unauthenticated and stranger users are denied across all collections", async () => {
  await seedConfig();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("warung_config").doc("main").get());
  await assertFails(unauth.collection("transactions").where("allowedEmails", "array-contains", OWNER_EMAIL).get());
  await assertFails(unauth.collection("categories").where("allowedEmails", "array-contains", OWNER_EMAIL).get());
  await assertFails(unauth.collection("cash_closings").where("allowedEmails", "array-contains", OWNER_EMAIL).get());
  await assertFails(unauth.collection("debts").where("allowedEmails", "array-contains", OWNER_EMAIL).get());

  const stranger = strangerDb();
  await assertFails(stranger.collection("warung_config").doc("main").get());
  await assertFails(stranger.collection("transactions").where("allowedEmails", "array-contains", OWNER_EMAIL).get());
  await assertFails(stranger.collection("debts").where("allowedEmails", "array-contains", OWNER_EMAIL).get());
});

test("Owner config strictly enforces max 2 emails (owner and wife)", async () => {
  const past = new Date(Date.now() - 5000);
  const owner = ownerDb();
  await assertSucceeds(
    owner.collection("warung_config").doc("main").set({
      ownerEmail: OWNER_EMAIL,
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL],
      warungName: "Warung Nyanyak",
      updatedByUid: OWNER_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Adding a 3rd email must be rejected
  await assertFails(
    owner.collection("warung_config").doc("main").update({
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL, STRANGER_EMAIL],
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Categories, transactions with audit/soft-delete/restore, cash_closings, and debts work for owner & wife", async () => {
  await seedConfig();
  const past = new Date(Date.now() - 5000);
  const owner = ownerDb();
  const wife = wifeDb();

  // Custom category
  await assertSucceeds(
    wife.collection("categories").doc("cat_custom_1").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL],
      name: "Catering Kantor",
      type: "PEMASUKAN",
      hidden: false,
      sortOrder: 10,
      createdByUid: WIFE_UID,
      createdByEmail: WIFE_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    owner.collection("categories").doc("cat_custom_1").update({
      name: "Catering Harian",
      hidden: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Transaction with audit & receipt photo
  await assertSucceeds(
    wife.collection("transactions").doc("tx_1").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL],
      createdByUid: WIFE_UID,
      createdByEmail: WIFE_EMAIL,
      createdByName: "Istri",
      updatedByEmail: WIFE_EMAIL,
      updatedByName: "Istri",
      entryKind: "OPERASIONAL",
      type: "PEMASUKAN",
      amount: 120000,
      category: "Catering Harian",
      paymentMethod: "QRIS",
      targetPaymentMethod: "",
      note: "4 box ayam bakar",
      receiptPhotoBase64: "abc123",
      dateKey: "2026-12-17",
      transactionAtMillis: Date.now() - 2000,
      updatedAtMillis: Date.now() - 2000,
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Soft delete & restore by owner
  await assertSucceeds(
    owner.collection("transactions").doc("tx_1").update({
      deletedAtMillis: Date.now(),
      deletedByEmail: OWNER_EMAIL,
      deletedByName: "Rizki",
      updatedByEmail: OWNER_EMAIL,
      updatedByName: "Rizki",
      updatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    owner.collection("transactions").doc("tx_1").update({
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      updatedByEmail: OWNER_EMAIL,
      updatedByName: "Rizki",
      updatedAtMillis: Date.now(),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Cash closing
  await assertSucceeds(
    wife.collection("cash_closings").doc("close_1").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL],
      dateKey: "2026-12-17",
      openingCash: 200000,
      cashInToday: 500000,
      cashOutToday: 150000,
      expectedCash: 550000,
      actualCash: 545000,
      difference: -5000,
      note: "Selisih receh",
      createdByUid: WIFE_UID,
      createdByEmail: WIFE_EMAIL,
      createdByName: "Istri",
      recordedAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Debt / Kasbon + installment update
  await assertSucceeds(
    owner.collection("debts").doc("debt_1").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL],
      kind: "PIUTANG_PELANGGAN",
      personName: "Pak Budi",
      phone: "08123456789",
      totalAmount: 100000,
      paidAmount: 0,
      dueDateKey: "2026-12-25",
      note: "Nasi kotak acara",
      settled: false,
      disburseWallet: "",
      paymentsJson: "[]",
      createdByUid: OWNER_UID,
      createdByEmail: OWNER_EMAIL,
      createdByName: "Rizki",
      createdAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    wife.collection("debts").doc("debt_1").update({
      paidAmount: 100000,
      settled: true,
      paymentsJson: "[{\"amount\":100000}]",
      updatedAt: new Date(Date.now() - 200),
    })
  );
});
