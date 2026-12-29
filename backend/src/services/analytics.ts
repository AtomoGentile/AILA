import type { Env } from '../types';

export type AnalyticsPlatform = 'android' | 'ios' | 'pwa';
export type AnalyticsSection =
  | 'circolari'
  | 'calendario'
  | 'bacheca'
  | 'mappa'
  | 'gita'
  | 'forum'
  | 'sondaggi'
  | 'ai';
export type AnalyticsAction =
  | 'summary_read'
  | 'deadline_added'
  | 'proposal_created'
  | 'vote_cast'
  | 'comment_created';
export type AnalyticsErrorKind = 'crash' | 'sync' | 'ai';

export const ALLOWED_PLATFORMS = new Set<string>(['android', 'ios', 'pwa']);
export const ALLOWED_SECTIONS = new Set<string>([
  'circolari',
  'calendario',
  'bacheca',
  'mappa',
  'gita',
  'forum',
  'sondaggi',
  'ai',
]);
export const ALLOWED_ACTIONS = new Set<string>([
  'summary_read',
  'deadline_added',
  'proposal_created',
  'vote_cast',
  'comment_created',
]);
export const ALLOWED_ERRORS = new Set<string>(['crash', 'sync', 'ai']);

const MAX_BATCH_COUNT = 50;
const MAX_VERSION_LEN = 40;
const MONTH_REGEX = /^\d{4}-(0[1-9]|1[0-2])$/;
const YEAR_REGEX = /^\d{4}$/;

export interface AnalyticsBatchInput {
  platform: AnalyticsPlatform;
  appVersion: string;
  open?: boolean;
  sections?: Partial<Record<AnalyticsSection, number>>;
  actions?: Partial<Record<AnalyticsAction, number>>;
  errors?: Partial<Record<AnalyticsErrorKind, number>>;
}

export function todayIsoDay(): string {
  return new Date().toISOString().slice(0, 10);
}

export function sanitizeAppVersion(raw: unknown): string {
  if (typeof raw !== 'string') return 'unknown';
  const cleaned = raw.trim().replace(/[^a-zA-Z0-9._+\-() ]/g, '').slice(0, MAX_VERSION_LEN).trim();
  return cleaned || 'unknown';
}

function clampCount(raw: unknown): number {
  if (typeof raw !== 'number' || !Number.isFinite(raw)) return 0;
  const n = Math.floor(raw);
  if (n <= 0) return 0;
  return Math.min(n, MAX_BATCH_COUNT);
}

function toHex(buffer: ArrayBuffer): string {
  const bytes = new Uint8Array(buffer);
  let out = '';
  for (let i = 0; i < bytes.length; i++) {
    out += bytes[i].toString(16).padStart(2, '0');
  }
  return out;
}

/**
 * Pseudonimo stabile giornaliero/storico derivato via HMAC-SHA256 con JWT_SECRET.
 * Nelle tabelle di analytics non finisce mai lo user_id in chiaro.
 */
export async function analyticsAnonId(env: Env, userId: string): Promise<string> {
  const secret = env.JWT_SECRET && env.JWT_SECRET.length >= 8 ? env.JWT_SECRET : 'aila-analytics-dev-fallback-key';
  const enc = new TextEncoder();
  const key = await crypto.subtle.importKey(
    'raw',
    enc.encode(secret),
    { name: 'HMAC', hash: 'SHA-256' },
    false,
    ['sign']
  );
  const sig = await crypto.subtle.sign('HMAC', key, enc.encode(`analytics:v1:${userId}`));
  return toHex(sig).slice(0, 32);
}

export async function isUserExcludedFromAnalytics(env: Env, userId: string): Promise<boolean> {
  const row = await env.DB.prepare(
    'SELECT analytics_opt_out, analytics_admin_excluded FROM users WHERE id = ?'
  )
    .bind(userId)
    .first<{ analytics_opt_out: number; analytics_admin_excluded: number }>();
  if (!row) return true;
  return Boolean(row.analytics_opt_out) || Boolean(row.analytics_admin_excluded);
}

export async function recordAnalyticsBatch(
  env: Env,
  userId: string,
  payload: AnalyticsBatchInput,
  day: string = todayIsoDay()
): Promise<boolean> {
  if (await isUserExcludedFromAnalytics(env, userId)) {
    return false;
  }

  const anonId = await analyticsAnonId(env, userId);
  const platform = payload.platform;
  const appVersion = sanitizeAppVersion(payload.appVersion);
  const statements: D1PreparedStatement[] = [];

  // Presenza giornaliera (si registra anche se arrivano solo sezioni/azioni per avere DAU coerente).
  const hasActivity =
    Boolean(payload.open) ||
    (payload.sections && Object.values(payload.sections).some((v) => clampCount(v) > 0)) ||
    (payload.actions && Object.values(payload.actions).some((v) => clampCount(v) > 0));

  if (hasActivity) {
    statements.push(
      env.DB.prepare(
        `INSERT INTO analytics_daily_presence (day, anon_id, platform, app_version)
         VALUES (?, ?, ?, ?)
         ON CONFLICT(day, anon_id) DO UPDATE SET
           platform = excluded.platform,
           app_version = excluded.app_version`
      ).bind(day, anonId, platform, appVersion)
    );
  }

  if (payload.sections) {
    for (const [section, rawCount] of Object.entries(payload.sections)) {
      if (!ALLOWED_SECTIONS.has(section)) continue;
      const count = clampCount(rawCount);
      if (count <= 0) continue;
      statements.push(
        env.DB.prepare(
          `INSERT INTO analytics_daily_sections (day, anon_id, section, opens)
           VALUES (?, ?, ?, ?)
           ON CONFLICT(day, anon_id, section) DO UPDATE SET
             opens = opens + excluded.opens`
        ).bind(day, anonId, section, count)
      );
    }
  }

  if (payload.actions) {
    for (const [action, rawCount] of Object.entries(payload.actions)) {
      if (!ALLOWED_ACTIONS.has(action)) continue;
      const count = clampCount(rawCount);
      if (count <= 0) continue;
      statements.push(
        env.DB.prepare(
          `INSERT INTO analytics_daily_counters (day, metric, platform, count)
           VALUES (?, ?, ?, ?)
           ON CONFLICT(day, metric, platform) DO UPDATE SET
             count = count + excluded.count`
        ).bind(day, `action:${action}`, platform, count)
      );
    }
  }

  if (payload.errors) {
    for (const [kind, rawCount] of Object.entries(payload.errors)) {
      if (!ALLOWED_ERRORS.has(kind)) continue;
      const count = clampCount(rawCount);
      if (count <= 0) continue;
      statements.push(
        env.DB.prepare(
          `INSERT INTO analytics_daily_counters (day, metric, platform, count)
           VALUES (?, ?, ?, ?)
           ON CONFLICT(day, metric, platform) DO UPDATE SET
             count = count + excluded.count`
        ).bind(day, `error:${kind}`, platform, count)
      );
    }
  }

  if (statements.length === 0) return true;
  await env.DB.batch(statements);
  return true;
}

/**
 * Registra errori server-side (sync Spaggiari, fallimenti Workers AI) senza mai lanciare eccezioni.
 */
export async function recordServerAnalyticsError(env: Env, kind: 'sync' | 'ai'): Promise<void> {
  try {
    const day = todayIsoDay();
    await env.DB.prepare(
      `INSERT INTO analytics_daily_counters (day, metric, platform, count)
       VALUES (?, ?, 'server', 1)
       ON CONFLICT(day, metric, platform) DO UPDATE SET
         count = count + 1`
    )
      .bind(day, `error:${kind}`)
      .run();
  } catch (err) {
    console.warn('[Analytics] errore registrazione contatore server:', err);
  }
}

export interface AnalyticsReport {
  mode: 'month' | 'year';
  period: string;
  year: string;
  activeUsers: number;
  totalUsers: number;
  optOutUsers: number;
  adminExcludedUsers: number;
  frequency: {
    d1: number;
    d2_4: number;
    d5plus: number;
  };
  sections: Array<{
    section: AnalyticsSection;
    uniqueUsers: number;
    totalOpens: number;
  }>;
  actions: Record<AnalyticsAction, number>;
  platforms: Record<AnalyticsPlatform, number>;
  versions: Array<{
    platform: AnalyticsPlatform;
    appVersion: string;
    activeUsers: number;
  }>;
  errors: {
    crash: { total: number; byPlatform: Record<string, number> };
    sync: { total: number; byPlatform: Record<string, number> };
    ai: { total: number; byPlatform: Record<string, number> };
    total: number;
  };
  monthlySeries: Array<{
    month: string;
    activeUsers: number;
    totalActions: number;
    totalErrors: number;
  }>;
}

export function isValidPeriod(mode: 'month' | 'year', period: string): boolean {
  return mode === 'month' ? MONTH_REGEX.test(period) : YEAR_REGEX.test(period);
}

export async function getAnalyticsReport(
  env: Env,
  mode: 'month' | 'year',
  period: string
): Promise<AnalyticsReport> {
  const prefix = `${period}%`;
  const year = period.slice(0, 4);
  const yearPrefix = `${year}%`;

  const [
    activeRow,
    userCountsRow,
    freqRows,
    sectionRows,
    counterRows,
    platformRows,
    versionRows,
    seriesPresenceRows,
    seriesCounterRows,
  ] = await Promise.all([
    env.DB.prepare('SELECT COUNT(DISTINCT anon_id) AS n FROM analytics_daily_presence WHERE day LIKE ?')
      .bind(prefix)
      .first<{ n: number }>(),
    env.DB.prepare(
      `SELECT
         SUM(CASE WHEN analytics_admin_excluded = 0 THEN 1 ELSE 0 END) AS total_users,
         SUM(CASE WHEN analytics_opt_out = 1 AND analytics_admin_excluded = 0 THEN 1 ELSE 0 END) AS opt_out_users,
         SUM(CASE WHEN analytics_admin_excluded = 1 THEN 1 ELSE 0 END) AS admin_excluded_users
       FROM users`
    ).first<{ total_users: number | null; opt_out_users: number | null; admin_excluded_users: number | null }>(),
    env.DB.prepare(
      `SELECT days_count, COUNT(*) AS users_count
       FROM (
         SELECT anon_id, COUNT(DISTINCT day) AS days_count
         FROM analytics_daily_presence
         WHERE day LIKE ?
         GROUP BY anon_id
       )
       GROUP BY days_count`
    )
      .bind(prefix)
      .all<{ days_count: number; users_count: number }>(),
    env.DB.prepare(
      `SELECT section, COUNT(DISTINCT anon_id) AS unique_users, SUM(opens) AS total_opens
       FROM analytics_daily_sections
       WHERE day LIKE ?
       GROUP BY section`
    )
      .bind(prefix)
      .all<{ section: AnalyticsSection; unique_users: number; total_opens: number }>(),
    env.DB.prepare(
      `SELECT metric, platform, SUM(count) AS total
       FROM analytics_daily_counters
       WHERE day LIKE ?
       GROUP BY metric, platform`
    )
      .bind(prefix)
      .all<{ metric: string; platform: string; total: number }>(),
    env.DB.prepare(
      `SELECT platform, COUNT(DISTINCT anon_id) AS active_users
       FROM analytics_daily_presence
       WHERE day LIKE ?
       GROUP BY platform`
    )
      .bind(prefix)
      .all<{ platform: AnalyticsPlatform; active_users: number }>(),
    env.DB.prepare(
      `SELECT platform, app_version, COUNT(DISTINCT anon_id) AS active_users
       FROM analytics_daily_presence
       WHERE day LIKE ?
       GROUP BY platform, app_version
       ORDER BY active_users DESC, platform ASC, app_version DESC
       LIMIT 30`
    )
      .bind(prefix)
      .all<{ platform: AnalyticsPlatform; app_version: string; active_users: number }>(),
    env.DB.prepare(
      `SELECT substr(day, 1, 7) AS month, COUNT(DISTINCT anon_id) AS active_users
       FROM analytics_daily_presence
       WHERE day LIKE ?
       GROUP BY month`
    )
      .bind(yearPrefix)
      .all<{ month: string; active_users: number }>(),
    env.DB.prepare(
      `SELECT substr(day, 1, 7) AS month,
              SUM(CASE WHEN metric LIKE 'action:%' THEN count ELSE 0 END) AS total_actions,
              SUM(CASE WHEN metric LIKE 'error:%' THEN count ELSE 0 END) AS total_errors
       FROM analytics_daily_counters
       WHERE day LIKE ?
       GROUP BY month`
    )
      .bind(yearPrefix)
      .all<{ month: string; total_actions: number | null; total_errors: number | null }>(),
  ]);

  const frequency = { d1: 0, d2_4: 0, d5plus: 0 };
  for (const r of freqRows.results) {
    if (r.days_count <= 1) frequency.d1 += r.users_count;
    else if (r.days_count <= 4) frequency.d2_4 += r.users_count;
    else frequency.d5plus += r.users_count;
  }

  const sectionOrder: AnalyticsSection[] = [
    'circolari',
    'calendario',
    'bacheca',
    'mappa',
    'gita',
    'forum',
    'sondaggi',
    'ai',
  ];
  const sectionMap = new Map(sectionRows.results.map((r) => [r.section, r]));
  const sections = sectionOrder.map((section) => {
    const row = sectionMap.get(section);
    return {
      section,
      uniqueUsers: row?.unique_users ?? 0,
      totalOpens: row?.total_opens ?? 0,
    };
  });

  const actions: Record<AnalyticsAction, number> = {
    summary_read: 0,
    deadline_added: 0,
    proposal_created: 0,
    vote_cast: 0,
    comment_created: 0,
  };
  const errors = {
    crash: { total: 0, byPlatform: {} as Record<string, number> },
    sync: { total: 0, byPlatform: {} as Record<string, number> },
    ai: { total: 0, byPlatform: {} as Record<string, number> },
    total: 0,
  };
  for (const r of counterRows.results) {
    if (r.metric.startsWith('action:')) {
      const key = r.metric.slice('action:'.length) as AnalyticsAction;
      if (key in actions) actions[key] += r.total;
    } else if (r.metric.startsWith('error:')) {
      const key = r.metric.slice('error:'.length) as AnalyticsErrorKind;
      if (key in errors) {
        errors[key].total += r.total;
        errors[key].byPlatform[r.platform] = (errors[key].byPlatform[r.platform] ?? 0) + r.total;
        errors.total += r.total;
      }
    }
  }

  const platforms: Record<AnalyticsPlatform, number> = { android: 0, ios: 0, pwa: 0 };
  for (const r of platformRows.results) {
    if (r.platform in platforms) platforms[r.platform] = r.active_users;
  }

  const presenceByMonth = new Map(seriesPresenceRows.results.map((r) => [r.month, r.active_users]));
  const countersByMonth = new Map(
    seriesCounterRows.results.map((r) => [
      r.month,
      { totalActions: r.total_actions ?? 0, totalErrors: r.total_errors ?? 0 },
    ])
  );
  const monthlySeries = Array.from({ length: 12 }, (_, idx) => {
    const mm = String(idx + 1).padStart(2, '0');
    const month = `${year}-${mm}`;
    const c = countersByMonth.get(month);
    return {
      month,
      activeUsers: presenceByMonth.get(month) ?? 0,
      totalActions: c?.totalActions ?? 0,
      totalErrors: c?.totalErrors ?? 0,
    };
  });

  return {
    mode,
    period,
    year,
    activeUsers: activeRow?.n ?? 0,
    totalUsers: userCountsRow?.total_users ?? 0,
    optOutUsers: userCountsRow?.opt_out_users ?? 0,
    adminExcludedUsers: userCountsRow?.admin_excluded_users ?? 0,
    frequency,
    sections,
    actions,
    platforms,
    versions: versionRows.results.map((r) => ({
      platform: r.platform,
      appVersion: r.app_version,
      activeUsers: r.active_users,
    })),
    errors,
    monthlySeries,
  };
}
