import { test } from "node:test";
import assert from "node:assert/strict";
import { decryptExport, encryptExport } from "../export-crypto.mjs";

test("encrypted backups decrypt exactly and never reuse the same ciphertext", async () => {
  const archive = Buffer.from("PK fake archive bytes");
  const passphrase = "frase llarga de prova";
  const encrypted = await encryptExport(archive, passphrase);
  assert.deepEqual(await decryptExport(encrypted, passphrase), archive);
  assert.notDeepEqual(await encryptExport(archive, passphrase), encrypted);
  assert.equal(encrypted.includes(archive), false);
});

test("incorrect passphrases and modified backups fail authentication", async () => {
  const passphrase = "frase llarga de prova";
  const encrypted = await encryptExport(Buffer.from("original"), passphrase);
  await assert.rejects(decryptExport(encrypted, "una frase incorrecta"));
  encrypted[encrypted.length - 1] ^= 1;
  await assert.rejects(decryptExport(encrypted, passphrase));
});
