import { initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";
import { refreshTeam } from "./league.mjs";

const projectId = process.argv[2];
if (!projectId || !/^[a-z][a-z0-9-]{4,29}$/.test(projectId) || process.argv.length !== 3) {
  throw new Error("Ús: node functions/rebuild-league.mjs PROJECT_ID");
}

initializeApp({ projectId });
const db = getFirestore();
const [members, teams] = await Promise.all([
  db.collection("members").select("yearKey").get(),
  db.collection("leagueTeams").select().get(),
]);
const keys = new Set([
  ...teams.docs.map(doc => doc.id),
  ...members.docs.map(doc => doc.get("yearKey")).filter(Boolean),
]);
for (const key of keys) await refreshTeam(db, key);
console.log(`Equips actualitzats a ${projectId}: ${keys.size}`);
