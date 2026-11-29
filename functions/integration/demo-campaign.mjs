export async function publishDemoCampaign({
  authHost, firestoreHost, adminEmail, studentEmail, password, campaign, fetchRequest = fetch,
}) {
  const loopback = /^(127\.0\.0\.1|localhost):[1-9]\d*$/;
  if (!loopback.test(authHost ?? "") || !loopback.test(firestoreHost ?? "")) {
    throw new Error("La publicació de demostració requereix emuladors locals.");
  }
  const ID = "bloodbag-demo-campus";
  const base = `http://${firestoreHost}/v1/projects/demo-bloodbag/databases/(default)/documents`;
  const signInUrl = `http://${authHost}/identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=fake-api-key`;

  async function request(url, method, body, token) {
    const headers = { "Content-Type": "application/json" };
    if (token) headers.Authorization = `Bearer ${token}`;
    const response = await fetchRequest(url, {
      method, headers, body: JSON.stringify(body), redirect: "error", signal: AbortSignal.timeout(15_000),
    });
    if (!response.ok) throw new Error(`L'emulador ha rebutjat ${method} (${response.status}).`);
    return response.json();
  }

  async function signIn(email) {
    const result = await request(signInUrl, "POST", { email, password, returnSecureToken: true });
    if (!result.idToken) throw new Error("Authentication no ha retornat el token del compte de prova.");
    return result.idToken;
  }

  const adminToken = await signIn(adminEmail);
  await request(`${base}/campaigns/${ID}`, "PATCH", {
    fields: {
      title: { stringValue: campaign.title },
      location: { stringValue: campaign.location },
      published: { booleanValue: true },
      startAt: { timestampValue: campaign.startAt.toISOString() },
      endAt: { timestampValue: campaign.endAt.toISOString() },
      slots: { arrayValue: { values: campaign.slots.map(stringValue => ({ stringValue })) } },
    },
  }, adminToken);

  const studentToken = await signIn(studentEmail);
  const rows = await request(`${base}:runQuery`, "POST", {
    structuredQuery: {
      from: [{ collectionId: "campaigns" }],
      where: { fieldFilter: { field: { fieldPath: "published" }, op: "EQUAL", value: { booleanValue: true } } },
    },
  }, studentToken);
  const document = rows.map(row => row.document).find(item => item?.name.endsWith(`/campaigns/${ID}`));
  if (document?.fields?.title?.stringValue !== campaign.title ||
      !(Date.parse(document?.fields?.endAt?.timestampValue) > Date.now())) {
    throw new Error("La campanya no apareix com a publicada i vigent per a l'estudiant de prova.");
  }
  return ID;
}
