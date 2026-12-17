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

function spoofedOwnerDb() {
  return testEnv.authenticatedContext("spoof_uid", {
    email: OWNER_EMAIL,
    email_verified: false,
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

test("Unauthenticated and unverified email (spoofed) users are denied", async () => {
  await seedConfig();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("warung_config").doc("main").get());
  await assertFails(unauth.collection("transactions").where("allowedEmails", "array-contains", OWNER_EMAIL).get());

  const spoofed = spoofedOwnerDb();
  await assertFails(spoofed.collection("warung_config").doc("main").get());
  await assertFails(
    spoofed.collection("transactions").doc("tx_spoof").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL],
      createdByUid: "spoof_uid",
      createdByEmail: OWNER_EMAIL,
      type: "PEMASUKAN",
      amount: 50000,
      category: "Makanan",
      paymentMethod: "Tunai",
      note: "Spoof",
      dateKey: "2026-12-16",
      transactionAtMillis: Date.now(),
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Stranger email is blocked from reading config and transactions", async () => {
  await seedConfig();
  const past = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("transactions").doc("tx_1").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL],
      createdByUid: OWNER_UID,
      createdByEmail: OWNER_EMAIL,
      type: "PEMASUKAN",
      amount: 25000,
      category: "Makanan",
      paymentMethod: "Tunai",
      note: "Nasi uduk",
      dateKey: "2026-12-16",
      transactionAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    });
  });

  const stranger = strangerDb();
  await assertFails(stranger.collection("warung_config").doc("main").get());
  await assertFails(stranger.collection("transactions").doc("tx_1").get());
  const selfSnap = await assertSucceeds(
    stranger.collection("transactions").where("allowedEmails", "array-contains", STRANGER_EMAIL).get()
  );
  if (selfSnap.size !== 0) {
    throw new Error(`Expected 0 docs for stranger, got ${selfSnap.size}`);
  }
  await assertFails(
    stranger.collection("transactions").where("allowedEmails", "array-contains", OWNER_EMAIL).get()
  );
  await assertFails(stranger.collection("transactions").get());
  await assertFails(
    stranger.collection("transactions").doc("tx_stranger").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL, STRANGER_EMAIL],
      createdByUid: STRANGER_UID,
      createdByEmail: STRANGER_EMAIL,
      type: "PEMASUKAN",
      amount: 10000,
      category: "Makanan",
      paymentMethod: "Tunai",
      note: "Illegal",
      dateKey: "2026-12-16",
      transactionAtMillis: Date.now(),
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner and registered wife share real-time read, create, update, and delete", async () => {
  const past = new Date(Date.now() - 2000);
  const owner = ownerDb();

  // Owner creates config
  await assertSucceeds(
    owner.collection("warung_config").doc("main").set({
      ownerEmail: OWNER_EMAIL,
      allowedEmails: [OWNER_EMAIL],
      warungName: "Warung Nyanyak",
      updatedByUid: OWNER_UID,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner adds wife email
  await assertSucceeds(
    owner.collection("warung_config").doc("main").update({
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL],
      updatedByUid: OWNER_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Wife cannot modify config
  const wife = wifeDb();
  await assertSucceeds(wife.collection("warung_config").doc("main").get());
  await assertFails(
    wife.collection("warung_config").doc("main").update({
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL, STRANGER_EMAIL],
      updatedByUid: WIFE_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Wife creates expense transaction
  await assertSucceeds(
    wife.collection("transactions").doc("tx_gas_1").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL, WIFE_EMAIL],
      createdByUid: WIFE_UID,
      createdByEmail: WIFE_EMAIL,
      type: "PENGELUARAN",
      amount: 22000,
      category: "Gas",
      paymentMethod: "Tunai",
      note: "Gas 3kg",
      dateKey: "2026-12-16",
      transactionAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner lists via array-contains query
  await assertSucceeds(
    owner.collection("transactions").where("allowedEmails", "array-contains", OWNER_EMAIL).get()
  );

  // Unfiltered list is rejected even for owner
  await assertFails(owner.collection("transactions").get());

  // Owner updates wife's transaction
  await assertSucceeds(
    owner.collection("transactions").doc("tx_gas_1").update({
      amount: 23000,
      note: "Gas 3kg naik",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field, invalid category, future timestamp, or @DocumentId 'id' field
  await assertFails(
    owner.collection("transactions").doc("tx_bad_1").set({
      id: "tx_bad_1",
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL],
      createdByUid: OWNER_UID,
      createdByEmail: OWNER_EMAIL,
      type: "PEMASUKAN",
      amount: 10000,
      category: "Makanan",
      paymentMethod: "Tunai",
      note: "",
      dateKey: "2026-12-16",
      transactionAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    owner.collection("transactions").doc("tx_bad_2").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL],
      createdByUid: OWNER_UID,
      createdByEmail: OWNER_EMAIL,
      type: "PEMASUKAN",
      amount: 10000,
      category: "Gas", // Invalid category for PEMASUKAN
      paymentMethod: "Tunai",
      note: "",
      dateKey: "2026-12-16",
      transactionAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    owner.collection("transactions").doc("tx_bad_3").set({
      warungId: "warung_nyanyak",
      allowedEmails: [OWNER_EMAIL],
      createdByUid: OWNER_UID,
      createdByEmail: OWNER_EMAIL,
      type: "PEMASUKAN",
      amount: 10000,
      category: "Makanan",
      paymentMethod: "Tunai",
      note: "",
      dateKey: "2026-12-16",
      transactionAtMillis: Date.now(),
      createdAt: new Date(Date.now() + 60000), // Future timestamp
      updatedAt: past,
    })
  );

  // Wife deletes transaction
  await assertSucceeds(wife.collection("transactions").doc("tx_gas_1").delete());
});
