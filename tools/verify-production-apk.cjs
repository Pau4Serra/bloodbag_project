// Inspect the APK itself, not just source files, for accidentally packaged alternate environments.
const fs = require('node:fs');
const zlib = require('node:zlib');
const assert = require('node:assert/strict');

function entries(buffer) {
  let end = buffer.length - 22;
  const limit = Math.max(0, buffer.length - 65557);
  while (end >= limit && buffer.readUInt32LE(end) !== 0x06054b50) end--;
  assert.ok(end >= limit, 'Invalid ZIP directory');
  const count = buffer.readUInt16LE(end + 10), result = [];
  let offset = buffer.readUInt32LE(end + 16);
  for (let i = 0; i < count; i++) {
    assert.equal(buffer.readUInt32LE(offset), 0x02014b50);
    const nameLength = buffer.readUInt16LE(offset + 28);
    const name = buffer.toString('utf8', offset + 46, offset + 46 + nameLength);
    const method = buffer.readUInt16LE(offset + 10), size = buffer.readUInt32LE(offset + 20);
    const local = buffer.readUInt32LE(offset + 42);
    result.push({ name, read() {
      assert.equal(buffer.readUInt32LE(local), 0x04034b50);
      const start = local + 30 + buffer.readUInt16LE(local + 26) + buffer.readUInt16LE(local + 28);
      const bytes = buffer.subarray(start, start + size);
      assert.ok(method === 0 || method === 8, 'Unsupported ZIP compression');
      return method === 0 ? bytes : zlib.inflateRawSync(bytes);
    } });
    offset += 46 + nameLength + buffer.readUInt16LE(offset + 30) + buffer.readUInt16LE(offset + 32);
  }
  return result;
}

const file = process.argv[2] || 'app/build/outputs/apk/debug/app-debug.apk';
const zip = entries(fs.readFileSync(file));
const dex = zip.filter(e => /^classes\d*\.dex$/.test(e.name));
assert.ok(dex.length, 'No DEX files found');
const content = Buffer.concat(dex.map(e => e.read())).toString('utf8');
const forbidden = [
  'Lcat/tecnocampus/bloodbag/domain/DemoEngine;',
  'Lcat/tecnocampus/bloodbag/data/DemoRepository;',
  'Lcat/tecnocampus/bloodbag/data/LocalStore;',
  'Lcat/tecnocampus/bloodbag/ui/DemoAppKt;',
  'demo-bloodbag', 'bloodbag-emulator', 'fake-api-key', 'DEMO-2026',
  'demo-student', 'demo-donation', 'cat.tecnocampus.bloodbag.integration',
  'PERFIL FICTICI', 'Simula la lectura', 'Obre la demostració',
  'Landroidx/compose/ui/test/EmptyActivity;'
];
for (const marker of forbidden) assert.ok(!content.includes(marker), `Forbidden APK content: ${marker}`);
// Release optimization can shorten resource file paths while retaining the resource entry name.
const resources = zip.find(e => e.name === 'resources.arsc')?.read();
assert.ok(zip.some(e => e.name.endsWith('/banc_de_sang.png')) ||
  resources?.toString('utf8').includes('banc_de_sang') || resources?.toString('utf16le').includes('banc_de_sang'), 'Blood bank logo is missing');
console.log(JSON.stringify({ apk:file, dexFiles:dex.length, noAlternateModes:true, noEmulatorConfiguration:true, bloodBankLogo:true }));
