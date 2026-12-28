# Nginx Deployment Runbook

## Files

- Site template: `nginx/conf.d/commerce-platform.conf`
- Main config: `nginx/nginx.conf`
- Frontend static deploy script: `nginx/deploy_wsl.sh`
- Backend upstream config: `nginx/backend-upstream.conf`

## Template Rendering & Routing

The site template contains one `__BACKEND_UPSTREAM__` placeholder in the named upstream block:

```nginx
upstream commerce_backend {
  server __BACKEND_UPSTREAM__;
  keepalive 32;
}
```

Expected format in `nginx/backend-upstream.conf`:

```properties
BACKEND_UPSTREAM=host:port
```

Proxy locations in `nginx/conf.d/commerce-platform.conf`:
- `/api/` → `http://commerce_backend`
- `/auth/` → `http://commerce_backend`
- `^~ /images/` → `http://commerce_backend` (uses `^~` so the static-asset regex for `.jpg`/`.png`/`.webp` does not hijack uploaded product images)
- `/` → SPA fallback (`try_files $uri $uri/ /index.html`)

## Important Paths

- Rendered site path: `/etc/nginx/conf.d/commerce-platform.conf`
- Frontend deploy path: `/var/www/commerce-platform/frontend/dist`
- TLS certificate path: `/etc/nginx/certs/commerce-platform.crt`
- TLS key path: `/etc/nginx/certs/commerce-platform.key`

## Deploy Script Behavior (`nginx/deploy_wsl.sh`)

`nginx/deploy_wsl.sh` is intentionally focused on fast static-asset deployment only (no `apt-get`, no Nginx reload, no backend health probe):

- Verifies `rsync` is available in WSL.
- Runs `npm run build` in `frontend/` (unless `--skip-build` is passed).
- Verifies `frontend/dist/index.html` exists.
- Syncs `frontend/dist/` into `/var/www/commerce-platform/frontend/dist/` with `sudo rsync -a --delete`.

Usage in WSL:

```bash
./nginx/deploy_wsl.sh
# or if dist/ is already built:
./nginx/deploy_wsl.sh --skip-build
```

Nginx configuration linking, `__BACKEND_UPSTREAM__` rendering, TLS certificate placement, and `sudo nginx -t && sudo service nginx reload` are handled as a separate one-time (or config-change) setup step.

## Troubleshooting

### Images return 404 or Mixed Content warnings over HTTPS
- Ensure `/etc/nginx/conf.d/commerce-platform.conf` uses `location ^~ /images/` (not plain `location /images/`).
- Ensure `app.media.public-base-url` defaults to `/images/` and existing `product_images` rows use relative `/images/...` paths (then flush Redis with `redis-cli flushall`).

### TLS reload is skipped or fails
- Verify `/etc/nginx/certs/commerce-platform.crt` and `/etc/nginx/certs/commerce-platform.key` exist, then run `sudo nginx -t && sudo service nginx reload`.

## Current Notes: Load-Test Timing

For Nginx-vs-backend attribution during k6 runs, the default access log includes upstream timing fields:

```nginx
$request_time $upstream_response_time $upstream_status
```

Run direct backend tests first with `BASE_URL=http://localhost:8080`, then repeat through Nginx by changing only `BASE_URL`.
