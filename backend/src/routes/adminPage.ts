// =============================================================================
// AILA — Pagina di amministrazione (GET /admin)
//
// Per emettere inviti e codici di recupero dei Rappresentanti dal browser.
// La pagina non contiene niente di segreto: chi la apre deve scrivere ADMIN_SECRET, che il browser
// manda alle rotte /api/admin (stessa origine, header X-Admin-Secret) e non salva da nessuna parte
// (il gestore di password puo' ricordarlo, se lo si vuole). I tentativi sbagliati sono limitati
// dalle rotte stesse.
// =============================================================================

import type { Context } from 'hono';
import type { Env } from '../types';

export function adminPage(c: Context<{ Bindings: Env }>) {
  const nonce = crypto.randomUUID().replace(/-/g, '');
  c.header(
    'Content-Security-Policy',
    `default-src 'none'; script-src 'nonce-${nonce}'; style-src 'nonce-${nonce}'; connect-src 'self'; ` +
      "img-src 'none'; form-action 'none'; frame-ancestors 'none'; base-uri 'none'"
  );
  c.header('Cache-Control', 'no-store');
  c.header('Referrer-Policy', 'no-referrer');
  c.header('X-Robots-Tag', 'noindex, nofollow');
  c.header('X-Content-Type-Options', 'nosniff');
  return c.html(PAGE.replace(/__NONCE__/g, nonce));
}

const PAGE = `<!doctype html>
<html lang="it">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="robots" content="noindex, nofollow">
<title>AILA · Amministrazione e Analytics</title>
<style nonce="__NONCE__">
  :root {
    --bg: #f5f6fa; --card: #ffffff; --text: #16182b; --muted: #5d6178; --line: #dfe2ec;
    --accent: #4f46e5; --accent-ink: #ffffff; --danger: #b42318; --ok: #067647; --code-bg: #eef0fb;
    --bar-bg: #e8eaf5; --warn: #b45309;
  }
  @media (prefers-color-scheme: dark) {
    :root {
      --bg: #0f1020; --card: #1a1c30; --text: #eceefa; --muted: #a3a7c2; --line: #2d3050;
      --accent: #8b85ff; --accent-ink: #0f1020; --danger: #ff8a80; --ok: #6ee7a8; --code-bg: #24274a;
      --bar-bg: #262945; --warn: #fbbf24;
    }
  }
  * { box-sizing: border-box; }
  body {
    margin: 0; background: var(--bg); color: var(--text);
    font: 16px/1.5 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif;
  }
  main { max-width: 760px; margin: 0 auto; padding: 24px 16px 64px; }
  h1 { font-size: 1.45rem; margin: 0 0 4px; }
  h2 { font-size: 1.05rem; margin: 0 0 12px; }
  h3 { font-size: .92rem; margin: 0 0 10px; color: var(--muted); text-transform: uppercase; letter-spacing: .04em; }
  p.lead { color: var(--muted); margin: 0 0 20px; }
  .card { background: var(--card); border: 1px solid var(--line); border-radius: 14px; padding: 18px; margin-bottom: 16px; }
  label { display: block; font-weight: 600; font-size: .9rem; margin: 14px 0 6px; }
  label:first-of-type { margin-top: 0; }
  input, select {
    width: 100%; min-height: 44px; padding: 10px 12px; font: inherit; color: var(--text);
    background: var(--bg); border: 1px solid var(--line); border-radius: 10px;
  }
  input:focus-visible, select:focus-visible, button:focus-visible { outline: 3px solid var(--accent); outline-offset: 2px; }
  .row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
  .row-3 { display: grid; grid-template-columns: 1fr 1fr 1fr; gap: 12px; }
  .kpi-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 10px; margin: 14px 0; }
  .kpi { background: var(--bg); border: 1px solid var(--line); border-radius: 12px; padding: 12px 14px; }
  .kpi strong { display: block; font-size: 1.55rem; line-height: 1.2; }
  .kpi span { font-size: .8rem; color: var(--muted); }
  .grid-2 { display: grid; grid-template-columns: repeat(auto-fit, minmax(280px, 1fr)); gap: 14px; margin-top: 14px; }
  .subcard { background: var(--bg); border: 1px solid var(--line); border-radius: 12px; padding: 14px; }
  .bar-row { display: grid; grid-template-columns: 1fr auto; gap: 4px 10px; align-items: center; margin-bottom: 10px; font-size: .88rem; }
  .bar-row:last-child { margin-bottom: 0; }
  .bar-row progress { grid-column: 1 / -1; width: 100%; height: 8px; appearance: none; border: 0; border-radius: 99px; overflow: hidden; background: var(--bar-bg); }
  .bar-row progress::-webkit-progress-bar { background: var(--bar-bg); border-radius: 99px; }
  .bar-row progress::-webkit-progress-value { background: var(--accent); border-radius: 99px; }
  .bar-row progress::-moz-progress-bar { background: var(--accent); border-radius: 99px; }
  .bar-row small { color: var(--muted); font-variant-numeric: tabular-nums; }
  .toolbar { display: flex; gap: 10px; flex-wrap: wrap; align-items: end; }
  .toolbar > div { flex: 1; min-width: 140px; }
  .tab-bar { display: inline-flex; border: 1px solid var(--line); border-radius: 10px; overflow: hidden; }
  .tab-bar button { border: 0; border-radius: 0; background: transparent; color: var(--muted); min-height: 44px; padding: 0 16px; }
  .tab-bar button.active { background: var(--accent); color: var(--accent-ink); }
  table.series { width: 100%; border-collapse: collapse; font-size: .88rem; font-variant-numeric: tabular-nums; }
  table.series th, table.series td { padding: 8px 6px; border-bottom: 1px solid var(--line); text-align: left; }
  table.series th.num, table.series td.num { text-align: right; }
  table.series tr:last-child td { border-bottom: 0; }
  .hint { color: var(--muted); font-size: .85rem; margin: 6px 0 0; }
  button {
    min-height: 44px; padding: 10px 16px; font: inherit; font-weight: 600; border-radius: 10px;
    border: 1px solid var(--accent); background: var(--accent); color: var(--accent-ink); cursor: pointer;
  }
  button.secondary { background: transparent; color: var(--accent); }
  button.danger { background: transparent; border-color: var(--danger); color: var(--danger); min-height: 36px; padding: 6px 12px; }
  button:disabled { opacity: .55; cursor: default; }
  .actions { display: flex; gap: 10px; flex-wrap: wrap; margin-top: 18px; }
  .msg { margin: 12px 0 0; font-weight: 600; }
  .msg.error { color: var(--danger); }
  .code {
    display: flex; align-items: center; justify-content: space-between; gap: 12px;
    background: var(--code-bg); border-radius: 10px; padding: 12px 14px; margin-top: 10px;
  }
  .code strong { font: 700 1.35rem/1.2 ui-monospace, "SF Mono", Menlo, Consolas, monospace; letter-spacing: .06em; }
  .code small { display: block; color: var(--muted); font-size: .8rem; }
  ul.list { list-style: none; padding: 0; margin: 0; }
  ul.list li { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 10px 0; border-top: 1px solid var(--line); }
  ul.list li:first-child { border-top: 0; }
  .state { font-size: .85rem; color: var(--muted); }
  .state.used { color: var(--ok); }
  .sr { position: absolute; width: 1px; height: 1px; overflow: hidden; clip: rect(0 0 0 0); }
  .mt-0 { margin-top: 0; }
  .mt-12 { margin-top: 12px; }
  .mt-14 { margin-top: 14px; }
  .flex-none { flex: 0 0 auto; }
  @media (prefers-reduced-motion: no-preference) { button { transition: opacity .15s; } }
</style>
</head>
<body>
<main>
  <h1>Amministrazione AILA</h1>
  <p class="lead">Codici Rappresentante, recupero accessi e statistiche anonime di sviluppo (senza IP, orari precisi o contenuti).</p>

  <form class="card" id="issue" autocomplete="on">
    <h2>Nuovi codici</h2>
    <input class="sr" type="text" name="username" autocomplete="username" value="aila-admin" tabindex="-1" aria-hidden="true">
    <label for="secret">Segreto di amministrazione</label>
    <input id="secret" name="password" type="password" autocomplete="current-password" required>
    <p class="hint">È <code>ADMIN_SECRET</code> del Worker. Il gestore di password del browser può ricordarlo.</p>

    <label for="cls">Classe</label>
    <input id="cls" list="classes" placeholder="Per esempio 4 CSA" required autocapitalize="characters" autocomplete="off">
    <datalist id="classes"></datalist>

    <div class="row">
      <div>
        <label for="count">Quanti codici</label>
        <select id="count" aria-describedby="count-hint">
          <option value="1">1</option>
          <option value="2" selected>2</option>
        </select>
        <p class="hint" id="count-hint">Uno per Rappresentante.</p>
      </div>
      <div>
        <label for="days">Validi per</label>
        <select id="days">
          <option value="1">1 giorno</option>
          <option value="3">3 giorni</option>
          <option value="7" selected>7 giorni</option>
          <option value="14">14 giorni</option>
          <option value="30">30 giorni</option>
        </select>
      </div>
    </div>

    <div class="actions">
      <button type="submit" id="go">Crea codici</button>
      <button type="button" class="secondary" id="show">Codici già emessi</button>
    </div>
    <p class="msg" id="msg" role="status" aria-live="polite"></p>
  </form>

  <section class="card" id="result" hidden>
    <h2 id="result-title">Codici creati</h2>
    <div id="codes"></div>
    <p class="hint">Li vedi solo adesso: sul server resta solo un'impronta. Se li perdi, creane di nuovi e ritira questi.</p>
  </section>

  <section class="card" id="history" hidden>
    <h2 id="history-title">Codici emessi</h2>
    <ul class="list" id="list"></ul>
  </section>

  <form class="card" id="recover" autocomplete="off">
    <h2>Recupera la password di un Rappresentante</h2>
    <p class="hint">Verifica l’identità del titolare, poi dagli il codice in privato. Vale 24 ore e si usa una sola volta.</p>
    <label for="reset-username">Username del Rappresentante</label>
    <input id="reset-username" required autocapitalize="none" spellcheck="false">
    <label for="reset-class">Classe</label>
    <input id="reset-class" list="classes" placeholder="Per esempio 4 CSA" required autocapitalize="characters">
    <div class="actions">
      <button type="submit" id="reset-go">Genera codice di recupero</button>
    </div>
    <p class="msg" id="reset-msg" role="status"></p>
    <div id="reset-result" aria-live="polite"></div>
  </form>

  <section class="card" id="analytics-card">
    <h2>Analytics di sviluppo</h2>
    <p class="hint">Solo dati pseudonimizzati e aggregati giornalieri (nessun IP, orario preciso o contenuto). Usa lo stesso <code>ADMIN_SECRET</code> qui sopra.</p>
    <div class="toolbar mt-12">
      <div class="flex-none">
        <div class="tab-bar" role="tablist" aria-label="Periodo">
          <button type="button" id="mode-month" class="active" role="tab" aria-selected="true">Mensile</button>
          <button type="button" id="mode-year" role="tab" aria-selected="false">Annuale</button>
        </div>
      </div>
      <div id="month-wrap">
        <label for="analytics-month" class="mt-0">Mese</label>
        <input id="analytics-month" type="month">
      </div>
      <div id="year-wrap" hidden>
        <label for="analytics-year" class="mt-0">Anno</label>
        <input id="analytics-year" type="number" min="2025" max="2099" step="1">
      </div>
      <div class="flex-none">
        <button type="button" id="analytics-load">Carica dati</button>
      </div>
    </div>
    <p class="msg" id="analytics-msg" role="status" aria-live="polite"></p>
    <div id="analytics-body" hidden>
      <div class="kpi-grid" id="analytics-kpis"></div>
      <div class="grid-2" id="analytics-breakdown"></div>
      <div class="subcard mt-14">
        <h3 id="series-title">Andamento mensile dell'anno</h3>
        <table class="series">
          <thead>
            <tr><th>Mese</th><th class="num">Utenti attivi</th><th class="num">Azioni utili</th><th class="num">Errori</th></tr>
          </thead>
          <tbody id="analytics-series"></tbody>
        </table>
      </div>
    </div>
  </section>

  <section class="card" id="exclusions-card">
    <h2>Scollega utenti dalle analytics (Admin)</h2>
    <p class="hint">Gli account esclusi (es. sviluppatore o test) non vengono registrati nelle statistiche. Diverso dall'opt-out scelto dall'utente in Impostazioni → Privacy.</p>
    <form id="exclude-form" autocomplete="off">
      <div class="row">
        <div>
          <label for="exclude-username">Username</label>
          <input id="exclude-username" placeholder="es. simone" required autocapitalize="none" spellcheck="false">
        </div>
        <div>
          <label for="exclude-class">Classe (opzionale)</label>
          <input id="exclude-class" list="classes" placeholder="es. 4 CSA" autocapitalize="characters">
        </div>
      </div>
      <div class="actions">
        <button type="submit" id="exclude-go">Scollega utente</button>
        <button type="button" class="secondary" id="exclude-refresh">Mostra esclusi</button>
      </div>
      <p class="msg" id="exclude-msg" role="status" aria-live="polite"></p>
    </form>
    <ul class="list mt-12" id="exclusions-list"></ul>
  </section>
</main>

<script nonce="__NONCE__">
(() => {
  const API = '/api/admin/representative-invites';
  const $ = (id) => document.getElementById(id);
  const msg = $('msg');

  function say(text, isError, target = msg) {
    target.textContent = text || '';
    target.className = 'msg' + (isError ? ' error' : '');
  }

  function el(tag, attrs, children) {
    const node = document.createElement(tag);
    Object.entries(attrs || {}).forEach(([k, v]) => {
      if (k === 'text') node.textContent = v; else node.setAttribute(k, v);
    });
    (children || []).forEach((c) => node.appendChild(c));
    return node;
  }

  function when(iso) {
    return new Date(iso).toLocaleString('it-IT', { day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' });
  }

  async function call(method, url, body, status = msg) {
    const secret = $('secret').value;
    if (!secret) { say('Scrivi il segreto di amministrazione.', true, status); $('secret').focus(); return null; }
    const res = await fetch(url, {
      method,
      headers: Object.assign({ 'X-Admin-Secret': secret }, body ? { 'Content-Type': 'application/json' } : {}),
      body: body ? JSON.stringify(body) : undefined,
    }).catch(() => null);
    if (!res) { say('Server non raggiungibile. Controlla la connessione.', true, status); return null; }
    const json = await res.json().catch(() => ({}));
    if (!res.ok) {
      say(res.status === 401 ? 'Segreto sbagliato.' : (json.error || 'Errore ' + res.status), true, status);
      return null;
    }
    return json;
  }

  // Classi esistenti, per sceglierle invece di riscriverle (rotta pubblica della registrazione).
  fetch('/api/auth/classes').then((r) => r.json()).then((j) => {
    (j.classes || []).forEach((c) => $('classes').appendChild(el('option', { value: c.label })));
  }).catch(() => {});

  $('issue').addEventListener('submit', async (e) => {
    e.preventDefault();
    say('');
    const go = $('go');
    go.disabled = true;
    try {
      const json = await call('POST', API, {
        classLabel: $('cls').value,
        count: Number($('count').value),
        ttlDays: Number($('days').value),
      });
      if (!json) return;
      const box = $('codes');
      box.replaceChildren();
      json.codes.forEach((c, i) => {
        const copy = el('button', { type: 'button', class: 'secondary', text: 'Copia' });
        copy.addEventListener('click', async () => {
          try { await navigator.clipboard.writeText(c.code); copy.textContent = 'Copiato'; }
          catch { copy.textContent = 'Copia a mano'; }
          setTimeout(() => { copy.textContent = 'Copia'; }, 2000);
        });
        box.appendChild(el('div', { class: 'code' }, [
          el('div', {}, [
            el('small', { text: json.codes.length > 1 ? 'Rappresentante ' + (i + 1) : 'Rappresentante' }),
            el('strong', { text: c.code }),
          ]),
          copy,
        ]));
      });
      $('result-title').textContent = 'Codici per la ' + json.classLabel + ' · validi fino al ' + when(json.expiresAt);
      $('result').hidden = false;
      const free = 2 - json.representatives;
      say(json.representatives > 0
        ? 'La classe ha già ' + json.representatives + (json.representatives === 1 ? ' Rappresentante' : ' Rappresentanti') +
          (free <= 0 ? ': i codici non serviranno finché uno non lascia il posto.' : ': resta ' + free + ' posto.')
        : '', free <= 0);
      $('result').scrollIntoView({ behavior: matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth', block: 'start' });
    } finally {
      go.disabled = false;
    }
  });

  async function showHistory() {
    say('');
    const cls = $('cls').value.trim();
    const json = await call('GET', API + (cls ? '?classLabel=' + encodeURIComponent(cls) : ''));
    if (!json) return;
    const list = $('list');
    list.replaceChildren();
    const now = Date.now();
    if (!json.invites.length) list.appendChild(el('li', { text: 'Nessun codice emesso.' }));
    json.invites.forEach((inv) => {
      let state, used = false;
      if (inv.usedAt) { state = 'Usato da ' + (inv.usedBy || '?') + ' il ' + when(inv.usedAt); used = true; }
      else if (new Date(inv.expiresAt).getTime() <= now) state = 'Scaduto il ' + when(inv.expiresAt);
      else state = 'Libero fino al ' + when(inv.expiresAt);
      const children = [el('div', {}, [
        el('div', { text: inv.classLabel + (inv.createdAt ? ' · creato il ' + when(inv.createdAt) : '') }),
        el('div', { class: 'state' + (used ? ' used' : ''), text: state }),
      ])];
      if (!inv.usedAt) {
        const del = el('button', { type: 'button', class: 'danger', text: 'Ritira' });
        del.addEventListener('click', async () => {
          if (!confirm('Ritirare questo codice? Chi lo ha ricevuto non potrà più usarlo.')) return;
          if (await call('DELETE', API + '/' + encodeURIComponent(inv.id))) showHistory();
        });
        children.push(del);
      }
      list.appendChild(el('li', {}, children));
    });
    $('history-title').textContent = cls ? 'Codici emessi per la classe' : 'Codici emessi (tutte le classi)';
    $('history').hidden = false;
  }
  $('show').addEventListener('click', showHistory);

  $('recover').addEventListener('submit', async (e) => {
    e.preventDefault();
    const go = $('reset-go');
    const status = $('reset-msg');
    const result = $('reset-result');
    result.replaceChildren();
    say('', false, status);
    go.disabled = true;
    try {
      const reset = await call('POST', '/api/admin/representative-reset-code', {
        username: $('reset-username').value,
        classLabel: $('reset-class').value,
      }, status);
      if (!reset) return;
      result.appendChild(el('div', { class: 'code' }, [
        el('div', {}, [
          el('small', { text: '@' + reset.username + ' · scade il ' + when(reset.expiresAt) }),
          el('strong', { text: reset.code }),
        ]),
      ]));
      say('Il titolare può usare il codice da «Password dimenticata?» in AILA.', false, status);
    } finally {
      go.disabled = false;
    }
  });

  // --- Analytics di sviluppo ---
  let analyticsMode = 'month';
  const nowIso = new Date().toISOString();
  $('analytics-month').value = nowIso.slice(0, 7);
  $('analytics-year').value = nowIso.slice(0, 4);

  const SECTION_LABELS = {
    circolari: 'Circolari',
    calendario: 'Calendario',
    bacheca: 'Bacheca',
    mappa: 'Mappa posti',
    gita: 'Gita',
    forum: 'Revisione tra pere',
    sondaggi: 'Sondaggi',
    ai: 'AI / ACA',
  };
  const ACTION_LABELS = {
    summary_read: 'Riassunti letti',
    deadline_added: 'Scadenze aggiunte',
    proposal_created: 'Proposte create',
    vote_cast: 'Voti espressi',
    comment_created: 'Commenti / messaggi',
  };
  const PLATFORM_LABELS = { android: 'Android', ios: 'iOS', pwa: 'PWA', server: 'Server' };
  const MONTH_NAMES = ['Gen', 'Feb', 'Mar', 'Apr', 'Mag', 'Giu', 'Lug', 'Ago', 'Set', 'Ott', 'Nov', 'Dic'];

  function setAnalyticsMode(next) {
    analyticsMode = next;
    const isMonth = next === 'month';
    $('mode-month').className = isMonth ? 'active' : '';
    $('mode-month').setAttribute('aria-selected', String(isMonth));
    $('mode-year').className = !isMonth ? 'active' : '';
    $('mode-year').setAttribute('aria-selected', String(!isMonth));
    $('month-wrap').hidden = !isMonth;
    $('year-wrap').hidden = isMonth;
  }
  $('mode-month').addEventListener('click', () => setAnalyticsMode('month'));
  $('mode-year').addEventListener('click', () => setAnalyticsMode('year'));

  function barRow(label, value, maxValue, detail) {
    const p = el('progress', { max: String(Math.max(maxValue, 1)), value: String(value) });
    return el('div', { class: 'bar-row' }, [
      el('span', { text: label }),
      el('small', { text: detail || String(value) }),
      p,
    ]);
  }

  function renderAnalytics(data) {
    const kpis = $('analytics-kpis');
    kpis.replaceChildren(
      el('div', { class: 'kpi' }, [el('strong', { text: String(data.activeUsers) }), el('span', { text: 'Utenti attivi (' + data.period + ')' })]),
      el('div', { class: 'kpi' }, [el('strong', { text: String(data.optOutUsers) }), el('span', { text: 'Opt-out utenti (tot. ' + data.totalUsers + ')' })]),
      el('div', { class: 'kpi' }, [el('strong', { text: String(data.adminExcludedUsers) }), el('span', { text: 'Esclusi admin' })]),
      el('div', { class: 'kpi' }, [el('strong', { text: String(data.errors.total) }), el('span', { text: 'Errori totali' })])
    );

    const freqTotal = Math.max(data.frequency.d1 + data.frequency.d2_4 + data.frequency.d5plus, 1);
    const freqCard = el('div', { class: 'subcard' }, [
      el('h3', { text: 'Frequenza (giorni diversi)' }),
      barRow('1 giorno', data.frequency.d1, freqTotal, String(data.frequency.d1)),
      barRow('2–4 giorni', data.frequency.d2_4, freqTotal, String(data.frequency.d2_4)),
      barRow('5+ giorni', data.frequency.d5plus, freqTotal, String(data.frequency.d5plus)),
    ]);

    const maxSec = Math.max(...data.sections.map((s) => s.uniqueUsers), 1);
    const secCard = el('div', { class: 'subcard' }, [
      el('h3', { text: 'Sezioni usate (utenti / aperture)' }),
      ...data.sections.map((s) =>
        barRow(SECTION_LABELS[s.section] || s.section, s.uniqueUsers, maxSec, s.uniqueUsers + ' u · ' + s.totalOpens + ' ap.')
      ),
    ]);

    const actionEntries = Object.entries(ACTION_LABELS);
    const maxAct = Math.max(...actionEntries.map(([k]) => data.actions[k] || 0), 1);
    const actCard = el('div', { class: 'subcard' }, [
      el('h3', { text: 'Azioni utili (solo conteggi)' }),
      ...actionEntries.map(([k, label]) => barRow(label, data.actions[k] || 0, maxAct, String(data.actions[k] || 0))),
    ]);

    const platMax = Math.max(data.platforms.android || 0, data.platforms.ios || 0, data.platforms.pwa || 0, 1);
    const verNodes = (data.versions || []).slice(0, 8).map((v) =>
      el('div', { class: 'state', text: (PLATFORM_LABELS[v.platform] || v.platform) + ' · ' + v.appVersion + ' — ' + v.activeUsers + ' utenti' })
    );
    const platCard = el('div', { class: 'subcard' }, [
      el('h3', { text: 'Piattaforme e versioni' }),
      barRow('Android', data.platforms.android || 0, platMax, String(data.platforms.android || 0)),
      barRow('iOS', data.platforms.ios || 0, platMax, String(data.platforms.ios || 0)),
      barRow('PWA', data.platforms.pwa || 0, platMax, String(data.platforms.pwa || 0)),
      ...(verNodes.length ? [el('div', { class: 'mt-12' }, verNodes)] : []),
    ]);

    function errDetail(obj) {
      const parts = Object.entries(obj.byPlatform || {}).map(([p, n]) => (PLATFORM_LABELS[p] || p) + ': ' + n);
      return obj.total + (parts.length ? ' (' + parts.join(', ') + ')' : '');
    }
    const maxErr = Math.max(data.errors.crash.total, data.errors.sync.total, data.errors.ai.total, 1);
    const errCard = el('div', { class: 'subcard' }, [
      el('h3', { text: 'Errori e stabilità' }),
      barRow('Crash', data.errors.crash.total, maxErr, errDetail(data.errors.crash)),
      barRow('Sincronizzazioni fallite', data.errors.sync.total, maxErr, errDetail(data.errors.sync)),
      barRow('Chiamate AI fallite', data.errors.ai.total, maxErr, errDetail(data.errors.ai)),
    ]);

    $('analytics-breakdown').replaceChildren(freqCard, secCard, actCard, platCard, errCard);

    $('series-title').textContent = 'Andamento mensile ' + data.year;
    const tbody = $('analytics-series');
    tbody.replaceChildren();
    (data.monthlySeries || []).forEach((m) => {
      const idx = Math.max(0, Math.min(11, Number(m.month.slice(5, 7)) - 1));
      tbody.appendChild(el('tr', {}, [
        el('td', { text: MONTH_NAMES[idx] + ' ' + data.year }),
        el('td', { class: 'num', text: String(m.activeUsers) }),
        el('td', { class: 'num', text: String(m.totalActions) }),
        el('td', { class: 'num', text: String(m.totalErrors) }),
      ]));
    });

    $('analytics-body').hidden = false;
  }

  async function loadAnalytics() {
    const status = $('analytics-msg');
    say('', false, status);
    const period = analyticsMode === 'year' ? $('analytics-year').value.trim() : $('analytics-month').value.trim();
    const btn = $('analytics-load');
    btn.disabled = true;
    try {
      const data = await call(
        'GET',
        '/api/admin/analytics?mode=' + encodeURIComponent(analyticsMode) + '&period=' + encodeURIComponent(period),
        undefined,
        status
      );
      if (!data) return;
      renderAnalytics(data);
    } finally {
      btn.disabled = false;
    }
  }
  $('analytics-load').addEventListener('click', loadAnalytics);

  async function loadExclusions() {
    const status = $('exclude-msg');
    const json = await call('GET', '/api/admin/analytics/exclusions', undefined, status);
    if (!json) return;
    const list = $('exclusions-list');
    list.replaceChildren();
    if (!json.exclusions.length) {
      list.appendChild(el('li', { text: 'Nessun utente scollegato manualmente.' }));
      return;
    }
    json.exclusions.forEach((u) => {
      const btn = el('button', { type: 'button', class: 'danger', text: 'Ricollega' });
      btn.addEventListener('click', async () => {
        if (await call('DELETE', '/api/admin/analytics/exclusions/' + encodeURIComponent(u.id), undefined, status)) {
          say('@' + u.username + ' ricollegato alle analytics.', false, status);
          loadExclusions();
        }
      });
      list.appendChild(el('li', {}, [
        el('div', {}, [
          el('div', { text: '@' + u.username }),
          el('div', { class: 'state', text: u.classLabel + ' · ' + u.role }),
        ]),
        btn,
      ]));
    });
  }
  $('exclude-refresh').addEventListener('click', loadExclusions);

  $('exclude-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const status = $('exclude-msg');
    say('', false, status);
    const btn = $('exclude-go');
    btn.disabled = true;
    try {
      const json = await call('POST', '/api/admin/analytics/exclusions', {
        username: $('exclude-username').value,
        classLabel: $('exclude-class').value || undefined,
      }, status);
      if (!json) return;
      $('exclude-username').value = '';
      say('@' + json.user.username + ' scollegato dalle analytics.', false, status);
      loadExclusions();
    } finally {
      btn.disabled = false;
    }
  });
})();
</script>
</body>
</html>
`;
