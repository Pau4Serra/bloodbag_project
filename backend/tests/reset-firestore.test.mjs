import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
const { buildPlan } = createRequire(import.meta.url)('../../tools/reset-firestore.cjs');
const base='projects/demo-bloodbag/databases/(default)/documents';
const doc=(name,fields={})=>({ name:`${base}/${name}`,fields,updateTime:'2026-11-19T10:00:00Z' });
const seed=()=>[
  doc('profiles/keep',{ name:{ stringValue:'Student' } }),
  doc('members/keep',{ degreeId:{ stringValue:'info' },points:{ integerValue:'165' } }),
  doc('degrees/info',{ name:{ stringValue:'Informatics' },enrolled:{ integerValue:'360' } }),
  doc('profiles/remove'),doc('members/remove'),
  doc('profiles/keep/donations/campaign'),doc('profiles/remove/donations/past'),
  doc('campaigns/campaign'),doc('reservations/keep'),doc('donationCodes/hash')
];
test('retains approved profiles and the catalogue, zeroes counters, deletes all other documents including retained histories',()=>{
  const documents=seed(),copy=structuredClone(documents);
  const plan=buildPlan(documents,base,['keep','admin'],['keep']);
  assert.deepEqual(plan.counts,{ profilesKept:1,membersReset:1,degreesReset:1,deleted:7 });
  assert.ok(!plan.writes.some(w=>w.delete===`${base}/profiles/keep` || w.update?.name===`${base}/profiles/keep`));
  assert.ok(plan.writes.some(w=>w.delete===`${base}/profiles/keep/donations/campaign`));
  const member=plan.writes.find(w=>w.update?.name===`${base}/members/keep`);
  assert.deepEqual(member.updateMask.fieldPaths,['points','donationCount','lastClaimId']);
  assert.equal(member.update.fields.points.integerValue,'0');
  assert.equal(member.update.fields.donationCount.integerValue,'0');
  assert.equal(member.update.fields.lastClaimId.stringValue,'');
  assert.deepEqual(member.updateTransforms,[{ fieldPath:'updatedAt',setToServerValue:'REQUEST_TIME' }]);
  assert.ok(plan.writes.every(w=>w.currentDocument.updateTime));
  assert.deepEqual(documents,copy);
});
test('requires both profile and membership for every retained student before any write',()=>{
  assert.throws(()=>buildPlan(seed().filter(d=>!d.name.endsWith('/members/keep')),base,['keep'],['keep']),/membership/);
  assert.throws(()=>buildPlan(seed().filter(d=>!d.name.endsWith('/profiles/keep')),base,['keep'],['keep']),/profile/);
});
test('does not write missing parent stubs but removes their orphan subcollection documents',()=>{
  const documents=[...seed(),{ name:`${base}/unknown/missing` },doc('unknown/missing/children/orphan')];
  const plan=buildPlan(documents,base,['keep'],['keep']);
  assert.ok(!plan.writes.some(w=>w.delete===`${base}/unknown/missing`));
  assert.ok(plan.writes.some(w=>w.delete===`${base}/unknown/missing/children/orphan`));
});
test('rejects out-of-project paths, duplicate documents and resets too large for one atomic commit',()=>{
  assert.throws(()=>buildPlan([...seed(),doc('other').name.replace('demo-bloodbag','real')].map(d=>typeof d==='string'?{ name:d,updateTime:'x' }:d),base,['keep'],['keep']),/outside/);
  assert.throws(()=>buildPlan([...seed(),seed()[0]],base,['keep'],['keep']),/Duplicate/);
  assert.throws(()=>buildPlan([...seed(),...Array.from({length:451},(_,i)=>doc(`other/${i}`))],base,['keep'],['keep']),/Too many/);
});
