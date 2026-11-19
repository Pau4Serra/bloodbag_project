// Uses the Firebase CLI's existing OAuth session. Never prints or exports tokens.
// No service-account key is needed. The allowed project and operator are explicit.
const path = require('node:path');
const fs = require('node:fs');
const crypto = require('node:crypto');
const PROJECT = 'bloodbag-project';
const ACCOUNT = 'nsarinenav@edu.tecnocampus.cat';
const candidates = [process.env.FIREBASE_TOOLS_DIR, path.join(__dirname, '../backend/node_modules/firebase-tools'), process.env.APPDATA && path.join(process.env.APPDATA, 'npm/node_modules/firebase-tools'), '/usr/local/lib/node_modules/firebase-tools'].filter(Boolean);
const cli = candidates.find(p => fs.existsSync(path.join(p, 'lib/auth.js')));
if (!cli) throw new Error('Instal·la firebase-tools o defineix FIREBASE_TOOLS_DIR.');
const auth = require(path.join(cli, 'lib/auth.js'));
const { requireAuth } = require(path.join(cli, 'lib/requireAuth.js'));
const { Client } = require(path.join(cli, 'lib/apiv2.js'));
const options = { project: PROJECT, projectId: PROJECT, projectRoot: path.resolve(__dirname, '..'), nonInteractive: true };

async function client(origin) {
  auth.setActiveAccount(options, auth.selectAccount(ACCOUNT, options.projectRoot));
  const operator = await requireAuth(options);
  if (operator !== ACCOUNT) throw new Error('Compte Firebase incorrecte.');
  return new Client({ urlPrefix: origin, auth: true });
}
function fields(data) {
  return Object.fromEntries(Object.entries(data).map(([k,v]) => [k,
    v instanceof Date ? { timestampValue: v.toISOString() } :
    typeof v === 'number' ? { integerValue: String(v) } :
    typeof v === 'boolean' ? { booleanValue: v } :
    Array.isArray(v) ? { arrayValue: { values: v.map(x => ({ stringValue: x })) } } : { stringValue: v }
  ]));
}
async function main() {
  const command = process.argv[2] || 'status';
  const identity = await client('https://identitytoolkit.googleapis.com');
  if (command === 'provision-admin' || command === 'check-admin') {
    const email = '2001pauserra@gmail.com';
    const lookup = async () => (await identity.post(`/v1/projects/${PROJECT}/accounts:lookup`,{ email:[email] },{ skipLog:{ reqBody:true,resBody:true } })).body.users?.[0];
    let user = await lookup();
    if (command === 'check-admin') {
      if (!user || JSON.parse(user.customAttributes || '{}').admin !== true) throw new Error('Rol d’administració pendent.');
      console.log(JSON.stringify({ project:PROJECT,operator:ACCOUNT,email,admin:true,emailVerified:user.emailVerified === true },null,2));
      return;
    }
    const created = !user;
    if (!user) {
      // An unguessable bootstrap password is never printed or persisted. The owner sets their own.
      await identity.post('/v1/accounts:signUp',{ targetProjectId:PROJECT,email,password:crypto.randomBytes(32).toString('base64url'),
        displayName:'Pau Serra · Administració Bloodbag',emailVerified:false },{ skipLog:{ reqBody:true,resBody:true } });
      user = await lookup();
    }
    if (!user?.localId) throw new Error('No s’ha pogut crear el compte d’administració.');
    const claims = { ...JSON.parse(user.customAttributes || '{}'),admin:true };
    await identity.post(`/v1/projects/${PROJECT}/accounts:update`,{ localId:user.localId,customAttributes:JSON.stringify(claims) },{ skipLog:{ reqBody:true,resBody:true } });
    const links = [];
    for (const requestType of (user.emailVerified ? ['PASSWORD_RESET'] : ['PASSWORD_RESET','VERIFY_EMAIL'])) {
      const response = await identity.post(`/v1/projects/${PROJECT}/accounts:sendOobCode`,{ email,requestType,returnOobLink:true },{ skipLog:{ reqBody:true,resBody:true } });
      if (!response.body.oobLink) throw new Error('No s’ha generat l’enllaç d’activació.');
      links.push([requestType === 'PASSWORD_RESET' ? '1. Defineix la teva contrasenya de Bloodbag' : '2. Verifica el correu del compte',response.body.oobLink]);
    }
    const escape = s => s.replaceAll('&','&amp;').replaceAll('"','&quot;').replaceAll('<','&lt;');
    const output = path.join(__dirname,'../output/activa-admin.local.html');
    fs.mkdirSync(path.dirname(output),{ recursive:true });
    fs.writeFileSync(output,`<!doctype html><html lang="ca"><meta charset="utf-8"><title>Activa l’administració Bloodbag</title><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{font:18px system-ui;max-width:650px;margin:60px auto;padding:24px;color:#1f1e21}a{display:block;padding:20px;background:#f5af03;color:#1f1e21;margin:16px 0;border-radius:8px}small{color:#626166}</style><h1>Activa el teu compte Bloodbag</h1><p>${email}</p>${links.map(([label,url])=>`<a href="${escape(url)}" rel="noreferrer">${label}</a>`).join('')}<p>Després, obre l’app, prem «Entra amb el teu compte» i utilitza aquest correu i la teva contrasenya de Bloodbag.</p><small>Fitxer privat i temporal, exclòs de Git. Els enllaços són personals i caduquen. No s’ha enviat cap correu automàtic. Si caduquen, utilitza «He oblidat la contrasenya» i la verificació del correu dins de l’app.</small></html>`,{ encoding:'utf8',mode:0o600 });
    console.log(JSON.stringify({ project:PROJECT,operator:ACCOUNT,email,admin:true,created,activationFile:output,noEmailSent:true },null,2));
    return;
  }
  if (command === 'enable-apis') {
    const usage = await client('https://serviceusage.googleapis.com');
    for (const api of ['firestore.googleapis.com', 'firebaserules.googleapis.com', 'identitytoolkit.googleapis.com']) {
      const state = await usage.get(`/v1/projects/${PROJECT}/services/${api}`, { skipLog: { resBody: true } });
      if (state.body.state !== 'ENABLED') await usage.post(`/v1/projects/${PROJECT}/services/${api}:enable`, {}, { skipLog: { resBody: true } });
      console.log(`API preparada: ${api}`);
    }
    return;
  }
  if (command === 'seed') {
    const store = await client('https://firestore.googleapis.com');
    const base = `projects/${PROJECT}/databases/(default)/documents`;
    const definitions = [
      ['inf','Infermeria'], ['info','Enginyeria Informàtica'], ['ade','Administració i Direcció d’Empreses'],
      ['mkt','Màrqueting i Comunitats Digitals'], ['cafe','Ciències de l’Activitat Física i de l’Esport'], ['av','Mitjans Audiovisuals']
    ];
    // Create-only preconditions prevent overwriting a census entered by an administrator.
    for (const [id,name] of definitions) {
      try {
        await store.post(`/v1/${base}:commit`, { writes: [{ update: { name: `${base}/degrees/${id}`, fields: fields({ name, enrolled: 0 }) }, currentDocument: { exists: false } }] });
        console.log(`Grau creat, cens pendent: ${id}`);
      } catch (e) { if (e.status === 409 || e.message?.includes('already exists')) console.log(`Grau existent conservat: ${id}`); else throw e; }
    }
    return;
  }
  if (command === 'issue-code') {
    const [uid, campaignId, amount] = process.argv.slice(3);
    const points = Number(amount);
    if (!uid || !/^[A-Za-z0-9_-]{1,128}$/.test(uid) || !/^[A-Za-z0-9_-]{1,128}$/.test(campaignId || '') || ![100,115,150,165].includes(points)) throw new Error('Ús: issue-code UID CAMPANYA PUNTS (100, 115, 150 o 165).');
    const store = await client('https://firestore.googleapis.com');
    const base = `projects/${PROJECT}/databases/(default)/documents`;
    await store.get(`/v1/${base}/profiles/${uid}`, { skipLog: { resBody: true } });
    await store.get(`/v1/${base}/campaigns/${campaignId}`, { skipLog: { resBody: true } });
    const raw = crypto.randomBytes(16).toString('hex').toUpperCase();
    const id = crypto.createHash('sha256').update(raw).digest('hex');
    await store.post(`/v1/${base}:commit`, { writes: [{ update: { name: `${base}/donationCodes/${id}`, fields: fields({ uid, campaignId, points, status: 'issued', expiresAt: new Date(Date.now()+7*86400000) }) }, currentDocument: { exists: false } }] });
    // This is a single-use student code, not an administration credential. Deliver privately.
    console.log(`Codi per a l’estudiant indicat: ${raw}`);
    return;
  }
  if (command === 'audit') {
    const store = await client('https://firestore.googleapis.com');
    const database = await store.get(`/v1/projects/${PROJECT}/databases/(default)`);
    const rules = await client('https://firebaserules.googleapis.com');
    const release = await rules.get(`/v1/projects/${PROJECT}/releases/cloud.firestore`);
    const ruleset = await rules.get(`/v1/${release.body.rulesetName}`);
    const expected = fs.readFileSync(path.join(__dirname,'../firebase/firestore.rules'),'utf8').replace(/\r\n/g,'\n').trim();
    const deployed = ruleset.body.source.files.some(f => f.content.replace(/\r\n/g,'\n').trim() === expected);
    const config = await identity.get(`/admin/v2/projects/${PROJECT}/config`, { skipLog: { resBody: true } });
    const publicStore = new Client({ urlPrefix:'https://firestore.googleapis.com', auth:false });
    let anonymousDenied = false;
    try { await publicStore.get(`/v1/projects/${PROJECT}/databases/(default)/documents/degrees/info`); }
    catch (e) { if (e.status === 403 || e.status === 401 || e.message?.includes('PERMISSION_DENIED') || e.message?.includes('Missing or insufficient permissions')) anonymousDenied=true; else throw e; }
    if (!deployed || !anonymousDenied) throw new Error('La comprovació de les regles desplegades ha fallat.');
    console.log(JSON.stringify({ project:PROJECT, operator:ACCOUNT, location:database.body.locationId, edition:database.body.databaseEdition,
      freeTier:database.body.freeTier, emailPasswordEnabled:config.body.signIn?.email?.enabled === true,
      deployedRulesMatchLocal:deployed, anonymousReadDenied:anonymousDenied },null,2));
    return;
  }
  if (command !== 'status') throw new Error('Ordre desconeguda.');
  const config = await identity.get(`/admin/v2/projects/${PROJECT}/config`, { skipLog: { resBody: true } });
  console.log(JSON.stringify({ project: PROJECT, operator: ACCOUNT, emailPasswordEnabled: config.body.signIn?.email?.enabled === true, passwordRequired: config.body.signIn?.email?.passwordRequired === true }, null, 2));
}
module.exports = { PROJECT, ACCOUNT, client };
if (require.main === module) main().catch(e => { console.error(e.message || String(e)); process.exitCode = 1; });
