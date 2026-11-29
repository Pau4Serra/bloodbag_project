import { before, after, beforeEach, describe, test } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { collection, doc, getDoc, getDocs, setDoc, updateDoc, deleteDoc, serverTimestamp, Timestamp } from 'firebase/firestore';

for (const rulesFile of ['firestore.rules', 'firestore.spark-compat.rules']) {
  describe(rulesFile, () => {
    let env;
    before(async () => {
      const rules = await readFile(new URL(`../../firebase/${rulesFile}`, import.meta.url), 'utf8');
      const fragment = (await readFile(new URL('../../firebase/export-audit.rules', import.meta.url), 'utf8')).trim();
      assert.ok(rules.replaceAll('\r\n', '\n').includes(fragment.replaceAll('\r\n', '\n')), 'Audit policies must stay identical in both rulesets');
      env = await initializeTestEnvironment({ projectId: 'demo-bloodbag', firestore: { host: '127.0.0.1', port: 8080, rules } });
    });
    beforeEach(() => env.clearFirestore());
    after(() => env.cleanup());
    const claims = (extra = {}) => ({ email: 'admin@example.test', email_verified: true, admin: true,
      auth_time: Math.floor(Date.now() / 1000), ...extra });
    const admin = (extra = {}) => env.authenticatedContext('operator', claims(extra)).firestore();
    const receipt = (scope = 'summary', extra = {}) => ({ uid: 'operator', scope, createdAt: serverTimestamp(), ...extra });

    test('only a verified administrator can create a strictly shaped audit under their own UID', async () => {
      await assertSucceeds(setDoc(doc(admin(), 'exportAudits', 'valid'), receipt()));
      for (const invalid of [{ admin: false }, { email_verified: false }]) {
        await assertFails(setDoc(doc(admin(invalid), 'exportAudits', 'invalid'), receipt()));
      }
      const student = env.authenticatedContext('alice', { email: 'alice@edu.tecnocampus.cat', email_verified: true }).firestore();
      await assertFails(setDoc(doc(student, 'exportAudits', 'student'), receipt('summary', { uid: 'alice' })));
      await assertFails(setDoc(doc(env.unauthenticatedContext().firestore(), 'exportAudits', 'anonymous'), receipt()));
      await assertFails(setDoc(doc(admin(), 'exportAudits', 'forged'), receipt('summary', { uid: 'someone-else' })));
      await assertFails(setDoc(doc(admin(), 'exportAudits', 'unknown'), receipt('unknown')));
      await assertFails(setDoc(doc(admin(), 'exportAudits', 'personal-data'), receipt('summary', { email: 'excluded@example.test' })));
      await assertFails(setDoc(doc(admin(), 'exportAudits', 'wrong-date'), receipt('summary', { createdAt: Timestamp.fromMillis(1) })));
    });

    test('complete export requires recent authentication and audits cannot be read, replaced or deleted', async () => {
      await assertSucceeds(setDoc(doc(admin(), 'exportAudits', 'complete'), receipt('complete')));
      await assertFails(setDoc(doc(admin({ auth_time: Math.floor(Date.now() / 1000) - 600 }), 'exportAudits', 'stale'), receipt('complete')));
      await assertFails(setDoc(doc(admin({ auth_time: Math.floor(Date.now() / 1000) + 600 }), 'exportAudits', 'future'), receipt('complete')));
      await assertFails(getDocs(collection(admin(), 'exportAudits')));
      await assertFails(getDoc(doc(admin(), 'exportAudits', 'complete')));
      await assertFails(updateDoc(doc(admin(), 'exportAudits', 'complete'), { scope: 'summary' }));
      await assertFails(deleteDoc(doc(admin(), 'exportAudits', 'complete')));
    });

    test('administrator can read every export source while student profiles and receipts remain private', async () => {
      await env.withSecurityRulesDisabled(async context => {
        for (const path of ['profiles/alice', 'degrees/info', 'members/alice', 'campaigns/campus',
          'reservations/alice', 'profiles/alice/donations/campus', 'campaigns/campus/referrals/bob']) {
          await setDoc(doc(context.firestore(), path), { fixture: true });
        }
      });
      for (const path of ['profiles', 'degrees', 'members', 'campaigns', 'reservations', 'profiles/alice/donations', 'campaigns/campus/referrals']) {
        await assertSucceeds(getDocs(collection(admin(), path)));
      }
      const other = env.authenticatedContext('other', { email: 'other@edu.tecnocampus.cat', email_verified: true }).firestore();
      await assertFails(getDocs(collection(other, 'profiles')));
      await assertFails(getDocs(collection(other, 'profiles/alice/donations')));
      await assertFails(getDocs(collection(other, 'campaigns/campus/referrals')));
    });
  });
}
