import { before, beforeEach, after, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { doc, getDoc, getDocs, collection, query, where, setDoc, updateDoc, writeBatch, runTransaction, serverTimestamp, Timestamp } from 'firebase/firestore';

let env;
function admin(verified = true, claims = true) {
  return env.authenticatedContext('organizer',{ email:'2001pauserra@gmail.com',email_verified:verified,...(claims ? { admin:true } : {}) }).firestore();
}
const codeA = 'a'.repeat(64);
const codeB = 'b'.repeat(64);
const future = () => Timestamp.fromMillis(Date.now()+86400000);
function user(uid = 'alice', verified = true, email = `${uid}@edu.tecnocampus.cat`) {
  return env.authenticatedContext(uid,{ email, email_verified: verified }).firestore();
}
function profileData(uid) { return { name: uid, email: `${uid}@edu.tecnocampus.cat`, degreeId: 'info', year: 4, group: 'A', classKey: 'info-4-A', createdAt: serverTimestamp() }; }
function memberData(points = 0) { return { degreeId: 'info', classKey: 'info-4-A', points, donationCount: 0, lastClaimId: '', updatedAt: serverTimestamp() }; }
async function register(db, uid = 'alice', points = 0) {
  const batch = writeBatch(db);
  batch.set(doc(db,'profiles',uid),profileData(uid));
  batch.set(doc(db,'members',uid),memberData(points));
  return batch.commit();
}
async function issue(id, overrides = {}) {
  await env.withSecurityRulesDisabled(async ctx => setDoc(doc(ctx.firestore(),'donationCodes',id), { uid:'alice', campaignId:'campus', points:165, status:'issued', expiresAt:future(), ...overrides }));
}
async function redeem(db,id,extra = 0) {
  return runTransaction(db,async tx => {
    const codeRef=doc(db,'donationCodes',id), memberRef=doc(db,'members','alice');
    const code=(await tx.get(codeRef)).data();
    const member=(await tx.get(memberRef)).data();
    const receipt=doc(db,'profiles','alice','donations',code.campaignId);
    const reservation=doc(db,'reservations','alice');
    const r=await tx.get(reservation);
    tx.update(codeRef,{ status:'used', consumedAt:serverTimestamp() });
    tx.update(memberRef,{ points:member.points+code.points+extra, donationCount:member.donationCount+1, lastClaimId:id, updatedAt:serverTimestamp() });
    tx.set(receipt,{ campaignId:code.campaignId, claimId:id, points:code.points, createdAt:serverTimestamp() });
    if (r.exists() && r.data().status==='reserved' && r.data().campaignId===code.campaignId) tx.update(reservation,{ status:'attended', updatedAt:serverTimestamp() });
  });
}
before(async () => {
  env=await initializeTestEnvironment({ projectId:'demo-bloodbag', firestore:{ host:'127.0.0.1', port:8080, rules:await readFile(new URL('../../firebase/firestore.rules',import.meta.url),'utf8') } });
});
beforeEach(async () => {
  await env.clearFirestore();
  await env.withSecurityRulesDisabled(async ctx => {
    const db=ctx.firestore();
    await setDoc(doc(db,'degrees','info'),{ name:'Enginyeria Informàtica', enrolled:360 });
    await setDoc(doc(db,'campaigns','campus'),{ title:'Campanya local de prova', location:'Campus', published:true, startAt:Timestamp.now(), endAt:future(), slots:['10:00','10:30'] });
    await setDoc(doc(db,'campaigns','draft'),{ title:'Esborrany', published:false });
  });
});
after(async () => { await env.cleanup(); });

test('Gmail administrator requires both a server claim and verified email',async () => {
  await register(user());
  await assertSucceeds(getDocs(collection(admin(),'profiles')));
  await assertSucceeds(getDocs(collection(admin(),'campaigns')));
  await assertSucceeds(getDocs(collection(admin(),'reservations')));
  await assertFails(getDocs(collection(admin(true,false),'profiles')));
  await assertFails(getDocs(collection(admin(false,true),'profiles')));
  await assertFails(getDocs(collection(user('organizer',true,'2001pauserra@gmail.com'),'campaigns')));
});

test('administrator can publish campaigns and edit census without changing student scores',async () => {
  await register(user());
  const db=admin();
  const campaign={ title:'Nova campanya',location:'Campus',startAt:Timestamp.now(),endAt:future(),slots:['10:00'],published:false };
  await assertSucceeds(setDoc(doc(db,'campaigns','new'),campaign));
  await assertSucceeds(updateDoc(doc(db,'campaigns','new'),{ published:true }));
  await assertSucceeds(updateDoc(doc(db,'degrees','info'),{ enrolled:450 }));
  await assertFails(updateDoc(doc(db,'members','alice'),{ points:9999 }));
  await assertFails(updateDoc(doc(db,'degrees','info'),{ enrolled:-1 }));
  await assertFails(setDoc(doc(db,'campaigns','invalid'),{ ...campaign,endAt:Timestamp.fromMillis(1) }));
});

test('administrator issues only bounded recipient codes; codes and student receipts stay immutable',async () => {
  await register(user());
  const db=admin();
  const code={ uid:'alice',campaignId:'campus',points:165,status:'issued',expiresAt:future(),issuedBy:'organizer',createdAt:serverTimestamp() };
  await assertSucceeds(setDoc(doc(db,'donationCodes',codeA),code));
  await assertFails(updateDoc(doc(db,'donationCodes',codeA),{ points:150 }));
  await assertFails(setDoc(doc(db,'donationCodes',codeB),{ ...code,points:999 }));
  await assertFails(setDoc(doc(db,'donationCodes',codeB),{ ...code,uid:'not-registered' }));
  await assertFails(setDoc(doc(db,'donationCodes',codeB),{ ...code,expiresAt:Timestamp.fromMillis(Date.now()+8*86400000) }));
  await assertFails(setDoc(doc(db,'donationCodes',codeB),{ ...code,issuedBy:'alice' }));
  await assertFails(getDocs(collection(db,'donationCodes')));
  await assertSucceeds(redeem(user(),codeA));
  await assertFails(setDoc(doc(db,'donationCodes',codeB),code));
  await assertFails(updateDoc(doc(db,'profiles','alice','donations','campus'),{ points:999 }));
});

test('students cannot grant themselves an admin role or issue a QR token',async () => {
  await register(user());
  await assertFails(updateDoc(doc(user(),'profiles','alice'),{ admin:true }));
  await assertFails(setDoc(doc(user(),'admins','alice'),{ admin:true }));
  await assertFails(setDoc(doc(user(),'donationCodes',codeA),{ uid:'alice',campaignId:'campus',points:165,status:'issued',expiresAt:future(),issuedBy:'alice',createdAt:serverTimestamp() }));
});

test('no account, unverified account and outsider cannot read the league',async () => {
  await assertFails(getDocs(collection(env.unauthenticatedContext().firestore(),'members')));
  await assertFails(getDocs(collection(user('alice',false),'members')));
  await assertFails(getDocs(collection(user('outsider',true,'outsider@gmail.com'),'members')));
});
test('verified campus user can create an atomic zero-point private profile and membership',async () => {
  const db=user();
  await assertSucceeds(register(db));
  assert.equal((await getDoc(doc(db,'members','alice'))).data().points,0);
  await assertFails(setDoc(doc(db,'profiles','bob'),profileData('bob')));
});
test('both exact campus domains are allowed but suffix attacks are denied',async () => {
  await assertSucceeds(getDocs(collection(user('staff',true,'staff@tecnocampus.cat'),'degrees')));
  await assertFails(getDocs(collection(user('fake',true,'fake@edu.tecnocampus.cat.evil.com'),'degrees')));
});
test('a new member cannot inject points or skip the paired profile',async () => {
  await assertFails(register(user(),'alice',999));
  await assertFails(setDoc(doc(user(),'members','alice'),memberData()));
});
test('profiles and donation receipts are private; the shared league contains no names or email',async () => {
  await register(user());
  const bob=user('bob');
  await assertFails(getDoc(doc(bob,'profiles','alice')));
  await assertFails(getDocs(collection(bob,'profiles','alice','donations')));
  await assertFails(getDocs(collection(user(),'profiles')));
  const shared=(await getDocs(collection(bob,'members'))).docs[0].data();
  assert.equal('email' in shared,false);
  assert.equal('name' in shared,false);
});
test('a verified client cannot invent points or swap degree after registration',async () => {
  const db=user(); await register(db);
  await assertFails(updateDoc(doc(db,'members','alice'),{ points:1000 }));
  await assertFails(updateDoc(doc(db,'profiles','alice'),{ degreeId:'inf', classKey:'inf-4-A' }));
});
test('only published campaigns can be queried and students cannot create campaigns or codes',async () => {
  const db=user();
  await assertSucceeds(getDocs(query(collection(db,'campaigns'),where('published','==',true))));
  await assertFails(getDocs(collection(db,'campaigns')));
  await assertFails(setDoc(doc(db,'campaigns','new'),{ published:true }));
  await assertFails(setDoc(doc(db,'donationCodes',codeA),{ uid:'alice',points:999 }));
});
test('reservation allows a real slot, rejects arbitrary slots and supports cancellation before replacement',async () => {
  const db=user(); await register(db);
  const ref=doc(db,'reservations','alice');
  const reservation={ campaignId:'campus',slot:'10:00',status:'reserved',updatedAt:serverTimestamp() };
  await assertFails(setDoc(ref,{ ...reservation,slot:'99:99' }));
  await assertSucceeds(setDoc(ref,reservation));
  await assertFails(updateDoc(ref,{ slot:'10:30',updatedAt:serverTimestamp() }));
  await assertSucceeds(updateDoc(ref,{ status:'cancelled',updatedAt:serverTimestamp() }));
  await assertSucceeds(setDoc(ref,{ ...reservation,slot:'10:30' }));
  await assertFails(updateDoc(ref,{ status:'attended',updatedAt:serverTimestamp() }));
});
test('a personal code updates points, receipt and attendance atomically exactly once',async () => {
  const db=user(); await register(db); await issue(codeA);
  await setDoc(doc(db,'reservations','alice'),{ campaignId:'campus',slot:'10:00',status:'reserved',updatedAt:serverTimestamp() });
  await assertSucceeds(redeem(db,codeA));
  const member=(await getDoc(doc(db,'members','alice'))).data();
  assert.equal(member.points,165); assert.equal(member.donationCount,1);
  assert.equal((await getDoc(doc(db,'reservations','alice'))).data().status,'attended');
  await assertFails(redeem(db,codeA));
  await issue(codeB);
  await assertFails(redeem(db,codeB));
  assert.equal((await getDoc(doc(db,'members','alice'))).data().points,165);
});
test('a recipient cannot add extra points, consume a code alone or forge a receipt',async () => {
  const db=user(); await register(db); await issue(codeA);
  await assertFails(redeem(db,codeA,1000));
  await assertFails(updateDoc(doc(db,'donationCodes',codeA),{ status:'used',consumedAt:serverTimestamp() }));
  await assertFails(setDoc(doc(db,'profiles','alice','donations','campus'),{ campaignId:'campus',claimId:codeA,points:165,createdAt:serverTimestamp() }));
});
test('expired codes and another students codes cannot be redeemed or listed',async () => {
  const db=user(); await register(db);
  await issue(codeA,{ expiresAt:Timestamp.fromMillis(Date.now()-1000) });
  await assertFails(redeem(db,codeA));
  await issue(codeB,{ uid:'bob' });
  await assertFails(getDoc(doc(db,'donationCodes',codeB)));
  await assertFails(getDocs(collection(db,'donationCodes')));
});
