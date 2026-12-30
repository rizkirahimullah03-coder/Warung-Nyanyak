const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const CEO_UID = "ceo_uid_1";
const CEO_EMAIL = "rizkirahimullah03@gmail.com";
const OWNER_UID = "owner_uid_2";
const OWNER_EMAIL = "istri.owner@gmail.com";
const STAF_UID = "staf_uid_3";
const STAF_EMAIL = "kasir.staf@gmail.com";
const STRANGER_UID = "stranger_uid_4";
const STRANGER_EMAIL = "orang.asing@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function jakartaToday() {
  const jkt = new Date(Date.now() + 7 * 3600 * 1000);
  return jkt.toISOString().slice(0, 10);
}

function ceoDb() {
  return testEnv.authenticatedContext(CEO_UID, {
    email: CEO_EMAIL,
    email_verified: true,
  }).firestore();
}

function ownerDb() {
  return testEnv.authenticatedContext(OWNER_UID, {
    email: OWNER_EMAIL,
    email_verified: true,
  }).firestore();
}

function stafDb() {
  return testEnv.authenticatedContext(STAF_UID, {
    email: STAF_EMAIL,
    email_verified: true,
  }).firestore();
}

function strangerDb() {
  return testEnv.authenticatedContext(STRANGER_UID, {
    email: STRANGER_EMAIL,
    email_verified: true,
  }).firestore();
}

async function seedUsers() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const past = new Date(Date.now() - 10000);
    await db.collection("users").doc(CEO_EMAIL).set({
      email: CEO_EMAIL,
      role: "CEO",
      displayName: "Rizki CEO",
      active: true,
      addedByEmail: CEO_EMAIL,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(OWNER_EMAIL).set({
      email: OWNER_EMAIL,
      role: "OWNER",
      displayName: "Istri Owner",
      active: true,
      addedByEmail: CEO_EMAIL,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(STAF_EMAIL).set({
      email: STAF_EMAIL,
      role: "STAF",
      displayName: "Kasir Staf",
      active: true,
      addedByEmail: CEO_EMAIL,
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

test("Unauthenticated and unregistered users are denied everywhere", async () => {
  await seedUsers();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").get());
  await assertFails(unauth.collection("transactions").get());
  await assertFails(unauth.collection("activity_logs").get());

  const stranger = strangerDb();
  await assertFails(stranger.collection("users").doc(CEO_EMAIL).get());
  await assertFails(stranger.collection("transactions").get());
  await assertFails(stranger.collection("categories").get());
  await assertFails(stranger.collection("debts").get());
});

test("Only CEO can manage user roles, view activity logs, and permanently delete", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 5000);
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();

  // Owner & Staf cannot manage users or list users
  await assertFails(owner.collection("users").get());
  await assertFails(staf.collection("users").get());
  await assertFails(
    owner.collection("users").doc("baru@gmail.com").set({
      email: "baru@gmail.com",
      role: "STAF",
      displayName: "Baru",
      active: true,
      addedByEmail: OWNER_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
  // Owner & Staf cannot escalate their own role
  await assertFails(owner.collection("users").doc(OWNER_EMAIL).update({ role: "CEO", updatedAt: past }));
  await assertFails(staf.collection("users").doc(STAF_EMAIL).update({ role: "CEO", updatedAt: past }));

  // CEO CAN create and update users
  await assertSucceeds(
    ceo.collection("users").doc("staf2@gmail.com").set({
      email: "staf2@gmail.com",
      role: "STAF",
      displayName: "Staf 2",
      active: true,
      addedByEmail: CEO_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staf & Owner can log activity; ONLY CEO can read activity_logs
  await assertSucceeds(
    staf.collection("activity_logs").doc("log_1").set({
      warungId: "warung_nyanyak",
      action: "LOGIN",
      detail: "Staf masuk",
      actorEmail: STAF_EMAIL,
      actorName: "Kasir Staf",
      actorRole: "STAF",
      timestampMillis: Date.now() - 1000,
      createdAt: past,
    })
  );
  await assertFails(owner.collection("activity_logs").get());
  await assertFails(staf.collection("activity_logs").get());
  await assertSucceeds(ceo.collection("activity_logs").get());

  // Seed transaction for deletion test
  const today = jakartaToday();
  await assertSucceeds(
    owner.collection("transactions").doc("tx_del_1").set({
      warungId: "warung_nyanyak",
      createdByUid: OWNER_UID,
      createdByEmail: OWNER_EMAIL,
      createdByName: "Istri",
      createdByRole: "OWNER",
      updatedByEmail: OWNER_EMAIL,
      updatedByName: "Istri",
      entryKind: "OPERASIONAL",
      type: "PEMASUKAN",
      amount: 34000,
      grossAmount: 40000,
      platformFee: 6000,
      platformName: "GoFood",
      feeInputMode: "PERSEN",
      feeInputValue: 15,
      category: "Makol",
      paymentMethod: "Saldo Platform",
      targetPaymentMethod: "",
      note: "Ayam bakar Makol",
      receiptPhotoBase64: "",
      dateKey: today,
      transactionAtMillis: Date.now() - 2000,
      updatedAtMillis: Date.now() - 2000,
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner CANNOT permanent delete, CAN soft delete
  await assertFails(owner.collection("transactions").doc("tx_del_1").delete());
  await assertSucceeds(
    owner.collection("transactions").doc("tx_del_1").update({
      deletedAtMillis: Date.now(),
      deletedByEmail: OWNER_EMAIL,
      deletedByName: "Istri",
      updatedAt: past,
    })
  );
  // CEO CAN permanent delete
  await assertSucceeds(ceo.collection("transactions").doc("tx_del_1").delete());
});

test("Staf is locked to today operational transactions & today cash closings only", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 5000);
  const today = jakartaToday();
  const ceo = ceoDb();
  const staf = stafDb();

  // Seed yesterday + today operational transactions
  await assertSucceeds(
    ceo.collection("transactions").doc("tx_yesterday").set({
      warungId: "warung_nyanyak",
      createdByUid: CEO_UID,
      createdByEmail: CEO_EMAIL,
      createdByName: "Rizki",
      createdByRole: "CEO",
      updatedByEmail: CEO_EMAIL,
      updatedByName: "Rizki",
      entryKind: "OPERASIONAL",
      type: "PEMASUKAN",
      amount: 100000,
      grossAmount: 100000,
      platformFee: 0,
      platformName: "",
      feeInputMode: "",
      feeInputValue: 0,
      category: "Makanan",
      paymentMethod: "Tunai",
      targetPaymentMethod: "",
      note: "Kemarin",
      receiptPhotoBase64: "",
      dateKey: "2025-01-01",
      transactionAtMillis: Date.now() - 86400000,
      updatedAtMillis: Date.now() - 86400000,
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staf CANNOT read full transactions or yesterday's transactions
  await assertFails(staf.collection("transactions").get());
  await assertFails(staf.collection("transactions").doc("tx_yesterday").get());

  // Staf CAN add today's operational transaction
  await assertSucceeds(
    staf.collection("transactions").doc("tx_today_staf").set({
      warungId: "warung_nyanyak",
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdByName: "Kasir Staf",
      createdByRole: "STAF",
      updatedByEmail: STAF_EMAIL,
      updatedByName: "Kasir Staf",
      entryKind: "OPERASIONAL",
      type: "PEMASUKAN",
      amount: 42500,
      grossAmount: 50000,
      platformFee: 7500,
      platformName: "GrabFood",
      feeInputMode: "PERSEN",
      feeInputValue: 15,
      category: "Makol",
      paymentMethod: "Saldo Platform",
      targetPaymentMethod: "",
      note: "Order Grab",
      receiptPhotoBase64: "",
      dateKey: today,
      transactionAtMillis: Date.now() - 1000,
      updatedAtMillis: Date.now() - 1000,
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staf CAN query today's active operational transactions
  await assertSucceeds(
    staf.collection("transactions")
      .where("dateKey", "==", today)
      .where("deletedAtMillis", "==", 0)
      .where("entryKind", "==", "OPERASIONAL")
      .get()
  );

  // Staf CANNOT write backdated transactions or Pindah Dana
  await assertFails(
    staf.collection("transactions").doc("tx_backdate").set({
      warungId: "warung_nyanyak",
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdByName: "Kasir Staf",
      createdByRole: "STAF",
      updatedByEmail: STAF_EMAIL,
      updatedByName: "Kasir Staf",
      entryKind: "OPERASIONAL",
      type: "PEMASUKAN",
      amount: 10000,
      grossAmount: 10000,
      platformFee: 0,
      platformName: "",
      feeInputMode: "",
      feeInputValue: 0,
      category: "Makanan",
      paymentMethod: "Tunai",
      targetPaymentMethod: "",
      note: "Backdate",
      receiptPhotoBase64: "",
      dateKey: "2025-01-01",
      transactionAtMillis: Date.now() - 86400000,
      updatedAtMillis: Date.now() - 86400000,
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staf CANNOT edit or delete transactions, categories, or debts
  await assertFails(staf.collection("transactions").doc("tx_today_staf").update({ amount: 1000, updatedAt: past }));
  await assertFails(staf.collection("transactions").doc("tx_today_staf").delete());
  await assertFails(staf.collection("debts").get());
  await assertFails(
    staf.collection("categories").doc("cat_hack").set({
      warungId: "warung_nyanyak",
      name: "Hack",
      type: "PEMASUKAN",
      hidden: false,
      sortOrder: 1,
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staf CAN save & read today's cash closing
  await assertSucceeds(
    staf.collection("cash_closings").doc("close_today").set({
      warungId: "warung_nyanyak",
      dateKey: today,
      openingCash: 100000,
      cashInToday: 50000,
      cashOutToday: 10000,
      expectedCash: 140000,
      actualCash: 140000,
      difference: 0,
      note: "Tutup kas shift malam",
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdByName: "Kasir Staf",
      recordedAtMillis: Date.now() - 500,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(staf.collection("cash_closings").where("dateKey", "==", today).get());
  await assertFails(staf.collection("cash_closings").get());
});

test("Notifications, notification_prefs, and fcm_tokens are locked to CEO and Owner; Staf cannot read them", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 4000);
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();
  const stranger = strangerDb();

  // Staf CAN create NEW_TX or CASH_CLOSING_DIFF notification when saving operational entry
  await assertSucceeds(
    staf.collection("notifications").doc("notif_staf_tx_1").set({
      warungId: "warung_nyanyak",
      kind: "NEW_TX",
      title: "Pemasukan Baru",
      prefixText: "Pemasukan Makol",
      amount: 150000,
      suffixText: "(GoFood) oleh Kasir Staf, 12.30",
      targetKind: "TRANSACTION",
      targetId: "tx_today_staf",
      actorEmail: STAF_EMAIL,
      actorName: "Kasir Staf",
      actorRole: "STAF",
      readByEmails: [],
      createdAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staf CANNOT create EDIT_TX / DELETE_TX notifications or impersonate another email
  await assertFails(
    staf.collection("notifications").doc("notif_staf_bad").set({
      warungId: "warung_nyanyak",
      kind: "DELETE_TX",
      title: "Transaksi Dihapus",
      prefixText: "Hapus",
      amount: 50000,
      suffixText: "oleh Kasir Staf, 12.35",
      targetKind: "TRANSACTION",
      targetId: "tx_1",
      actorEmail: STAF_EMAIL,
      actorName: "Kasir Staf",
      actorRole: "STAF",
      readByEmails: [],
      createdAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staf and Stranger CANNOT read, list, update, or delete notifications
  await assertFails(staf.collection("notifications").get());
  await assertFails(staf.collection("notifications").doc("notif_staf_tx_1").get());
  await assertFails(
    staf.collection("notifications").doc("notif_staf_tx_1").update({
      readByEmails: [STAF_EMAIL],
      updatedAt: past,
    })
  );
  await assertFails(stranger.collection("notifications").get());

  // CEO and Owner CAN list/read and mark notifications as read
  await assertSucceeds(ceo.collection("notifications").get());
  await assertSucceeds(owner.collection("notifications").get());
  await assertSucceeds(
    owner.collection("notifications").doc("notif_staf_tx_1").update({
      readByEmails: [OWNER_EMAIL],
      updatedAt: past,
    })
  );

  // Only CEO can permanently delete notifications
  await assertFails(owner.collection("notifications").doc("notif_staf_tx_1").delete());
  await assertSucceeds(ceo.collection("notifications").doc("notif_staf_tx_1").delete());

  // Notification preferences: CEO & Owner can manage only their own doc; Staf is denied
  await assertSucceeds(
    owner.collection("notification_prefs").doc(OWNER_EMAIL).set({
      email: OWNER_EMAIL,
      enableNewTx: true,
      enableEditDeleteTx: true,
      enableDebtDue: true,
      enableCashClosingDiff: true,
      soundEnabled: false,
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );
  await assertSucceeds(owner.collection("notification_prefs").doc(OWNER_EMAIL).get());
  await assertFails(owner.collection("notification_prefs").doc(CEO_EMAIL).get());
  await assertFails(
    staf.collection("notification_prefs").doc(STAF_EMAIL).set({
      email: STAF_EMAIL,
      enableNewTx: true,
      enableEditDeleteTx: true,
      enableDebtDue: true,
      enableCashClosingDiff: true,
      soundEnabled: true,
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );

  // FCM tokens: CEO & Owner can register; Staf is denied
  await assertSucceeds(
    owner.collection("fcm_tokens").doc("tok_owner_1").set({
      warungId: "warung_nyanyak",
      token: "fcm_token_sample_owner_1234567890",
      email: OWNER_EMAIL,
      role: "OWNER",
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );
  await assertFails(
    staf.collection("fcm_tokens").doc("tok_staf_1").set({
      warungId: "warung_nyanyak",
      token: "fcm_token_sample_staf_1234567890",
      email: STAF_EMAIL,
      role: "STAF",
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );
  await assertSucceeds(owner.collection("fcm_tokens").doc("tok_owner_1").delete());
});

test("Menu costs are strictly hidden from Staf; Staf can run Kasir drafts/paid today but cannot edit menus or cancel/return orders", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 4000);
  const today = jakartaToday();
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();

  // Owner CAN create a menu and its secret costPrice, and price <= 0 is rejected
  await assertFails(
    owner.collection("menu").doc("menu_invalid").set({
      warungId: "warung_nyanyak",
      name: "Menu Gratis",
      category: "Makanan",
      sellPrice: 0,
      available: true,
      favorite: false,
      bestSeller: false,
      trackStock: false,
      stockQty: 0,
      lowStockThreshold: 5,
      photoBase64: "",
      variantsJson: "[]",
      updatedAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    owner.collection("menu").doc("menu_ayam").set({
      warungId: "warung_nyanyak",
      name: "Ayam Bakar Madu",
      category: "Makanan",
      sellPrice: 25000,
      available: true,
      favorite: true,
      bestSeller: false,
      trackStock: true,
      stockQty: 20,
      lowStockThreshold: 5,
      photoBase64: "",
      variantsJson: "[]",
      updatedAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    owner.collection("menu_costs").doc("menu_ayam").set({
      warungId: "warung_nyanyak",
      menuId: "menu_ayam",
      costPrice: 14000,
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );

  // Staf CAN read /menu but CANNOT read/write /menu_costs or edit /menu price/name
  await assertSucceeds(staf.collection("menu").get());
  await assertFails(staf.collection("menu_costs").get());
  await assertFails(staf.collection("menu_costs").doc("menu_ayam").get());
  await assertFails(staf.collection("menu").doc("menu_ayam").update({ sellPrice: 1000, updatedAt: past }));
  await assertFails(staf.collection("menu").doc("menu_ayam").delete());

  // Staf CAN deduct stockQty during Kasir sale
  await assertSucceeds(
    staf.collection("menu").doc("menu_ayam").update({
      stockQty: 18,
      available: true,
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );

  // Staf CAN create a DRAFT order today and finalize it to PAID
  await assertSucceeds(
    staf.collection("sales_orders").doc("ord_staf_1").set({
      warungId: "warung_nyanyak",
      receiptNumber: "WN-001",
      status: "DRAFT",
      orderType: "MAKAN_DI_TEMPAT",
      tableNumber: "4",
      platformName: "",
      platformFee: 0,
      feeInputMode: "",
      feeInputValue: 0,
      pickupDateKey: "",
      downPayment: 0,
      itemsJson: "[{\"menuId\":\"menu_ayam\"}]",
      subtotal: 50000,
      discountMode: "",
      discountValue: 0,
      discountAmount: 0,
      finalTotal: 50000,
      paidAmount: 0,
      changeAmount: 0,
      paymentMethod: "Tunai",
      paymentsJson: "[]",
      linkedTransactionIdsJson: "[]",
      note: "",
      cashierUid: STAF_UID,
      cashierEmail: STAF_EMAIL,
      cashierName: "Kasir Staf",
      cashierRole: "STAF",
      dateKey: today,
      orderAtMillis: Date.now() - 1000,
      updatedAtMillis: Date.now() - 1000,
      cancelledByName: "",
      cancelReason: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    staf.collection("sales_orders").doc("ord_staf_1").update({
      status: "PAID",
      paidAmount: 50000,
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );

  // Staf CANNOT cancel or return a paid order, nor query all past sales orders
  await assertFails(
    staf.collection("sales_orders").doc("ord_staf_1").update({
      status: "CANCELLED",
      updatedAt: past,
    })
  );
  await assertFails(staf.collection("sales_orders").get());

  // Owner & CEO CAN cancel or return a paid order and read full sales history
  await assertSucceeds(
    owner.collection("sales_orders").doc("ord_staf_1").update({
      status: "RETURNED",
      cancelledByName: "Istri Owner",
      cancelReason: "Salah pesan",
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );
  await assertSucceeds(ceo.collection("sales_orders").get());
});

test("Menu uses foto field (<160KB) and lampiran allows Staf upload-today only while restricting view/delete to CEO & Owner", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 4000);
  const today = jakartaToday();
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();

  // Owner CAN save menu using "foto" field (< 150 KB) and oversized foto is rejected
  await assertSucceeds(
    owner.collection("menu").doc("menu_foto_ok").set({
      warungId: "warung_nyanyak",
      name: "Es Teh Manis",
      category: "Minuman",
      sellPrice: 6000,
      available: true,
      favorite: false,
      bestSeller: false,
      trackStock: false,
      stockQty: 0,
      lowStockThreshold: 5,
      foto: "/9j/4AAQSkZJRgABAQAAAQABAAD/2w==",
      photoBase64: "",
      variantsJson: "[]",
      updatedAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    owner.collection("menu").doc("menu_foto_huge").set({
      warungId: "warung_nyanyak",
      name: "Menu Terlalu Besar",
      category: "Makanan",
      sellPrice: 12000,
      available: true,
      favorite: false,
      bestSeller: false,
      trackStock: false,
      stockQty: 0,
      lowStockThreshold: 5,
      foto: "A".repeat(170000),
      photoBase64: "",
      variantsJson: "[]",
      updatedAtMillis: Date.now(),
      createdAt: past,
      updatedAt: past,
    })
  );

  // Staf CAN upload today's lampiran (< 400KB JPEG, < 700KB doc)
  await assertSucceeds(
    staf.collection("lampiran").doc("lamp_staf_1").set({
      warungId: "warung_nyanyak",
      parentKind: "TRANSACTION",
      category: "Makol",
      mimeType: "image/jpeg",
      dataBase64: "/9j/4AAQSkZJRgABAQ==",
      byteSize: 12000,
      width: 1080,
      height: 1280,
      dateKey: today,
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdAtMillis: Date.now() - 500,
      createdAt: past,
    })
  );

  // Staf CANNOT upload backdated lampiran or oversized lampiran (> 400KB)
  await assertFails(
    staf.collection("lampiran").doc("lamp_staf_old").set({
      warungId: "warung_nyanyak",
      parentKind: "TRANSACTION",
      category: "Makol",
      mimeType: "image/jpeg",
      dataBase64: "/9j/4AAQSkZJRgABAQ==",
      byteSize: 12000,
      width: 800,
      height: 1000,
      dateKey: "2024-01-01",
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdAtMillis: Date.now() - 500,
      createdAt: past,
    })
  );
  await assertFails(
    staf.collection("lampiran").doc("lamp_staf_huge").set({
      warungId: "warung_nyanyak",
      parentKind: "TRANSACTION",
      category: "Makol",
      mimeType: "image/jpeg",
      dataBase64: "A".repeat(570000),
      byteSize: 420000,
      width: 1280,
      height: 1280,
      dateKey: today,
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdAtMillis: Date.now() - 500,
      createdAt: past,
    })
  );

  // Staf CANNOT read, list, update, or delete lampiran (privacy lock)
  await assertFails(staf.collection("lampiran").doc("lamp_staf_1").get());
  await assertFails(staf.collection("lampiran").get());
  await assertFails(staf.collection("lampiran").doc("lamp_staf_1").delete());

  // CEO & Owner CAN read, list, and delete lampiran
  await assertSucceeds(owner.collection("lampiran").doc("lamp_staf_1").get());
  await assertSucceeds(ceo.collection("lampiran").get());
  await assertSucceeds(owner.collection("lampiran").doc("lamp_staf_1").delete());
  await assertSucceeds(ceo.collection("lampiran").doc("lamp_staf_1").set({
    warungId: "warung_nyanyak",
    parentKind: "ORDER",
    category: "Makol",
    mimeType: "image/jpeg",
    dataBase64: "/9j/4AAQSkZJRgABAQ==",
    byteSize: 8500,
    width: 720,
    height: 1280,
    dateKey: "2025-11-15",
    createdByUid: CEO_UID,
    createdByEmail: CEO_EMAIL,
    createdAtMillis: Date.now() - 500,
    createdAt: past,
  }));
  await assertSucceeds(ceo.collection("lampiran").doc("lamp_staf_1").delete());
});

test("viaStaffMode flag accepts boolean and rejects invalid types while preserving real actor identity", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 4000);
  const today = jakartaToday();
  const ceo = ceoDb();
  const owner = ownerDb();

  await assertSucceeds(
    ceo.collection("transactions").doc("tx_via_staff_ok").set({
      warungId: "warung_nyanyak",
      createdByUid: CEO_UID,
      createdByEmail: CEO_EMAIL,
      createdByName: "Rizki CEO",
      createdByRole: "CEO",
      updatedByEmail: CEO_EMAIL,
      updatedByName: "Rizki CEO",
      entryKind: "OPERASIONAL",
      type: "PEMASUKAN",
      amount: 25000,
      grossAmount: 25000,
      platformFee: 0,
      platformName: "",
      feeInputMode: "",
      feeInputValue: 0,
      category: "Makanan",
      paymentMethod: "Tunai",
      targetPaymentMethod: "",
      note: "Order kasir",
      receiptPhotoBase64: "",
      viaStaffMode: true,
      dateKey: today,
      transactionAtMillis: Date.now() - 500,
      updatedAtMillis: Date.now() - 500,
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(
    ceo.collection("transactions").doc("tx_via_staff_bad").set({
      warungId: "warung_nyanyak",
      createdByUid: CEO_UID,
      createdByEmail: CEO_EMAIL,
      createdByName: "Rizki CEO",
      createdByRole: "CEO",
      updatedByEmail: CEO_EMAIL,
      updatedByName: "Rizki CEO",
      entryKind: "OPERASIONAL",
      type: "PEMASUKAN",
      amount: 25000,
      grossAmount: 25000,
      platformFee: 0,
      platformName: "",
      feeInputMode: "",
      feeInputValue: 0,
      category: "Makanan",
      paymentMethod: "Tunai",
      targetPaymentMethod: "",
      note: "Bad type",
      receiptPhotoBase64: "",
      viaStaffMode: "yes",
      dateKey: today,
      transactionAtMillis: Date.now() - 500,
      updatedAtMillis: Date.now() - 500,
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    owner.collection("cash_closings").doc("close_via_staff_ok").set({
      warungId: "warung_nyanyak",
      dateKey: today,
      openingCash: 100000,
      cashInToday: 25000,
      cashOutToday: 0,
      expectedCash: 125000,
      actualCash: 125000,
      difference: 0,
      note: "Tutup kas",
      createdByUid: OWNER_UID,
      createdByEmail: OWNER_EMAIL,
      createdByName: "Istri Owner",
      viaStaffMode: true,
      recordedAtMillis: Date.now() - 500,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    owner.collection("sales_orders").doc("ord_via_staff_ok").set({
      warungId: "warung_nyanyak",
      receiptNumber: "WN-888",
      status: "PAID",
      orderType: "BAWA_PULANG",
      tableNumber: "",
      platformName: "",
      platformFee: 0,
      feeInputMode: "",
      feeInputValue: 0,
      pickupDateKey: "",
      downPayment: 0,
      itemsJson: "[]",
      subtotal: 25000,
      discountMode: "",
      discountValue: 0,
      discountAmount: 0,
      finalTotal: 25000,
      paidAmount: 25000,
      changeAmount: 0,
      paymentMethod: "Tunai",
      paymentsJson: "[]",
      linkedTransactionIdsJson: "[]",
      note: "",
      cashierUid: OWNER_UID,
      cashierEmail: OWNER_EMAIL,
      cashierName: "Istri Owner",
      cashierRole: "OWNER",
      viaStaffMode: true,
      dateKey: today,
      orderAtMillis: Date.now() - 500,
      updatedAtMillis: Date.now() - 500,
      cancelledByName: "",
      cancelReason: "",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("CEO and Owner can write menu and foto_menu; Staf can read only", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 5000);
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();
  const stranger = strangerDb();

  const validFotoDoc = {
    warungId: "warung_nyanyak",
    menuId: "menu_foto_1",
    mimeType: "image/jpeg",
    dataBase64: "dGVzdA==",
    byteSize: 4,
    updatedAtMillis: Date.now() - 500,
    updatedAt: past,
  };

  await assertSucceeds(ceo.collection("foto_menu").doc("menu_foto_1").set(validFotoDoc));
  await assertSucceeds(
    owner.collection("foto_menu").doc("menu_foto_2").set({
      ...validFotoDoc,
      menuId: "menu_foto_2",
      mimeType: "image/png",
    })
  );

  // Staf boleh membaca foto_menu untuk tampilan Kasir, tapi TIDAK boleh menulis/menghapus
  await assertSucceeds(staf.collection("foto_menu").doc("menu_foto_1").get());
  await assertFails(
    staf.collection("foto_menu").doc("menu_foto_staf").set({
      ...validFotoDoc,
      menuId: "menu_foto_staf",
    })
  );
  await assertFails(staf.collection("foto_menu").doc("menu_foto_1").delete());

  // Orang asing ditolak
  await assertFails(stranger.collection("foto_menu").doc("menu_foto_1").get());

  // CEO dan Owner boleh hapus foto_menu
  await assertSucceeds(owner.collection("foto_menu").doc("menu_foto_2").delete());
  await assertSucceeds(ceo.collection("foto_menu").doc("menu_foto_1").delete());

  // Batas ukuran dokumen foto_menu ditolak jika > 750000 chars
  await assertFails(
    ceo.collection("foto_menu").doc("menu_foto_big").set({
      ...validFotoDoc,
      menuId: "menu_foto_big",
      dataBase64: "a".repeat(750001),
    })
  );
});

test("CEO and Owner can manage warung_settings/qris; Staf can read only", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 5000);
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();
  const stranger = strangerDb();

  const qrisDoc = {
    warungId: "warung_nyanyak",
    mimeType: "image/jpeg",
    dataBase64: "dGVzdA==",
    byteSize: 4,
    updatedByEmail: CEO_EMAIL,
    updatedAtMillis: Date.now() - 500,
    updatedAt: past,
  };

  await assertSucceeds(ceo.collection("warung_settings").doc("qris").set(qrisDoc));
  await assertSucceeds(
    owner.collection("warung_settings").doc("qris").set({
      ...qrisDoc,
      updatedByEmail: OWNER_EMAIL,
    })
  );

  // Staf boleh get untuk menampilkan QRIS ke pelanggan, tapi TIDAK boleh list/write/delete
  await assertSucceeds(staf.collection("warung_settings").doc("qris").get());
  await assertFails(staf.collection("warung_settings").get());
  await assertFails(
    staf.collection("warung_settings").doc("qris").set({
      ...qrisDoc,
      updatedByEmail: STAF_EMAIL,
    })
  );
  await assertFails(staf.collection("warung_settings").doc("qris").delete());

  // Orang asing dan docId selain qris ditolak
  await assertFails(stranger.collection("warung_settings").doc("qris").get());
  await assertFails(ceo.collection("warung_settings").doc("other").set(qrisDoc));

  // CEO & Owner boleh simpan kode QRIS Dinamis saja (tanpa gambar poster)
  const payloadOnlyDoc = {
    warungId: "warung_nyanyak",
    mimeType: "text/plain",
    dataBase64: "",
    byteSize: 0,
    qrisPayload: "00020101021126610014COM.SHOPEE.WWW011893600918002153642002090001234565204581253033605802ID5914WARUNG NYANYAK6007JAKARTA6304ABCD",
    updatedByEmail: CEO_EMAIL,
    updatedAtMillis: Date.now() - 300,
    updatedAt: past,
  };
  await assertSucceeds(ceo.collection("warung_settings").doc("qris").set(payloadOnlyDoc));
  await assertSucceeds(
    owner.collection("warung_settings").doc("qris").set({
      ...payloadOnlyDoc,
      updatedByEmail: OWNER_EMAIL,
    })
  );

  // Dokumen kosong (tanpa gambar & tanpa kode) dan kode > 1024 karakter ditolak
  await assertFails(
    ceo.collection("warung_settings").doc("qris").set({
      ...payloadOnlyDoc,
      qrisPayload: "",
    })
  );
  await assertFails(
    ceo.collection("warung_settings").doc("qris").set({
      ...payloadOnlyDoc,
      qrisPayload: "0".repeat(1025),
    })
  );

  // CEO / Owner boleh hapus
  await assertSucceeds(owner.collection("warung_settings").doc("qris").delete());
});

test("Uang Laci (drawer_float, drawer_movements, PINDAH_DANA) enforces CEO/Owner write and Staf today-only read", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 5000);
  const today = jakartaToday();
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();
  const stranger = strangerDb();

  const floatDoc = {
    warungId: "warung_nyanyak",
    initialAmount: 200000,
    updatedByEmail: CEO_EMAIL,
    updatedByName: "Rizki CEO",
    updatedAtMillis: Date.now() - 500,
    updatedAt: past,
  };

  // CEO & Owner can set drawer_float
  await assertSucceeds(ceo.collection("warung_settings").doc("drawer_float").set(floatDoc));
  await assertSucceeds(
    owner.collection("warung_settings").doc("drawer_float").set({
      ...floatDoc,
      initialAmount: 250000,
      updatedByEmail: OWNER_EMAIL,
      updatedByName: "Istri Owner",
    })
  );

  // Staf can read drawer_float for Tutup Kas, CANNOT write or delete
  await assertSucceeds(staf.collection("warung_settings").doc("drawer_float").get());
  await assertFails(
    staf.collection("warung_settings").doc("drawer_float").set({
      ...floatDoc,
      updatedByEmail: STAF_EMAIL,
    })
  );
  await assertFails(ceo.collection("warung_settings").doc("drawer_float").delete());
  await assertFails(stranger.collection("warung_settings").doc("drawer_float").get());

  // drawer_movements: CEO & Owner can create; Staf can only read/list today
  const movToday = {
    warungId: "warung_nyanyak",
    kind: "TAMBAH",
    amount: 50000,
    reason: "Tambah uang receh",
    dateKey: today,
    actorUid: OWNER_UID,
    actorEmail: OWNER_EMAIL,
    actorName: "Istri Owner",
    actorRole: "OWNER",
    createdAtMillis: Date.now() - 400,
    createdAt: past,
  };
  const movOld = {
    ...movToday,
    kind: "AMBIL",
    reason: "Setor kemarin",
    dateKey: "2025-01-01",
    actorUid: CEO_UID,
    actorEmail: CEO_EMAIL,
    actorName: "Rizki CEO",
    actorRole: "CEO",
  };
  await assertSucceeds(owner.collection("drawer_movements").doc("mov_today").set(movToday));
  await assertSucceeds(ceo.collection("drawer_movements").doc("mov_old").set(movOld));

  await assertSucceeds(staf.collection("drawer_movements").doc("mov_today").get());
  await assertSucceeds(staf.collection("drawer_movements").where("dateKey", "==", today).get());
  await assertFails(staf.collection("drawer_movements").doc("mov_old").get());
  await assertFails(staf.collection("drawer_movements").get());
  await assertFails(
    staf.collection("drawer_movements").doc("mov_staf_bad").set({
      ...movToday,
      actorUid: STAF_UID,
      actorEmail: STAF_EMAIL,
      actorRole: "STAF",
    })
  );
  await assertFails(owner.collection("drawer_movements").doc("mov_today").update({ amount: 1000 }));
  await assertFails(owner.collection("drawer_movements").doc("mov_today").delete());
  await assertSucceeds(ceo.collection("drawer_movements").doc("mov_today").delete());

  // PINDAH_DANA touching Uang Laci: Owner/CEO allowed, Staf denied
  const pindahUangLaci = {
    warungId: "warung_nyanyak",
    createdByUid: OWNER_UID,
    createdByEmail: OWNER_EMAIL,
    createdByName: "Istri Owner",
    createdByRole: "OWNER",
    updatedByEmail: OWNER_EMAIL,
    updatedByName: "Istri Owner",
    entryKind: "PINDAH_DANA",
    type: "PENGELUARAN",
    amount: 100000,
    grossAmount: 100000,
    platformFee: 0,
    platformName: "",
    feeInputMode: "",
    feeInputValue: 0,
    category: "Pindah Dana",
    paymentMethod: "Tunai",
    targetPaymentMethod: "Uang Laci",
    note: "Top up laci kembalian",
    receiptPhotoBase64: "",
    dateKey: today,
    transactionAtMillis: Date.now() - 300,
    updatedAtMillis: Date.now() - 300,
    deletedAtMillis: 0,
    deletedByEmail: "",
    deletedByName: "",
    createdAt: past,
    updatedAt: past,
  };
  await assertSucceeds(owner.collection("transactions").doc("tx_pindah_laci").set(pindahUangLaci));
  await assertFails(
    staf.collection("transactions").doc("tx_pindah_laci_staf").set({
      ...pindahUangLaci,
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdByRole: "STAF",
      updatedByEmail: STAF_EMAIL,
    })
  );
  await assertFails(
    staf.collection("transactions").doc("tx_op_laci_staf").set({
      ...pindahUangLaci,
      entryKind: "OPERASIONAL",
      category: "Makanan",
      paymentMethod: "Uang Laci",
      targetPaymentMethod: "",
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdByRole: "STAF",
      updatedByEmail: STAF_EMAIL,
    })
  );
});

test("Multi-Cabang: Staf Cabang 2 cannot read/write Cabang 1, single-branch Owner is locked, CEO manages all branches and transfer_antar_cabang", async () => {
  const past = new Date(Date.now() - 5000);
  const today = jakartaToday();
  const stafC2Email = "staf.cabang2@gmail.com";
  const stafC2Uid = "staf_c2_uid";
  const ownerC1Email = "owner.cabang1@gmail.com";
  const ownerC1Uid = "owner_c1_uid";

  await seedUsers();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(stafC2Email).set({
      email: stafC2Email,
      role: "STAF",
      displayName: "Staf Cabang 2",
      active: true,
      cabangIds: ["cabang_2"],
      addedByEmail: CEO_EMAIL,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("users").doc(ownerC1Email).set({
      email: ownerC1Email,
      role: "OWNER",
      displayName: "Owner Cabang 1",
      active: true,
      cabangIds: ["cabang_1"],
      addedByEmail: CEO_EMAIL,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("cabang").doc("cabang_1").set({
      warungId: "warung_nyanyak",
      nama: "Cabang 1",
      alamat: "Jl. Utama 1",
      telepon: "08123456789",
      kepalaStruk: "Warung Nyanyak Cabang 1",
      aktif: true,
      updatedAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    });
    await db.collection("cabang").doc("cabang_2").set({
      warungId: "warung_nyanyak",
      nama: "Cabang 2",
      alamat: "Jl. Kedua 2",
      telepon: "08123456780",
      kepalaStruk: "Warung Nyanyak Cabang 2",
      aktif: true,
      updatedAtMillis: Date.now() - 1000,
      createdAt: past,
      updatedAt: past,
    });
  });

  const ceo = ceoDb();
  const stafC2 = testEnv.authenticatedContext(stafC2Uid, {
    email: stafC2Email,
    email_verified: true,
  }).firestore();
  const ownerC1 = testEnv.authenticatedContext(ownerC1Uid, {
    email: ownerC1Email,
    email_verified: true,
  }).firestore();

  const makeTx = (cabangId, uid, email, role, extra = {}) => ({
    warungId: "warung_nyanyak",
    cabangId,
    createdByUid: uid,
    createdByEmail: email,
    createdByName: role,
    createdByRole: role,
    updatedByEmail: email,
    updatedByName: role,
    entryKind: "OPERASIONAL",
    type: "PEMASUKAN",
    amount: 35000,
    grossAmount: 35000,
    platformFee: 0,
    platformName: "",
    feeInputMode: "",
    feeInputValue: 0,
    category: "Makanan",
    paymentMethod: "Tunai",
    targetPaymentMethod: "",
    note: "Tes cabang",
    receiptPhotoBase64: "",
    dateKey: today,
    transactionAtMillis: Date.now() - 500,
    updatedAtMillis: Date.now() - 500,
    deletedAtMillis: 0,
    deletedByEmail: "",
    deletedByName: "",
    createdAt: past,
    updatedAt: past,
    ...extra,
  });

  // CEO seeds Cabang 1 & Cabang 2 transactions, settings, and costs
  await assertSucceeds(
    ceo.collection("transactions").doc("tx_c1").set(makeTx("cabang_1", CEO_UID, CEO_EMAIL, "CEO"))
  );
  await assertSucceeds(
    ceo.collection("transactions").doc("tx_c2").set(makeTx("cabang_2", CEO_UID, CEO_EMAIL, "CEO"))
  );
  await assertSucceeds(
    ceo.collection("warung_settings").doc("drawer_float_cabang_1").set({
      warungId: "warung_nyanyak",
      cabangId: "cabang_1",
      initialAmount: 200000,
      updatedByEmail: CEO_EMAIL,
      updatedByName: "Rizki CEO",
      updatedAtMillis: Date.now() - 500,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ceo.collection("warung_settings").doc("drawer_float_cabang_2").set({
      warungId: "warung_nyanyak",
      cabangId: "cabang_2",
      initialAmount: 150000,
      updatedByEmail: CEO_EMAIL,
      updatedByName: "Rizki CEO",
      updatedAtMillis: Date.now() - 500,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ceo.collection("sales_orders").doc("ord_c1").set({
      warungId: "warung_nyanyak",
      cabangId: "cabang_1",
      receiptNumber: "WN-C1-01",
      status: "PAID",
      orderType: "BAWA_PULANG",
      tableNumber: "",
      platformName: "",
      platformFee: 0,
      feeInputMode: "",
      feeInputValue: 0,
      pickupDateKey: "",
      downPayment: 0,
      itemsJson: "[]",
      subtotal: 25000,
      discountMode: "",
      discountValue: 0,
      discountAmount: 0,
      finalTotal: 25000,
      paidAmount: 25000,
      changeAmount: 0,
      paymentMethod: "Tunai",
      paymentsJson: "[]",
      linkedTransactionIdsJson: "[]",
      note: "",
      cashierUid: CEO_UID,
      cashierEmail: CEO_EMAIL,
      cashierName: "Rizki CEO",
      cashierRole: "CEO",
      dateKey: today,
      orderAtMillis: Date.now() - 500,
      updatedAtMillis: Date.now() - 500,
      cancelledByName: "",
      cancelReason: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ceo.collection("cash_closings").doc("cc_c1").set({
      warungId: "warung_nyanyak",
      cabangId: "cabang_1",
      dateKey: today,
      openingCash: 100000,
      cashInToday: 25000,
      cashOutToday: 0,
      expectedCash: 125000,
      actualCash: 125000,
      difference: 0,
      note: "",
      createdByUid: CEO_UID,
      createdByEmail: CEO_EMAIL,
      createdByName: "Rizki CEO",
      recordedAtMillis: Date.now() - 500,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ceo.collection("menu_costs_cabang").doc("menu_ayam__cabang_1").set({
      warungId: "warung_nyanyak",
      menuId: "menu_ayam",
      cabangId: "cabang_1",
      costPrice: 12000,
      updatedAtMillis: Date.now() - 500,
      updatedAt: past,
    })
  );

  // Staf Cabang 2 DENIED reading/writing Cabang 1 data everywhere
  await assertFails(stafC2.collection("transactions").doc("tx_c1").get());
  await assertFails(
    stafC2.collection("transactions")
      .where("cabangId", "==", "cabang_1")
      .where("dateKey", "==", today)
      .where("deletedAtMillis", "==", 0)
      .where("entryKind", "==", "OPERASIONAL")
      .get()
  );
  await assertFails(
    stafC2.collection("transactions").doc("tx_c2_hack_c1").set(makeTx("cabang_1", stafC2Uid, stafC2Email, "STAF"))
  );
  await assertFails(stafC2.collection("sales_orders").doc("ord_c1").get());
  await assertFails(stafC2.collection("cash_closings").doc("cc_c1").get());
  await assertFails(stafC2.collection("warung_settings").doc("drawer_float_cabang_1").get());
  await assertFails(stafC2.collection("menu_costs_cabang").doc("menu_ayam__cabang_1").get());

  // Staf Cabang 2 ALLOWED reading/writing Cabang 2 only
  await assertSucceeds(
    stafC2.collection("transactions").doc("tx_c2_ok").set(makeTx("cabang_2", stafC2Uid, stafC2Email, "STAF"))
  );
  await assertSucceeds(
    stafC2.collection("transactions")
      .where("cabangId", "==", "cabang_2")
      .where("dateKey", "==", today)
      .where("deletedAtMillis", "==", 0)
      .where("entryKind", "==", "OPERASIONAL")
      .get()
  );
  await assertSucceeds(stafC2.collection("warung_settings").doc("drawer_float_cabang_2").get());

  // Single-branch Owner Cabang 1 DENIED Cabang 2, ALLOWED Cabang 1
  await assertSucceeds(ownerC1.collection("transactions").doc("tx_c1").get());
  await assertSucceeds(ownerC1.collection("menu_costs_cabang").doc("menu_ayam__cabang_1").get());
  await assertFails(ownerC1.collection("transactions").doc("tx_c2").get());
  await assertFails(ownerC1.collection("warung_settings").doc("drawer_float_cabang_2").get());
  await assertFails(
    ownerC1.collection("menu_cabang").doc("menu_ayam__cabang_2").set({
      warungId: "warung_nyanyak",
      menuId: "menu_ayam",
      cabangId: "cabang_2",
      enabled: true,
      sellPriceOverride: 20000,
      available: true,
      trackStock: false,
      stockQty: 0,
      lowStockThreshold: 5,
      updatedAtMillis: Date.now() - 500,
      updatedAt: past,
    })
  );

  // CEO ALLOWED to manage cabang and create/settle transfer_antar_cabang
  await assertSucceeds(
    ceo.collection("cabang").doc("cabang_3").set({
      warungId: "warung_nyanyak",
      nama: "Cabang 3",
      alamat: "Jl. Ketiga 3",
      telepon: "0812000000",
      kepalaStruk: "Warung Nyanyak Cabang 3",
      aktif: true,
      updatedAtMillis: Date.now() - 500,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ceo.collection("transfer_antar_cabang").doc("ibt_1").set({
      warungId: "warung_nyanyak",
      fromCabangId: "cabang_1",
      fromCabangName: "Cabang 1",
      toCabangId: "cabang_2",
      toCabangName: "Cabang 2",
      fromWallet: "Tunai",
      toWallet: "Tunai",
      itemKind: "UANG",
      amount: 50000,
      paidAmount: 0,
      reason: "Modal awal cabang 2",
      dateKey: today,
      settled: false,
      settledAtMillis: 0,
      outTransactionId: "tx_tf_out",
      inTransactionId: "tx_tf_in",
      actorUid: CEO_UID,
      actorEmail: CEO_EMAIL,
      actorName: "Rizki CEO",
      actorRole: "CEO",
      createdAtMillis: Date.now() - 500,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ceo.collection("transfer_antar_cabang").doc("ibt_1").update({
      paidAmount: 50000,
      settled: true,
      settledAtMillis: Date.now(),
      updatedAt: past,
    })
  );
  await assertFails(stafC2.collection("transfer_antar_cabang").get());
  await assertFails(
    ownerC1.collection("cabang").doc("cabang_4").set({
      warungId: "warung_nyanyak",
      nama: "Cabang Liar",
      alamat: "",
      telepon: "",
      kepalaStruk: "",
      aktif: true,
      updatedAtMillis: Date.now() - 500,
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Bon / Faktur (invoices, bon_counters, bon_bank) enforces role & branch isolation", async () => {
  const { ceo, owner, staf, stranger } = await setupRoles();
  const today = jakartaTodayKey();
  const past = new Date(Date.now() - 5000);

  const makeInv = (cabangId, uid, email, role, extra = {}) => ({
    warungId: "warung_nyanyak",
    cabangId,
    cabangName: cabangId === "cabang_1" ? "Cabang 1" : "Cabang 2",
    invoiceNumber: "WN-C1-2026-0001",
    dateKey: today,
    customerName: "Bu Ani",
    customerAddress: "Jl. Mawar No. 5",
    itemsJson: JSON.stringify([{ name: "Nasi Uduk", qty: 2, unitPrice: 15000 }]),
    subtotal: 30000,
    discountAmount: 0,
    totalAmount: 30000,
    note: "",
    showBankBox: true,
    status: "BELUM_LUNAS",
    paymentMethod: "",
    dueDateKey: "",
    linkedDebtId: "",
    linkedTransactionId: "",
    sourceOrderId: "",
    settledAtMillis: 0,
    viaStaffMode: false,
    createdByUid: uid,
    createdByEmail: email,
    createdByName: role,
    createdByRole: role,
    createdAtMillis: Date.now() - 500,
    updatedAtMillis: Date.now() - 500,
    createdAt: past,
    updatedAt: past,
    ...extra,
  });

  const bankDoc = {
    warungId: "warung_nyanyak",
    cabangId: "cabang_1",
    bankName: "Bank Syariah Indonesia",
    accountNumber: "7363489251",
    accountOwner: "RAITA JUWITA PUTRI",
    updatedByEmail: CEO_EMAIL,
    updatedByName: "Rizki CEO",
    updatedAtMillis: Date.now() - 500,
    updatedAt: past,
  };
  await assertSucceeds(ceo.collection("warung_settings").doc("bon_bank_cabang_1").set(bankDoc));
  await assertSucceeds(ceo.collection("warung_settings").doc("bon_bank_cabang_1").set({
    ...bankDoc,
    ownerSignatureBase64: "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
    ownerSignatureLabel: "Raita Juwita Putri",
  }));
  await assertFails(ceo.collection("warung_settings").doc("bon_bank_cabang_1").set({
    ...bankDoc,
    ownerSignatureBase64: "a".repeat(160001),
  }));
  await assertSucceeds(staf.collection("warung_settings").doc("bon_bank_cabang_1").get());
  await assertFails(staf.collection("warung_settings").doc("bon_bank_cabang_1").set({
    ...bankDoc,
    ownerSignatureBase64: "abc",
    updatedByEmail: STAF_EMAIL,
  }));
  await assertFails(stranger.collection("warung_settings").doc("bon_bank_cabang_1").get());

  await assertSucceeds(staf.collection("bon_counters").doc("cabang_1_2026").set({
    warungId: "warung_nyanyak",
    cabangId: "cabang_1",
    year: 2026,
    lastSeq: 1,
    updatedAt: past,
  }));
  await assertFails(staf.collection("bon_counters").doc("cabang_1_2026").update({
    lastSeq: 5,
    updatedAt: past,
  }));
  await assertSucceeds(owner.collection("bon_counters").doc("cabang_1_2026").update({
    lastSeq: 2,
    updatedAt: past,
  }));
  await assertFails(staf.collection("bon_counters").get());

  await assertSucceeds(
    staf.collection("invoices").doc("inv_staf_1").set(makeInv("cabang_1", STAF_UID, STAF_EMAIL, "STAF"))
  );
  await assertFails(staf.collection("invoices").doc("inv_staf_1").get());
  await assertFails(staf.collection("invoices").get());
  await assertFails(staf.collection("invoices").doc("inv_staf_1").update({ note: "hack", updatedAt: past }));
  await assertFails(staf.collection("invoices").doc("inv_staf_1").delete());
  await assertFails(
    staf.collection("invoices").doc("inv_staf_old").set(
      makeInv("cabang_1", STAF_UID, STAF_EMAIL, "STAF", { dateKey: "2024-01-01" })
    )
  );

  await assertSucceeds(owner.collection("invoices").doc("inv_staf_1").get());
  await assertSucceeds(owner.collection("invoices").doc("inv_staf_1").update({
    status: "LUNAS",
    paymentMethod: "Transfer",
    linkedTransactionId: "tx_bon_1",
    settledAtMillis: Date.now(),
    updatedAtMillis: Date.now(),
    updatedAt: past,
  }));
  await assertSucceeds(owner.collection("invoices").doc("inv_staf_1").delete());
  await assertFails(stranger.collection("invoices").doc("inv_staf_1").get());
});

test("Daily and monthly summary rules scope Staf strictly to today and deny reports", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 5000);
  const today = jakartaToday();
  const monthKey = today.slice(0, 7);
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();
  const stranger = strangerDb();

  const dailyDoc = (dateKey, extra = {}) => ({
    warungId: "warung_nyanyak",
    cabangId: "cabang_1",
    dateKey,
    monthKey: dateKey.slice(0, 7),
    masukTunai: 500000,
    keluarTunai: 100000,
    masukQris: 0,
    keluarQris: 0,
    masukTransfer: 0,
    keluarTransfer: 0,
    masukPlatform: 0,
    keluarPlatform: 0,
    totalMasuk: 500000,
    totalKeluar: 100000,
    laba: 400000,
    txCount: 2,
    updatedAtMillis: Date.now() - 100,
    updatedAt: past,
    ...extra,
  });

  const monthlyDoc = (mKey, extra = {}) => ({
    warungId: "warung_nyanyak",
    cabangId: "cabang_1",
    monthKey: mKey,
    masukTunai: 500000,
    keluarTunai: 100000,
    masukQris: 0,
    keluarQris: 0,
    masukTransfer: 0,
    keluarTransfer: 0,
    masukPlatform: 0,
    keluarPlatform: 0,
    totalMasuk: 500000,
    totalKeluar: 100000,
    laba: 400000,
    txCount: 2,
    updatedAtMillis: Date.now() - 100,
    updatedAt: past,
    ...extra,
  });

  await assertSucceeds(ceo.collection("ringkasan_harian").doc(`cabang_1__2024-01-01`).set(dailyDoc("2024-01-01")));
  await assertSucceeds(staf.collection("ringkasan_harian").doc(`cabang_1__${today}`).set(dailyDoc(today)));
  await assertSucceeds(staf.collection("ringkasan_harian").doc(`cabang_1__${today}`).get());
  await assertFails(staf.collection("ringkasan_harian").doc(`cabang_1__2024-01-01`).get());
  await assertFails(staf.collection("ringkasan_harian").get());
  await assertFails(staf.collection("ringkasan_harian").doc(`cabang_1__2024-01-01`).set(dailyDoc("2024-01-01")));
  await assertSucceeds(owner.collection("ringkasan_harian").doc(`cabang_1__2024-01-01`).get());
  await assertFails(stranger.collection("ringkasan_harian").doc(`cabang_1__${today}`).get());

  await assertSucceeds(staf.collection("ringkasan_bulanan").doc(`cabang_1__${monthKey}`).set(monthlyDoc(monthKey)));
  await assertFails(staf.collection("ringkasan_bulanan").doc(`cabang_1__2024-01`).set(monthlyDoc("2024-01")));
  await assertFails(staf.collection("ringkasan_bulanan").doc(`cabang_1__${monthKey}`).get());
  await assertFails(staf.collection("ringkasan_bulanan").get());
  await assertSucceeds(owner.collection("ringkasan_bulanan").doc(`cabang_1__${monthKey}`).get());
  await assertFails(stranger.collection("ringkasan_bulanan").doc(`cabang_1__${monthKey}`).get());
});

test("uang_laci_harian enforces CEO/Owner full access and Staf single create for today only", async () => {
  const { ceo, owner, staf, stranger } = await setupUsers();
  const today = jakartaToday();
  const tomorrow = "2099-12-31";
  const past = new Date(Date.now() - 60000);
  const modalDoc = (cabangId, dateKey, role, email, uid, amount = 50000, extra = {}) => ({
    warungId: "warung_nyanyak",
    cabangId,
    dateKey,
    modalAwal: amount,
    note: "modal awal",
    updatedByUid: uid,
    updatedByEmail: email,
    updatedByName: "Tester",
    updatedByRole: role,
    updatedAtMillis: Date.now() - 100,
    createdAt: past,
    updatedAt: past,
    ...extra,
  });

  // Staf can create today's modal ONCE on their branch
  await assertSucceeds(
    staf.collection("uang_laci_harian").doc(`cabang_1_${today}`).set(
      modalDoc("cabang_1", today, "STAF", STAF_EMAIL, STAF_UID, 50000)
    )
  );
  // Staf CANNOT update today's modal a second time
  await assertFails(
    staf.collection("uang_laci_harian").doc(`cabang_1_${today}`).set(
      modalDoc("cabang_1", today, "STAF", STAF_EMAIL, STAF_UID, 55000)
    )
  );
  // Staf CANNOT set tomorrow or past dates or another branch
  await assertFails(
    staf.collection("uang_laci_harian").doc(`cabang_1_${tomorrow}`).set(
      modalDoc("cabang_1", tomorrow, "STAF", STAF_EMAIL, STAF_UID, 60000)
    )
  );
  await assertFails(
    staf.collection("uang_laci_harian").doc(`cabang_2_${today}`).set(
      modalDoc("cabang_2", today, "STAF", STAF_EMAIL, STAF_UID, 50000)
    )
  );

  // CEO & Owner can update today and create tomorrow / past dates
  await assertSucceeds(
    ceo.collection("uang_laci_harian").doc(`cabang_1_${today}`).set(
      modalDoc("cabang_1", today, "CEO", CEO_EMAIL, CEO_UID, 55000)
    )
  );
  await assertSucceeds(
    owner.collection("uang_laci_harian").doc(`cabang_1_${tomorrow}`).set(
      modalDoc("cabang_1", tomorrow, "OWNER", OWNER_EMAIL, OWNER_UID, 60000)
    )
  );
  await assertSucceeds(
    ceo.collection("uang_laci_harian").doc("cabang_1_2025-01-01").set(
      modalDoc("cabang_1", "2025-01-01", "CEO", CEO_EMAIL, CEO_UID, 45000)
    )
  );

  // Staf can read own branch modal (for inheritance), stranger cannot
  await assertSucceeds(staf.collection("uang_laci_harian").doc(`cabang_1_${today}`).get());
  await assertFails(stranger.collection("uang_laci_harian").doc(`cabang_1_${today}`).get());
});

test("antrian_makol allows CEO/Owner/Staf today queue operations, enforces Makol fees settings, and restricts Staf tx reversal", async () => {
  await seedUsers();
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();
  const stranger = strangerDb();
  const today = jakartaToday();
  const past = new Date(Date.now() - 60000);

  const makolDoc = (cabangId, dateKey, role, email, uid, extra = {}) => ({
    warungId: "warung_nyanyak",
    cabangId,
    platform: "GrabFood",
    orderNumber: "GF-101",
    normalizedOrderNumber: "GF-101",
    grossAmount: 50000,
    feeInputMode: "PERSEN",
    feeInputValue: 20,
    platformFee: 10000,
    netAmount: 40000,
    items: [{ name: "Nasi Goreng", qty: 2, price: 25000 }],
    note: "",
    status: "BARU",
    dateKey,
    createdAtMillis: Date.now() - 500,
    readyAtMillis: 0,
    completedAtMillis: 0,
    cancelledAtMillis: 0,
    cancelReason: "",
    cancelledByName: "",
    cancelledByEmail: "",
    linkedTransactionId: "",
    source: "QUICK",
    needsReview: false,
    uncertainFields: [],
    createdByUid: uid,
    createdByEmail: email,
    createdByName: "Tester",
    createdByRole: role,
    updatedByEmail: email,
    updatedByName: "Tester",
    updatedAtMillis: Date.now() - 200,
    viaStaffMode: false,
    createdAt: past,
    updatedAt: past,
    ...extra,
  });

  // Staf creates today's Makol order and updates status to SIAP
  await assertSucceeds(
    staf.collection("antrian_makol").doc("makol_1").set(
      makolDoc("cabang_1", today, "STAF", STAF_EMAIL, STAF_UID)
    )
  );
  await assertSucceeds(
    staf.collection("antrian_makol").doc("makol_1").update({
      status: "SIAP",
      readyAtMillis: Date.now() - 100,
      linkedTransactionId: "tx_makol_1",
      updatedAtMillis: Date.now() - 50,
      updatedAt: past,
    })
  );
  // Staf cannot create for yesterday or another branch
  await assertFails(
    staf.collection("antrian_makol").doc("makol_old").set(
      makolDoc("cabang_1", "2024-01-01", "STAF", STAF_EMAIL, STAF_UID)
    )
  );
  await assertFails(
    staf.collection("antrian_makol").doc("makol_other").set(
      makolDoc("cabang_2", today, "STAF", STAF_EMAIL, STAF_UID)
    )
  );
  // Stranger denied
  await assertFails(stranger.collection("antrian_makol").doc("makol_1").get());

  // Staf CAN strictly soft-delete reversal of today's Makol Saldo Platform transaction
  await assertSucceeds(
    staf.collection("transactions").doc("tx_makol_1").set({
      warungId: "warung_nyanyak",
      cabangId: "cabang_1",
      createdByUid: STAF_UID,
      createdByEmail: STAF_EMAIL,
      createdByName: "Kasir Staf",
      createdByRole: "STAF",
      updatedByEmail: STAF_EMAIL,
      updatedByName: "Kasir Staf",
      entryKind: "OPERASIONAL",
      type: "PEMASUKAN",
      amount: 40000,
      grossAmount: 50000,
      platformFee: 10000,
      platformName: "GrabFood",
      feeInputMode: "PERSEN",
      feeInputValue: 20,
      category: "Makol",
      paymentMethod: "Saldo Platform",
      targetPaymentMethod: "",
      note: "Antrian Makol GrabFood #GF-101",
      receiptPhotoBase64: "",
      lampiranIds: [],
      viaStaffMode: false,
      dateKey: today,
      transactionAtMillis: Date.now() - 100,
      updatedAtMillis: Date.now() - 100,
      deletedAtMillis: 0,
      deletedByEmail: "",
      deletedByName: "",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    staf.collection("transactions").doc("tx_makol_1").update({
      deletedAtMillis: Date.now() - 10,
      deletedByEmail: STAF_EMAIL,
      deletedByName: "Kasir Staf",
      updatedAtMillis: Date.now() - 10,
      updatedAt: past,
    })
  );
  // Staf CANNOT edit amount of that transaction
  await assertFails(
    staf.collection("transactions").doc("tx_makol_1").update({
      amount: 99999,
      updatedAtMillis: Date.now(),
      updatedAt: past,
    })
  );

  // Makol fee settings: CEO/Owner can write, Staf can read only
  const feeDoc = {
    warungId: "warung_nyanyak",
    cabangId: "cabang_1",
    rulesJson: JSON.stringify({ GrabFood: { mode: "PERSEN", value: 20 } }),
    updatedByEmail: OWNER_EMAIL,
    updatedAtMillis: Date.now() - 100,
    updatedAt: past,
  };
  await assertSucceeds(owner.collection("warung_settings").doc("makol_fees_cabang_1").set(feeDoc));
  await assertSucceeds(staf.collection("warung_settings").doc("makol_fees_cabang_1").get());
  await assertFails(staf.collection("warung_settings").doc("makol_fees_cabang_1").set(feeDoc));
  await assertSucceeds(ceo.collection("antrian_makol").doc("makol_1").delete());
});

test("Kelola Akun: lowercase email IDs, first sign-in Google displayName auto-fill, locked fields, and root CEO protection", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 5000);
  const ceo = ceoDb();
  const owner = ownerDb();
  const newStaffEmail = "kasir.baru@gmail.com";
  const newStaffUid = "new_staff_uid_99";

  // Mixed-case document ID must be rejected
  await assertFails(
    ceo.collection("users").doc("Kasir.Baru@Gmail.com").set({
      email: "Kasir.Baru@Gmail.com",
      role: "STAF",
      displayName: "",
      active: true,
      cabangIds: ["cabang_1"],
      addedByEmail: CEO_EMAIL,
      hasSignedIn: false,
      lastLoginAtMillis: 0,
      linkedUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // CEO creates staff with ONLY email (blank displayName, STAF default)
  await assertSucceeds(
    ceo.collection("users").doc(newStaffEmail).set({
      email: newStaffEmail,
      role: "STAF",
      displayName: "",
      active: true,
      cabangIds: ["cabang_1"],
      addedByEmail: CEO_EMAIL,
      hasSignedIn: false,
      lastLoginAtMillis: 0,
      linkedUid: "",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Owner cannot delete or edit staff
  await assertFails(owner.collection("users").doc(newStaffEmail).update({ displayName: "Hack", updatedAt: past }));
  await assertFails(owner.collection("users").doc(newStaffEmail).delete());

  // Root CEO cannot be deleted or demoted or deactivated even by CEO
  await assertFails(ceo.collection("users").doc(CEO_EMAIL).delete());
  await assertFails(ceo.collection("users").doc(CEO_EMAIL).update({ role: "OWNER", updatedAt: past }));
  await assertFails(ceo.collection("users").doc(CEO_EMAIL).update({ active: false, updatedAt: past }));

  // New staff signs in for the first time and auto-fills blank displayName from Google profile
  const newStaff = testEnv.authenticatedContext(newStaffUid, {
    email: newStaffEmail,
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    newStaff.collection("users").doc(newStaffEmail).update({
      displayName: "Budi Google",
      hasSignedIn: true,
      lastLoginAtMillis: Date.now(),
      linkedUid: newStaffUid,
      updatedAt: past,
    })
  );

  // After displayName is set, staff CANNOT overwrite their own displayName or escalate role/active/cabang
  await assertFails(
    newStaff.collection("users").doc(newStaffEmail).update({
      displayName: "Nama Palsu",
      updatedAt: past,
    })
  );
  await assertFails(
    newStaff.collection("users").doc(newStaffEmail).update({
      role: "CEO",
      updatedAt: past,
    })
  );
  await assertFails(
    newStaff.collection("users").doc(newStaffEmail).update({
      cabangIds: ["cabang_1", "cabang_2"],
      updatedAt: past,
    })
  );
  await assertFails(
    newStaff.collection("users").doc(newStaffEmail).update({
      linkedUid: "other_uid_spoof",
      updatedAt: past,
    })
  );

  // CEO CAN edit displayName to a new value (<= 40 chars)
  await assertSucceeds(
    ceo.collection("users").doc(newStaffEmail).update({
      displayName: "Budi Kasir Utama",
      updatedAt: past,
    })
  );

  // Deactivated user CANNOT self-update
  await assertSucceeds(
    ceo.collection("users").doc(newStaffEmail).update({
      active: false,
      updatedAt: past,
    })
  );
  await assertFails(
    newStaff.collection("users").doc(newStaffEmail).update({
      hasSignedIn: true,
      lastLoginAtMillis: Date.now(),
      updatedAt: past,
    })
  );

  // CEO CAN delete non-root staff
  await assertSucceeds(ceo.collection("users").doc(newStaffEmail).delete());
});

test("Card appearance settings (warung_photo_card & summary_card_theme): CEO/Owner write, Staf read-only, validates bounds", async () => {
  await seedUsers();
  const past = new Date(Date.now() - 4000);
  const ceo = ceoDb();
  const owner = ownerDb();
  const staf = stafDb();
  const stranger = strangerDb();

  const validCardDoc = (email) => ({
    warungId: "warung_nyanyak",
    cabangId: "cabang_1",
    presetId: "marun_warung",
    customHex: "#6E1B1F",
    photoBase64: "/9j/4AAQSkZJRgABAQ==",
    photoMimeType: "image/jpeg",
    photoByteSize: 12000,
    photoCropOffsetX: 0.1,
    photoCropOffsetY: -0.2,
    photoZoom: 1.5,
    dimPercent: 55,
    applyToAllBranches: true,
    updatedByEmail: email,
    updatedAtMillis: Date.now() - 500,
    updatedAt: past,
  });

  // CEO can write both global card settings separately
  await assertSucceeds(ceo.collection("warung_settings").doc("warung_photo_card").set(validCardDoc(CEO_EMAIL)));
  await assertSucceeds(ceo.collection("warung_settings").doc("summary_card_theme").set(validCardDoc(CEO_EMAIL)));

  // Owner can write branch-specific override
  await assertSucceeds(
    owner.collection("warung_settings").doc("summary_card_theme_cabang_1").set({
      ...validCardDoc(OWNER_EMAIL),
      applyToAllBranches: false,
    })
  );

  // Staf can read global docs but cannot write or delete
  await assertSucceeds(staf.collection("warung_settings").doc("warung_photo_card").get());
  await assertSucceeds(staf.collection("warung_settings").doc("summary_card_theme").get());
  await assertFails(staf.collection("warung_settings").doc("warung_photo_card").set(validCardDoc(STAF_EMAIL)));
  await assertFails(staf.collection("warung_settings").doc("summary_card_theme").delete());

  // Stranger rejected
  await assertFails(stranger.collection("warung_settings").doc("warung_photo_card").get());

  // Invalid dimPercent rejected (< 30 or > 80)
  await assertFails(
    ceo.collection("warung_settings").doc("summary_card_theme").set({
      ...validCardDoc(CEO_EMAIL),
      dimPercent: 10,
    })
  );
  await assertFails(
    ceo.collection("warung_settings").doc("summary_card_theme").set({
      ...validCardDoc(CEO_EMAIL),
      dimPercent: 95,
    })
  );

  // Oversized photoBase64 rejected (> 560000 chars)
  await assertFails(
    ceo.collection("warung_settings").doc("warung_photo_card").set({
      ...validCardDoc(CEO_EMAIL),
      photoBase64: "A".repeat(560001),
    })
  );

  // Invalid preset rejected
  await assertFails(
    ceo.collection("warung_settings").doc("summary_card_theme").set({
      ...validCardDoc(CEO_EMAIL),
      presetId: "pelangi_invalid",
    })
  );

  // CEO can reset (delete) both docs
  await assertSucceeds(ceo.collection("warung_settings").doc("summary_card_theme_cabang_1").delete());
  await assertSucceeds(ceo.collection("warung_settings").doc("warung_photo_card").delete());
  await assertSucceeds(ceo.collection("warung_settings").doc("summary_card_theme").delete());
});

