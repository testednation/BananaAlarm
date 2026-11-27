# Shachar MyZmanim Backend Proxy

Deploy this lightweight Node.js 18+ proxy (Cloud Run, Fly.io, Render, or Railway) so your MyZmanim credentials never ship inside the Android APK.

## Environment Variables (Server-Side Only)
- `MYZMANIM_USER`: Your MyZmanim Developer User ID
- `MYZMANIM_KEY`: Your MyZmanim Developer API Key
- `PORT` (optional): Defaults to `8080`

## Run Locally
```bash
MYZMANIM_USER=your_user MYZMANIM_KEY=your_key node server.mjs
```

## Endpoint Contract
- `GET /api/zmanim?lat=31.7683&lon=35.2137&date=2026-11-27`
- `GET /api/zmanim?postal=10001&date=2026-11-27`

Once deployed over HTTPS, paste your proxy base URL (for example `https://zmanim-proxy.yourdomain.com`) into **Zmanim → Proxy Settings** inside the Shachar app.
