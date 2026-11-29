import { randomBytes } from "node:crypto";
import { FieldValue } from "firebase-admin/firestore";
import { HttpsError } from "firebase-functions/v2/https";

export const referralCode = /^[A-Za-z0-9_-]{22}$/;
export const referralPoints = 5;

function liveCampaign(snapshot, now = Date.now()) {
  return snapshot.get("published") === true && snapshot.get("endAt")?.toMillis() > now;
}

export async function issueReferral(db, uid, campaignId) {
  if (typeof campaignId !== "string" || !/^[a-zA-Z0-9_-]{1,128}$/.test(campaignId)) {
    throw new HttpsError("invalid-argument", "Campanya no vàlida.");
  }
  const campaign = db.collection("campaigns").doc(campaignId);
  const member = db.collection("members").doc(uid);
  const profile = db.collection("profiles").doc(uid);
  const link = profile.collection("referralLinks").doc(campaignId);
  return db.runTransaction(async (tx) => {
    const [campaignDoc, memberDoc, profileDoc, linkDoc] = await tx.getAll(campaign, member, profile, link);
    if (!liveCampaign(campaignDoc) || !memberDoc.exists || !profileDoc.exists) {
      throw new HttpsError("failed-precondition", "La campanya ha d'estar publicada i el perfil ha d'estar complet.");
    }
    if (linkDoc.exists) return { code: linkDoc.get("code") };
    const code = randomBytes(16).toString("base64url");
    tx.create(db.collection("referralLinks").doc(code), { inviterUid: uid, campaignId });
    tx.create(link, { code });
    return { code };
  });
}

export async function acceptReferral(db, uid, code) {
  if (typeof code !== "string" || !referralCode.test(code)) return { status: "unavailable" };
  const link = db.collection("referralLinks").doc(code);
  return db.runTransaction(async (tx) => {
    const invitation = await tx.get(link);
    if (!invitation.exists) return { status: "unavailable" };
    const { campaignId, inviterUid } = invitation.data();
    const campaign = db.collection("campaigns").doc(campaignId);
    const attribution = campaign.collection("referrals").doc(uid);
    const profiles = db.collection("profiles");
    const members = db.collection("members");
    const inviter = members.doc(inviterUid);
    if (uid === inviterUid) {
      return liveCampaign(await tx.get(campaign)) ? { status: "self", campaignId } : { status: "unavailable" };
    }
    const [campaignDoc, existing, guestProfile, guestMember, inviterProfile, inviterMember] = await tx.getAll(
      campaign, attribution, profiles.doc(uid), members.doc(uid), profiles.doc(inviterUid), inviter,
    );
    if (!liveCampaign(campaignDoc) || !inviterProfile.exists || !inviterMember.exists) return { status: "unavailable" };
    if (!guestProfile.exists || !guestMember.exists) {
      throw new HttpsError("failed-precondition", "Completa el teu perfil abans d'utilitzar la invitació.");
    }
    if (existing.exists) return { status: "already", campaignId };
    tx.create(attribution, { inviterUid, points: referralPoints, createdAt: FieldValue.serverTimestamp() });
    tx.update(inviter, {
      points: FieldValue.increment(referralPoints),
      referralPoints: FieldValue.increment(referralPoints),
      updatedAt: FieldValue.serverTimestamp(),
    });
    return { status: "accepted", campaignId };
  });
}

export async function publicCampaign(db, code) {
  if (!referralCode.test(code)) return null;
  const link = await db.collection("referralLinks").doc(code).get();
  if (!link.exists) return null;
  const campaign = await db.collection("campaigns").doc(link.get("campaignId")).get();
  if (!liveCampaign(campaign)) return null;
  return { title: campaign.get("title"), location: campaign.get("location"), startAt: campaign.get("startAt").toDate() };
}
