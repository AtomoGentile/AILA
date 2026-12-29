import { readFileSync } from 'node:fs';
import { DatabaseSync } from 'node:sqlite';
import { describe, expect, it } from 'vitest';
import worker from '../src/index';
import { CURRENT_PRIVACY_VERSION } from '../src/privacy';
import { recordAnalyticsBatch, recordServerAnalyticsError } from '../src/services/analytics';
import { createD1 } from './d1shim';

const ADMIN_SECRET = 'super-secret-admin-key-1234';
const JWT_SECRET = 'super-secret-jwt-key-1234567890';
const ctx = { waitUntil() {}, passThroughOnException() {} } as unknown as ExecutionContext;

function makeEnv(d1: D1Database) {
  return {
    DB: d1,
    JWT_SECRET,
    ADMIN_SECRET,
    WEB_ORIGINS: 'https://aila-scuola.pages.dev',
  } as unknown as Env;
}

async function req(
  env: Env,
  path: string,
  opts: { method?: string; body?: unknown; token?: string; admin?: boolean } = {}
) {
  const headers: Record<string, string> = {};
  if (opts.body !== undefined) headers['Content-Type'] = 'application/json';
  if (opts.token) headers.Authorization = `Bearer ${opts.token}`;
  if (opts.admin) headers['X-Admin-Secret'] = ADMIN_SECRET;
  const res = await worker.fetch(
    new Request(`https://api.test${path}`, {
      method: opts.method ?? 'GET',
      headers,
      body: opts.body !== undefined ? JSON.stringify(opts.body) : undefined,
    }),
    env,
    ctx
  );
  const json = await res.json().catch(() => null);
  return { res, json };
}

describe('migration 039', () => {
  it('applies cleanly on an existing users table and creates analytics tables', () => {
    const db = new DatabaseSync(':memory:');
    try {
      db.exec(`
        CREATE TABLE users (
          id TEXT PRIMARY KEY,
          first_name TEXT NOT NULL,
          last_name TEXT NOT NULL,
          username TEXT UNIQUE NOT NULL,
          password_hash TEXT NOT NULL,
          role TEXT NOT NULL DEFAULT 'STUDENT',
          class_id TEXT NOT NULL DEFAULT 'DEFAULT_CLASS',
          signature_expires_at TEXT,
          created_at DATETIME DEFAULT CURRENT_TIMESTAMP
        );
        INSERT INTO users (id, first_name, last_name, username, password_hash)
        VALUES ('u1', 'Mario', 'Rossi', 'mario', 'hash:salt');
      `);
      db.exec(readFileSync(new URL('../migrations/039_analytics_and_privacy_consent.sql', import.meta.url), 'utf8'));
      const user = db.prepare('SELECT privacy_accepted_version, analytics_opt_out, analytics_admin_excluded FROM users WHERE id = ?').get('u1') as Record<string, unknown>;
      expect(user.privacy_accepted_version).toBeNull();
      expect(user.analytics_opt_out).toBe(0);
      expect(user.analytics_admin_excluded).toBe(0);
      const tables = db.prepare("SELECT name FROM sqlite_master WHERE type = 'table' AND name LIKE 'analytics_%' ORDER BY name").all() as Array<{ name: string }>;
      expect(tables.map((t) => t.name)).toEqual([
        'analytics_daily_counters',
        'analytics_daily_presence',
        'analytics_daily_sections',
      ]);
    } finally {
      db.close();
    }
  });
});

describe('privacy consent and analytics', () => {
  it('returns privacy version fields, supports mandatory accept and opt-out', async () => {
    const { d1, db } = createD1();
    try {
      const env = makeEnv(d1);

      const reg = await req(env, '/api/auth/register', {
        method: 'POST',
        body: {
          firstName: 'Giulia',
          lastName: 'Verdi',
          username: 'giulia.v',
          password: 'Password123!',
          heightCm: 165,
          classLabel: '4 B',
        },
      });
      expect(reg.res.status).toBe(201);
      expect(reg.json.user.privacyAcceptedVersion).toBeNull();
      expect(reg.json.user.requiredPrivacyVersion).toBe(CURRENT_PRIVACY_VERSION);
      expect(reg.json.user.analyticsEnabled).toBe(true);
      const token = reg.json.token as string;
      const userId = reg.json.user.id as string;

      // Reject outdated privacy version
      const badAccept = await req(env, '/api/users/me/privacy-accept', {
        method: 'POST',
        token,
        body: { version: '2020-01-01' },
      });
      expect(badAccept.res.status).toBe(400);

      // Accept current privacy version
      const okAccept = await req(env, '/api/users/me/privacy-accept', {
        method: 'POST',
        token,
        body: { version: CURRENT_PRIVACY_VERSION },
      });
      expect(okAccept.res.status).toBe(200);
      expect(okAccept.json.privacyAcceptedVersion).toBe(CURRENT_PRIVACY_VERSION);

      const me = await req(env, '/api/users/me', { token });
      expect(me.res.status).toBe(200);
      expect(me.json.privacyAcceptedVersion).toBe(CURRENT_PRIVACY_VERSION);
      expect(me.json.requiredPrivacyVersion).toBe(CURRENT_PRIVACY_VERSION);
      expect(me.json.analyticsEnabled).toBe(true);

      // Invalid platform rejected
      const badEvent = await req(env, '/api/analytics/events', {
        method: 'POST',
        token,
        body: { platform: 'windows', appVersion: '2.0.8-beta.12', open: true },
      });
      expect(badEvent.res.status).toBe(400);

      // Valid event recorded with pseudonymized ID (never raw user_id) and YYYY-MM-DD day only
      const goodEvent = await req(env, '/api/analytics/events', {
        method: 'POST',
        token,
        body: {
          platform: 'android',
          appVersion: '2.0.8-beta.12',
          open: true,
          sections: { circolari: 2, mappa: 1, invalid_sec: 9 },
          actions: { summary_read: 1, vote_cast: 2, invalid_act: 9 },
          errors: { ai: 1 },
        },
      });
      expect(goodEvent.res.status).toBe(200);
      expect(goodEvent.json.recorded).toBe(true);

      const presenceRows = db.prepare('SELECT day, anon_id, platform, app_version FROM analytics_daily_presence').all() as Array<Record<string, string>>;
      expect(presenceRows).toHaveLength(1);
      expect(presenceRows[0].day).toMatch(/^\d{4}-\d{2}-\d{2}$/);
      expect(presenceRows[0].anon_id).not.toBe(userId);
      expect(presenceRows[0].anon_id).toHaveLength(32);

      // User opts out -> future events are ignored
      const optOut = await req(env, '/api/users/me/analytics', {
        method: 'PUT',
        token,
        body: { enabled: false },
      });
      expect(optOut.res.status).toBe(200);
      expect(optOut.json.analyticsEnabled).toBe(false);

      const ignoredEvent = await req(env, '/api/analytics/events', {
        method: 'POST',
        token,
        body: { platform: 'android', appVersion: '2.0.8-beta.12', actions: { proposal_created: 5 } },
      });
      expect(ignoredEvent.res.status).toBe(200);
      expect(ignoredEvent.json.recorded).toBe(false);

      const proposalCounter = db.prepare("SELECT SUM(count) AS n FROM analytics_daily_counters WHERE metric = 'action:proposal_created'").get() as { n: number | null };
      expect(proposalCounter.n).toBeNull();
    } finally {
      db.close();
    }
  });

  it('supports admin exclusions and monthly/annual analytics reports with frequency buckets', async () => {
    const { d1, db } = createD1();
    try {
      const env = makeEnv(d1);

      const u1 = await req(env, '/api/auth/register', {
        method: 'POST',
        body: {
          firstName: 'Luca',
          lastName: 'Bianchi',
          username: 'luca.b',
          password: 'Password123!',
          heightCm: 175,
          classLabel: '4 B',
          acceptedPrivacyVersion: CURRENT_PRIVACY_VERSION,
        },
      });
      expect(u1.res.status).toBe(201);
      expect(u1.json.user.privacyAcceptedVersion).toBe(CURRENT_PRIVACY_VERSION);

      const u2b = await req(env, '/api/auth/register', {
        method: 'POST',
        body: {
          firstName: 'Anna',
          lastName: 'Neri',
          username: 'anna.n',
          password: 'Password123!',
          heightCm: 170,
          classLabel: '5 B',
        },
      });
      expect(u2b.res.status).toBe(201);

      const u3 = await req(env, '/api/auth/register', {
        method: 'POST',
        body: {
          firstName: 'Dev',
          lastName: 'Test',
          username: 'dev.admin',
          password: 'Password123!',
          heightCm: 180,
          classLabel: '3 A',
        },
      });

      // Admin excludes dev.admin
      const excl = await req(env, '/api/admin/analytics/exclusions', {
        method: 'POST',
        admin: true,
        body: { username: 'dev.admin' },
      });
      expect(excl.res.status).toBe(200);

      const exclList = await req(env, '/api/admin/analytics/exclusions', { admin: true });
      expect(exclList.json.exclusions).toHaveLength(1);
      expect(exclList.json.exclusions[0].username).toBe('dev.admin');

      // dev.admin events are ignored
      expect(await recordAnalyticsBatch(env, u3.json.user.id, { platform: 'pwa', appVersion: '2.0.8-beta.12', open: true }, '2026-12-01')).toBe(false);

      // u1 active on 5 days in Dec 2026; u2b active on 3 days in Dec 2026 + 1 day in Nov 2026
      for (const day of ['2026-12-01', '2026-12-02', '2026-12-03', '2026-12-04', '2026-12-05']) {
        await recordAnalyticsBatch(env, u1.json.user.id, {
          platform: 'ios',
          appVersion: '2.0.8-beta.12',
          open: true,
          sections: { calendario: 1 },
          actions: { deadline_added: 1 },
        }, day);
      }
      for (const day of ['2026-12-02', '2026-12-05', '2026-12-08']) {
        await recordAnalyticsBatch(env, u2b.json.user.id, {
          platform: 'pwa',
          appVersion: '2.0.8-beta.12',
          open: true,
          sections: { bacheca: 2, gita: 1 },
          actions: { comment_created: 1 },
          errors: { crash: 1 },
        }, day);
      }
      await recordAnalyticsBatch(env, u2b.json.user.id, {
        platform: 'pwa',
        appVersion: '2.0.8-beta.11',
        open: true,
        actions: { summary_read: 2 },
      }, '2026-11-15');
      await recordServerAnalyticsError(env, 'ai');

      // u2b opts out after activity
      await req(env, '/api/users/me/analytics', {
        method: 'PUT',
        token: u2b.json.token,
        body: { enabled: false },
      });

      const monthly = await req(env, '/api/admin/analytics?mode=month&period=2026-12', { admin: true });
      expect(monthly.res.status).toBe(200);
      expect(monthly.json.activeUsers).toBe(2);
      expect(monthly.json.optOutUsers).toBe(1);
      expect(monthly.json.adminExcludedUsers).toBe(1);
      expect(monthly.json.frequency).toEqual({ d1: 0, d2_4: 1, d5plus: 1 });
      expect(monthly.json.platforms).toEqual({ android: 0, ios: 1, pwa: 1 });
      expect(monthly.json.actions.deadline_added).toBe(5);
      expect(monthly.json.actions.comment_created).toBe(3);
      expect(monthly.json.errors.crash.total).toBe(3);
      expect(monthly.json.monthlySeries).toHaveLength(12);
      const nov = monthly.json.monthlySeries.find((m: { month: string }) => m.month === '2026-11');
      expect(nov.activeUsers).toBe(1);
      expect(nov.totalActions).toBe(2);

      const yearly = await req(env, '/api/admin/analytics?mode=year&period=2026', { admin: true });
      expect(yearly.res.status).toBe(200);
      expect(yearly.json.activeUsers).toBe(2);
      expect(yearly.json.actions.summary_read).toBe(2);
      expect(yearly.json.actions.deadline_added).toBe(5);

      // Admin re-links dev.admin
      const unExcl = await req(env, `/api/admin/analytics/exclusions/${u3.json.user.id}`, {
        method: 'DELETE',
        admin: true,
      });
      expect(unExcl.res.status).toBe(200);
      const afterList = await req(env, '/api/admin/analytics/exclusions', { admin: true });
      expect(afterList.json.exclusions).toHaveLength(0);
    } finally {
      db.close();
    }
  });
});
