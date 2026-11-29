const projectId = "demo-bloodbag";
const authHost = process.env.FIREBASE_AUTH_EMULATOR_HOST;
const firestoreHost = process.env.FIRESTORE_EMULATOR_HOST;
const loopback = /^(127\.0\.0\.1|localhost):[1-9]\d*$/;
if (!loopback.test(authHost ?? "") || !loopback.test(firestoreHost ?? "") ||
    (process.env.GCLOUD_PROJECT && process.env.GCLOUD_PROJECT !== projectId)) {
  throw new Error("Aquesta càrrega requereix els emuladors locals d’Authentication i Firestore del projecte demo-bloodbag.");
}

const [{ initializeApp }, { getAuth }, { FieldValue, getFirestore }, { refreshTeam }, { publishDemoCampaign }] = await Promise.all([
  import("firebase-admin/app"),
  import("firebase-admin/auth"),
  import("firebase-admin/firestore"),
  import("../league.mjs"),
  import("./demo-campaign.mjs"),
]);

initializeApp({ projectId });
const auth = getAuth();
const db = getFirestore();
const password = "Bloodbag-Demo-2026!";
const emails = {
  admin: "gestio.demo@edu.tecnocampus.cat",
  inviter: "aina.demo@edu.tecnocampus.cat",
  guest: "nil.demo@edu.tecnocampus.cat",
};

async function createAccount(role, name, year) {
  const uid = `bloodbag-demo-${role}`;
  const email = emails[role];
  const emailVerified = true;
  try {
    const existing = await auth.getUser(uid);
    if (existing.email !== email) throw new Error(`Compte de demostració inesperat: ${uid}`);
    await auth.updateUser(uid, { emailVerified, password, disabled: false });
  } catch (error) {
    if (error.code !== "auth/user-not-found") throw error;
    await auth.createUser({ uid, email, emailVerified, password, displayName: name });
  }
  await auth.setCustomUserClaims(uid, role === "admin" ? { admin: true } : null);
  if (role === "admin") return;
  const profile = db.collection("profiles").doc(uid);
  const member = db.collection("members").doc(uid);
  const degreeId = "info";
  const yearKey = `${degreeId}-${year}`;
  await db.runTransaction(async tx => {
    const [p, m] = await tx.getAll(profile, member);
    if (!p.exists) tx.create(profile, { name, email, degreeId, year, yearKey, createdAt: FieldValue.serverTimestamp() });
    if (!m.exists) tx.create(member, {
      degreeId, year, yearKey, points: 0, referralPoints: 0, donationCount: 0, lastClaimId: "", updatedAt: FieldValue.serverTimestamp(),
    });
  });
}

await db.collection("degrees").doc("info").set({ name: "Enginyeria Informàtica", enrolled: 120 });
await createAccount("admin", "Gestió de demostració");
await createAccount("inviter", "Aina Demo", 4);
await createAccount("guest", "Nil Demo", 4);
await refreshTeam(db, "info-4");

// Pick morning in Europe/Madrid on the calendar day after tomorrow.
const zone = "Europe/Madrid";
const dayFormat = new Intl.DateTimeFormat("en-CA", { timeZone: zone, year: "numeric", month: "2-digit", day: "2-digit" });
const localDate = dayFormat.formatToParts(new Date());
const part = name => Number(localDate.find(entry => entry.type === name).value);
const morning = Date.UTC(part("year"), part("month") - 1, part("day") + 2, 10);
const time = new Intl.DateTimeFormat("en-GB", { timeZone: zone, hour: "numeric", hourCycle: "h23" });
const start = morning - (Number(time.format(new Date(morning))) - 10) * 60 * 60 * 1000;
await publishDemoCampaign({
  authHost, firestoreHost, adminEmail: emails.admin, studentEmail: emails.inviter, password,
  campaign: {
    title: "Campanya de demostració BLOODBAG",
    location: "Plaça del TecnoCampus · Prova",
    startAt: new Date(start),
    endAt: new Date(start + 2 * 60 * 60 * 1000),
    slots: ["10:00", "10:30", "11:00", "11:30"],
  },
});

console.log("Campanya publicada amb el compte d'administració i verificada amb el compte d'estudiant.");
for (const [role, email] of Object.entries(emails)) console.log(`${role}: ${email}`);
console.log(`Contrasenya dels comptes ficticis: ${password}`);
if (process.argv.includes("--keep-open")) setInterval(() => {}, 60_000);
