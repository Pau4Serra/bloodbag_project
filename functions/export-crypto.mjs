import { createCipheriv, createDecipheriv, randomBytes, scrypt, pbkdf2 } from "node:crypto";
import { promisify } from "node:util";

const deriveKey = promisify(scrypt);
const derivePortableKey = promisify(pbkdf2);
const magic = Buffer.from("BLOODBAG1");
const saltLength = 16;
const nonceLength = 12;
const tagLength = 16;
const headerLength = magic.length + saltLength + nonceLength;
const options = { N: 32768, r: 8, p: 3, maxmem: 64 * 1024 * 1024 };

export async function encryptExport(archive, passphrase) {
  const salt = randomBytes(saltLength);
  const nonce = randomBytes(nonceLength);
  const header = Buffer.concat([magic, salt, nonce]);
  const key = await deriveKey(passphrase, salt, 32, options);
  try {
    const cipher = createCipheriv("aes-256-gcm", key, nonce);
    cipher.setAAD(header);
    const body = Buffer.concat([cipher.update(archive), cipher.final()]);
    return Buffer.concat([header, cipher.getAuthTag(), body]);
  } finally {
    key.fill(0);
  }
}

export async function decryptExport(file, passphrase) {
  const version = file.subarray(0, magic.length).toString("ascii");
  if (file.length <= headerLength + tagLength || !["BLOODBAG1", "BLOODBAG2"].includes(version)) {
    throw new Error("El fitxer no és una exportació BLOODBAG compatible.");
  }
  const header = file.subarray(0, headerLength);
  const salt = header.subarray(magic.length, magic.length + saltLength);
  const nonce = header.subarray(magic.length + saltLength);
  const key = version === "BLOODBAG2"
    ? await derivePortableKey(passphrase, salt, 600000, 32, "sha256")
    : await deriveKey(passphrase, salt, 32, options);
  try {
    const cipher = createDecipheriv("aes-256-gcm", key, nonce);
    cipher.setAAD(header);
    cipher.setAuthTag(file.subarray(headerLength, headerLength + tagLength));
    return Buffer.concat([cipher.update(file.subarray(headerLength + tagLength)), cipher.final()]);
  } finally {
    key.fill(0);
  }
}
