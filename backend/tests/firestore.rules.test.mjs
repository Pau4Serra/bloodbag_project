import { before, beforeEach, after, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { createRequire } from 'node:module';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { doc, getDoc, getDocs, collection, query, where, setDoc, updateDoc, writeBatch, runTransaction, increment, serverTimestamp, Timestamp } from 'firebase/firestore';
const { planMigration } = createRequire(import.meta.url)('../../tools/firestore-year-migration.cjs');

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
function profileData(uid, year = 4) { return { name: uid, email: `${uid}@edu.tecnocampus.cat`, degreeId: 'info', year, yearKey: `info-${year}`, createdAt: serverTimestamp() }; }
function memberData(points = 0, year = 4) { return { degreeId: 'info', year, yearKey: `info-${year}`, points, donationCount: 0, lastClaimId: '', updatedAt: serverTimestamp() }; }
async function register(db, uid = 'alice', points = 0) {
  const batch = writeBatch(db);
  batch.set(doc(db,'profiles',uid),profileData(uid));
  batch.set(doc(db,'members',uid),memberData(points));
  return batch.commit();
}
async function issue(id, overrides = {}) {
  await env.withSecurityRulesDisabled(async ctx => setDoc(doc(ctx.firestore(),'donationCodes',id), { uid:'alice', campaignId:'campus', points:165, status:'issued', expiresAt:future(), ...overrides }));
}
async function redeem(db,id,extra = 0,memberOverrides = {}) {
  return runTransaction(db,async tx => {
    const codeRef=doc(db,'donationCodes',id), memberRef=doc(db,'members','alice');
    const code=(await tx.get(codeRef)).data();
    const member=(await tx.get(memberRef)).data();
    const receipt=doc(db,'profiles','alice','donations',code.campaignId);
    const reservation=doc(db,'reservations','alice');
    const r=await tx.get(reservation);
    tx.update(codeRef,{ status:'used', consumedAt:serverTimestamp() });
    tx.update(memberRef,{ points:member.points+code.points+extra, donationCount:member.donationCount+1, lastClaimId:id, updatedAt:serverTimestamp(),...memberOverrides });
    tx.set(receipt,{ campaignId:code.campaignId, claimId:id, points:code.points, createdAt:serverTimestamp() });
    tx.set(doc(db,'leagueTeams',member.yearKey),{ degreeId:member.degreeId, year:member.year, points:increment(code.points) },{ merge:true });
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
  await assertFails(getDocs(collection(env.unauthenticatedContext().firestore(),'leagueTeams')));
  await assertFails(getDocs(collection(user('alice',false),'leagueTeams')));
  await assertFails(getDocs(collection(user('outsider',true,'outsider@gmail.com'),'leagueTeams')));
});

const aliceInvite = "A".repeat(22);
const bobInvite = "B".repeat(22);
async function offerInvite(db, uid, code, campaignId = 'campus') {
  const batch = writeBatch(db);
  batch.set(doc(db,'referralLinks',code),{ inviterUid:uid, campaignId, degreeId:'info', year:4, yearKey:'info-4' });
  batch.set(doc(db,'profiles',uid,'referralLinks',campaignId),{ code });
  return batch.commit();
}
function useInvite(db, guest, inviter, code, { points = 5, team = true, campaignId = 'campus' } = {}) {
  const batch = writeBatch(db);
  batch.set(doc(db,'referralActions',guest),{ campaignId, code, createdAt:serverTimestamp() });
  batch.set(doc(db,'campaigns',campaignId,'referrals',guest),{ code, inviterUid:inviter, points:5, createdAt:serverTimestamp() });
  batch.update(doc(db,'members',inviter),{ points:increment(points), referralPoints:increment(5), updatedAt:serverTimestamp() });
  if (team) batch.set(doc(db,'leagueTeams','info-4'),{ degreeId:'info', year:4, points:increment(5) },{ merge:true });
  return batch.commit();
}
test('Spark awards five points once, without exposing member balances or allowing forged referrals', async () => {
  const alice = user(), bob = user('bob'), guest = user('guest');
  await register(alice);
  await register(bob,'bob');
  await register(guest,'guest');
  await assertFails(offerInvite(alice,'alice',aliceInvite,'draft'));
  await assertSucceeds(offerInvite(alice,'alice',aliceInvite));
  await assertSucceeds(offerInvite(bob,'bob',bobInvite));
  await assertFails(getDocs(collection(guest,'referralLinks')));
  await assertFails(getDoc(doc(guest,'members','alice')));
  await assertFails(useInvite(alice,'alice','alice',aliceInvite));
  await assertFails(useInvite(guest,'guest','bob',aliceInvite));
  await assertFails(useInvite(guest,'guest','alice',aliceInvite,{ points:50 }));
  await assertFails(useInvite(guest,'guest','alice',aliceInvite,{ team:false }));
  await assertSucceeds(useInvite(guest,'guest','alice',aliceInvite));
  await assertFails(useInvite(guest,'guest','bob',bobInvite));
  assert.equal((await getDoc(doc(alice,'members','alice'))).get('points'),5);
  assert.equal((await getDoc(doc(guest,'members','guest'))).get('points'),0);
  assert.equal((await getDoc(doc(guest,'leagueTeams','info-4'))).get('points'),5);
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
test('profiles, individual balances and referrals are private; only aggregate league scores can be listed',async () => {
  await register(user());
  const bob=user('bob');
  await assertFails(getDoc(doc(bob,'profiles','alice')));
  await assertFails(getDocs(collection(bob,'profiles','alice','donations')));
  await assertFails(getDocs(collection(user(),'profiles')));
  await assertFails(getDoc(doc(bob,'members','alice')));
  await assertFails(getDocs(collection(bob,'members')));
  await assertSucceeds(getDoc(doc(user(),'members','alice')));
  await assertSucceeds(getDocs(collection(admin(),'members')));
  const total = { degreeId:'info', year:4, points:0 };
  await env.withSecurityRulesDisabled(ctx => setDoc(doc(ctx.firestore(),'leagueTeams','info-4'),total));
  assert.deepEqual((await getDocs(collection(bob,'leagueTeams'))).docs[0].data(), total);
  await assertFails(setDoc(doc(bob,'leagueTeams','info-4'),{ ...total,points:5 }));
  await assertFails(updateDoc(doc(user(),'members','alice'),{ referralPoints:5 }));
  await assertFails(setDoc(doc(user(),'referralLinks','new'),{ inviterUid:'alice',campaignId:'campus' }));
  await assertFails(getDocs(collection(admin(),'exportAudits')));
});
test('a verified client cannot invent points or swap degree after registration',async () => {
  const db=user(); await register(db);
  await assertFails(updateDoc(doc(db,'members','alice'),{ points:1000 }));
  await assertFails(updateDoc(doc(db,'profiles','alice'),{ degreeId:'inf', yearKey:'inf-4' }));
  await assertFails(updateDoc(doc(db,'profiles','alice'),{ year:3, yearKey:'info-3' }));
  await assertFails(updateDoc(doc(db,'members','alice'),{ year:3, yearKey:'info-3' }));
});
test('registration groups by degree and year only; rejects legacy groups, invalid years and mismatched team keys',async () => {
  const db=user();
  async function attempt(profile, member) {
    const batch=writeBatch(db);
    batch.set(doc(db,'profiles','alice'),profile);
    batch.set(doc(db,'members','alice'),member);
    return batch.commit();
  }
  await assertFails(attempt({ ...profileData('alice'),group:'A' },memberData()));
  await assertFails(attempt({ ...profileData('alice'),classKey:'info-4-A' },memberData()));
  await assertFails(attempt(profileData('alice'),{ ...memberData(),classKey:'info-4-B' }));
  await assertFails(attempt(profileData('alice',0),memberData(0,0)));
  await assertFails(attempt(profileData('alice',5),memberData(0,5)));
  await assertFails(attempt({ ...profileData('alice'),yearKey:'info-3' },memberData()));
  await assertFails(attempt(profileData('alice'),memberData(0,3)));
  await assertFails(attempt(profileData('alice'),{ ...memberData(),yearKey:'info-4-A' }));
  await assertSucceeds(attempt(profileData('alice'),memberData()));
  assert.equal((await getDoc(doc(db,'members','alice'))).data().yearKey,'info-4');
});
test('all four years can register and students in the same degree and year share one team key',async () => {
  for (const year of [1,2,3,4]) {
    const uid=`year${year}`, db=user(uid), batch=writeBatch(db);
    batch.set(doc(db,'profiles',uid),profileData(uid,year));
    batch.set(doc(db,'members',uid),memberData(0,year));
    await assertSucceeds(batch.commit());
  }
  await register(user());
  const members=(await getDocs(collection(admin(),'members'))).docs.map(d=>d.data());
  assert.equal(members.filter(m=>m.yearKey==='info-4').length,2);
  assert.equal(new Set(members.map(m=>m.yearKey)).size,4);
  assert.ok(members.every(m=>!('classKey' in m) && !('group' in m)));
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
  await assertFails(redeem(db,codeA,0,{ year:3,yearKey:'info-3' }));
  await assertFails(redeem(db,codeA,0,{ degreeId:'inf',yearKey:'inf-4' }));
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

test('REST migration removes A/B fields without losing counters, receipts or bookings and permits subsequent redemption',async () => {
  await env.withSecurityRulesDisabled(async ctx => {
    const db=ctx.firestore();
    for (const [uid,group] of [['alice','A'],['bob','B']]) {
      const { yearKey,...profile }=profileData(uid);
      const { year,yearKey:unused,...member }=memberData(315);
      await setDoc(doc(db,'profiles',uid),{ ...profile,group,classKey:`info-4-${group}` });
      await setDoc(doc(db,'members',uid),{ ...member,donationCount:2,classKey:`info-4-${group}` });
    }
    await setDoc(doc(db,'profiles','alice','donations','past'),{ campaignId:'past',claimId:codeB,points:315,createdAt:Timestamp.now() });
    await setDoc(doc(db,'reservations','alice'),{ campaignId:'campus',slot:'10:00',status:'reserved',updatedAt:serverTimestamp() });
  });
  const base='http://127.0.0.1:8080/v1/projects/demo-bloodbag/databases/(default)/documents';
  async function rest(path, body) {
    const response=await fetch(`${base}${path}`,{ method:body ? 'POST' : 'GET',headers:{ Authorization:'Bearer owner','Content-Type':'application/json' },...(body ? { body:JSON.stringify(body) } : {}) });
    assert.ok(response.ok,`Emulator REST request failed: ${response.status}`);
    return response.json();
  }
  const profiles=(await rest('/profiles')).documents, members=(await rest('/members')).documents;
  const plans=planMigration(profiles,members);
  assert.equal(plans.length,2);
  for (const plan of plans) await rest(':commit',plan);
  assert.deepEqual(planMigration((await rest('/profiles')).documents,(await rest('/members')).documents),[]);
  const db=user();
  for (const uid of ['alice','bob']) {
    const member=(await getDoc(doc(admin(),'members',uid))).data();
    assert.equal(member.points,315);
    assert.equal(member.donationCount,2);
    assert.equal(member.year,4);
    assert.equal(member.yearKey,'info-4');
    assert.equal('classKey' in member,false);
  }
  const profile=(await getDoc(doc(db,'profiles','alice'))).data();
  assert.equal('group' in profile,false);
  assert.equal('classKey' in profile,false);
  assert.equal(profile.yearKey,'info-4');
  assert.equal((await getDoc(doc(db,'profiles','alice','donations','past'))).data().points,315);
  assert.equal((await getDoc(doc(db,'reservations','alice'))).data().status,'reserved');
  // Stale plans must not overwrite any later write.
  const conflict=await fetch(`${base}:commit`,{ method:'POST',headers:{ Authorization:'Bearer owner','Content-Type':'application/json' },body:JSON.stringify(plans[0]) });
  assert.equal(conflict.ok,false);
  await issue(codeA);
  await assertSucceeds(redeem(db,codeA));
  assert.equal((await getDoc(doc(db,'members','alice'))).data().points,480);
  assert.equal((await getDoc(doc(db,'members','alice'))).data().yearKey,'info-4');
});
