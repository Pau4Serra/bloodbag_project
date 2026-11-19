// Dry-run by default. Only grouping fields change; balances, receipts and bookings do not.
const fs = require('node:fs');
const path = require('node:path');
const crypto = require('node:crypto');

function planMigration(profiles, members) {
  const byId = docs => new Map(docs.map(d => [d.name.split('/').at(-1),d]));
  const p = byId(profiles), m = byId(members), plans = [];
  if (p.size !== profiles.length || m.size !== members.length) throw Error('Duplicate document IDs.');
  if (p.size !== m.size || [...p.keys()].some(uid => !m.has(uid))) throw Error('Unpaired profile/member documents; investigate before migration.');
  for (const [uid,profile] of p) {
    const member = m.get(uid), pf = profile.fields || {}, mf = member.fields || {};
    const degree = pf.degreeId?.stringValue, year = Number(pf.year?.integerValue);
    if (!degree || !Number.isInteger(year) || year < 1 || year > 4 || mf.degreeId?.stringValue !== degree) throw Error('Invalid degree/year or mismatched membership; no migration applied.');
    const key = `${degree}-${year}`;
    for (const d of [profile,member]) {
      const f = d.fields || {};
      if (!d.updateTime) throw Error('Missing updateTime precondition.');
      if (f.year && (f.year.integerValue === undefined || Number(f.year.integerValue) !== year)) throw Error('Mismatched year.');
      if (f.yearKey && f.yearKey.stringValue !== key) throw Error('Mismatched yearKey.');
      if (f.group && !['A','B'].includes(f.group.stringValue)) throw Error('Invalid legacy group.');
      if (f.classKey && !['A','B'].some(group => f.classKey.stringValue === `${key}-${group}`)) throw Error('Invalid legacy classKey.');
    }
    if (pf.group && pf.classKey && pf.classKey.stringValue !== `${key}-${pf.group.stringValue}`) throw Error('Mismatched legacy profile group.');
    if (pf.classKey && mf.classKey && pf.classKey.stringValue !== mf.classKey.stringValue) throw Error('Mismatched legacy class membership.');
    const needsChange = d => {
      const f = d.fields;
      return f.group !== undefined || f.classKey !== undefined || f.yearKey?.stringValue !== key || f.year?.integerValue !== String(year);
    };
    if (![profile,member].some(needsChange)) continue;
    // Each pair is committed atomically with optimistic concurrency guards.
    plans.push({ writes:[profile,member].map(d => ({
      update:{ name:d.name,fields:{ year:{ integerValue:String(year) },yearKey:{ stringValue:key } } },
      updateMask:{ fieldPaths:['year','yearKey','group','classKey'] },
      currentDocument:{ updateTime:d.updateTime }
    })) });
  }
  return plans;
}

async function listDocuments(store, base, collection) {
  const docs = [];
  let pageToken;
  do {
    const response = await store.get(`/v1/${base}/${collection}`,{
      queryParams:{ pageSize:1000,...(pageToken ? { pageToken } : {}) },skipLog:{ reqBody:true,resBody:true }
    });
    docs.push(...(response.body.documents || []));
    pageToken = response.body.nextPageToken;
  } while (pageToken);
  return docs;
}

async function main() {
  const args = process.argv.slice(2);
  if (args.some(a => !['--apply','--dry-run'].includes(a)) || args.length > 1) throw Error('Usage: node tools/firestore-year-migration.cjs [--dry-run|--apply]');
  const { PROJECT, ACCOUNT, client } = require('./firebase-admin.cjs');
  const store = await client('https://firestore.googleapis.com');
  const base = `projects/${PROJECT}/databases/(default)/documents`;
  async function snapshot() {
    const [profiles,members] = await Promise.all(['profiles','members'].map(c => listDocuments(store,base,c)));
    return { profiles,members };
  }
  const before = await snapshot();
  const plans = planMigration(before.profiles,before.members);
  console.log(JSON.stringify({ project:PROJECT,operator:ACCOUNT,profiles:before.profiles.length,members:before.members.length,pairsToMigrate:plans.length,apply:args.includes('--apply') }));
  if (!args.includes('--apply') || plans.length === 0) return;
  // Original documents stay in the user's local temp directory, outside the repository.
  const directory = path.join(process.env.LOCALAPPDATA || require('node:os').tmpdir(),'Temp','opencode');
  fs.mkdirSync(directory,{ recursive:true });
  const backup = path.join(directory,`bloodbag-years-${crypto.randomUUID()}.local.json`);
  fs.writeFileSync(backup,JSON.stringify({ project:PROJECT,createdAt:new Date().toISOString(),...before },null,2),{ flag:'wx',mode:0o600 });
  console.log(`Local backup: ${backup}`);
  let completed = 0;
  try {
    for (const plan of plans) {
      await store.post(`/v1/${base}:commit`,plan,{ skipLog:{ reqBody:true,resBody:true } });
      completed++;
    }
  } catch (error) {
    console.error(`${completed}/${plans.length} pairs migrated. Safe to rerun after resolving concurrent edits; do not restore counters from a stale backup.`);
    throw error;
  }
  const after = await snapshot();
  if (planMigration(after.profiles,after.members).length) throw Error('Post-migration verification found remaining legacy documents; rerun before deploying strict rules.');
  console.log(JSON.stringify({ migratedPairs:completed,verified:true }));
}

module.exports = { planMigration };
if (require.main === module) main().catch(error => { console.error(error.message);process.exitCode=1; });
