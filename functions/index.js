import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore } from "firebase-admin/firestore";
import { setGlobalOptions } from "firebase-functions/v2";
import { onDocumentWritten } from "firebase-functions/v2/firestore";
import { HttpsError, onCall, onRequest } from "firebase-functions/v2/https";
import { acceptReferral, issueReferral, publicCampaign, referralCode } from "./referrals.mjs";
import { refreshTeam } from "./league.mjs";
import { campaignExport } from "./export.mjs";
import { encryptExport } from "./export-crypto.mjs";

initializeApp();
setGlobalOptions({ region: "europe-southwest1", maxInstances: 5 });
const db = getFirestore();

function student(request) {
  const token = request.auth?.token;
  if (token?.email_verified !== true || typeof token.email !== "string" ||
      !/^[^@]+@(?:edu\.)?tecnocampus\.cat$/i.test(token.email) || token.admin === true) {
    throw new HttpsError("permission-denied", "Cal un compte d'estudiant verificat.");
  }
  return request.auth.uid;
}

export const createInvitation = onCall(request => issueReferral(db, student(request), request.data?.campaignId));
export const redeemInvitation = onCall(request => acceptReferral(db, student(request), request.data?.code));

export const updateLeague = onDocumentWritten({
  document: "members/{uid}", retry: true,
}, async event => {
  const before = event.data?.before;
  const after = event.data?.after;
  const oldKey = before?.get("yearKey");
  const newKey = after?.get("yearKey");
  if (oldKey === newKey && before?.get("points") === after?.get("points")) return;
  await Promise.all([...new Set([oldKey, newKey].filter(Boolean))].map(key => refreshTeam(db, key)));
});

export const exportData = onCall({ timeoutSeconds: 120, memory: "512MiB" }, async request => {
  const token = request.auth?.token;
  if (token?.email_verified !== true || token.admin !== true) {
    throw new HttpsError("permission-denied", "Cal accés d'administració.");
  }
  const uid = request.auth.uid;
  const { scope, passphrase } = request.data ?? {};
  if (scope !== "summary" && scope !== "complete") {
    throw new HttpsError("invalid-argument", "Tipus d'exportació no vàlid.");
  }
  const admin = await getAuth().getUser(uid);
  if (admin.disabled || !admin.emailVerified || admin.customClaims?.admin !== true ||
      token.auth_time < Date.parse(admin.tokensValidAfterTime ?? "") / 1000) {
    throw new HttpsError("permission-denied", "La sessió d'administració ha caducat.");
  }
  if (scope === "complete") {
    if (!Number.isInteger(token.auth_time) || Date.now() / 1000 - token.auth_time > 300) {
      throw new HttpsError("failed-precondition", "Torna a autenticar-te per fer l'exportació completa.");
    }
    if (typeof passphrase !== "string" || passphrase.trim().length < 16 || passphrase.length > 128) {
      throw new HttpsError("invalid-argument", "Tria una frase de pas d'entre 16 i 128 caràcters.");
    }
  }
  const contents = await campaignExport(db, scope);
  if (contents.length > 8 * 1024 * 1024) throw new HttpsError("resource-exhausted", "El fitxer supera el límit del panell.");
  const file = scope === "complete" ? await encryptExport(contents, passphrase) : contents;
  await db.collection("exportAudits").add({ uid, scope, createdAt: FieldValue.serverTimestamp() });
  return { file: file.toString("base64") };
});

function html(value) {
  return String(value).replace(/[&<>"']/g, char => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[char]);
}

export const invitationPage = onRequest(async (request, response) => {
  response.set({
    "Cache-Control": "no-store",
    "Referrer-Policy": "no-referrer",
    "X-Robots-Tag": "noindex, nofollow",
    "Content-Security-Policy": "default-src 'none'; style-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'",
    "X-Content-Type-Options": "nosniff",
  });
  if (request.method !== "GET" && request.method !== "HEAD") {
    response.set("Allow", "GET, HEAD").status(405).end();
    return;
  }
  const code = /^\/i\/([^/]+)\/?$/.exec(request.path)?.[1] ?? "";
  const campaign = referralCode.test(code) ? await publicCampaign(db, code) : null;
  const date = campaign ? new Intl.DateTimeFormat("ca-ES", { dateStyle: "full", timeZone: "Europe/Madrid" }).format(campaign.startAt) : "";
  const content = campaign ? `<h1>${html(campaign.title)}</h1><p>${html(date)} · ${html(campaign.location)}</p>
    <p>Entra a BLOODBAG amb el correu del TecnoCampus. Si el navegador no obre l’app automàticament, introdueix aquest codi a Inici.</p>
    <label for="code">Codi d’invitació</label><input id="code" readonly value="${code}" spellcheck="false">
    <p><a href="/install/bloodbag.apk" download>Descarrega BLOODBAG per a Android</a></p>`
    : "<h1>Invitació no disponible</h1><p>La campanya s’ha tancat o l’enllaç ja no és vàlid.</p>";
  response.status(campaign ? 200 : 404).type("html").send(`<!doctype html>
    <html lang="ca"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
    <title>BLOODBAG · Invitació</title><link rel="stylesheet" href="/invite.css"></head>
    <body><main><strong>BLOODBAG</strong>${content}</main></body></html>`);
});
