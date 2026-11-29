import { readFile, writeFile } from "node:fs/promises";
import { Writable } from "node:stream";
import { createInterface } from "node:readline/promises";
import { decryptExport } from "../functions/export-crypto.mjs";

const [input, output] = process.argv.slice(2);
if (process.argv.length !== 4 || !input.endsWith(".bloodbag") || !output.endsWith(".zip") || !process.stdin.isTTY) {
  console.error("Ús: node tools/open-bloodbag-export.mjs fitxer.bloodbag fitxer.zip");
  process.exitCode = 1;
} else {
  // Render the prompt separately and mute readline's input echo.
  process.stderr.write("Frase de pas: ");
  const muted = new Writable({ write(_chunk, _encoding, done) { done(); } });
  const terminal = createInterface({ input: process.stdin, output: muted, terminal: true });
  let passphrase;
  try { passphrase = await terminal.question(""); }
  finally { terminal.close(); process.stderr.write("\n"); }
  try {
    const content = await readFile(input);
    const archive = await decryptExport(content, passphrase);
    try {
      await writeFile(output, archive, { flag: "wx", mode: 0o600 });
      console.log("ZIP desat.");
    } finally {
      archive.fill(0);
    }
  } catch (error) {
    console.error(error.code === "EEXIST" ? "El fitxer de sortida ja existeix."
      : error.code === "ENOENT" ? "Comprova el fitxer d'entrada i la carpeta de sortida."
        : "No s'ha pogut obrir l'exportació. Comprova la frase de pas i el fitxer.");
    process.exitCode = 1;
  }
}
