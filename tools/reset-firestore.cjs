// Explicitly scoped Firestore reset. Authentication is read only and is never modified.
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');
const assert = require('node:assert/strict');

const KEEP_EMAILS = ['nsarinenav@edu.tecnocampus.cat','mraposoa@edu.tecnocampus.cat','2001pauserra@gmail.com'];

function buildPlan(documents, base, keepUids, studentUids) {
  const keep = new Set(keepUids);
  const existing = documents.filter(d => d.updateTime);
  const byName = new Map(existing.map(d => [d.name,d]));
  assert.equal(byName.size,existing.length,'Duplicate documents in inventory');
  for (const uid of studentUids) {
    assert.ok(byName.has(`${base}/profiles/${uid}`),'A retained student profile is missing');
    assert.ok(byName.has(`${base}/members/${uid}`),'A retained membership is missing');
  }
  const writes = [], counts = { profilesKept:0,membersReset:0,degreesReset:0,deleted:0 };
  for (const d of existing) {
    assert.ok(d.name.startsWith(`${base}/`),'Document outside the allowed database');
    const parts = d.name.slice(base.length+1).split('/');
    const currentDocument = { updateTime:d.updateTime };
    if (parts.length === 2 && parts[0] === 'profiles' && keep.has(parts[1])) {
      counts.profilesKept++;
    } else if (parts.length === 2 && parts[0] === 'members' && keep.has(parts[1])) {
      const fields = { points:{ integerValue:'0' },donationCount:{ integerValue:'0' },lastClaimId:{ stringValue:'' } };
      if (d.fields?.referralPoints) fields.referralPoints = { integerValue:'0' };
      writes.push({ update:{ name:d.name,fields },
        updateMask:{ fieldPaths:Object.keys(fields) },currentDocument,
        updateTransforms:[{ fieldPath:'updatedAt',setToServerValue:'REQUEST_TIME' }] });
      counts.membersReset++;
    } else if (parts.length === 2 && parts[0] === 'degrees') {
      writes.push({ update:{ name:d.name,fields:{ enrolled:{ integerValue:'0' } } },updateMask:{ fieldPaths:['enrolled'] },currentDocument });
      counts.degreesReset++;
    } else {
      writes.push({ delete:d.name,currentDocument });
      counts.deleted++;
    }
  }
  assert.ok(writes.length <= 450,'Too many writes for the single atomic reset; no changes made');
  return { writes,counts };
}

async function inventory(store, base) {
  const documents = [];
  async function collections(parent) {
    let pageToken;
    do {
      const result = (await store.post(`/v1/${parent}:listCollectionIds`,{ pageSize:1000,...(pageToken ? { pageToken } : {}) },{ skipLog:{ reqBody:true,resBody:true } })).body;
      for (const id of result.collectionIds || []) await collection(parent,id);
      pageToken = result.nextPageToken;
    } while (pageToken);
  }
  async function collection(parent,id) {
    let pageToken;
    do {
      // Missing parent documents can still own subcollections; include them in traversal.
      const result = (await store.get(`/v1/${parent}/${encodeURIComponent(id)}`,{ queryParams:{ pageSize:1000,showMissing:true,...(pageToken ? { pageToken } : {}) },skipLog:{ reqBody:true,resBody:true } })).body;
      for (const d of result.documents || []) {
        documents.push(d);
        await collections(d.name);
      }
      pageToken = result.nextPageToken;
    } while (pageToken);
  }
  await collections(base);
  return documents;
}

async function main() {
  const args = process.argv.slice(2);
  assert.ok(args.length <= 1 && args.every(a => ['--dry-run','--apply'].includes(a)),'Usage: node tools/reset-firestore.cjs [--dry-run|--apply]');
  const { PROJECT,ACCOUNT,client } = require('./firebase-admin.cjs');
  assert.equal(PROJECT,'bloodbag-project');
  const identity = await client('https://identitytoolkit.googleapis.com');
  const keep = [];
  for (const email of KEEP_EMAILS) {
    const result = (await identity.post(`/v1/projects/${PROJECT}/accounts:lookup`,{ email:[email] },{ skipLog:{ reqBody:true,resBody:true } })).body;
    assert.equal(result.users?.length,1,'A retained Authentication account could not be uniquely resolved');
    const user = result.users[0];
    assert.equal(user.email.toLowerCase(),email);
    if (email === KEEP_EMAILS[2]) assert.equal(JSON.parse(user.customAttributes || '{}').admin,true,'Expected administrator claim is missing');
    keep.push(user.localId);
  }
  const store = await client('https://firestore.googleapis.com');
  const base = `projects/${PROJECT}/databases/(default)/documents`;
  const before = await inventory(store,base);
  const plan = buildPlan(before,base,keep,keep.slice(0,2));
  console.log(JSON.stringify({ project:PROJECT,operator:ACCOUNT,authentication:'unchanged',retainedAccounts:KEEP_EMAILS,documents:before.filter(d=>d.updateTime).length,...plan.counts,atomicWrites:plan.writes.length,apply:args.includes('--apply') },null,2));
  if (!args.includes('--apply')) return;

  const directory = path.join(process.env.LOCALAPPDATA,'Temp','opencode');
  fs.mkdirSync(directory,{ recursive:true });
  const backup = path.join(directory,`bloodbag-before-reset-${crypto.randomUUID()}.local.json`);
  fs.writeFileSync(backup,JSON.stringify({ project:PROJECT,createdAt:new Date().toISOString(),documents:before },null,2),{ flag:'wx',mode:0o600 });
  console.log(`Private local Firestore backup: ${backup}`);
  if (plan.writes.length) await store.post(`/v1/${base}:commit`,{ writes:plan.writes },{ skipLog:{ reqBody:true,resBody:true } });

  const after = (await inventory(store,base)).filter(d=>d.updateTime);
  const previous = new Map(before.map(d=>[d.name,d]));
  const keepSet = new Set(keep);
  let profiles = 0,members = 0,degrees = 0;
  for (const d of after) {
    const parts = d.name.slice(base.length+1).split('/');
    assert.equal(parts.length,2,'A nested document remains after reset');
    const f = d.fields || {};
    if (parts[0] === 'profiles' && keepSet.has(parts[1])) {
      assert.deepEqual(f,previous.get(d.name)?.fields,'A retained profile changed');
      profiles++;
    } else if (parts[0] === 'members' && keepSet.has(parts[1])) {
      assert.equal(f.points?.integerValue,'0');
      assert.equal(f.donationCount?.integerValue,'0');
      assert.equal(f.lastClaimId?.stringValue,'');
      if (f.referralPoints) assert.equal(f.referralPoints.integerValue,'0');
      const affiliations = fields => Object.fromEntries(Object.entries(fields).filter(([key])=>!['points','donationCount','referralPoints','lastClaimId','updatedAt'].includes(key)));
      assert.deepEqual(affiliations(f),affiliations(previous.get(d.name).fields),'A retained affiliation changed');
      members++;
    } else if (parts[0] === 'degrees') {
      assert.equal(f.enrolled?.integerValue,'0');
      assert.deepEqual(f.name,previous.get(d.name).fields.name);
      degrees++;
    } else if (parts[0] === 'leagueTeams') {
      // The scoring trigger may already have regenerated a retained team after the atomic reset.
      assert.equal(f.points?.integerValue,'0');
    } else throw Error('Unexpected document remains after reset; concurrent activity may require review');
  }
  assert.equal(profiles,plan.counts.profilesKept);
  assert.equal(members,plan.counts.membersReset);
  assert.equal(degrees,plan.counts.degreesReset);
  console.log(JSON.stringify({ verified:true,profiles,members,degrees,campaigns:0,reservations:0,donationCodes:0,donationReceipts:0,authentication:'unchanged' },null,2));
}

module.exports = { buildPlan };
if (require.main === module) main().catch(error=>{ console.error(error.message);process.exitCode=1; });
