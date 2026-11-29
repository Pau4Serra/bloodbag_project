import assert from "node:assert/strict";
import { test } from "node:test";
import { publishDemoCampaign } from "../integration/demo-campaign.mjs";

const campaign = {
  title: "Campanya de prova BLOODBAG",
  location: "TecnoCampus",
  startAt: new Date(Date.now() + 86_400_000),
  endAt: new Date(Date.now() + 93_600_000),
  slots: ["10:00", "10:30"],
};
const options = {
  authHost: "127.0.0.1:9099", firestoreHost: "127.0.0.1:8080",
  adminEmail: "admin@example.test", studentEmail: "student@example.test", password: "demo only", campaign,
};

test("publishes with the administrator token and checks visibility with the student token", async () => {
  const calls = [];
  let fields;
  const fetchRequest = async (url, { method, body, headers }) => {
    const input = JSON.parse(body);
    calls.push({ url, method, input, headers });
    if (url.includes("signInWithPassword")) return Response.json({ idToken: input.email });
    if (method === "PATCH") {
      fields = input.fields;
      return Response.json({ fields });
    }
    return Response.json([{ document: { name: "projects/demo-bloodbag/databases/(default)/documents/campaigns/bloodbag-demo-campus", fields } }]);
  };
  assert.equal(await publishDemoCampaign({ ...options, fetchRequest }), "bloodbag-demo-campus");
  assert.deepEqual(calls.map(({ method }) => method), ["POST", "PATCH", "POST", "POST"]);
  assert.equal(calls[1].headers.Authorization, `Bearer ${options.adminEmail}`);
  assert.equal(calls[3].headers.Authorization, `Bearer ${options.studentEmail}`);
  assert.equal(calls[3].input.structuredQuery.where.fieldFilter.field.fieldPath, "published");
  assert.deepEqual(fields.published, { booleanValue: true });
});

test("rejects nonlocal destinations before any request", async () => {
  await assert.rejects(publishDemoCampaign({
    ...options,
    firestoreHost: "firestore.googleapis.com:443",
    fetchRequest: () => assert.fail("Production must never be contacted by the demo"),
  }), /emuladors locals/);
});
