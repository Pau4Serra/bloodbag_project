import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createRequire } from 'node:module';
const { planMigration } = createRequire(import.meta.url)('../../tools/firestore-year-migration.cjs');
const string = stringValue => ({ stringValue });
const integer = value => ({ integerValue:String(value) });
function pair(uid = 'alice', group = 'A') {
  const document = (collection, fields) => ({ name:`projects/demo-bloodbag/databases/(default)/documents/${collection}/${uid}`,updateTime:'2026-11-19T10:00:00Z',fields });
  return [document('profiles',{ name:string(uid),degreeId:string('info'),year:integer(4),group:string(group),classKey:string(`info-4-${group}`),createdAt:{ timestampValue:'2026-11-01T10:00:00Z' } }),
    document('members',{ degreeId:string('info'),classKey:string(`info-4-${group}`),points:integer(315),donationCount:integer(2),lastClaimId:string('a'.repeat(64)),updatedAt:{ timestampValue:'2026-11-18T10:00:00Z' } })];
}
function apply(document, write) {
  assert.equal(write.currentDocument.updateTime,document.updateTime);
  const fields = structuredClone(document.fields);
  for (const field of write.updateMask.fieldPaths) {
    if (write.update.fields[field]) fields[field]=write.update.fields[field];
    else delete fields[field];
  }
  return { ...document,fields };
}
test('migration joins A/B in the same year, preserves all other fields, and is idempotent',() => {
  const [pa,ma]=pair(), [pb,mb]=pair('bob','B');
  const original=structuredClone([pa,pb,ma,mb]);
  const plans=planMigration([pa,pb],[ma,mb]);
  assert.equal(plans.length,2);
  const converted=plans.flatMap((p,i)=>[apply([pa,pb][i],p.writes[0]),apply([ma,mb][i],p.writes[1])]);
  assert.ok(converted.every(d=>d.fields.yearKey.stringValue==='info-4' && d.fields.year.integerValue==='4'));
  for (const [index,document] of converted.entries()) {
    assert.equal('group' in document.fields,false);
    assert.equal('classKey' in document.fields,false);
    const before = index < 2 ? [pa,ma][index] : [pb,mb][index-2];
    for (const [key,value] of Object.entries(before.fields)) {
      if (!['group','classKey','year','yearKey'].includes(key)) assert.deepEqual(document.fields[key],value);
    }
  }
  assert.deepEqual([pa,pb,ma,mb],original);
  assert.deepEqual(planMigration([converted[0],converted[2]],[converted[1],converted[3]]),[]);
});
test('migration rejects orphans, inconsistent years or degrees and malformed legacy keys before writing',() => {
  const [p,m]=pair();
  assert.throws(()=>planMigration([p],[]),/Unpaired/);
  for (const patch of [{ degreeId:string('inf') },{ year:integer(3) },{ yearKey:string('info-3') },{ classKey:string('info-4-C') }]) {
    assert.throws(()=>planMigration([p],[{ ...m,fields:{ ...m.fields,...patch } }]));
  }
  assert.throws(()=>planMigration([{ ...p,fields:{ ...p.fields,year:integer(5) } }],[m]));
  assert.throws(()=>planMigration([p],[{ ...m,updateTime:undefined }]),/precondition/);
});
test('migration handles no students and already converted documents with no writes',() => {
  assert.deepEqual(planMigration([],[]),[]);
  const [p,m]=pair();
  const plan=planMigration([p],[m])[0];
  assert.deepEqual(planMigration([apply(p,plan.writes[0])],[apply(m,plan.writes[1])]),[]);
});
