import assert from 'node:assert/strict';
import { initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getFirestore, Timestamp } from 'firebase-admin/firestore';
const local = /^(127\.0\.0\.1|localhost):[1-9]\d*$/;
assert.ok(local.test(process.env.FIREBASE_AUTH_EMULATOR_HOST ?? '') && local.test(process.env.FIRESTORE_EMULATOR_HOST ?? ''), 'Local emulators are required');
assert.equal(process.env.GCLOUD_PROJECT, 'demo-bloodbag');
initializeApp({ projectId: 'demo-bloodbag' });
const db = getFirestore();
if (process.argv.includes('--verify')) {
  const receipts = await db.collection('exportAudits').where('uid', '==', 'export-admin').get();
  assert.deepEqual([...new Set(receipts.docs.map(d => d.get('scope')))].sort(), ['complete', 'summary']);
  console.log('Both Android exports have server-confirmed audit records.');
} else {
  const auth = getAuth();
  for (const [uid, admin] of [['export-admin', true], ['export-student', false]]) {
    await auth.createUser({ uid, email: `${uid}@edu.tecnocampus.cat`, password: 'Export-Local-2026!', emailVerified: true });
    if (admin) await auth.setCustomUserClaims(uid, { admin: true });
  }
  const date = Timestamp.fromDate(new Date('2026-12-02T09:00:00Z'));
  const fixtures = {
    'profiles/alice': { name: 'Alícia de prova', email: 'alice@example.test', degreeId: 'info', year: 2, yearKey: 'info-2', createdAt: date },
    'members/alice': { degreeId: 'info', year: 2, yearKey: 'info-2', points: 170, donationCount: 1, referralPoints: 5, lastClaimId: 'PRIVATE-CLAIM', updatedAt: date },
    'campaigns/campus': { title: 'Campanya exportació de prova', location: 'Campus', startAt: date, endAt: date, slots: ['10:00'], published: true },
    'campaigns/empty': { title: 'Sense donacions', location: 'Campus', startAt: date, endAt: date, slots: ['10:00'], published: false },
    'reservations/alice': { campaignId: 'campus', slot: '10:00', status: 'attended', updatedAt: date },
    'reservations/bob': { campaignId: 'campus', slot: '10:00', status: 'reserved', updatedAt: date },
    'reservations/carol': { campaignId: 'campus', slot: '10:00', status: 'cancelled', updatedAt: date },
    'profiles/alice/donations/campus': { campaignId: 'campus', claimId: 'PRIVATE-CLAIM', points: 165, createdAt: date },
    'campaigns/campus/referrals/bob': { inviterUid: 'alice', points: 5, code: 'PRIVATE-REFERRAL', createdAt: date },
  };
  const entries = Object.entries(fixtures);
  // Cross the Android reader's 500-document page boundary.
  for (let i = 0; i < 501; i++) entries.push([`degrees/degree-${String(i).padStart(3, '0')}`, { name: `Grau de prova ${i}`, enrolled: 10 }]);
  for (let offset = 0; offset < entries.length; offset += 400) {
    const batch = db.batch();
    for (const [path, fields] of entries.slice(offset, offset + 400)) batch.set(db.doc(path), fields);
    await batch.commit();
  }
  console.log('Local export fixtures prepared; no production project was accessed.');
}
