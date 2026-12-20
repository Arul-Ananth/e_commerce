# Contributing

Thanks for helping improve the Commerce Platform.

## Workflow

1. Fork the repository and create a branch from `main`.
2. Follow the Local Development steps in `README.md` to set up MySQL, Redis, the backend and the frontend.
3. Keep each pull request focused on one change.
4. Open a pull request against `main` describing what changed and how you tested it.

## Before opening a pull request

Frontend:

```bash
cd frontend
npm run lint
npm run typecheck
npm run build
```

Backend (unit and architecture tests, no Docker needed):

```bash
cd backend-services
mvn test
```

For changes touching persistence, caching or payments, also run the full suite (requires Docker):

```bash
mvn verify
```

For frontend workflow changes, follow `docs/frontend/manual-smoke-checklist.md`.

## Guidelines

- Never commit secrets, API keys or payment credentials.
- Schema changes go in `DatabaseUpgrade.sql` as non-destructive migrations.
- Update the docs in `docs/` when you change behaviour they describe.
