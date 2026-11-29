import { zipSync, strToU8 } from "fflate";
import { HttpsError } from "firebase-functions/v2/https";

const tables = [
  ["perfils", "profiles", ["name", "email", "degreeId", "year", "yearKey", "createdAt"]],
  ["graus", "degrees", ["name", "enrolled"]],
  ["campanyes", "campaigns", ["title", "location", "startAt", "endAt", "slots", "published"]],
  ["reserves_actuals", "reservations", ["campaignId", "slot", "status", "updatedAt"]],
  ["punts", "members", ["degreeId", "year", "yearKey", "points", "donationCount", "referralPoints", "updatedAt"]],
  ["donacions", "donations", ["campaignId", "points", "createdAt"], true],
  ["referits", "referrals", ["inviterUid", "points", "createdAt"], true],
];

const maxRows = 25_000;

function csvValue(value) {
  if (value == null) return '""';
  let text = value?.toDate ? value.toDate().toISOString() : Array.isArray(value) ? value.join(", ") : String(value);
  // Prevent formulas from being evaluated when externally supplied text is opened in a spreadsheet.
  if (typeof value === "string" && /^(?:\s*[=+\-@]|[\t\r\n])/.test(text)) text = "'" + text;
  return '"' + text.replaceAll('"', '""') + '"';
}

export function csv(rows) {
  return "\uFEFF" + rows.map(row => row.map(csvValue).join(",")).join("\r\n") + "\r\n";
}

export async function campaignExport(db, scope) {
  const data = await db.runTransaction(async tx => {
    const result = new Map();
    let remaining = maxRows;
    for (const [name, path, , nested] of tables) {
      if (scope === "summary" && !["campanyes", "reserves_actuals", "donacions", "referits"].includes(name)) continue;
      const query = nested ? db.collectionGroup(path) : db.collection(path);
      const rows = await tx.get(query.limit(remaining + 1));
      if (rows.size > remaining) throw new HttpsError("resource-exhausted", "L'exportació supera el límit del panell.");
      remaining -= rows.size;
      result.set(name, rows.docs);
    }
    return result;
  }, { readOnly: true });

  if (scope === "summary") {
    const counts = new Map(data.get("campanyes").map(doc => [doc.id, [doc.id, doc.get("title"), 0, 0, 0, 0, 0, 0]]));
    for (const row of data.get("reserves_actuals")) {
      const count = counts.get(row.get("campaignId"));
      const col = { reserved: 2, attended: 3, cancelled: 4 }[row.get("status")];
      if (count && Number.isInteger(col)) count[col]++;
    }
    for (const row of data.get("donacions")) {
      const count = counts.get(row.id);
      if (count) { count[5]++; count[6] += row.get("points") ?? 0; }
    }
    for (const row of data.get("referits")) {
      const count = counts.get(row.ref.parent.parent.id);
      if (count) count[7] += row.get("points") ?? 0;
    }
    return Buffer.from(csv([
      ["campanya", "titol", "reserves_actives", "reserves_ateses", "reserves_cancel_lades", "donacions_validades", "punts_donacio", "punts_referits"],
      ...counts.values(),
    ]));
  }
  const files = {};
  for (const [name, , fields, nested] of tables) {
    const ids = name === "referits" ? ["convidatUid", "campaignId"] : name === "donacions" ? ["uid"] : ["id"];
    const rows = data.get(name).map(doc => {
      const leading = name === "referits" ? [doc.id, doc.ref.parent.parent.id] : nested ? [doc.ref.parent.parent.id] : [doc.id];
      return [...leading, ...fields.map(field => doc.get(field))];
    });
    files[name + ".csv"] = strToU8(csv([[...ids, ...fields], ...rows]));
  }
  return Buffer.from(zipSync(files, { level: 6 }));
}
