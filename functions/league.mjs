export async function refreshTeam(db, yearKey) {
  const team = db.collection("leagueTeams").doc(yearKey);
  await db.runTransaction(async (tx) => {
    const previous = await tx.get(team);
    const members = await tx.get(db.collection("members").where("yearKey", "==", yearKey));
    if (members.empty) {
      if (previous.exists) tx.delete(team);
      return;
    }
    const { degreeId, year } = members.docs[0].data();
    const points = members.docs.reduce((total, member) => total + (member.get("points") ?? 0), 0);
    if (previous.get("degreeId") !== degreeId || previous.get("year") !== year || previous.get("points") !== points) {
      tx.set(team, { degreeId, year, points });
    }
  });
}
