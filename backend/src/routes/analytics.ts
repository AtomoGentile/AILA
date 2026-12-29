import { Hono } from 'hono';
import type { Env, JWTPayload } from '../types';
import { authMiddleware } from '../auth';
import {
  ALLOWED_ACTIONS,
  ALLOWED_ERRORS,
  ALLOWED_PLATFORMS,
  ALLOWED_SECTIONS,
  recordAnalyticsBatch,
  sanitizeAppVersion,
  type AnalyticsAction,
  type AnalyticsErrorKind,
  type AnalyticsPlatform,
  type AnalyticsSection,
} from '../services/analytics';

const analytics = new Hono<{ Bindings: Env; Variables: { jwtPayload: JWTPayload } }>();

analytics.use('*', authMiddleware());

function filterNumericMap<K extends string>(
  raw: unknown,
  allowed: Set<string>
): Partial<Record<K, number>> | undefined {
  if (!raw || typeof raw !== 'object' || Array.isArray(raw)) return undefined;
  const out: Partial<Record<K, number>> = {};
  let any = false;
  for (const [k, v] of Object.entries(raw as Record<string, unknown>)) {
    if (!allowed.has(k)) continue;
    if (typeof v !== 'number' || !Number.isFinite(v) || v <= 0) continue;
    out[k as K] = Math.floor(v);
    any = true;
  }
  return any ? out : undefined;
}

// ---------------------------------------------------------------------------
// POST /api/analytics/events — Batch di eventi anonimizzati di sviluppo
// ---------------------------------------------------------------------------
analytics.post('/events', async (c) => {
  const payload = c.get('jwtPayload');
  const body = await c.req.json<{
    platform?: unknown;
    appVersion?: unknown;
    open?: unknown;
    sections?: unknown;
    actions?: unknown;
    errors?: unknown;
  }>();

  const platform = typeof body.platform === 'string' ? body.platform.toLowerCase() : '';
  if (!ALLOWED_PLATFORMS.has(platform)) {
    return c.json({ error: 'Piattaforma non valida' }, 400);
  }

  const appVersion = sanitizeAppVersion(body.appVersion);
  const open = body.open === true;
  const sections = filterNumericMap<AnalyticsSection>(body.sections, ALLOWED_SECTIONS);
  const actions = filterNumericMap<AnalyticsAction>(body.actions, ALLOWED_ACTIONS);
  const errors = filterNumericMap<AnalyticsErrorKind>(body.errors, ALLOWED_ERRORS);

  const recorded = await recordAnalyticsBatch(c.env, payload.sub, {
    platform: platform as AnalyticsPlatform,
    appVersion,
    open,
    sections,
    actions,
    errors,
  });

  return c.json({ ok: true, recorded });
});

export default analytics;
