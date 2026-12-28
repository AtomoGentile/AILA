// Rotte vere su un D1 finto (test/d1shim.ts) con lo schema reale.
import { beforeEach, describe, expect, it, vi } from 'vitest';
import worker from '../src/index';
import { createD1 } from './d1shim';
import { anonymizePairs } from '../src/routes/preferences';
import { normalizeTitle } from '../src/routes/calendar';
import { isDeadToken } from '../src/services/fcm';
import { italianToday, upsertAnalysis } from '../src/services/summarizer';
import type { Env } from '../src/types';
import { POLL_RULES } from '../src/services/pollAssignments';

// Le notifiche si registrano invece di partire: servono a controllare chi viene avvisato.
const notified = vi.hoisted(() => [] as { userIds: string[]; title: string; data?: Record<string, string> }[]);
vi.mock('../src/services/fcm', async (importOriginal) => ({
  ...(await importOriginal<typeof import('../src/services/fcm')>()),
  notifyUser: async (_env: unknown, userId: string, title: string, _body: string, data?: Record<string, string>) => {
    notified.push({ userIds: [userId], title, data });
  },
  notifyUsers: async (_env: unknown, userIds: string[], title: string, _body: string, data?: Record<string, string>) => {
    notified.push({ userIds, title, data });
  },
  notifyUser: async (_env: unknown, userId: string, title: string, _body: string, data?: Record<string, string>) => {
    notified.push({ userIds: [userId], title, data });
  },
}));

const ctx = { waitUntil() {}, passThroughOnException() {} } as never;
let env: Env;

beforeEach(() => {
  const { d1 } = createD1();
  env = { DB: d1, JWT_SECRET: 'test-secret', ADMIN_SECRET: ADMIN } as unknown as Env;
  notified.length = 0;
});

const ADMIN = 'admin-secret-di-prova-1234';

/** Nuovo codice Rappresentante per la classe, emesso dalla rotta di amministrazione. */
async function repCode(classLabel = '3 B', ttlDays?: number): Promise<string> {
  const res = await call('POST', '/api/admin/representative-invites', { classLabel, ttlDays }, undefined, { 'X-Admin-Secret': ADMIN });
  expect(res.status).toBe(201);
  return res.json.codes[0].code;
}

/** Codice della classe del Rappresentante (serve a chi si registra dopo di lui). */
async function classCodeOf(repToken: string): Promise<string> {
  return (await call('GET', '/api/users/class-code', undefined, repToken)).json.code;
}

async function call(method: string, path: string, body?: unknown, token?: string, headers: Record<string, string> = {}) {
  const res = await worker.fetch(
    new Request(`https://api.test${path}`, {
      method,
      headers: {
        ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...headers,
      },
      body: body !== undefined ? JSON.stringify(body) : undefined,
    }),
    env,
    ctx
  );
  const json = (await res.json().catch(() => ({}))) as Record<string, any>;
  return { status: res.status, json };
}

function register(username: string, extra: Record<string, unknown> = {}) {
  return call('POST', '/api/auth/register', {
    firstName: 'Nome',
    lastName: username,
    username,
    password: 'password123',
    heightCm: 170,
    classLabel: '3 B',
    ...extra,
  });
}

describe('registrazione e codice classe', () => {
  it('chiede il codice solo dopo che il Rappresentante lo ha generato', async () => {
    expect((await register('primo')).status).toBe(201);
    // Nessun codice ancora: si entra come prima.
    expect((await register('secondo')).status).toBe(201);

    const rep = await register('rappresentante', { representativeCode: await repCode() });
    expect(rep.status).toBe(201);
    const code = await call('GET', '/api/users/class-code', undefined, rep.json.token);
    expect(code.status).toBe(200);
    expect(code.json.code).toMatch(/^[A-Z2-9]{6}$/);

    const without = await register('terzo');
    expect(without.status).toBe(403);
    expect(without.json.classCodeRequired).toBe(true);
    expect((await register('terzo', { classCode: 'ZZZZZZ' })).status).toBe(403);
    expect((await register('terzo', { classCode: code.json.code.toLowerCase() })).status).toBe(201);

    // Una classe nuova non chiede codici.
    expect((await register('altra', { classLabel: '5 A' })).status).toBe(201);
  });

  it('al massimo due Rappresentanti per classe', async () => {
    expect((await register('rep1', { representativeCode: await repCode() })).status).toBe(201);
    // Il secondo non deve chiedere il codice classe al primo: il suo codice vale gia' solo qui.
    expect((await register('rep2', { representativeCode: await repCode() })).status).toBe(201);
    expect((await register('rep3', { representativeCode: await repCode() })).status).toBe(409);
  });

  it('con un Rappresentante in classe il codice serve anche se lui non ha mai aperto la Scheda Classe', async () => {
    expect((await register('rep1', { representativeCode: await repCode() })).status).toBe(201);
    const stranger = await register('sconosciuto');
    expect(stranger.status).toBe(403);
    expect(stranger.json.classCodeRequired).toBe(true);
  });
});

describe('ore di lezione della classe', () => {
  const hoursOf = async (token: string) => (await call('GET', '/api/preferences/config', undefined, token)).json.lessonHours;

  it('la sceglie chi crea la classe; senza scelta sono 6', async () => {
    const five = await register('rep5', { classLabel: '2 A', lessonHours: 5, representativeCode: await repCode('2 A') });
    expect(five.status).toBe(201);
    expect(await hoursOf(five.json.token)).toBe(5);

    const dflt = await register('rep6', { classLabel: '2 B', representativeCode: await repCode('2 B') });
    expect(await hoursOf(dflt.json.token)).toBe(6);
  });

  it('chi si iscrive a una classe esistente non cambia le ore', async () => {
    const rep = await register('rep', { classLabel: '2 A', lessonHours: 5, representativeCode: await repCode('2 A') });
    const code = await classCodeOf(rep.json.token);
    const student = await register('studente', { classLabel: '2 A', lessonHours: 6, classCode: code });
    expect(student.status).toBe(201);
    expect(await hoursOf(student.json.token)).toBe(5);
  });

  it('rifiuta valori diversi da 5 e 6', async () => {
    expect((await register('ore_sette', { classLabel: '2 C', lessonHours: 7 })).status).toBe(400);
    expect((await register('ore_testo', { classLabel: '2 C', lessonHours: '5' })).status).toBe(400);
    expect((await register('ore_null', { classLabel: '2 C', lessonHours: null })).status).toBe(201);
  });

  it('il Rappresentante le cambia, lo studente no', async () => {
    const rep = await register('rep', { classLabel: '2 A', representativeCode: await repCode('2 A') });
    const code = await classCodeOf(rep.json.token);
    const student = await register('studente', { classLabel: '2 A', classCode: code });

    expect((await call('PUT', '/api/preferences/lesson-hours', { lessonHours: 5 }, rep.json.token)).status).toBe(200);
    expect(await hoursOf(student.json.token)).toBe(5);
    expect((await call('PUT', '/api/preferences/lesson-hours', { lessonHours: 4 }, rep.json.token)).status).toBe(400);
    expect((await call('PUT', '/api/preferences/lesson-hours', { lessonHours: 6 }, student.json.token)).status).toBe(403);
    expect(await hoursOf(rep.json.token)).toBe(5);
  });
});

describe('codici Rappresentante per classe e monouso', () => {
  it('un codice di un\'altra classe viene rifiutato', async () => {
    const other = await repCode('5 A');
    const res = await register('estraneo', { representativeCode: other });
    expect(res.status).toBe(400);
    expect(res.json.error).toMatch(/altra classe/);
    // Nella sua classe vale.
    expect((await register('estraneo', { representativeCode: other, classLabel: '5 A' })).status).toBe(201);
  });

  it('un codice gia\' usato viene rifiutato', async () => {
    const code = await repCode();
    const first = await register('rep1', { representativeCode: code });
    expect(first.status).toBe(201);
    expect(first.json.user.role).toBe('REPRESENTATIVE');
    const again = await register('rep2', { representativeCode: code });
    expect(again.status).toBe(400);
    expect(again.json.error).toMatch(/già usato/);
  });

  it('un codice scaduto viene rifiutato', async () => {
    const code = await repCode();
    await env.DB.prepare('UPDATE representative_invites SET expires_at = ?').bind(Math.floor(Date.now() / 1000) - 1).run();
    const res = await register('rep1', { representativeCode: code });
    expect(res.status).toBe(400);
    expect(res.json.error).toMatch(/scaduto/);
  });

  it('un codice inventato viene rifiutato, minuscole e trattini non contano', async () => {
    expect((await register('rep1', { representativeCode: 'AAAAA-AAAAA' })).status).toBe(400);
    const code = await repCode();
    const ok = await register('rep1', { representativeCode: ` ${code.toLowerCase().replace('-', ' ')} ` });
    expect(ok.status).toBe(201);
    expect(ok.json.user.role).toBe('REPRESENTATIVE');
  });

  it('se la registrazione fallisce il codice non si consuma', async () => {
    await register('preso', { classLabel: '5 A' });
    const code = await repCode();
    expect((await register('preso', { representativeCode: code })).status).toBe(409);
    expect((await register('libero', { representativeCode: code })).status).toBe(201);
  });

  it('solo con il segreto di amministrazione, mai con un token dell\'app', async () => {
    const rep = await register('rep1', { representativeCode: await repCode() });
    const issue = (headers: Record<string, string>, token?: string) =>
      call('POST', '/api/admin/representative-invites', { classLabel: '3 B' }, token, headers);
    expect((await issue({}, rep.json.token)).status).toBe(401);
    expect((await issue({ 'X-Admin-Secret': 'sbagliato' })).status).toBe(401);
    expect((await issue({ 'X-Admin-Secret': ADMIN })).status).toBe(201);
    expect((await call('POST', '/api/admin/representative-invites', { classLabel: '3 B', ttlDays: 90 }, undefined, { 'X-Admin-Secret': ADMIN })).status).toBe(400);

    env = { ...env, ADMIN_SECRET: undefined } as Env;
    const missing = await issue({ 'X-Admin-Secret': '' });
    expect(missing.status).toBe(503);
    expect(missing.json.error).toMatch(/non arriva/);
    env = { ...env, ADMIN_SECRET: 'corto' } as Env;
    const short = await issue({ 'X-Admin-Secret': 'corto' });
    expect(short.status).toBe(503);
    expect(short.json.error).toMatch(/troppo corto/);
  });

  it('count 2: due codici diversi, uno per Rappresentante', async () => {
    const headers = { 'X-Admin-Secret': ADMIN };
    const res = await call('POST', '/api/admin/representative-invites', { classLabel: '3 B', count: 2 }, undefined, headers);
    expect(res.status).toBe(201);
    const [a, b] = res.json.codes.map((c: { code: string }) => c.code);
    expect(a).toMatch(/^[A-Z2-9]{5}-[A-Z2-9]{5}$/);
    expect(a).not.toBe(b);
    expect((await register('rep1', { representativeCode: a })).status).toBe(201);
    expect((await register('rep2', { representativeCode: b })).status).toBe(201);
    expect((await call('POST', '/api/admin/representative-invites', { classLabel: '3 B', count: 3 }, undefined, headers)).status).toBe(400);
  });

  it('la pagina di amministrazione non contiene segreti e non si mette in cache', async () => {
    const res = await worker.fetch(new Request('https://api.test/admin'), env, ctx);
    expect(res.status).toBe(200);
    const html = await res.text();
    expect(html).toContain('Codici Rappresentante');
    expect(html).not.toContain(ADMIN);
    expect(res.headers.get('Cache-Control')).toBe('no-store');
    const csp = res.headers.get('Content-Security-Policy') ?? '';
    expect(csp).toContain("frame-ancestors 'none'");
    const nonce = /script-src 'nonce-([a-f0-9]+)'/.exec(csp)?.[1];
    expect(nonce && html.includes(`<script nonce="${nonce}">`)).toBe(true);
  });

  it('elenco senza codici in chiaro e ritiro di un codice non usato', async () => {
    const headers = { 'X-Admin-Secret': ADMIN };
    const used = await repCode();
    await register('rep1', { representativeCode: used });
    const spare = (await call('POST', '/api/admin/representative-invites', { classLabel: '3B' }, undefined, headers)).json.codes[0];

    const list = await call('GET', '/api/admin/representative-invites?classLabel=3%20B', undefined, undefined, headers);
    expect(list.status).toBe(200);
    expect(list.json.invites).toHaveLength(2);
    expect(JSON.stringify(list.json)).not.toContain(spare.code);
    expect(list.json.invites.map((i: any) => i.usedBy)).toContain('rep1');

    expect((await call('DELETE', `/api/admin/representative-invites/${spare.id}`, undefined, undefined, headers)).status).toBe(200);
    expect((await register('rep2', { representativeCode: spare.code })).status).toBe(400);
  });

  it('avvisa i Rappresentanti e la Guardia della classe quando ne arriva uno nuovo', async () => {
    const rep1 = await register('rep1', { representativeCode: await repCode() });
    const guard = await register('guardia', { classCode: await classCodeOf(rep1.json.token) });
    expect((await call('PUT', '/api/proposals/security-guard', { userId: guard.json.user.id }, rep1.json.token)).status).toBe(200);
    await register('altrove', { classLabel: '5 A', representativeCode: await repCode('5 A') });
    notified.length = 0;

    const rep2 = await register('rep2', { representativeCode: await repCode() });
    expect(rep2.status).toBe(201);
    await new Promise((r) => setTimeout(r, 0));
    const sent = notified.find((n) => n.data?.action === 'representative_joined');
    expect(sent?.userIds.sort()).toEqual([rep1.json.user.id, guard.json.user.id].sort());
  });

  it('codice unico di transizione: solo fino alla data e solo in una classe senza Rappresentanti', async () => {
    env = { ...env, REPRESENTATIVE_SIGNUP_CODE: 'VECCHIO', REPRESENTATIVE_GLOBAL_CODE_UNTIL: '2999-12-31' } as Env;
    const first = await register('rep1', { representativeCode: 'VECCHIO' });
    expect(first.status).toBe(201);
    expect(first.json.user.role).toBe('REPRESENTATIVE');
    // Il secondo, che chiude il quorum, no.
    expect((await register('rep2', { representativeCode: 'VECCHIO' })).status).toBe(400);

    env = { ...env, REPRESENTATIVE_GLOBAL_CODE_UNTIL: '2020-01-01' } as Env;
    expect((await register('rep3', { representativeCode: 'VECCHIO', classLabel: '5 A' })).status).toBe(400);
    env = { ...env, REPRESENTATIVE_GLOBAL_CODE_UNTIL: undefined } as Env;
    expect((await register('rep3', { representativeCode: 'VECCHIO', classLabel: '5 A' })).status).toBe(400);
  });

  it('il codice globale di transizione accetta maiuscole/minuscole e trattini in modo case-insensitive', async () => {
    env = { ...env, REPRESENTATIVE_SIGNUP_CODE: 'VECCHIO', REPRESENTATIVE_GLOBAL_CODE_UNTIL: '2999-12-31' } as Env;
    const first = await register('rep1', { representativeCode: 'vecchio' });
    expect(first.status).toBe(201);
    expect(first.json.user.role).toBe('REPRESENTATIVE');

    const second = await register('rep2', { representativeCode: 've-cc-hi-o' });
    expect(second.status).toBe(400);
    expect(second.json.error).toMatch(/già|non valido|transizione/i);
  });
});

describe('token', () => {
  async function sign(header: object, payload: object) {
    const enc = (o: object) => Buffer.from(JSON.stringify(o)).toString('base64url');
    const data = `${enc(header)}.${enc(payload)}`;
    const key = await crypto.subtle.importKey('raw', new TextEncoder().encode('test-secret'), { name: 'HMAC', hash: 'SHA-256' }, false, ['sign']);
    const sig = Buffer.from(await crypto.subtle.sign('HMAC', key, new TextEncoder().encode(data))).toString('base64url');
    return `${data}.${sig}`;
  }

  it('rifiuta un token senza scadenza o con un algoritmo diverso, anche se firmato', async () => {
    const { json } = await register('tok');
    const noExp = await sign({ alg: 'HS256', typ: 'JWT' }, { sub: json.user.id, username: 'tok', role: 'STUDENT', iat: 1 });
    expect((await call('GET', '/api/users/me', undefined, noExp)).status).toBe(401);
    const otherAlg = await sign({ alg: 'none', typ: 'JWT' }, { sub: json.user.id, username: 'tok', role: 'STUDENT', iat: 1, exp: 4102444800 });
    expect((await call('GET', '/api/users/me', undefined, otherAlg)).status).toBe(401);
  });
});

describe('login', () => {
  it('blocca i tentativi sbagliati ripetuti', async () => {
    await register('mario');
    for (let i = 0; i < 8; i++) {
      expect((await call('POST', '/api/auth/login', { username: 'mario', password: 'sbagliata1' })).status).toBe(401);
    }
    expect((await call('POST', '/api/auth/login', { username: 'mario', password: 'password123' })).status).toBe(429);
  });

  it('un corpo non JSON e\' un 400, non un 500', async () => {
    const res = await worker.fetch(
      new Request('https://api.test/api/auth/login', { method: 'POST', body: '{nope', headers: { 'Content-Type': 'application/json' } }),
      env,
      ctx
    );
    expect(res.status).toBe(400);
  });
});

describe('password e token', () => {
  it('dopo il cambio password il token vecchio non vale piu\'', async () => {
    const { json } = await register('luca');
    const old = json.token;
    expect((await call('GET', '/api/users/me', undefined, old)).status).toBe(200);

    expect((await call('PUT', '/api/users/me/password', { currentPassword: 'sbagliata', newPassword: 'nuovapass1' }, old)).status).toBe(403);
    const changed = await call('PUT', '/api/users/me/password', { currentPassword: 'password123', newPassword: 'nuovapass1' }, old);
    expect(changed.status).toBe(200);

    expect((await call('GET', '/api/users/me', undefined, old)).status).toBe(401);
    expect((await call('GET', '/api/users/me', undefined, changed.json.token)).status).toBe(200);
    expect((await call('POST', '/api/auth/login', { username: 'luca', password: 'nuovapass1' })).status).toBe(200);
  });

  it('reset con il codice del Rappresentante, una volta sola', async () => {
    const student = await register('giulia');
    const rep = await register('capo', { representativeCode: await repCode() });
    const reset = await call('POST', `/api/users/${student.json.user.id}/reset-code`, {}, rep.json.token);
    expect(reset.status).toBe(200);
    // Uno studente non puo' generarne.
    expect((await call('POST', `/api/users/${rep.json.user.id}/reset-code`, {}, student.json.token)).status).toBe(403);

    const bad = await call('POST', '/api/auth/reset-password', { username: 'giulia', code: 'AAAAAAAA', newPassword: 'nuovapass1' });
    expect(bad.status).toBe(400);
    const ok = await call('POST', '/api/auth/reset-password', { username: 'giulia', code: reset.json.code, newPassword: 'nuovapass1' });
    expect(ok.status).toBe(200);
    expect(ok.json.user.username).toBe('giulia');
    // Il token di prima del reset non vale piu', il codice non si riusa.
    expect((await call('GET', '/api/users/me', undefined, student.json.token)).status).toBe(401);
    expect((await call('POST', '/api/auth/reset-password', { username: 'giulia', code: reset.json.code, newPassword: 'altrapass1' })).status).toBe(400);
  });

  it('un Rappresentante non genera il codice di reset per l\'altro Rappresentante', async () => {
    // Con l'account dell'altro Rappresentante una persona sola avrebbe due firme del quorum
    // (la terza, la Guardia, la nomina lei stessa) e potrebbe svelare gli anonimi da sola.
    const rep1 = await register('rep1', { representativeCode: await repCode() });
    const rep2 = await register('rep2', { representativeCode: await repCode() });
    expect((await call('POST', `/api/users/${rep2.json.user.id}/reset-code`, {}, rep1.json.token)).status).toBe(403);
  });

  it('il gestore emette il codice per il Rappresentante, preservandone ruolo e classe', async () => {
    await register('studente');
    const rep = await register('rep1', { representativeCode: await repCode() });
    const path = '/api/admin/representative-reset-code';
    const body = { username: ' @Rep1 ', classLabel: '3 B' };
    const admin = { 'X-Admin-Secret': ADMIN };
    expect((await call('POST', path, body, rep.json.token)).status).toBe(401);
    expect((await call('POST', path, { ...body, classLabel: '4 B' }, undefined, admin)).status).toBe(404);
    expect((await call('POST', path, { ...body, username: 'studente' }, undefined, admin)).status).toBe(404);

    const replaced = await call('POST', path, body, undefined, admin);
    const issued = await call('POST', path, body, undefined, admin);
    expect(issued.status).toBe(201);
    expect(issued.json.username).toBe('rep1');
    expect(notified).toContainEqual({
      userIds: [rep.json.user.id],
      title: 'Codice per reimpostare la password',
      data: { action: 'password_reset_code' },
    });
    const redeem = (code: string) =>
      call('POST', '/api/auth/reset-password', { username: '@Rep1', code, newPassword: 'nuovapass1' });
    expect((await redeem(replaced.json.code)).status).toBe(400);
    const attempts = await Promise.all([redeem(issued.json.code), redeem(issued.json.code)]);
    expect(attempts.map((attempt) => attempt.status).sort()).toEqual([200, 400]);
    const reset = attempts.find((attempt) => attempt.status === 200);
    expect(reset?.json.user).toMatchObject({ id: rep.json.user.id, role: 'REPRESENTATIVE', classId: rep.json.user.classId });
    expect((await call('GET', '/api/users/me', undefined, rep.json.token)).status).toBe(401);
    expect((await call('GET', '/api/users/class-code', undefined, reset?.json.token)).status).toBe(200);
  });

  it('un account eliminato non entra piu\' con il token vecchio', async () => {
    const { json } = await register('anna');
    expect((await call('DELETE', '/api/users/me', { password: 'password123' }, json.token)).status).toBe(200);
    expect((await call('GET', '/api/calendar', undefined, json.token)).status).toBe(401);
  });
});

describe('cambio nome', () => {
  async function setup() {
    const rep = await register('capo', { representativeCode: await repCode() });
    const student = await register('studente', { classCode: await classCodeOf(rep.json.token) });
    return { repToken: rep.json.token, repId: rep.json.user.id, studentToken: student.json.token, studentId: student.json.user.id };
  }

  it('lo studente chiede, il Rappresentante approva: il nome cambia per tutti', async () => {
    const { repToken, repId, studentToken, studentId } = await setup();

    // Nome uguale, maiuscole diverse: non serve nessuna firma.
    const same = await call('POST', '/api/users/me/name-request', { firstName: 'NOME', lastName: 'STUDENTE' }, studentToken);
    expect(same.status).toBe(400);

    const asked = await call('POST', '/api/users/me/name-request', { firstName: 'GIULIO', lastName: 'rossi.rossi' }, studentToken);
    expect(asked.status).toBe(201);

    // La richiesta ha avvisato chi puo' decidere (il Rappresentante), non il richiedente.
    const requestNotice = notified.find((n) => n.data?.action === 'name_change_request');
    expect(requestNotice?.userIds).toContain(repId);

    // Uno studente non vede l'elenco di chi decide e non puo' decidere nulla.
    expect((await call('GET', '/api/users/name-requests/pending', undefined, studentToken)).status).toBe(403);

    const pending = await call('GET', '/api/users/name-requests/pending', undefined, repToken);
    expect(pending.status).toBe(200);
    expect(pending.json.requests).toHaveLength(1);
    expect(pending.json.requests[0]).toMatchObject({
      oldName: 'Nome Studente',
      newFirstName: 'Giulio',
      newLastName: 'Rossi.rossi',
      canDecide: true,
    });
    const requestId = pending.json.requests[0].id as string;

    const approved = await call('POST', `/api/users/name-requests/${requestId}/approve`, {}, repToken);
    expect(approved.status).toBe(200);

    // Identita' allineata dappertutto: profilo e nomi dei compagni.
    expect((await call('GET', '/api/users/me', undefined, studentToken)).json).toMatchObject({ firstName: 'Giulio', lastName: 'Rossi.rossi' });
    const classmates = await call('GET', '/api/users', undefined, repToken);
    expect(classmates.json.users.find((u: { id: string }) => u.id === studentId).firstName).toBe('Giulio');

    // La decisione ha avvisato il richiedente.
    expect(notified.find((n) => n.data?.action === 'name_change_approved')?.userIds).toContain(studentId);

    // Già deliberata: una seconda firma non sostituisce la prima.
    expect((await call('POST', `/api/users/name-requests/${requestId}/approve`, {}, repToken)).status).toBe(409);
  });

  it('un rifiuto non cambia il nome e avvisa il richiedente', async () => {
    const { repToken, repId, studentToken, studentId } = await setup();
    expect((await call('POST', '/api/users/me/name-request', { firstName: 'Giulio', lastName: 'Bianco' }, studentToken)).status).toBe(201);
    const pending = await call('GET', '/api/users/name-requests/pending', undefined, repToken);
    expect(pending.json.requests[0].oldName).toBe('Nome Studente');

    const rejected = await call('POST', `/api/users/name-requests/${pending.json.requests[0].id}/reject`, {}, repToken);
    expect(rejected.status).toBe(200);
    expect((await call('GET', '/api/users/me', undefined, studentToken)).json.firstName).toBe('Nome');
    expect((await call('GET', '/api/users/me/name-request', undefined, studentToken)).json.request).toBeNull();
    expect(notified.find((n) => n.data?.action === 'name_change_rejected')?.userIds).toContain(studentId);
    // La richiesta rifiutata non risponde piu' alla funga di approvazione.
    expect((await call('POST', `/api/users/name-requests/${pending.json.requests[0].id}/approve`, {}, repToken)).status).toBe(409);
  });

  it('nessuno decide sulla propria richiesta', async () => {
    const { repToken } = await setup();
    expect((await call('POST', '/api/users/me/name-request', { firstName: 'Capo', lastName: 'Supremo' }, repToken)).status).toBe(201);
    const pending = await call('GET', '/api/users/name-requests/pending', undefined, repToken);
    expect(pending.json.requests).toHaveLength(1);
    expect(pending.json.requests[0].canDecide).toBe(false);
    expect((await call('POST', `/api/users/name-requests/${pending.json.requests[0].id}/approve`, {}, repToken)).status).toBe(403);
  });

  it('una richiesta nuova sostituisce quella in attesa', async () => {
    const { repToken, studentToken } = await setup();
    expect((await call('POST', '/api/users/me/name-request', { firstName: 'Giulio', lastName: 'Bianco' }, studentToken)).status).toBe(201);
    expect((await call('POST', '/api/users/me/name-request', { firstName: 'Gino', lastName: 'Bianco' }, studentToken)).status).toBe(201);
    const pending = await call('GET', '/api/users/name-requests/pending', undefined, repToken);
    expect(pending.json.requests).toHaveLength(1);
    expect(pending.json.requests[0].newFirstName).toBe('Gino');
  });

  it('i nomi si mostrano sempre "Prima Maiuscola" e gli elenchi si ordinano a prescindere dalle maiuscole salvate', async () => {
    const { repToken, studentToken, studentId } = await setup();
    const code = await classCodeOf(repToken);
    await register('antonelli', { classCode: code });
    await register('bianchi', { classCode: code });
    // Un nome salvato com'e' venuto fuori prima della grafia unica ("ALFIERI"): nell'elenco non
    // deve sconvolgere l'ordine alfabetico (in SQLite le maiuscole vengono prima delle minuscole)
    // né la sua grafia: lower() nell'ORDER BY e nameCase() in lettura lo ripulisce.
    await env.DB.prepare('UPDATE users SET last_name = ? WHERE username = ?').bind('ALFIERI', 'antonelli').run();

    await env.DB.prepare('UPDATE users SET first_name = ?, last_name = ? WHERE id = ?').bind('ZULA', 'zun.*', studentId).run();

    const list = await call('GET', '/api/users', undefined, studentToken);
    const names = list.json.users.map((u: { lastName: string }) => u.lastName);
    // Quattro compagni: l'ALFIERI scritto tutto in maiuscole, Bianchi, il Rappresentante ("Capo")
    // e lo studente, il cognome del quale qui sotto e' stato rinominato in "zun.*". Il lower()
    // nell'ORDER BY tiene Alfieri al primo posto nonostante le sue maiuscole salvate.
    expect(names).toEqual(['Alfieri', 'Bianchi', 'Capo', 'Zun.*']);
  });

  it('nei nomi composti la maiuscola tocca a ogni pezzo: spazio, apostrofo e trattino', async () => {
    const { repToken, studentToken } = await setup();
    const code = await classCodeOf(repToken);
    // Scritte a casaccio in registrazione: "dE paoli" non puo' restare sul solo primo pezzo.
    await register('paoloa', { classCode: code, firstName: 'giulio cesare', lastName: 'dE paoli' });
    await register('paolob', { classCode: code, lastName: "d'AURIA" });
    await register('paoloc', { classCode: code, lastName: 'rossi-VERDI' });

    const list = await call('GET', '/api/users', undefined, repToken);
    const byUsername = new Map(list.json.users.map((u: { username: string; firstName: string; lastName: string }) => [u.username, u]));
    expect(byUsername.get('paoloa')).toMatchObject({ firstName: 'Giulio Cesare', lastName: 'De Paoli' });
    expect(byUsername.get('paolob')?.lastName).toBe("D'Auria");
    expect(byUsername.get('paoloc')?.lastName).toBe('Rossi-Verdi');
    // Nessuno a modo suo: anche chi decide e' nella stessa grafia.
    expect(byUsername.get('capo')?.lastName).toBe('Capo');
  });
});

describe('calendario', () => {
  it('piu\' verifiche lo stesso giorno, avviso solo per lo stesso evento', async () => {
    const { json } = await register('paolo');
    const t = json.token;
    const ev = (title: string, extra = {}) =>
      call('POST', '/api/calendar', { title, eventDate: '2026-10-12', category: 'VERIFICA', ...extra }, t);
    expect((await ev('Verifica di matematica')).status).toBe(201);
    expect((await ev('Verifica di inglese')).status).toBe(201);
    const dup = await ev('  verifica di MATEMATICA ');
    expect(dup.status).toBe(200);
    expect(dup.json.warning).toBeTruthy();
    expect((await ev('Verifica di matematica', { force: true })).status).toBe(201);
    const list = await call('GET', '/api/calendar', undefined, t);
    expect(list.json.events).toHaveLength(3);
  });

  it('gli eventi per persone specifiche li vedono solo loro e chi li ha creati', async () => {
    const a = await register('autore');
    const b = await register('destinatario');
    const c = await register('estraneo');
    const created = await call(
      'POST',
      '/api/calendar',
      { title: 'Interrogazione', eventDate: '2026-10-13', category: 'INTERROGAZIONE', visibleToUserIds: [b.json.user.id] },
      a.json.token
    );
    expect(created.status).toBe(201);
    const count = async (token: string) => (await call('GET', '/api/calendar', undefined, token)).json.events.length;
    expect(await count(a.json.token)).toBe(1);
    expect(await count(b.json.token)).toBe(1);
    expect(await count(c.json.token)).toBe(0);
  });
});

describe('analisi delle circolari', () => {
  it('un telefono non sovrascrive il riassunto del server', async () => {
    const { json } = await register('lettore');
    await env.DB.prepare(
      "INSERT INTO circulars (number, title, publish_date, r2_pdf_key) VALUES (7, 'Uscita', '2026-10-01', 'circulars/7.pdf')"
    ).run();
    const analysis = { badge: 'RELEVANT', summary: 'Server', deadlines: [], isFallback: false, modelLabel: 'Google Gemini (x)' };
    expect(await upsertAnalysis(env, 7, { ...analysis, perClass: {} }, 2, null)).toBe(true);

    const put = await call('PUT', '/api/circulars/7/analysis', { ...analysis, summary: 'Telefono' }, json.token);
    expect(put.json.stored).toBe(false);
    expect(put.json.current.summary).toBe('Server');

    // Fra telefoni, allo stesso livello, vince l'ultimo; il server resta sopra a tutti.
    await env.DB.prepare('DELETE FROM circular_ai_analysis').run();
    expect((await call('PUT', '/api/circulars/7/analysis', { ...analysis, summary: 'Uno' }, json.token)).json.stored).toBe(true);
    expect((await call('PUT', '/api/circulars/7/analysis', { ...analysis, summary: 'Due' }, json.token)).json.stored).toBe(true);
    expect(await upsertAnalysis(env, 7, { ...analysis, summary: 'Server' }, 2, null)).toBe(true);
  });

  it('rifiuta riassunti enormi', async () => {
    const { json } = await register('spam');
    await env.DB.prepare(
      "INSERT INTO circulars (number, title, publish_date, r2_pdf_key) VALUES (8, 'X', '2026-10-01', 'circulars/8.pdf')"
    ).run();
    const res = await call(
      'PUT',
      '/api/circulars/8/analysis',
      { badge: 'RELEVANT', summary: 'x'.repeat(5000), deadlines: [], isFallback: false, modelLabel: 'AI locale (x)' },
      json.token
    );
    expect(res.status).toBe(400);
  });
});

describe('sondaggi interrogazioni', () => {
  it('calcolato il calendario non si ricalcola e non si ritira l\'invio', async () => {
    const rep = await register('prof', { representativeCode: await repCode() });
    const s = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    const created = await call(
      'POST',
      '/api/polls',
      { subject: 'Storia', slots: [{ slotDate: '2026-10-20', capacity: 1 }, { slotDate: '2026-10-21', capacity: 1 }] },
      rep.json.token
    );
    expect(created.status).toBe(201);
    const id = created.json.id;
    expect((await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token)).status).toBe(200);
    expect((await call('POST', `/api/polls/${id}/submit`, {}, s.json.token)).status).toBe(200);
    expect((await call('POST', `/api/polls/${id}/assignments/run?force=1`, {}, rep.json.token)).status).toBe(200);

    expect((await call('POST', `/api/polls/${id}/assignments/run?force=1`, {}, rep.json.token)).status).toBe(409);
    expect((await call('DELETE', `/api/polls/${id}/submit`, undefined, s.json.token)).status).toBe(409);

    // Lo storico e' di tutta la classe: anche lo studente legge i risultati calcolati.
    const asStudent = await call('GET', `/api/polls/${id}/assignments`, undefined, s.json.token);
    expect(asStudent.status).toBe(200);
    expect(asStudent.json.assignments.length).toBeGreaterThan(0);
  });
});

describe('pubblicazione delle circolari', () => {
  it('la card è pronta solo dopo un riassunto effettivo e la fine della coda di invio', async () => {
    const user = await register('lettore');
    await env.DB.prepare("INSERT INTO circulars (number, title, publish_date, r2_pdf_key, notification_pending) VALUES (99, 'Titolo', '2026-10-01', '99.pdf', 1)").run();
    const ready = async () => (await call('GET', '/api/circulars', undefined, user.json.token)).json.circulars[0].summaryReady;
    expect(await ready()).toBe(false);
    await env.DB.prepare("INSERT INTO circular_ai_analysis (circular_number, badge, summary, tier) VALUES (99, 'POTENTIAL', 'Riassunto completo', 2)").run();
    expect(await ready()).toBe(false);
    await env.DB.prepare('UPDATE circulars SET notification_pending = 0 WHERE number = 99').run();
    expect(await ready()).toBe(true);
    await env.DB.prepare('UPDATE circular_ai_analysis SET is_fallback = 1 WHERE circular_number = 99').run();
    expect(await ready()).toBe(false);
  });
});

describe('funzioni di supporto', () => {
  it('la matrice delle preferenze non dice chi ha votato cosa', () => {
    const out = anonymizePairs([
      { from_student_id: 'b', to_student_id: 'a', score: -2 },
      { from_student_id: 'a', to_student_id: 'b', score: 1 },
      { from_student_id: 'c', to_student_id: 'a', score: 2 },
    ]);
    // Coppia a-b: il voto piu' basso sempre da "a" (id minore), qualunque sia il vero autore.
    expect(out).toContainEqual({ from: 'a', to: 'b', score: -2 });
    expect(out).toContainEqual({ from: 'b', to: 'a', score: 1 });
    // Coppia a-c con un voto solo: resta un voto solo, sempre nella stessa direzione.
    expect(out).toContainEqual({ from: 'c', to: 'a', score: 2 });
    expect(out).toHaveLength(3);
  });

  it('titoli confrontati senza maiuscole, accenti e spazi', () => {
    expect(normalizeTitle(' Verifica di Città ')).toBe(normalizeTitle('verifica di citta'));
  });

  it('riconosce i token FCM morti', () => {
    expect(isDeadToken(404, '')).toBe(true);
    expect(isDeadToken(400, '{"error":{"details":[{"errorCode":"UNREGISTERED"}]}}')).toBe(true);
    expect(isDeadToken(400, 'Invalid JSON payload')).toBe(false);
    expect(isDeadToken(500, '')).toBe(false);
  });

  it('la data di oggi e\' quella italiana', () => {
    expect(italianToday(new Date('2026-10-12T23:30:00Z'))).toBe('2026-10-13');
    expect(italianToday(new Date('2026-12-01T10:00:00Z'))).toBe('2026-12-01');
  });
});

describe('elenco classi', () => {
  it('nasconde le classi che non hanno il formato anno + sezione', async () => {
    await register('primo');
    await env.DB.prepare("INSERT OR IGNORE INTO classes (id, label) VALUES ('X', 'DEFAULT_CLASS')").run();
    const r = await call('GET', '/api/auth/classes');
    const labels = (r.json.classes as { label: string }[]).map((c) => c.label);
    expect(labels).toContain('3 B');
    expect(labels).not.toContain('DEFAULT_CLASS');
  });
});

describe('altezza corretta dal Rappresentante', () => {
  it("il Rappresentante la vede nella Scheda Classe e la corregge, il compagno riceve la notifica", async () => {
    const rep = await register('rappresentante', { representativeCode: await repCode() });
    expect(rep.status).toBe(201);
    const classCode = await classCodeOf(rep.json.token);
    const student = await register('alunno', { classCode, heightCm: 170 });
    expect(student.status).toBe(201);

    // Nella Scheda Classe arriva l'altezza dichiarata alla registrazione.
    const roster = await call('GET', '/api/ratings', undefined, rep.json.token);
    expect(roster.json.ratings.find((r: any) => r.studentId === student.json.user.id).heightCm).toBe(170);

    const changed = await call('PUT', `/api/users/${student.json.user.id}/height`, { heightCm: 160 }, rep.json.token);
    expect(changed.status).toBe(200);
    expect(changed.json).toMatchObject({ success: true, heightCm: 160, previousHeightCm: 170 });

    // Nessuna modifica silenziosa: il compagno riceve vecchio e nuovo valore.
    await new Promise((r) => setTimeout(r, 0));
    const sent = notified.find((n) => n.data?.action === 'height_updated');
    expect(sent?.userIds).toEqual([student.json.user.id]);
    expect(sent?.title).toBe('Altezza aggiornata');
  });

  it('la può cambiare solo il Rappresentante della classe, e solo a scaglioni validi', async () => {
    const rep = await register('rappresentante', { representativeCode: await repCode() });
    const classCode = await classCodeOf(rep.json.token);
    const student = await register('alunno', { classCode });
    const other = await register('estraneo', { classLabel: '5 A' });
    const otherRep = await register('altrorep', { classLabel: '5 A', representativeCode: await repCode('5 A') });
    const id = student.json.user.id;

    // Né un compagno né il Rappresentante di un'altra classe.
    expect((await call('PUT', `/api/users/${id}/height`, { heightCm: 165 }, student.json.token)).status).toBe(403);
    expect((await call('PUT', `/api/users/${id}/height`, { heightCm: 165 }, other.json.token)).status).toBe(403);
    expect((await call('PUT', `/api/users/${id}/height`, { heightCm: 165 }, otherRep.json.token)).status).toBe(404);

    expect((await call('PUT', `/api/users/${id}/height`, { heightCm: 165 }, rep.json.token)).status).toBe(200);
    for (const bad of [139, 143, 215, 165.5, '165', null]) {
      expect((await call('PUT', `/api/users/${id}/height`, { heightCm: bad }, rep.json.token)).status).toBe(400);
    }
  });
});

describe('evento AI con rimando alla circolare', () => {
  it('salva il numero solo se la circolare esiste e solo per eventi AI', async () => {
    const u = await register('mario');
    await env.DB.prepare(
      "INSERT INTO circulars (number, title, publish_date, r2_pdf_key) VALUES (42, 'Gita', '2026-09-01', 'k')"
    ).run();
    const create = (extra: Record<string, unknown>, title: string) =>
      call('POST', '/api/calendar', { title, eventDate: '2026-10-10', category: 'AVVISO', ...extra }, u.json.token);

    expect((await create({ isAiGenerated: true, circularNumber: 42 }, 'Uno')).status).toBe(201);
    expect((await create({ isAiGenerated: true, circularNumber: 999 }, 'Due')).status).toBe(201);
    expect((await create({ circularNumber: 42 }, 'Tre')).status).toBe(201);

    const list = await call('GET', '/api/calendar', undefined, u.json.token);
    const byTitle = Object.fromEntries((list.json.events as any[]).map((e) => [e.title, e.circularNumber]));
    expect(byTitle).toEqual({ Uno: 42, Due: null, Tre: null });
  });
});

describe('storico delle mappe pubblicate', () => {
  async function setup() {
    const rep = await register('rappresentante', { representativeCode: await repCode() });
    const student = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    return { rep: rep.json.token, student: student.json.token, id: student.json.user.id };
  }

  it('inserisce mappe passate, corregge lo storico e applica i permessi della classe', async () => {
    const { rep, student, id } = await setup();
    const layout = [{ row: 0, column: 0, studentAId: id, studentBId: null }];
    const current = await call('POST', '/api/seat-map/publish', { layout }, rep);
    expect((await call('POST', '/api/seat-map/history', { layout, publishedAt: '2026-01-01T12:00:00Z' }, student)).status).toBe(403);
    const old = await call('POST', '/api/seat-map/history', { layout, publishedAt: '2026-01-01T12:00:00Z' }, rep);
    expect(old.status).toBe(201);
    const older = await call('POST', '/api/seat-map/history', { layout, publishedAt: '2025-01-01T12:00:00Z' }, rep);
    const history = (await call('GET', '/api/seat-map/history?archive=true', undefined, student)).json.history;
    expect(history.map((h: any) => h.id)).toEqual([current.json.id, old.json.id, older.json.id]);
    expect(history.map((h: any) => h.mapIndex)).toEqual([1, 2, 3]);
    const corrected = [{ ...layout[0], row: 2 }];
    expect((await call('PUT', `/api/seat-map/history/${old.json.id}`, { layout: corrected }, rep)).status).toBe(200);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history[1]).toMatchObject({ layout: corrected, publishedAt: '2026-01-01 12:00:00' });
    const other = await register('altraclasse', { classLabel: '5 D', representativeCode: await repCode('5 D') });
    expect((await call('PUT', `/api/seat-map/history/${old.json.id}`, { layout }, other.json.token)).status).toBe(404);
    expect((await call('POST', '/api/seat-map/history', { layout: [...layout, { ...layout[0], column: 1 }], publishedAt: '2026-01-01' }, rep)).status).toBe(400);
    expect((await call('POST', '/api/seat-map/history', { layout, publishedAt: '2099-01-01' }, rep)).status).toBe(400);
  });

  it('ricollega un account ricreato in tutte le mappe, senza duplicare studenti', async () => {
    const { rep, student, id } = await setup();
    const layout = [{ row: 0, column: 0, studentAId: id, studentBId: null }];
    await call('POST', '/api/seat-map/publish', { layout }, rep);
    await call('POST', '/api/seat-map/history', { layout, publishedAt: '2026-01-01' }, rep);
    expect((await call('DELETE', '/api/users/me', { password: 'password123' }, student)).status).toBe(200);
    const recreated = await register('alunno', { classCode: await classCodeOf(rep) });
    const newId = recreated.json.user.id;
    const body = { previousId: id, studentId: newId };
    expect((await call('POST', '/api/seat-map/relink-student', body, recreated.json.token)).status).toBe(403);
    expect((await call('POST', '/api/seat-map/relink-student', body, rep)).status).toBe(200);
    const history = (await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history;
    expect(history).toHaveLength(2);
    expect(history.every((h: any) => h.layout[0].studentAId === newId)).toBe(true);
    expect((await call('POST', '/api/seat-map/relink-student', { previousId: newId, studentId: id }, rep)).status).toBe(400);
  });

  it('lettura, anteprime locali e proposte non pubblicate non cambiano lo storico', async () => {
    const { rep, student, id } = await setup();
    const proposal = [{ row: 0, column: 2, studentAId: id, studentBId: null }];
    expect((await call('GET', '/api/seat-map/history', undefined, rep)).json.history).toEqual([]);
    expect((await call('GET', '/api/seat-map/current', undefined, student)).json.seatMap).toBeNull();
    // Anche una pubblicazione tentata da chi non ha il ruolo non crea una voce.
    expect((await call('POST', '/api/seat-map/publish', { layout: proposal }, student)).status).toBe(403);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history).toEqual([]);
    const published = await call('POST', '/api/seat-map/publish', { layout: proposal }, rep);
    expect(published.status).toBe(201);
    for (let i = 0; i < 3; i++) await call('GET', '/api/seat-map/current', undefined, rep);
    const history = (await call('GET', '/api/seat-map/history?archive=true', undefined, student)).json.history;
    expect(history).toHaveLength(1);
    expect(history[0]).toMatchObject({ id: published.json.id, mapIndex: 1, layout: proposal });
    expect(history[0].publishedAt).toBeTruthy();
  });

  it('conserva più di quattro pubblicazioni e identifica la corrente anche con date uguali', async () => {
    const { rep, student, id } = await setup();
    const ids: string[] = [];
    for (let row = 0; row < 7; row++) {
      const res = await call('POST', '/api/seat-map/publish', { layout: [{ row, column: 0, studentAId: id }] }, rep);
      expect(res.status).toBe(201);
      ids.unshift(res.json.id);
    }
    await env.DB.prepare("UPDATE seat_map_history SET published_at = '2026-10-30 10:00:00'").run();
    const history = (await call('GET', '/api/seat-map/history?archive=true', undefined, student)).json.history;
    expect(history.map((m: any) => m.id)).toEqual(ids);
    expect(history.map((m: any) => m.mapIndex)).toEqual([1, 2, 3, 4, 5, 6, 7]);
    expect((await call('GET', '/api/seat-map/current', undefined, student)).json.seatMap.id).toBe(ids[0]);
  });

  it('mantiene l’archivio completo separato dalla finestra usata dall’algoritmo', async () => {
    const { rep } = await setup();
    for (let i = 0; i < 6; i++) expect((await call('POST', '/api/seat-map/publish', { layout: [] }, rep)).status).toBe(201);
    await env.DB.prepare("UPDATE seat_map_history SET published_at = datetime('now', '-13 months') WHERE map_index > 4").run();
    expect((await call('GET', '/api/seat-map/history', undefined, rep)).json.history).toHaveLength(4);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history).toHaveLength(6);
    // Una nuova pubblicazione non cancella nemmeno le mappe vecchie dell'archivio.
    expect((await call('POST', '/api/seat-map/publish', { layout: [] }, rep)).status).toBe(201);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history).toHaveLength(7);
  });

  it('salva le regole per classe e conta anche le pubblicazioni fuori dalla finestra di calendario', async () => {
    const { rep, student } = await setup();
    const history = '/api/seat-map/history?rotation=true';
    const rotation = '/api/seat-map/rotation';
    const policy = { rowCycleMaps: 3, companionWaitMaps: 7 };
    expect((await call('GET', history, undefined, student)).json)
      .toEqual({ history: [], rotation: { rowCycleMaps: null, companionWaitMaps: 4 }, publishedCount: 0, rotationRevision: 0, rowResets: [] });
    expect((await call('PUT', rotation, policy, student)).status).toBe(403);
    expect((await call('PUT', rotation, { ...policy, rowCycleMaps: 0 }, rep)).status).toBe(400);
    expect((await call('PUT', rotation, { ...policy, companionWaitMaps: 31 }, rep)).status).toBe(400);
    expect((await call('PUT', rotation, policy, rep)).json).toEqual(policy);
    for (let i = 0; i < 32; i++) {
      await call('POST', '/api/seat-map/publish', { layout: [] }, rep);
    }
    await env.DB.prepare("UPDATE seat_map_history SET published_at = datetime('now', '-13 months')").run();
    const snapshot = (await call('GET', history, undefined, student)).json;
    expect(snapshot).toMatchObject({ rotation: policy, publishedCount: 32, rowResets: [] });
    expect(snapshot.history).toHaveLength(30);
    const publication = { layout: [], rotationRevision: snapshot.rotationRevision };
    const concurrent = await Promise.all([
      call('POST', '/api/seat-map/publish', publication, rep),
      call('POST', '/api/seat-map/publish', publication, rep),
    ]);
    expect(concurrent.map((res) => res.status).sort()).toEqual([201, 409]);
    await call('DELETE', '/api/seat-map/history/' + snapshot.history[0].id, undefined, rep);
    expect((await call('GET', history, undefined, student)).json.publishedCount).toBe(32);
    expect((await call('PUT', rotation, { rowCycleMaps: null, companionWaitMaps: 0 }, rep)).status).toBe(200);
  });

  it('reset manuale rotazione: richiede guardia nominata, quorum completo, non cancella lo storico e incrementa seat_rotation_revision', async () => {
    const { rep, student, id: studentId } = await setup();
    const rep2Reg = await register('rep2', { representativeCode: await repCode() });
    expect(rep2Reg.status).toBe(201);
    const rep2 = rep2Reg.json.token;
    const guardReg = await register('guardia', { classCode: await classCodeOf(rep) });
    expect(guardReg.status).toBe(201);
    const guard = guardReg.json.token;
    const guardId = guardReg.json.user.id;
    const classRow = await env.DB.prepare('SELECT class_id FROM users WHERE id = ?').bind(studentId).first<{ class_id: string }>();
    const classId = classRow!.class_id;

    // Pubblica una mappa nello storico
    const mapId = (await call('POST', '/api/seat-map/publish', {
      layout: [{ row: 0, column: 0, studentAId: studentId, studentBId: guardId, seats: 2 }],
    }, rep)).json.id;
    const beforeSnapshot = (await call('GET', '/api/seat-map/history?rotation=true', undefined, rep)).json;
    const revBefore = beforeSnapshot.rotationRevision;

    // Senza guardia di sicurezza nominata -> errore chiaro 409
    const noGuardRes = await call('POST', '/api/seat-map/rotation-resets/requests', { studentIds: [studentId], reason: 'Cambio fila' }, rep);
    expect(noGuardRes.status).toBe(409);
    expect(noGuardRes.json.error).toContain('Guardia di Sicurezza');

    // Nomina la guardia di sicurezza
    await env.DB.prepare('UPDATE classes SET security_guard_id = ? WHERE id = ?').bind(guardId, classId).run();

    // Uno studente normale non può creare richieste
    expect((await call('POST', '/api/seat-map/rotation-resets/requests', { studentIds: [studentId] }, student)).status).toBe(403);

    // Il rappresentante 1 apre la richiesta (1/2 rep, 0/1 guard)
    const createRes = await call('POST', '/api/seat-map/rotation-resets/requests', { studentIds: [studentId], reason: 'Blocco fila' }, rep);
    expect(createRes.status).toBe(201);
    const reqId = createRes.json.id;

    // Approvazione mancante: nessun marcatore salvato e revisione invariata
    const pendingSnapshot1 = (await call('GET', '/api/seat-map/history?rotation=true', undefined, rep)).json;
    expect(pendingSnapshot1.rowResets).toEqual([]);
    expect(pendingSnapshot1.rotationRevision).toBe(revBefore);

    // Firma del secondo rappresentante (2/2 rep, 0/1 guard): ancora NON eseguita
    const approveRep2 = await call('POST', `/api/seat-map/rotation-resets/requests/${reqId}/approve`, {}, rep2);
    expect(approveRep2.status).toBe(200);
    expect(approveRep2.json.executed).toBe(false);
    const pendingSnapshot2 = (await call('GET', '/api/seat-map/history?rotation=true', undefined, rep)).json;
    expect(pendingSnapshot2.rowResets).toEqual([]);
    expect(pendingSnapshot2.rotationRevision).toBe(revBefore);

    // Firma della Guardia di Sicurezza (2/2 rep, 1/1 guard): quorum raggiunto!
    const approveGuard = await call('POST', `/api/seat-map/rotation-resets/requests/${reqId}/approve`, {}, guard);
    expect(approveGuard.status).toBe(200);
    expect(approveGuard.json.executed).toBe(true);

    // Ora il marcatore è presente, la revisione è incrementata e lo storico NON è stato cancellato
    const afterSnapshot = (await call('GET', '/api/seat-map/history?rotation=true', undefined, rep)).json;
    expect(afterSnapshot.history).toHaveLength(1);
    expect(afterSnapshot.history[0].id).toBe(mapId);
    expect(afterSnapshot.rotationRevision).toBe(revBefore + 1);
    expect(afterSnapshot.rowResets).toHaveLength(1);
    expect(afterSnapshot.rowResets[0]).toMatchObject({
      studentId,
      lastMapId: mapId,
    });
  });

  it('elimina una sola mappa e ricompatta gli indici senza toccare le date o le altre pubblicazioni', async () => {
    const { rep, student } = await setup();
    const ids: string[] = [];
    for (let i = 0; i < 5; i++) ids.unshift((await call('POST', '/api/seat-map/publish', { layout: [{ row: i }] }, rep)).json.id);
    const before = (await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history;
    expect((await call('DELETE', `/api/seat-map/history/${ids[2]}`, undefined, student)).status).toBe(403);
    expect((await call('DELETE', `/api/seat-map/history/${ids[2]}`, undefined, rep)).status).toBe(200);
    const after = (await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history;
    expect(after).toEqual(before.filter((m: any) => m.id !== ids[2]).map((m: any, i: number) => ({ ...m, mapIndex: i + 1 })));
    expect((await call('GET', '/api/seat-map/current', undefined, student)).json.seatMap.id).toBe(ids[0]);
    expect((await call('DELETE', `/api/seat-map/history/${ids[2]}`, undefined, rep)).status).toBe(404);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history).toEqual(after);
  });

  it('eliminando la corrente ripristina la precedente, fino a uno storico vuoto', async () => {
    const { rep } = await setup();
    const first = (await call('POST', '/api/seat-map/publish', { layout: [{ row: 0 }] }, rep)).json.id;
    const second = (await call('POST', '/api/seat-map/publish', { layout: [{ row: 1 }] }, rep)).json.id;
    expect((await call('DELETE', `/api/seat-map/history/${second}`, undefined, rep)).status).toBe(200);
    expect((await call('GET', '/api/seat-map/current', undefined, rep)).json.seatMap.id).toBe(first);
    expect((await call('GET', '/api/seat-map/history', undefined, rep)).json.history[0].mapIndex).toBe(1);
    expect((await call('DELETE', `/api/seat-map/history/${first}`, undefined, rep)).status).toBe(200);
    expect((await call('GET', '/api/seat-map/current', undefined, rep)).json.seatMap).toBeNull();
    expect((await call('GET', '/api/seat-map/history', undefined, rep)).json.history).toEqual([]);
  });

  it('non permette di eliminare la mappa di un’altra classe', async () => {
    const { rep } = await setup();
    const other = await register('altro', { classLabel: '5 A', representativeCode: await repCode('5 A') });
    const id = (await call('POST', '/api/seat-map/publish', { layout: [] }, rep)).json.id;
    const before = (await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history;
    expect((await call('DELETE', `/api/seat-map/history/${id}`, undefined, other.json.token)).status).toBe(404);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history).toEqual(before);
  });

  it('isola le classi e consente il reset solo al rappresentante della classe', async () => {
    const { rep, student } = await setup();
    const other = await register('altro', { classLabel: '5 A', representativeCode: await repCode('5 A') });
    await call('POST', '/api/seat-map/publish', { layout: [] }, rep);
    await call('POST', '/api/seat-map/publish', { layout: [] }, other.json.token);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, student)).json.history).toHaveLength(1);
    expect((await call('POST', '/api/seat-map/reset-history', {}, student)).status).toBe(403);
    expect((await call('POST', '/api/seat-map/reset-history', {}, rep)).status).toBe(200);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, rep)).json.history).toEqual([]);
    expect((await call('GET', '/api/seat-map/history?archive=true', undefined, other.json.token)).json.history).toHaveLength(1);
  });
});

describe('fantocci della Mappa Posti', () => {
  async function setup() {
    const rep = await register('rappresentante', { representativeCode: await repCode() });
    const classCode = await classCodeOf(rep.json.token);
    const student = await register('alunno', { classCode });
    return { rep: rep.json.token, repId: rep.json.user.id, student: student.json.token, studentId: student.json.user.id };
  }

  it('li crea solo il Rappresentante; chiunque li legge per i nomi in mappa', async () => {
    const { rep, student } = await setup();

    const created = await call('POST', '/api/seat-map/dummies', { firstName: ' Pinco ', lastName: ' Pallo ' }, rep);
    expect(created.status).toBe(201);
    expect(created.json.dummy).toMatchObject({ firstName: 'Pinco', lastName: 'Pallo' });
    expect(created.json.dummy.id).toBeTruthy();

    const invalid = [
      { firstName: 'Solo nome' },
      { lastName: 'Solo cognome' },
      { firstName: '   ', lastName: 'Vuoto' },
      { firstName: 'x'.repeat(31), lastName: 'Troppo lungo' },
    ];
    for (const body of invalid) {
      expect((await call('POST', '/api/seat-map/dummies', body, rep)).status).toBe(400);
    }

    // Gli altri non creano n� eliminano.
    expect((await call('POST', '/api/seat-map/dummies', { firstName: 'A', lastName: 'B' }, student)).status).toBe(403);
    expect((await call('DELETE', `/api/seat-map/dummies/${created.json.dummy.id}`, undefined, student)).status).toBe(403);

    const list = await call('GET', '/api/seat-map/dummies', undefined, student);
    expect(list.status).toBe(200);
    expect(list.json.dummies).toEqual([{ id: created.json.dummy.id, firstName: 'Pinco', lastName: 'Pallo' }]);
  });

  it('non sono utenti: non compaiono nell\'elenco compagni n� nel conteggio della votazione', async () => {
    const { rep, repId, student, studentId } = await setup();
    await call('POST', '/api/seat-map/dummies', { firstName: 'Pinco', lastName: 'Pallo' }, rep);

    expect((await call('GET', '/api/users', undefined, student)).json.users.some((u: any) => u.firstName === 'Pinco')).toBe(false);

    expect((await call('POST', '/api/preferences/config', { open: true }, rep)).status).toBe(200);
    // Solo gli alunni veri votano: il fantoccio non entra nella finestra.
    expect((await call('POST', '/api/preferences/vote', { toStudentId: studentId, score: 0 }, rep)).status).toBe(200);
    expect((await call('POST', '/api/preferences/vote', { toStudentId: repId, score: 0 }, student)).status).toBe(200);
    const progress = await call('GET', '/api/preferences/progress', undefined, rep);
    expect(progress.json.totalStudents).toBe(2);
    expect(progress.json.allVoted).toBe(true);
  });

  it('non si pu� votare un fantoccio', async () => {
    const { rep, repId, student } = await setup();
    const dummy = (await call('POST', '/api/seat-map/dummies', { firstName: 'Pinco', lastName: 'Pallo' }, rep)).json.dummy;
    await call('POST', '/api/preferences/config', { open: true }, rep);

    // Voto verso un compagno vero: ok. Voto verso il fantoccio: respinto per costruzione.
    expect((await call('POST', '/api/preferences/vote', { toStudentId: repId, score: 1 }, student)).status).toBe(200);
    const refused = await call('POST', '/api/preferences/vote', { toStudentId: dummy.id, score: 1 }, student);
    expect(refused.status).toBe(400);
    expect(refused.json.error).toMatch(/fantoccio/);
  });

  it('il Rappresentante lo elimina; un id di un\'altra classe non ne tocca nessuno', async () => {
    const { rep } = await setup();
    const here = (await call('POST', '/api/seat-map/dummies', { firstName: 'Pinco', lastName: 'Pallo' }, rep)).json.dummy;
    const otherRep = await register('altrorep', { classLabel: '5 A', representativeCode: await repCode('5 A') });

    expect((await call('DELETE', `/api/seat-map/dummies/${here.id}`, undefined, otherRep.json.token)).status).toBe(404);
    expect((await call('DELETE', `/api/seat-map/dummies/${here.id}`, undefined, rep)).status).toBe(200);
    expect((await call('DELETE', `/api/seat-map/dummies/${here.id}`, undefined, rep)).status).toBe(404);

    const list = await call('GET', '/api/seat-map/dummies', undefined, rep);
    expect(list.json.dummies).toEqual([]);
  });
});

describe('ricorrenza personalizzata', () => {
  it('salva martedì, venerdì e sabato con ore diverse e categoria Entrata', async () => {
    const user = await register('ricorrenza');
    const token = user.json.token;
    const created = await call('POST', '/api/calendar', {
      title: 'Entrata posticipata', category: 'ENTRATA', eventDate: '2026-11-02', endDate: '2026-11-08', repeat: 'CUSTOM',
      customSchedule: [{ weekday: 1, time: '2ª ora' }, { weekday: 4, time: '3ª ora' }, { weekday: 5, time: '4ª ora' }],
    }, token);
    expect(created.status).toBe(201);
    expect(created.json.count).toBe(3);
    const events = (await call('GET', '/api/calendar', undefined, token)).json.events;
    expect(events.map((e: any) => [e.eventDate, e.startTime]).sort()).toEqual([
      ['2026-11-03', '2ª ora'], ['2026-11-06', '3ª ora'], ['2026-11-07', '4ª ora'],
    ]);
    expect(events.every((e: any) => e.category === 'ENTRATA')).toBe(true);
  });
});

describe('assegnazione globale e chiusura atomica dei sondaggi', () => {
  async function setup(subject = 'Verifica', onlyStudent = false) {
    const rep = await register('prof', { representativeCode: await repCode() });
    const student = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject, audienceUserIds: onlyStudent ? [student.json.user.id] : null,
      slots: [{ slotDate: '2090-12-01', capacity: 1 }, { slotDate: '2090-12-02', capacity: 1 }] }, rep.json.token);
    expect(created.status).toBe(201);
    const gridId = created.json.id;
    await call('PUT', `/api/polls/${gridId}/publish`, {}, rep.json.token);
    const slots = (await call('GET', `/api/polls/${gridId}`, undefined, rep.json.token)).json.slots;
    return { rep, student, gridId, slots };
  }
  function overlapBatches(count = 2) {
    const base = env.DB;
    let arrived = 0;
    let release: () => void = () => {};
    const gate = new Promise<void>(resolve => { release = resolve; });
    env.DB = { prepare: base.prepare.bind(base), async batch(statements: D1PreparedStatement[]) {
      if (++arrived === count) release();
      await gate;
      return base.batch(statements);
    } } as D1Database;
    return base;
  }

  it('assegna entrambi sul verde e salva voti, pesi e bonus prima/dopo il calcolo', async () => {
    const { rep, student, gridId, slots } = await setup();
    await env.DB.prepare('INSERT INTO student_sacrifice_bonus VALUES (?, ?, ?)').bind(rep.json.user.id, 'Verifica', 40).run();
    for (const slot of slots) expect((await call('POST', `/api/polls/${gridId}/vote`, { slotId: slot.id, voteScore: 50 }, rep.json.token)).status).toBe(200);
    await call('POST', `/api/polls/${gridId}/vote`, { slotId: slots[0].id, voteScore: 50 }, student.json.token);
    await call('POST', `/api/polls/${gridId}/vote`, { slotId: slots[1].id, voteScore: -60 }, student.json.token);
    const run = await call('POST', `/api/polls/${gridId}/assignments/run?force=1`, {}, rep.json.token);
    expect(run.status).toBe(200);
    expect(run.json.assignments.find((a: any) => a.studentId === student.json.user.id).slotId).toBe(slots[0].id);
    const audit = await call('GET', `/api/polls/${gridId}/calculation`, undefined, rep.json.token);
    expect(audit.json).toMatchObject({ snapshotAvailable: true, algorithmVersion: 'global-score-v1', redactedStudents: 0 });
    expect(audit.json.input.students[rep.json.user.id].bonus).toBe(40);
    expect(audit.json.originalResult[rep.json.user.id]).toMatchObject({ vote: 50, effectiveScore: 90, bonusBefore: 40, bonusAfter: 0 });
    expect(audit.json.rules).toMatchObject({ fairNegativeShare: 0.4, maxSacrificeBonus: 300, lightRedBonus: 40, darkRedBonus: 150 });
    const listed = (await call('GET', '/api/polls', undefined, rep.json.token)).json.polls.find((p: any) => p.id === gridId);
    expect(listed).toMatchObject({ assignmentAlgorithmVersion: 'global-score-v1', calculationAlgorithm: 'global-score-v1' });
    expect((await call('GET', `/api/polls/${gridId}`, undefined, rep.json.token)).json.assignmentAlgorithmVersion).toBe('global-score-v1');
    expect((await call('GET', `/api/polls/${gridId}/calculation`, undefined, student.json.token)).status).toBe(403);
    const other = await register('altro', { classLabel: '5 D', representativeCode: await repCode('5 D') });
    expect((await call('GET', `/api/polls/${gridId}/calculation`, undefined, other.json.token)).status).toBe(404);
  });

  it('due chiusure sovrapposte applicano i bonus e creano il calendario una sola volta', async () => {
    const { rep, student, gridId, slots } = await setup('Race');
    for (const user of [rep, student]) for (const slot of slots) await call('POST', `/api/polls/${gridId}/vote`, { slotId: slot.id, voteScore: -60 }, user.json.token);
    overlapBatches();
    const results = await Promise.all([rep, student].map(() => call('POST', `/api/polls/${gridId}/assignments/run?force=1`, {}, rep.json.token)));
    expect(results.map(r => r.status).sort()).toEqual([200, 409]);
    expect((await env.DB.prepare("SELECT bonus_points FROM student_sacrifice_bonus WHERE subject = 'Race'").all()).results.map((r: any) => r.bonus_points)).toEqual([20, 20]);
    expect((await env.DB.prepare('SELECT COUNT(*) AS n FROM interrogation_calculations').first<any>()).n).toBe(1);
    expect((await call('GET', `/api/polls/${gridId}/assignments`, undefined, rep.json.token)).json.assignments).toHaveLength(2);
  });

  it('gli ultimi due invii simultanei chiudono automaticamente senza duplicare i bonus', async () => {
    const { rep, student, gridId, slots } = await setup('Auto');
    for (const user of [rep, student]) for (const slot of slots) await call('POST', `/api/polls/${gridId}/vote`, { slotId: slot.id, voteScore: -60 }, user.json.token);
    const base = env.DB;
    let arrived = 0;
    let release: () => void = () => {};
    const gate = new Promise<void>(resolve => { release = resolve; });
    env.DB = { prepare(sql: string) {
      const statement = base.prepare(sql);
      if (!sql.includes('INSERT INTO interrogation_submissions')) return statement;
      return { bind(...args: unknown[]) { const bound = statement.bind(...args); return { async run() {
        const result = await bound.run(); if (++arrived === 2) release(); await gate; return result;
      } }; } };
    }, batch: base.batch.bind(base) } as D1Database;
    const results = await Promise.all([rep, student].map(user => call('POST', `/api/polls/${gridId}/submit`, {}, user.json.token)));
    expect(results.map(r => r.status)).toEqual([200, 200]);
    expect((await base.prepare("SELECT bonus_points FROM student_sacrifice_bonus WHERE subject = 'Auto'").all()).results.map((r: any) => r.bonus_points)).toEqual([20, 20]);
  });

  it('se cambia un bonus durante il calcolo riparte dagli input aggiornati', async () => {
    const { rep, gridId } = await setup('Aggiornati');
    const base = env.DB;
    let first = true;
    env.DB = { prepare: base.prepare.bind(base), async batch(statements: D1PreparedStatement[]) {
      if (first) { first = false; await base.prepare('INSERT INTO student_sacrifice_bonus VALUES (?, ?, ?)').bind(rep.json.user.id, 'Aggiornati', 70).run(); }
      return base.batch(statements);
    } } as D1Database;
    expect((await call('POST', `/api/polls/${gridId}/assignments/run?force=1`, {}, rep.json.token)).status).toBe(200);
    const audit = await call('GET', `/api/polls/${gridId}/calculation`, undefined, rep.json.token);
    expect(audit.json.input.students[rep.json.user.id].bonus).toBe(70);
  });

  it('un errore nella transazione non lascia un sondaggio bloccato o bonus parziali', async () => {
    const { rep, gridId } = await setup();
    const base = env.DB;
    env.DB = { prepare: base.prepare.bind(base), batch(statements: D1PreparedStatement[]) {
      return base.batch([statements[0], { runSync() { throw new Error('Scrittura interrotta'); } } as unknown as D1PreparedStatement, ...statements.slice(1)]);
    } } as D1Database;
    expect((await call('POST', `/api/polls/${gridId}/assignments/run?force=1`, {}, rep.json.token)).status).toBe(500);
    expect((await base.prepare('SELECT COUNT(*) AS n FROM interrogation_calculations').first<any>()).n).toBe(0);
    env.DB = base;
    expect((await call('POST', `/api/polls/${gridId}/assignments/run?force=1`, {}, rep.json.token)).status).toBe(200);
  });

  it('la cancellazione dell’account cancella anche i suoi dati dalla fotografia e non riapre il sondaggio', async () => {
    const { rep, student, gridId } = await setup('Privacy', true);
    expect((await call('POST', `/api/polls/${gridId}/assignments/run?force=1`, {}, rep.json.token)).status).toBe(200);
    expect((await call('DELETE', '/api/users/me', { password: 'password123' }, student.json.token)).status).toBe(200);
    const audit = await call('GET', `/api/polls/${gridId}/calculation`, undefined, rep.json.token);
    expect(audit.json.redactedStudents).toBe(1);
    expect(JSON.stringify(audit.json)).not.toContain(student.json.user.id);
    expect((await call('GET', '/api/polls', undefined, rep.json.token)).json.polls[0].isCalculated).toBe(true);
    expect((await call('POST', `/api/polls/${gridId}/assignments/run?force=1`, {}, rep.json.token)).status).toBe(409);
  });

  it('gli scambi restano distinti dal risultato originale e una doppia conferma non li applica due volte', async () => {
    const { rep, student, gridId } = await setup();
    await call('POST', `/api/polls/${gridId}/assignments/run?force=1`, {}, rep.json.token);
    const before = (await call('GET', `/api/polls/${gridId}/assignments`, undefined, rep.json.token)).json.assignments;
    const swap = await call('POST', `/api/polls/${gridId}/swap-request`, { targetStudentId: student.json.user.id }, rep.json.token);
    overlapBatches();
    const confirms = await Promise.all([1, 2].map(() => call('PUT', `/api/polls/swap/${swap.json.swapId}/confirm`, { accept: true }, student.json.token)));
    expect(confirms.map(c => c.status).sort()).toEqual([200, 409]);
    const after = (await call('GET', `/api/polls/${gridId}/assignments`, undefined, rep.json.token)).json.assignments;
    expect(after.find((a: any) => a.studentId === rep.json.user.id).slotId).toBe(before.find((a: any) => a.studentId === student.json.user.id).slotId);
    const audit = (await call('GET', `/api/polls/${gridId}/calculation`, undefined, rep.json.token)).json;
    expect(audit.swaps).toHaveLength(1);
    expect(audit.originalResult[rep.json.user.id].slotId).toBe(before.find((a: any) => a.studentId === rep.json.user.id).slotId);
  });
});

describe('richieste in volo durante la chiusura del sondaggio', () => {
  it('un voto partito prima della chiusura non modifica i voti dopo la fotografia del calcolo', async () => {
    const rep = await register('prof', { representativeCode: await repCode() });
    const student = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject: 'Voto in volo', slots: [{ slotDate: '2090-12-01', capacity: 2 }] }, rep.json.token);
    const id = created.json.id;
    await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token);
    const slot = (await call('GET', `/api/polls/${id}`, undefined, rep.json.token)).json.slots[0];
    const base = env.DB;
    let started: () => void = () => {}, release: () => void = () => {};
    const ready = new Promise<void>(resolve => { started = resolve; });
    const gate = new Promise<void>(resolve => { release = resolve; });
    env.DB = { prepare(sql: string) {
      const statement = base.prepare(sql);
      if (!sql.includes('INSERT INTO interrogation_votes')) return statement;
      return { bind(...args: unknown[]) { const bound = statement.bind(...args); return { async run() {
        started(); await gate; return bound.run();
      } }; } };
    }, batch: base.batch.bind(base) } as D1Database;
    const vote = call('POST', `/api/polls/${id}/vote`, { slotId: slot.id, voteScore: -60 }, student.json.token);
    await ready;
    expect((await call('POST', `/api/polls/${id}/assignments/run?force=1`, {}, rep.json.token)).status).toBe(200);
    release();
    expect((await vote).status).toBe(409);
    expect((await base.prepare('SELECT COUNT(*) AS n FROM interrogation_votes').first<any>()).n).toBe(0);
    const audit = await call('GET', `/api/polls/${id}/calculation`, undefined, rep.json.token);
    expect(audit.json.originalResult[student.json.user.id].vote).toBeNull();
  });

  it('riprova con i bonus aggiornati quando due sondaggi della stessa materia chiudono insieme', async () => {
    const rep = await register('prof', { representativeCode: await repCode() });
    const id = rep.json.user.id;
    const grids = [];
    for (let i = 0; i < 2; i++) {
      const grid = await call('POST', '/api/polls', { subject: 'Materia', slots: [{ slotDate: `2090-12-0${i + 1}`, capacity: 1 }] }, rep.json.token);
      await call('PUT', `/api/polls/${grid.json.id}/publish`, {}, rep.json.token);
      const slot = (await call('GET', `/api/polls/${grid.json.id}`, undefined, rep.json.token)).json.slots[0];
      await call('POST', `/api/polls/${grid.json.id}/vote`, { slotId: slot.id, voteScore: -60 }, rep.json.token);
      grids.push(grid.json.id);
    }
    const base = env.DB;
    let arrived = 0, release: () => void = () => {};
    const gate = new Promise<void>(resolve => { release = resolve; });
    env.DB = { prepare: base.prepare.bind(base), async batch(statements: D1PreparedStatement[]) {
      if (++arrived === 2) release();
      await gate;
      return base.batch(statements);
    } } as D1Database;
    const results = await Promise.all(grids.map(grid => call('POST', `/api/polls/${grid}/assignments/run?force=1`, {}, rep.json.token)));
    expect(results.map(r => r.status)).toEqual([200, 200]);
    expect((await base.prepare("SELECT bonus_points FROM student_sacrifice_bonus WHERE student_id = ? AND subject = 'Materia'").bind(id).first<any>()).bonus_points).toBe(80);
    const snapshots = await Promise.all(grids.map(grid => call('GET', `/api/polls/${grid}/calculation`, undefined, rep.json.token)));
    expect(snapshots.map(s => s.json.originalResult[id].bonusBefore).sort((a, b) => a - b)).toEqual([0, 40]);
  });
});

describe('anteprima del nuovo algoritmo', () => {
  async function legacySetup(secondVote: number | null = -60) {
    const rep = await register('prof', { representativeCode: await repCode() });
    const student = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject: 'Anteprima', slots: [{ slotDate: '2090-12-01', capacity: 1 }, { slotDate: '2090-12-02', capacity: 1 }] }, rep.json.token);
    const id = created.json.id;
    await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token);
    const slots = (await call('GET', `/api/polls/${id}`, undefined, rep.json.token)).json.slots;
    for (const slot of slots) await call('POST', `/api/polls/${id}/vote`, { slotId: slot.id, voteScore: 50 }, rep.json.token);
    await call('POST', `/api/polls/${id}/vote`, { slotId: slots[0].id, voteScore: 50 }, student.json.token);
    if (secondVote !== null) await call('POST', `/api/polls/${id}/vote`, { slotId: slots[1].id, voteScore: secondVote }, student.json.token);
    // Risultato del vecchio greedy, anteriore al salvataggio delle fotografie.
    await env.DB.batch([
      env.DB.prepare('INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES(?,?,?)').bind('old-rep', slots[0].id, rep.json.user.id),
      env.DB.prepare('INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES(?,?,?)').bind('old-student', slots[1].id, student.json.user.id),
      env.DB.prepare('INSERT INTO student_sacrifice_bonus VALUES(?,?,?)').bind(student.json.user.id, 'Anteprima', 300),
    ]);
    return { rep, student, id, slots };
  }

  it('mostra i miglioramenti del calendario storico senza cambiare alcun dato', async () => {
    const { rep, student, id, slots } = await legacySetup();
    const tables = ['interrogation_assignments', 'interrogation_votes', 'student_sacrifice_bonus', 'interrogation_calculations', 'swap_requests'];
    const readTables = () => Promise.all(tables.map(t => env.DB.prepare(`SELECT * FROM ${t}`).all()));
    const before = await readTables();
    const preview = await call('GET', `/api/polls/${id}/assignments/preview`, undefined, rep.json.token);
    expect(preview.status).toBe(200);
    expect(preview.json).toMatchObject({ basis: 'VOTES_ONLY', originalAvailable: false, moved: 2, improved: 1, worsened: 0, totalStudents: 2 });
    expect(preview.json.before).toMatchObject({ green: 1, redLight: 1 });
    expect(preview.json.after).toMatchObject({ green: 2, redLight: 0 });
    expect(preview.json.assignments.find((a: any) => a.studentId === student.json.user.id)).toMatchObject({
      beforeDate: slots[1].slotDate, beforeVote: -60, afterDate: slots[0].slotDate, afterVote: 50, preferenceChange: 'IMPROVED'
    });
    expect(await readTables()).toEqual(before);
    expect((await call('GET', `/api/polls/${id}/assignments/preview?basis=ORIGINAL`, undefined, rep.json.token)).status).toBe(409);
  });

  it('distingue il giallo esplicito dalla risposta mancante', async () => {
    const { rep, id } = await legacySetup(null);
    const preview = await call('GET', `/api/polls/${id}/assignments/preview`, undefined, rep.json.token);
    expect(preview.json.before).toMatchObject({ missing: 1, yellow: 0 });
    expect(preview.json.after).toMatchObject({ missing: 0, green: 2 });
  });

  it('è accessibile solo al rappresentante della classe e non include nuovi iscritti', async () => {
    const { rep, student, id } = await legacySetup();
    await register('nuovo', { classCode: await classCodeOf(rep.json.token) });
    expect((await call('GET', `/api/polls/${id}/assignments/preview`, undefined, student.json.token)).status).toBe(403);
    const other = await register('altro', { classLabel: '5 D', representativeCode: await repCode('5 D') });
    expect((await call('GET', `/api/polls/${id}/assignments/preview`, undefined, other.json.token)).status).toBe(404);
    expect((await call('GET', `/api/polls/${id}/assignments/preview`, undefined, rep.json.token)).json.totalStudents).toBe(2);
    expect((await call('GET', `/api/polls/${id}/assignments/preview?basis=UNSUPPORTED`, undefined, rep.json.token)).status).toBe(400);
  });

  it('usa i bonus originali e mantiene gli scambi che hanno già lo stesso punteggio ottimo', async () => {
    const rep = await register('prof', { representativeCode: await repCode() });
    const student = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject: 'Fotografia', slots: [{ slotDate: '2090-12-01', capacity: 1 }, { slotDate: '2090-12-02', capacity: 1 }] }, rep.json.token);
    const id = created.json.id;
    await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token);
    const slots = (await call('GET', `/api/polls/${id}`, undefined, rep.json.token)).json.slots;
    for (const user of [rep, student]) for (const slot of slots) await call('POST', `/api/polls/${id}/vote`, { slotId: slot.id, voteScore: 50 }, user.json.token);
    await env.DB.prepare('INSERT INTO student_sacrifice_bonus VALUES(?,?,?)').bind(rep.json.user.id, 'Fotografia', 150).run();
    await call('POST', `/api/polls/${id}/assignments/run?force=1`, {}, rep.json.token);
    const swap = await call('POST', `/api/polls/${id}/swap-request`, { targetStudentId: student.json.user.id }, rep.json.token);
    await call('PUT', `/api/polls/swap/${swap.json.swapId}/confirm`, { accept: true }, student.json.token);
    const before = (await call('GET', `/api/polls/${id}/assignments`, undefined, rep.json.token)).json.assignments;
    const preview = await call('GET', `/api/polls/${id}/assignments/preview`, undefined, rep.json.token);
    expect(preview.status).toBe(200);
    expect(preview.json).toMatchObject({ basis: 'ORIGINAL', originalAvailable: true, acceptedSwaps: 1, moved: 0, improved: 0, worsened: 0 });
    for (const row of preview.json.assignments) expect(row.afterSlotId).toBe(before.find((a: any) => a.studentId === row.studentId).slotId);
    expect((await call('GET', `/api/polls/${id}/assignments/preview?basis=VOTES_ONLY`, undefined, rep.json.token)).json.basis).toBe('VOTES_ONLY');
  });
});

describe('confronto dei bonus e dei dati storici incompleti', () => {
  it('mostra anche chi peggiorerebbe e non usa i bonus già consumati dopo il calcolo', async () => {
    const rep = await register('prof', { representativeCode: await repCode() });
    const student = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject: 'Priorità', slots: [{ slotDate: '2090-12-01', capacity: 1 }, { slotDate: '2090-12-02', capacity: 1 }] }, rep.json.token);
    const id = created.json.id;
    await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token);
    const slots = (await call('GET', `/api/polls/${id}`, undefined, rep.json.token)).json.slots;
    for (const user of [rep, student]) {
      await call('POST', `/api/polls/${id}/vote`, { slotId: slots[0].id, voteScore: 50 }, user.json.token);
      await call('POST', `/api/polls/${id}/vote`, { slotId: slots[1].id, voteScore: 0 }, user.json.token);
    }
    await env.DB.prepare('INSERT INTO student_sacrifice_bonus VALUES(?,?,?)').bind(student.json.user.id, 'Priorità', 300).run();
    await call('POST', `/api/polls/${id}/assignments/run?force=1`, {}, rep.json.token);
    const swap = await call('POST', `/api/polls/${id}/swap-request`, { targetStudentId: student.json.user.id }, rep.json.token);
    await call('PUT', `/api/polls/swap/${swap.json.swapId}/confirm`, { accept: true }, student.json.token);
    const original = await call('GET', `/api/polls/${id}/assignments/preview?basis=ORIGINAL`, undefined, rep.json.token);
    expect(original.status).toBe(200);
    expect(original.json).toMatchObject({ moved: 2, improved: 1, worsened: 1 });
    expect(original.json.assignments.find((a: any) => a.studentId === rep.json.user.id).preferenceChange).toBe('WORSENED');
    const onlyVotes = await call('GET', `/api/polls/${id}/assignments/preview?basis=VOTES_ONLY`, undefined, rep.json.token);
    expect(onlyVotes.json).toMatchObject({ moved: 0, improved: 0, worsened: 0 });
    const automatic = await call('GET', `/api/polls/${id}/assignments/preview?basis=AUTO`, undefined, rep.json.token);
    expect(automatic.json.basis).toBe('ORIGINAL');
    expect(automatic.json.comparisons.map((p: any) => p.basis)).toEqual(['CURRENT_BONUSES', 'VOTES_ONLY']);
    expect(automatic.json.comparisons.every((p: any) => p.generatedAt === automatic.json.generatedAt)).toBe(true);
    expect(automatic.json.assignments.find((a: any) => a.studentId === student.json.user.id).bonusUsed).toBe(300);
    const current = await call('GET', `/api/polls/${id}/assignments/preview?basis=CURRENT_BONUSES`, undefined, rep.json.token);
    expect(current.json).toMatchObject({ basis: 'CURRENT_BONUSES', moved: 0 });
    expect(current.json.assignments.every((a: any) => a.bonusUsed === 0)).toBe(true);
  });

  it('se viene cancellato un account mostra solo una simulazione sui dati rimasti', async () => {
    const rep = await register('prof', { representativeCode: await repCode() });
    const student = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject: 'Cancellazione', slots: [{ slotDate: '2090-12-01', capacity: 2 }] }, rep.json.token);
    const id = created.json.id;
    await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token);
    await call('POST', `/api/polls/${id}/assignments/run?force=1`, {}, rep.json.token);
    await call('DELETE', '/api/users/me', { password: 'password123' }, student.json.token);
    const preview = await call('GET', `/api/polls/${id}/assignments/preview`, undefined, rep.json.token);
    expect(preview.json).toMatchObject({ basis: 'VOTES_ONLY', originalAvailable: false, historicalDataIncomplete: true, totalStudents: 1 });
    expect(JSON.stringify(preview.json)).not.toContain(student.json.user.id);
    expect((await call('GET', `/api/polls/${id}/assignments/preview?basis=ORIGINAL`, undefined, rep.json.token)).status).toBe(409);
  });
});

describe('bonus attuali fissati nella nuova anteprima', () => {
  it('fotografa i bonus alla generazione e non li modifica, senza cambiare il significato per i client precedenti', async () => {
    const rep = await register('prof', { representativeCode: await repCode() });
    const student = await register('alunno', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject: 'Bonus anteprima', slots: [{ slotDate: '2090-12-01', capacity: 1 }, { slotDate: '2090-12-02', capacity: 1 }] }, rep.json.token);
    const id = created.json.id;
    await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token);
    const slots = (await call('GET', `/api/polls/${id}`, undefined, rep.json.token)).json.slots;
    await env.DB.batch([
      env.DB.prepare('INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES(?,?,?)').bind('old-rep', slots[0].id, rep.json.user.id),
      env.DB.prepare('INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES(?,?,?)').bind('old-student', slots[1].id, student.json.user.id),
      env.DB.prepare('INSERT INTO student_sacrifice_bonus VALUES(?,?,?)').bind(student.json.user.id, 'Bonus anteprima', 120),
    ]);
    const legacy = await call('GET', `/api/polls/${id}/assignments/preview`, undefined, rep.json.token);
    expect(legacy.json.basis).toBe('VOTES_ONLY');
    const preview = await call('GET', `/api/polls/${id}/assignments/preview?basis=AUTO`, undefined, rep.json.token);
    expect(preview.status).toBe(200);
    expect(preview.json).toMatchObject({ basis: 'CURRENT_BONUSES', originalAvailable: false });
    const studentRow = preview.json.assignments.find((a: any) => a.studentId === student.json.user.id);
    expect(studentRow.bonusUsed).toBe(120);
    expect(preview.json.comparisons.map((p: any) => p.basis)).toEqual(['VOTES_ONLY']);
    expect(preview.json.comparisons[0].generatedAt).toBe(preview.json.generatedAt);
    expect(preview.json.comparisons[0].assignments.every((a: any) => a.bonusUsed === 0)).toBe(true);
    expect((await env.DB.prepare('SELECT bonus_points FROM student_sacrifice_bonus WHERE student_id = ?').bind(student.json.user.id).first<any>()).bonus_points).toBe(120);
    expect((await env.DB.prepare('SELECT COUNT(*) AS n FROM interrogation_calculations').first<any>()).n).toBe(0);
    await env.DB.prepare('UPDATE student_sacrifice_bonus SET bonus_points = 180 WHERE student_id = ?').bind(student.json.user.id).run();
    expect(studentRow.bonusUsed).toBe(120);
    const refreshed = await call('GET', `/api/polls/${id}/assignments/preview?basis=CURRENT_BONUSES`, undefined, rep.json.token);
    expect(refreshed.json.assignments.find((a: any) => a.studentId === student.json.user.id).bonusUsed).toBe(180);
    expect((await call('GET', `/api/polls/${id}/assignments/preview?basis=CURRENT_BONUSES`, undefined, student.json.token)).status).toBe(403);
  });
});

describe('pubblicazione e ripristino dei calendari rivisti', () => {
  async function setup(snapshot = false) {
    const rep = await register('revisionerep', { representativeCode: await repCode() });
    const student = await register('revisionestudente', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject: 'Revisione', slots: [{ slotDate: '2090-12-01', capacity: 1 }, { slotDate: '2090-12-02', capacity: 1 }] }, rep.json.token);
    const id = created.json.id;
    await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token);
    const slots = (await call('GET', `/api/polls/${id}`, undefined, rep.json.token)).json.slots;
    for (const slot of slots) await call('POST', `/api/polls/${id}/vote`, { slotId: slot.id, voteScore: 50 }, rep.json.token);
    await call('POST', `/api/polls/${id}/vote`, { slotId: slots[0].id, voteScore: 50 }, student.json.token);
    await call('POST', `/api/polls/${id}/vote`, { slotId: slots[1].id, voteScore: -60 }, student.json.token);
    await env.DB.batch([
      env.DB.prepare('INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES(?,?,?)').bind('revision-a1', slots[0].id, rep.json.user.id),
      env.DB.prepare('INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES(?,?,?)').bind('revision-a2', slots[1].id, student.json.user.id),
      env.DB.prepare('INSERT INTO student_sacrifice_bonus VALUES(?,?,?)').bind(student.json.user.id, 'Revisione', 120),
    ]);
    if (snapshot) {
      const input = { subject: 'Revisione', closesAt: null, slots: slots.map((s: any) => ({ id: s.id, date: s.slotDate, capacity: s.capacity })), students: {
        [rep.json.user.id]: { bonus: 0, submitted: 1, votes: { [slots[0].id]: 50, [slots[1].id]: 50 } },
        [student.json.user.id]: { bonus: 80, submitted: 1, votes: { [slots[0].id]: 50, [slots[1].id]: -60 } },
      } };
      await env.DB.prepare(`INSERT INTO interrogation_calculations(grid_id,run_id,algorithm_version,input_json,result_json,rules_json) VALUES(?,?,'legacy-snapshot',?,?,?)`)
        .bind(id, `old:${id}`, JSON.stringify(input), JSON.stringify({ [rep.json.user.id]: { bonusAfter: 0 }, [student.json.user.id]: { bonusAfter: 120 } }), JSON.stringify(POLL_RULES)).run();
    }
    const preview = async (basis = 'CURRENT_BONUSES') => (await call('GET', `/api/polls/${id}/assignments/preview?basis=${basis}`, undefined, rep.json.token)).json;
    const publish = (p: any, token = rep.json.token) => call('POST', `/api/polls/${id}/assignments/revisions`, { basis: p.basis, revisionToken: p.revisionToken }, token);
    const restore = (p: any, token = rep.json.token) => call('POST', `/api/polls/${id}/assignments/revisions/${p.activeRevisionId}/restore`, { revisionToken: p.revisionToken }, token);
    return { rep, student, id, slots, preview, publish, restore };
  }

  it('pubblica la precisa anteprima, sostituisce le date riconosciute e ripristina senza duplicare bonus o eventi', async () => {
    const { rep, student, id, slots, preview, publish, restore } = await setup();
    const classId = (await env.DB.prepare('SELECT class_id FROM users WHERE id=?').bind(rep.json.user.id).first<any>()).class_id;
    const old = await call('POST', '/api/calendar', { title: 'Interrogazione di Revisione', eventDate: slots[0].slotDate, category: 'INTERROGAZIONE', isForAll: true, isAiGenerated: true, notes: `Studenti: ${rep.json.user.firstName} ${rep.json.user.lastName}` }, rep.json.token);
    expect(old.status).toBe(201);
    await env.DB.prepare(`INSERT INTO calendar_events(id,title,event_date,category,class_id,notes) VALUES('unrelated','Interrogazione di Revisione','2090-12-05','INTERROGAZIONE',?,'Nota manuale')`).bind(classId).run();
    const oldRows = (await env.DB.prepare('SELECT * FROM calendar_events ORDER BY id').all()).results;
    const pending = await call('POST', `/api/polls/${id}/swap-request`, { targetStudentId: student.json.user.id }, rep.json.token);
    const p = await preview();
    expect(p).toMatchObject({ moved: 2, bonusPolicy: 'PRESERVE', canPublish: true });
    const published = await publish(p);
    expect(published.status).toBe(200);
    expect((await publish(p)).status).toBe(409);
    const assignments = (await call('GET', `/api/polls/${id}/assignments`, undefined, rep.json.token)).json.assignments;
    for (const a of p.assignments) expect(assignments.find((r: any) => r.studentId === a.studentId).slotId).toBe(a.afterSlotId);
    expect((await env.DB.prepare('SELECT bonus_points FROM student_sacrifice_bonus WHERE student_id=?').bind(student.json.user.id).first<any>()).bonus_points).toBe(120);
    expect((await env.DB.prepare('SELECT status FROM swap_requests WHERE id=?').bind(pending.json.swapId).first<any>()).status).toBe('REJECTED');
    const events = (await env.DB.prepare('SELECT * FROM calendar_events').all<any>()).results;
    expect(events.filter(e => e.poll_grid_id === id)).toHaveLength(2);
    expect(events.some(e => e.id === old.json.id)).toBe(false);
    expect(events.find(e => e.id === 'unrelated')?.notes).toBe('Nota manuale');
    const active = await preview();
    expect(active).toMatchObject({ canPublish: false, activeRevisionId: published.json.revisionId });
    expect((await restore(active)).status).toBe(200);
    expect((await restore(active)).status).toBe(409);
    expect((await env.DB.prepare('SELECT * FROM calendar_events ORDER BY id').all()).results).toEqual(oldRows);
    expect((await env.DB.prepare('SELECT slot_id FROM interrogation_assignments WHERE id=?').bind('revision-a1').first<any>()).slot_id).toBe(slots[0].id);
    expect((await env.DB.prepare('SELECT status FROM swap_requests WHERE id=?').bind(pending.json.swapId).first<any>()).status).toBe('REJECTED');
    expect((await publish(await preview())).status).toBe(200);
  });

  it('riconcilia i bonus soltanto con la fotografia completa e ripristina i saldi precedenti', async () => {
    const { id, student, preview, publish, restore } = await setup(true);
    const initial = await env.DB.prepare('SELECT * FROM interrogation_calculations WHERE grid_id=?').bind(id).first();
    const p = await preview('ORIGINAL');
    expect(p).toMatchObject({ bonusPolicy: 'RECONCILE', originalAvailable: true });
    expect((await publish(p)).status).toBe(200);
    expect((await env.DB.prepare('SELECT bonus_points FROM student_sacrifice_bonus WHERE student_id=?').bind(student.json.user.id).first<any>()).bonus_points).toBe(0);
    expect((await restore(await preview('ORIGINAL'))).status).toBe(200);
    expect((await env.DB.prepare('SELECT bonus_points FROM student_sacrifice_bonus WHERE student_id=?').bind(student.json.user.id).first<any>()).bonus_points).toBe(120);
    expect(await env.DB.prepare('SELECT * FROM interrogation_calculations WHERE grid_id=?').bind(id).first()).toEqual(initial);
  });

  it('rifiuta anteprime superate da bonus, calendario e operazioni concorrenti', async () => {
    const { student, preview, publish } = await setup();
    const p = await preview();
    await env.DB.prepare('UPDATE student_sacrifice_bonus SET bonus_points=180 WHERE student_id=?').bind(student.json.user.id).run();
    expect((await publish(p)).status).toBe(409);
    const fresh = await preview();
    const originalBatch = env.DB.batch.bind(env.DB);
    env.DB.batch = async (statements: D1PreparedStatement[]) => {
      await env.DB.prepare('UPDATE student_sacrifice_bonus SET bonus_points=200 WHERE student_id=?').bind(student.json.user.id).run();
      return originalBatch(statements);
    };
    expect((await publish(fresh)).status).toBe(409);
    env.DB.batch = originalBatch;
    expect((await env.DB.prepare('SELECT COUNT(*) n FROM interrogation_revisions').first<any>()).n).toBe(0);
  });

  it('non sovrascrive i bonus cambiati dopo la pubblicazione durante il ripristino', async () => {
    const { student, preview, publish, restore } = await setup();
    expect((await publish(await preview())).status).toBe(200);
    const active = await preview();
    await env.DB.prepare('UPDATE student_sacrifice_bonus SET bonus_points=160 WHERE student_id=?').bind(student.json.user.id).run();
    expect((await restore(active)).status).toBe(409);
    expect((await restore(await preview())).status).toBe(409);
    expect((await env.DB.prepare('SELECT bonus_points FROM student_sacrifice_bonus WHERE student_id=?').bind(student.json.user.id).first<any>()).bonus_points).toBe(160);
  });

  it('nega pubblicazione e ripristino agli studenti e ai rappresentanti di altre classi', async () => {
    const { student, preview, publish, restore } = await setup();
    const other = await register('revisionerepaltro', { classLabel: '5 Z', representativeCode: await repCode('5 Z') });
    const p = await preview();
    expect((await publish(p, student.json.token)).status).toBe(403);
    expect((await publish(p, other.json.token)).status).toBe(409);
    expect((await publish(p)).status).toBe(200);
    const active = await preview();
    expect((await restore(active, student.json.token)).status).toBe(403);
    expect((await restore(active, other.json.token)).status).toBe(409);
  });

  it('annulla l’intera transazione se la sincronizzazione del calendario fallisce', async () => {
    const { id, preview, publish } = await setup();
    const before = (await env.DB.prepare('SELECT * FROM interrogation_assignments ORDER BY id').all()).results;
    const db = env.DB;
    const originalBatch = db.batch.bind(db);
    // Forza un errore certo di chiave esterna dentro la medesima transazione.
    db.batch = async (statements: D1PreparedStatement[]) => originalBatch([...statements, db.prepare("INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES('failure','missing','missing')")]);
    expect((await publish(await preview())).status).toBe(500);
    db.batch = originalBatch;
    expect((await env.DB.prepare('SELECT * FROM interrogation_assignments ORDER BY id').all()).results).toEqual(before);
    expect((await env.DB.prepare('SELECT COUNT(*) n FROM interrogation_revisions WHERE grid_id=?').bind(id).first<any>()).n).toBe(0);
    expect((await env.DB.prepare('SELECT COUNT(*) n FROM calendar_events WHERE poll_grid_id=?').bind(id).first<any>()).n).toBe(0);
  });

  it('mantiene i bonus se un altro calcolo della materia è successivo alla fotografia iniziale', async () => {
    const { rep, student, preview, publish } = await setup(true);
    expect((await preview('ORIGINAL')).bonusPolicy).toBe('RECONCILE');
    const other = await call('POST', '/api/polls', { subject: 'Revisione', slots: [{ slotDate: '2091-01-01', capacity: 2 }] }, rep.json.token);
    await env.DB.prepare("INSERT INTO interrogation_calculations(grid_id,run_id,algorithm_version,calculated_at) VALUES(?,?,'global-score-v1','2091-01-01')").bind(other.json.id, 'later').run();
    const p = await preview('ORIGINAL');
    expect(p.bonusPolicy).toBe('PRESERVE');
    expect((await publish(p)).status).toBe(200);
    expect((await env.DB.prepare('SELECT bonus_points FROM student_sacrifice_bonus WHERE student_id=?').bind(student.json.user.id).first<any>()).bonus_points).toBe(120);
  });

  it('blocca un ripristino concorrente e mostra gli spostamenti di ritorno', async () => {
    const { student, preview, publish, restore } = await setup(true);
    expect((await publish(await preview('ORIGINAL'))).status).toBe(200);
    const active = await preview();
    expect(active.canRestore).toBe(true);
    expect(active.restoreAssignments.filter((a: any) => a.changed)).toHaveLength(2);
    const originalBatch = env.DB.batch.bind(env.DB);
    env.DB.batch = async (statements: D1PreparedStatement[]) => {
      await env.DB.prepare('UPDATE student_sacrifice_bonus SET bonus_points=20 WHERE student_id=?').bind(student.json.user.id).run();
      return originalBatch(statements);
    };
    expect((await restore(active)).status).toBe(409);
    env.DB.batch = originalBatch;
    expect((await preview()).canRestore).toBe(false);
    expect((await env.DB.prepare('SELECT bonus_points FROM student_sacrifice_bonus WHERE student_id=?').bind(student.json.user.id).first<any>()).bonus_points).toBe(20);
  });

  it('rimuove i dati personali dalle revisioni quando uno studente cancella l’account', async () => {
    const { student, preview, publish, restore } = await setup();
    expect((await publish(await preview())).status).toBe(200);
    expect((await call('DELETE', '/api/users/me', { password: 'password123' }, student.json.token)).status).toBe(200);
    const row = await env.DB.prepare('SELECT before_state,after_state FROM interrogation_revisions').first<any>();
    expect(row).toEqual({ before_state: null, after_state: null });
    expect((await restore(await preview())).status).toBe(409);
  });
});

describe('sincronizzazione del calendario dei sondaggi e PDF', () => {
  async function setup() {
    const rep = await register('calendariorep', { representativeCode: await repCode() });
    const student = await register('calendariostudente', { classCode: await classCodeOf(rep.json.token) });
    const created = await call('POST', '/api/polls', { subject: 'Calendario', slots: [{ slotDate: '2090-12-01', capacity: 1 }, { slotDate: '2090-12-02', capacity: 1 }] }, rep.json.token);
    const id = created.json.id;
    await call('PUT', `/api/polls/${id}/publish`, {}, rep.json.token);
    const slots = (await call('GET', `/api/polls/${id}`, undefined, rep.json.token)).json.slots;
    for (const slot of slots) await call('POST', `/api/polls/${id}/vote`, { slotId: slot.id, voteScore: 50 }, rep.json.token);
    await call('POST', `/api/polls/${id}/vote`, { slotId: slots[0].id, voteScore: 50 }, student.json.token);
    await call('POST', `/api/polls/${id}/vote`, { slotId: slots[1].id, voteScore: -60 }, student.json.token);
    await env.DB.batch([
      env.DB.prepare('INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES(?,?,?)').bind('sync-a1', slots[0].id, rep.json.user.id),
      env.DB.prepare('INSERT INTO interrogation_assignments(id,slot_id,student_id) VALUES(?,?,?)').bind('sync-a2', slots[1].id, student.json.user.id),
      env.DB.prepare('INSERT INTO student_sacrifice_bonus VALUES(?,?,?)').bind(student.json.user.id, 'Calendario', 90),
    ]);
    const old = await call('POST', '/api/calendar', { title: 'Interrogazione di Calendario', eventDate: slots[0].slotDate, category: 'INTERROGAZIONE', isForAll: true, isAiGenerated: false, notes: 'Vecchio elenco annotato a mano' }, rep.json.token);
    expect(old.status).toBe(201);
    const preview = async () => (await call('GET', `/api/polls/${id}/calendar/preview`, undefined, rep.json.token)).json;
    const sync = (p: any, ids: string[], token = rep.json.token) => call('POST', `/api/polls/${id}/calendar/sync`, { syncToken: p.syncToken, replaceEventIds: ids }, token);
    return { rep, student, id, slots, oldId: old.json.id, preview, sync };
  }

  it('sostituisce le vecchie date scelte, aggiorna quelle collegate e non duplica a una seconda sincronizzazione', async () => {
    const { id, oldId, preview, sync } = await setup();
    const before = (await env.DB.prepare('SELECT * FROM interrogation_assignments ORDER BY id').all()).results;
    const bonus = (await env.DB.prepare('SELECT * FROM student_sacrifice_bonus').all()).results;
    const p = await preview();
    expect(p.dates).toHaveLength(2);
    expect(p.previousEvents).toEqual([expect.objectContaining({ id: oldId, selectedByDefault: false })]);
    const result = await sync(p, [oldId]);
    expect(result).toMatchObject({ status: 200, json: { success: true, dateCount: 2, replacedCount: 1 } });
    expect(await env.DB.prepare('SELECT id FROM calendar_events WHERE id=?').bind(oldId).first()).toBeNull();
    expect((await env.DB.prepare('SELECT COUNT(*) n FROM calendar_events WHERE poll_grid_id=?').bind(id).first<any>()).n).toBe(2);
    const refreshed = await preview();
    expect(refreshed).toMatchObject({ linkedCount: 2, previousEvents: [] });
    expect((await sync(refreshed, [])).status).toBe(200);
    expect((await env.DB.prepare('SELECT COUNT(*) n FROM calendar_events').first<any>()).n).toBe(2);
    expect((await env.DB.prepare('SELECT * FROM interrogation_assignments ORDER BY id').all()).results).toEqual(before);
    expect((await env.DB.prepare('SELECT * FROM student_sacrifice_bonus').all()).results).toEqual(bonus);
  });

  it('conserva eventi non selezionati, di circolari e collegati ad altri sondaggi', async () => {
    const { rep, id, preview, sync } = await setup();
    const classId = (await env.DB.prepare('SELECT class_id FROM users WHERE id=?').bind(rep.json.user.id).first<any>()).class_id;
    await env.DB.prepare(`INSERT INTO calendar_events(id,title,event_date,category,class_id,circular_number) VALUES('circular','Interrogazione di Calendario','2090-12-04','INTERROGAZIONE',?,42)`).bind(classId).run();
    const otherGrid = await call('POST', '/api/polls', { subject: 'Calendario', slots: [{ slotDate: '2091-01-01', capacity: 2 }] }, rep.json.token);
    await env.DB.prepare(`INSERT INTO calendar_events(id,title,event_date,category,class_id,poll_grid_id) VALUES('other-linked','Interrogazione di Calendario','2091-01-01','INTERROGAZIONE',?,?)`).bind(classId, otherGrid.json.id).run();
    const p = await preview();
    expect(p.previousEvents.some((e: any) => e.id === 'other-linked')).toBe(false);
    expect((await sync(p, ['other-linked'])).status).toBe(409);
    expect(p.previousEvents.some((e: any) => e.id === 'circular')).toBe(false);
    expect((await sync(p, ['circular'])).status).toBe(409);
    expect((await sync(p, [])).status).toBe(200);
    expect((await env.DB.prepare('SELECT COUNT(*) n FROM calendar_events WHERE poll_grid_id IS NULL').first<any>()).n).toBe(2);
  });

  it('conserva il ripristino della revisione dopo la sostituzione esplicita di una vecchia data', async () => {
    const { rep, id, oldId, preview, sync } = await setup();
    const original = await env.DB.prepare('SELECT * FROM calendar_events WHERE id=?').bind(oldId).first();
    const p = (await call('GET', `/api/polls/${id}/assignments/preview?basis=AUTO`, undefined, rep.json.token)).json;
    expect((await call('POST', `/api/polls/${id}/assignments/revisions`, { basis: p.basis, revisionToken: p.revisionToken }, rep.json.token)).status).toBe(200);
    expect((await sync(await preview(), [oldId])).status).toBe(200);
    const active = (await call('GET', `/api/polls/${id}/assignments/preview?basis=AUTO`, undefined, rep.json.token)).json;
    expect(active.canRestore).toBe(true);
    expect((await call('POST', `/api/polls/${id}/assignments/revisions/${active.activeRevisionId}/restore`, { revisionToken: active.revisionToken }, rep.json.token)).status).toBe(200);
    expect(await env.DB.prepare('SELECT * FROM calendar_events WHERE id=?').bind(oldId).first()).toEqual(original);
    expect((await env.DB.prepare('SELECT COUNT(*) n FROM calendar_events').first<any>()).n).toBe(1);
  });

  it('non ripristina fotografie cancellate durante una sincronizzazione concorrente', async () => {
    const { rep, id, preview, sync } = await setup();
    const unassigned = await register('nonassegnato', { classCode: await classCodeOf(rep.json.token) });
    const p = (await call('GET', `/api/polls/${id}/assignments/preview?basis=AUTO`, undefined, rep.json.token)).json;
    expect((await call('POST', `/api/polls/${id}/assignments/revisions`, { basis: p.basis, revisionToken: p.revisionToken }, rep.json.token)).status).toBe(200);
    const data = await preview();
    const originalBatch = env.DB.batch.bind(env.DB);
    env.DB.batch = async (statements: D1PreparedStatement[]) => {
      await env.DB.prepare('DELETE FROM users WHERE id=?').bind(unassigned.json.user.id).run();
      return originalBatch(statements);
    };
    expect((await sync(data, [])).status).toBe(200);
    env.DB.batch = originalBatch;
    expect(await env.DB.prepare('SELECT before_state,after_state FROM interrogation_revisions').first()).toEqual({ before_state: null, after_state: null });
  });

  it('rifiuta modifiche concorrenti e non elimina vecchie date con un’anteprima superata', async () => {
    const { oldId, preview, sync } = await setup();
    const p = await preview();
    const originalBatch = env.DB.batch.bind(env.DB);
    env.DB.batch = async (statements: D1PreparedStatement[]) => {
      await env.DB.prepare("UPDATE calendar_events SET notes='Modifica successiva' WHERE id=?").bind(oldId).run();
      return originalBatch(statements);
    };
    expect((await sync(p, [oldId])).status).toBe(409);
    env.DB.batch = originalBatch;
    expect((await env.DB.prepare('SELECT notes FROM calendar_events WHERE id=?').bind(oldId).first<any>()).notes).toBe('Modifica successiva');
    expect((await env.DB.prepare('SELECT COUNT(*) n FROM interrogation_calendar_syncs').first<any>()).n).toBe(0);
  });

  it('limita la sincronizzazione al rappresentante della classe', async () => {
    const { id, student, oldId, preview, sync } = await setup();
    const p = await preview();
    expect((await sync(p, [oldId], student.json.token)).status).toBe(403);
    expect((await call('GET', `/api/polls/${id}/calendar/preview`, undefined, student.json.token)).status).toBe(403);
    const other = await register('calendarioaltro', { classLabel: '5 W', representativeCode: await repCode('5 W') });
    expect((await call('GET', `/api/polls/${id}/calendar/preview`, undefined, other.json.token)).status).toBe(404);
    expect((await sync(p, [oldId], other.json.token)).status).toBe(409);
  });

  it('esporta un PDF privato con gli stessi permessi dei risultati, senza copia cache permanente', async () => {
    const { id, rep, student } = await setup();
    async function pdf(token: string) {
      return worker.fetch(new Request(`https://api.test/api/polls/${id}/assignments/pdf`, { headers: { Authorization: `Bearer ${token}` } }), env, ctx);
    }
    const response = await pdf(student.json.token);
    expect(response.status).toBe(200);
    expect(response.headers.get('Content-Type')).toBe('application/pdf');
    expect(response.headers.get('Cache-Control')).toBe('private, no-store');
    const bytes = new Uint8Array(await response.arrayBuffer());
    expect(new TextDecoder().decode(bytes.slice(0, 5))).toBe('%PDF-');
    const other = await register('pdfaltro', { classLabel: '5 V', representativeCode: await repCode('5 V') });
    expect((await pdf(other.json.token)).status).toBe(404);
    await env.DB.prepare('UPDATE interrogation_grids SET audience_json=? WHERE id=?').bind(JSON.stringify([rep.json.user.id]), id).run();
    expect((await pdf(student.json.token)).status).toBe(404);
    expect((await pdf(rep.json.token)).status).toBe(200);
  });
});

describe('modifica manuale degli eventi del calendario', () => {
  it('salva titolo e data e permette di cancellare ora e note mantenendo i permessi di classe', async () => {
    const rep = await register('editcalrep', { representativeCode: await repCode() });
    const student = await register('editcalstud', { classCode: await classCodeOf(rep.json.token) });
    const other = await register('editcalother', { classLabel: '5 H', representativeCode: await repCode('5 H') });
    const created = await call('POST', '/api/calendar', { title: 'Evento originale', eventDate: '2026-12-03', startTime: '09:00', category: 'INTERROGAZIONE', notes: 'Note precedenti', isForAll: true }, rep.json.token);
    expect(created.status).toBe(201);
    const path = `/api/calendar/${created.json.id}`;
    const update = { title: 'Evento corretto', eventDate: '2026-12-04', startTime: null, category: 'VERIFICA', notes: null };
    expect((await call('PUT', path, update, student.json.token)).status).toBe(403);
    expect((await call('PUT', path, update, other.json.token)).status).toBe(404);
    expect((await call('PUT', path, update, rep.json.token)).status).toBe(200);
    const list = await call('GET', '/api/calendar', undefined, rep.json.token);
    expect(list.json.events.find((e: any) => e.id === created.json.id)).toMatchObject({ title: 'Evento corretto', eventDate: '2026-12-04', startTime: null, category: 'VERIFICA', notes: null });
  });

  it('updates recipients, validates class membership and preserves them for older clients', async () => {
    const rep = await register('editreciprep', { representativeCode: await repCode() });
    const student = await register('editrecipstud', { classCode: await classCodeOf(rep.json.token) });
    const other = await register('editrecipother', { classLabel: '5 H', representativeCode: await repCode('5 H') });
    const created = await call('POST', '/api/calendar', { title: 'Evento', eventDate: '2026-12-03', category: 'ALTRO', isForAll: true }, rep.json.token);
    const path = `/api/calendar/${created.json.id}`;
    const specific = {isForAll:false,visibleToUserIds:[student.json.user.id]};
    expect((await call('PUT',path,specific,student.json.token)).status).toBe(403);
    for(const body of [{isForAll:false,visibleToUserIds:[]},{isForAll:false,visibleToUserIds:[other.json.user.id]},{isForAll:false,visibleToUserIds:'bad'},{isForAll:'bad'},{visibleToUserIds:[student.json.user.id]}]){
      expect((await call('PUT',path,body,rep.json.token)).status).toBe(400);
    }
    expect((await call('PUT',path,specific,rep.json.token)).status).toBe(200);
    expect((await call('PUT',path,{title:'Corretto',isForAll:null,visibleToUserIds:null},rep.json.token)).status).toBe(200);
    let list = await call('GET','/api/calendar',undefined,rep.json.token);
    expect(list.json.events.find((e:any)=>e.id===created.json.id)).toMatchObject({...specific,title:'Corretto'});
    expect((await call('PUT',path,{isForAll:true,visibleToUserIds:null},rep.json.token)).status).toBe(200);
    list = await call('GET','/api/calendar',undefined,student.json.token);
    expect(list.json.events.find((e:any)=>e.id===created.json.id)).toMatchObject({isForAll:true,visibleToUserIds:null});
  });

  it('rifiuta date inesistenti o di tipo errato senza alterare l’evento', async () => {
    const rep = await register('editcaldate', { representativeCode: await repCode() });
    const created = await call('POST', '/api/calendar', { title: 'Data da modificare', eventDate: '2026-12-03', category: 'ALTRO', isForAll: true }, rep.json.token);
    for (const date of ['2026-02-30', '2026-13-01', 12345]) {
      expect((await call('PUT', `/api/calendar/${created.json.id}`, { eventDate: date }, rep.json.token)).status).toBe(400);
    }
    const list = await call('GET', '/api/calendar', undefined, rep.json.token);
    expect(list.json.events.find((e: any) => e.id === created.json.id).eventDate).toBe('2026-12-03');
    expect((await call('PUT', `/api/calendar/${created.json.id}`, { eventDate: '2028-02-29' }, rep.json.token)).status).toBe(200);
  });
});
