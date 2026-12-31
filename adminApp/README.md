# AILA Admin (PWA)

Pannello di controllo separato e installabile per AILA: statistiche anonimizzate, esclusioni analytics, codici Rappresentante e codici di recupero password.

## Deploy su Cloudflare

1. **Aggiorna il Worker** (per abilitare l'header CORS `X-Admin-Secret`):
   ```bash
   cd backend
   npx wrangler deploy
   ```

2. **Pubblica la PWA su Cloudflare Pages**:
   ```bash
   npx wrangler pages deploy adminApp --project-name aila-admin
   ```

3. **Aggiungi l'URL di Pages a `WEB_ORIGINS`** nel Worker (es. `https://aila-admin.pages.dev`) se non è già incluso.

## Installazione su PC o telefono

1. Apri una sola volta l'URL pubblicato (es. `https://aila-admin.pages.dev`).
2. Su **PC (Chrome/Edge)**: clicca l'icona **Installa** nella barra degli indirizzi.
3. Su **iPhone/Android**: **Condividi / Menu → Aggiungi a schermata Home**.
4. Inserisci l'URL del Worker e il tuo `ADMIN_SECRET` (l'URL resta salvato in locale, la chiave solo in memoria nella sessione).
