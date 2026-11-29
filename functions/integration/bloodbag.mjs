import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { test } from "node:test";
import { setTimeout as wait } from "node:timers/promises";
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, Timestamp } from "firebase-admin/firestore";
import { unzipSync, strFromU8 } from "fflate";
import { decryptExport } from "../export-crypto.mjs";

const projectId = "demo-bloodbag";
if (!process.env.FIRESTORE_EMULATOR_HOST || !process.env.FIREBASE_AUTH_EMULATOR_HOST) {
  throw new Error("Executa la prova amb els emuladors d'Authentication, Firestore i Cloud Functions.");
}
initializeApp({ projectId });
const db = getFirestore();
const auth = getAuth();
const password = "local test password";
const functionsUrl = `http://127.0.0.1:5001/${projectId}/europe-southwest1`;
const degreeId = `test-${randomUUID()}`;

async function account(label, { verified = true, admin = false, profile = !admin } = {}) {
  const email = `${label}-${randomUUID()}@edu.tecnocampus.cat`;
  const { uid } = await auth.createUser({ email, emailVerified: verified, password });
  if (admin) await auth.setCustomUserClaims(uid, { admin: true });
  if (profile) {
    await db.collection("profiles").doc(uid).set({ name: label, email, degreeId, year: 1 });
    await db.collection("members").doc(uid).set({ points: 0, donationCount: 0, degreeId, year: 1, yearKey: `${degreeId}-1` });
  }
  const session = await fetch(`http://${process.env.FIREBASE_AUTH_EMULATOR_HOST}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake`, {
    method: "POST", headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password, returnSecureToken: true }),
  });
  assert.equal(session.status, 200);
  return { uid, email, token: (await session.json()).idToken };
}

async function call(name, data, token) {
  const response = await fetch(`${functionsUrl}/${name}`, {
    method: "POST", headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
    body: JSON.stringify({ data }),
  });
  return response.json();
}

test("a verified guest can reward precisely one invitation per campaign", async () => {
  const first = await account("first");
  const second = await account("second");
  const guest = await account("guest");
  const pending = await account("pending", { verified: false });
  const campaign = db.collection("campaigns").doc();
  await campaign.set({
    title: "<Campanya>", location: "Campus", published: true,
    startAt: Timestamp.now(), endAt: Timestamp.fromMillis(Date.now() + 60_000),
  });
  const [firstLink, secondLink] = await Promise.all([first, second].map(student =>
    call("createInvitation", { campaignId: campaign.id }, student.token)));
  const code = firstLink.result.code;
  assert.equal((await call("createInvitation", { campaignId: campaign.id }, first.token)).result.code, code);
  assert.equal((await call("redeemInvitation", { code }, first.token)).result.status, "self");
  assert.equal((await call("redeemInvitation", { code }, pending.token)).error.status, "PERMISSION_DENIED");
  const publicPage = await fetch(`${functionsUrl}/invitationPage/i/${code}`).then(response => response.text());
  assert.ok(publicPage.includes("&lt;Campanya&gt;"));
  assert.ok(!publicPage.includes(first.uid) && !publicPage.includes(first.email));
  assert.ok((await campaign.collection("referrals").get()).empty);

  const replies = await Promise.all([code, secondLink.result.code].map(value =>
    call("redeemInvitation", { code: value }, guest.token)));
  assert.deepEqual(replies.map(reply => reply.result.status).sort(), ["accepted", "already"]);
  const members = await Promise.all([first, second].map(student => db.collection("members").doc(student.uid).get()));
  assert.deepEqual(members.map(member => member.get("points")).sort(), [0, 5]);
  assert.equal(members.reduce((total, member) => total + member.get("donationCount"), 0), 0);
  assert.equal((await campaign.collection("referrals").get()).size, 1);
  const team = db.collection("leagueTeams").doc(`${degreeId}-1`);
  let teamData;
  for (let attempt = 0; attempt < 30; attempt++) {
    teamData = (await team.get()).data();
    if (teamData?.points === 5) break;
    await wait(500);
  }
  assert.deepEqual(teamData, { degreeId, year: 1, points: 5 });
  await campaign.update({ published: false });
  assert.equal((await call("redeemInvitation", { code }, guest.token)).result.status, "unavailable");
});

test("only an administrator receives export data and personal rows are encrypted", async () => {
  const student = await account("export-guest");
  const admin = await account("administrator", { admin: true });
  assert.equal((await call("exportData", { scope: "summary" }, student.token)).error.status, "PERMISSION_DENIED");
  const summary = await call("exportData", { scope: "summary" }, admin.token);
  assert.ok(!Buffer.from(summary.result.file, "base64").includes(student.email));
  const passphrase = "una frase de pas de prova";
  const complete = await call("exportData", { scope: "complete", passphrase }, admin.token);
  const container = Buffer.from(complete.result.file, "base64");
  assert.ok(!container.includes(student.email));
  const files = unzipSync(await decryptExport(container, passphrase));
  assert.ok(strFromU8(files["perfils.csv"]).includes(student.email));
  assert.equal((await db.collection("exportAudits").where("uid", "==", admin.uid).get()).size, 2);
});
