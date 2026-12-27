# NOVIX Wevix backend

Express API for public Wevix HTML publishing and NOVIX's own searchable Wevix-site index.

## Hosting setup
- Create a persistent disk mounted at `/var/data`.
- Set `DATA_DIR=/var/data`.
- Set a strong private `WEVIX_PUBLISH_TOKEN` in the hosting dashboard. Never commit it or put it in the APK.
- Deploy with build command `npm install` and start command `npm start`.

## API
- `GET /healthz`
- `GET /api/search?q=words`
- `POST /api/publish` with JSON `{title,description,slug,html}` and header `X-Wevix-Publish-Token`.
- Public site: `GET /site/:slug`

Search currently indexes published Wevix websites only. It does not claim to index the entire internet. Publishing currently accepts one HTML document; ZIP asset publishing and user accounts are future work.
