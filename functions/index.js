/**
 * Kas Warung Nyanyak — Firebase Cloud Functions v2 (Reference Backend)
 *
 * NOTE: Deployment requires Firebase Blaze plan and running:
 *   cd functions && npm install && firebase deploy --only functions
 *
 * Features:
 * - Sends high-priority Android FCM push notifications on new transactions,
 *   POS sales orders, Antrian Makol orders, Pesanan Terjadwal, debts, and cash closings.
 * - Runs every 5 minutes to check due Pesanan Terjadwal reminders (H-1, morning, N hours before).
 * - Enforces role rules: STAF receives ONLY SCHEDULED_ORDER_REMINDER (never financial pushes).
 * - Respects per-user notification_prefs (category toggles, showNominalInNotification, DND window).
 * - Cleans up stale/invalid FCM tokens automatically.
 */

const { onDocumentCreated, onDocumentUpdated } = require("firebase-functions/v2/firestore");
const { onSchedule } = require("firebase-functions/v2/scheduler");
const { getFirestore } = require("firebase-admin/firestore");
const admin = require("firebase-admin");

admin.initializeApp();
const DATABASE_ID = "ai-studio-android-kaswarun-efeef067-797b-4872-99b4-aa2132137f67";
const db = getFirestore(DATABASE_ID);
const messaging = admin.messaging();

function getJakartaNow() {
  const now = new Date();
  const fmt = new Intl.DateTimeFormat("en-GB", {
    timeZone: "Asia/Jakarta",
    year: "numeric",
    month: "2-digit",
    day: "2-digit",
    hour: "2-digit",
    minute: "2-digit",
    hour12: false,
  });
  const parts = Object.fromEntries(fmt.formatToParts(now).map((p) => [p.type, p.value]));
  return {
    dateKey: `${parts.year}-${parts.month}-${parts.day}`,
    hhmm: `${parts.hour}:${parts.minute}`,
    minutes: Number(parts.hour) * 60 + Number(parts.minute),
    millis: now.getTime(),
  };
}

function parseMinutes(hhmm) {
  if (!hhmm || !hhmm.includes(":")) return null;
  const [h, m] = hhmm.split(":").map(Number);
  if (Number.isNaN(h) || Number.isNaN(m)) return null;
  return h * 60 + m;
}

function isInDnd(prefs, nowMinutes) {
  if (!prefs || !prefs.dndEnabled) return false;
  const start = parseMinutes(prefs.dndStart || "22:00");
  const end = parseMinutes(prefs.dndEnd || "06:00");
  if (start === null || end === null || start === end) return false;
  return start < end
    ? nowMinutes >= start && nowMinutes < end
    : nowMinutes >= start || nowMinutes < end;
}

function formatRupiah(amount) {
  return "Rp " + Number(amount || 0).toLocaleString("id-ID");
}

function isPrefEnabled(prefs, kind) {
  if (!prefs) return true;
  switch (kind) {
    case "NEW_TX":
      return prefs.enableNewTx !== false;
    case "EDIT_TX":
    case "DELETE_TX":
    case "RESTORE_TX":
      return prefs.enableEditDeleteTx !== false;
    case "DEBT_DUE":
      return prefs.enableDebtDue !== false;
    case "CASH_CLOSING_DIFF":
      return prefs.enableCashClosingDiff !== false;
    case "SCHEDULED_ORDER_REMINDER":
      return prefs.enableScheduledOrder !== false;
    default:
      return true;
  }
}

async function sendScopedPush({
  notificationId,
  kind,
  cabangId,
  cabangName,
  title,
  prefixText,
  suffixText,
  amount = 0,
  targetKind = "TRANSACTION",
  targetId = "",
  allowStaf = false,
}) {
  const firestore = db;
  const tokensSnap = await firestore.collection("fcm_tokens").get();
  if (tokensSnap.empty) return;

  const jakarta = getJakartaNow();
  const prefsCache = new Map();
  const messages = [];
  const tokenRefs = [];

  for (const doc of tokensSnap.docs) {
    const t = doc.data();
    if (!t.token) continue;
    const role = String(t.role || "").toUpperCase();
    if (role === "NONE") continue;
    if (role === "STAF" && !allowStaf) continue;
    if (role !== "CEO" && t.cabangId && cabangId && t.cabangId !== cabangId) continue;

    const email = String(t.email || "").toLowerCase();
    let prefs = prefsCache.get(email);
    if (prefs === undefined) {
      if (email) {
        const pSnap = await firestore.collection("notification_prefs").doc(email).get();
        prefs = pSnap.exists ? pSnap.data() : {};
      } else {
        prefs = {};
      }
      prefsCache.set(email, prefs);
    }

    if (!isPrefEnabled(prefs, kind)) continue;
    if (isInDnd(prefs, jakarta.minutes)) continue;

    const showNominal = role !== "STAF" && prefs.showNominalInNotification === true;
    const nominalStr = amount > 0 ? (showNominal ? formatRupiah(amount) : "Rp •••••") : "";
    const body = [prefixText, nominalStr, suffixText].filter(Boolean).join(" ").trim();
    const titled = cabangName ? `${title} • ${cabangName}` : title;
    const channelId =
      kind === "SCHEDULED_ORDER_REMINDER"
        ? "warung_scheduled_reminders_v1"
        : prefs.soundEnabled === false
        ? "warung_alerts_silent_v2"
        : "warung_alerts_sound_v2";

    messages.push({
      token: t.token,
      data: {
        notificationId: String(notificationId || ""),
        kind: String(kind || "NEW_TX"),
        title: titled,
        prefixText: String(prefixText || ""),
        suffixText: String(suffixText || ""),
        amount: String(amount || 0),
        cabangId: String(cabangId || ""),
        cabangName: String(cabangName || ""),
        targetKind: String(targetKind || ""),
        targetId: String(targetId || ""),
      },
      android: {
        priority: "high",
        notification: {
          title: titled,
          body,
          channelId,
          icon: "ic_stat_kas_warung",
          tag: String(notificationId || targetId || kind),
        },
      },
    });
    tokenRefs.push(doc.ref);
  }

  for (let i = 0; i < messages.length; i += 500) {
    const batch = messages.slice(i, i + 500);
    const refs = tokenRefs.slice(i, i + 500);
    const res = await messaging.sendEach(batch);
    const cleanup = [];
    res.responses.forEach((r, idx) => {
      if (!r.success && r.error) {
        const code = r.error.code;
        if (
          code === "messaging/registration-token-not-registered" ||
          code === "messaging/invalid-registration-token"
        ) {
          cleanup.push(refs[idx].delete());
        }
      }
    });
    await Promise.all(cleanup);
  }
}

exports.onTransactionCreated = onDocumentCreated(
  { document: "transactions/{txId}", database: DATABASE_ID },
  async (event) => {
    const tx = event.data?.data();
    if (!tx || tx.entryKind !== "OPERASIONAL") return;
    const isIncome = tx.type === "PEMASUKAN";
    await sendScopedPush({
      notificationId: `tx_${event.params.txId}`,
      kind: "NEW_TX",
      cabangId: tx.cabangId || "cabang-1",
      cabangName: tx.cabangName || "",
      title: isIncome ? "Pemasukan Baru" : "Pengeluaran Baru",
      prefixText: `${isIncome ? "Pemasukan" : "Pengeluaran"} ${tx.category || ""}`.trim(),
      amount: tx.amount || 0,
      suffixText: tx.paymentMethod || "",
      targetKind: "TRANSACTION",
      targetId: event.params.txId,
      allowStaf: false,
    });
  }
);

exports.onScheduledOrderCreated = onDocumentCreated(
  { document: "pesanan_terjadwal/{orderId}", database: DATABASE_ID },
  async (event) => {
    const order = event.data?.data();
    if (!order) return;
    const items = Array.isArray(order.items)
      ? order.items.map((it) => `${it.name} x${it.qty}`).join(", ")
      : "";
    await sendScopedPush({
      notificationId: `sched_new_${event.params.orderId}`,
      kind: "SCHEDULED_ORDER_REMINDER",
      cabangId: order.cabangId || "cabang-1",
      cabangName: order.cabangName || "",
      title: "Pesanan Terjadwal Baru",
      prefixText: `${order.customerName} (${order.dateKey} ${order.timeSlot})`,
      suffixText: items ? `— ${items}` : "",
      amount: 0,
      targetKind: "SCHEDULED_ORDER",
      targetId: event.params.orderId,
      allowStaf: true,
    });
  }
);

exports.onMakolCreated = onDocumentCreated(
  { document: "antrian_makol/{orderId}", database: DATABASE_ID },
  async (event) => {
    const order = event.data?.data();
    if (!order) return;
    await sendScopedPush({
      notificationId: `makol_${event.params.orderId}`,
      kind: "NEW_TX",
      cabangId: order.cabangId || "cabang-1",
      cabangName: order.cabangName || "",
      title: `Antrian ${order.platform || "Makol"}`,
      prefixText: `Order baru ${order.orderNumber ? "#" + order.orderNumber : ""}`.trim(),
      amount: order.netAmount || order.grossAmount || 0,
      suffixText: "",
      targetKind: "TRANSACTION",
      targetId: event.params.orderId,
      allowStaf: false,
    });
  }
);

exports.onCashClosingCreated = onDocumentCreated(
  { document: "cash_closings/{closingId}", database: DATABASE_ID },
  async (event) => {
    const c = event.data?.data();
    if (!c || !c.difference) return;
    await sendScopedPush({
      notificationId: `closing_${event.params.closingId}`,
      kind: "CASH_CLOSING_DIFF",
      cabangId: c.cabangId || "cabang-1",
      cabangName: c.cabangName || "",
      title: "Selisih Tutup Kas",
      prefixText: `Selisih kas ${c.dateKey || ""}`,
      amount: Math.abs(c.difference || 0),
      suffixText: c.difference > 0 ? "(lebih)" : "(kurang)",
      targetKind: "CASH_CLOSING",
      targetId: event.params.closingId,
      allowStaf: false,
    });
  }
);

exports.onDebtUpdated = onDocumentUpdated(
  { document: "debts/{debtId}", database: DATABASE_ID },
  async (event) => {
    const after = event.data?.after?.data();
    if (!after || after.settled) return;
    const jakarta = getJakartaNow();
    if (after.dueDateKey && after.dueDateKey === jakarta.dateKey) {
      await sendScopedPush({
        notificationId: `debt_${event.params.debtId}_${jakarta.dateKey}`,
        kind: "DEBT_DUE",
        cabangId: after.cabangId || "cabang-1",
        cabangName: after.cabangName || "",
        title: "Kasbon Jatuh Tempo",
        prefixText: `${after.personName || "Pelanggan"}`,
        amount: Math.max(0, (after.totalAmount || 0) - (after.paidAmount || 0)),
        suffixText: "jatuh tempo hari ini",
        targetKind: "DEBT",
        targetId: event.params.debtId,
        allowStaf: false,
      });
    }
  }
);

exports.checkScheduledOrderReminders = onSchedule(
  { schedule: "every 5 minutes", timeZone: "Asia/Jakarta" },
  async () => {
    const jakarta = getJakartaNow();
    const snap = await db
      .collection("pesanan_terjadwal")
      .where("status", "in", ["DIJADWALKAN", "DIPROSES", "SIAP"])
      .get();

    for (const doc of snap.docs) {
      const order = doc.data();
      const sent = new Set(Array.isArray(order.sentReminderKeys) ? order.sentReminderKeys : []);
      const [oy, om, od] = String(order.dateKey || "").split("-").map(Number);
      const [oh, omin] = String(order.timeSlot || "12:00").split(":").map(Number);
      if (!oy || !om || !od) continue;

      const orderUtcMs = Date.UTC(oy, om - 1, od, (oh || 12) - 7, omin || 0, 0);
      const summary = Array.isArray(order.items)
        ? order.items.map((it) => `${it.name} x${it.qty}`).join(", ")
        : "";

      const candidates = [];
      if (order.reminderH1Enabled !== false) {
        const [rh, rm] = String(order.reminderH1Time || "17:00").split(":").map(Number);
        const h1Ms = Date.UTC(oy, om - 1, od - 1, (rh || 17) - 7, rm || 0, 0);
        candidates.push({ key: `H1_${order.dateKey}`, label: "Pengingat Besok", ms: h1Ms });
      }
      if (order.reminderMorningEnabled !== false) {
        const [rh, rm] = String(order.reminderMorningTime || "07:00").split(":").map(Number);
        const mMs = Date.UTC(oy, om - 1, od, (rh || 7) - 7, rm || 0, 0);
        candidates.push({ key: `MORNING_${order.dateKey}`, label: "Pengingat Pagi", ms: mMs });
      }
      if (order.reminderBeforeEnabled !== false) {
        const hrs = Number(order.reminderBeforeHours || 2);
        const bMs = orderUtcMs - hrs * 60 * 60 * 1000;
        candidates.push({ key: `BEFORE_${hrs}H_${order.dateKey}`, label: `${hrs} Jam Lagi`, ms: bMs });
      }

      const newlySent = [];
      for (const c of candidates) {
        if (sent.has(c.key)) continue;
        if (jakarta.millis >= c.ms && jakarta.millis <= c.ms + 20 * 60 * 1000) {
          await sendScopedPush({
            notificationId: `sched_${doc.id}_${c.key}`,
            kind: "SCHEDULED_ORDER_REMINDER",
            cabangId: order.cabangId || "cabang-1",
            cabangName: order.cabangName || "",
            title: `${c.label}: ${order.customerName}`,
            prefixText: `Jam ${order.timeSlot || ""} (${order.orderType || "Ambil"})`,
            suffixText: summary ? `• ${summary}` : "",
            amount: 0,
            targetKind: "SCHEDULED_ORDER",
            targetId: doc.id,
            allowStaf: true,
          });
          newlySent.push(c.key);
        }
      }

      if (newlySent.length > 0) {
        await doc.ref.update({
          sentReminderKeys: admin.firestore.FieldValue.arrayUnion(...newlySent),
        });
      }
    }
  }
);
