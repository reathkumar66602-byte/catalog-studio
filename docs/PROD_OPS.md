# Production deploy and analysis

Use these scripts from the laptop. Do not open Cloud Shell in the browser for routine prod work.

## One-time login

Local `gcloud` must be authenticated once:

```powershell
powershell -File scripts/prod-login.ps1
```

## Analyze

HTTP health is enough for most checks and finishes in a few seconds:

```powershell
powershell -File scripts/prod-analyze.ps1 -Quick
```

Full analysis adds a compact VM log summary. Parallel agents share a 45-second cache:

```powershell
powershell -File scripts/prod-analyze.ps1
powershell -File scripts/prod-analyze.ps1 -Fresh
```

## Deploy

Default source is `git HEAD`. Only the named services are rebuilt.

```powershell
powershell -File scripts/prod-deploy.ps1 -Service platform-api
powershell -File scripts/prod-deploy.ps1 -Service dashboard
powershell -File scripts/prod-deploy.ps1 -All
```

Use `-FromWorktree` only when the intended code is still uncommitted.

A second deploy waits/fails on the lock instead of starting another rebuild.

VM-only full stack rebuild remains `scripts/gcp-deploy-microservices.sh` after source is already on `/opt/catalog-studio`.

## Copy production DB to local Postgres

```powershell
powershell -File scripts/prod-login.ps1
powershell -File scripts/copy-prod-db-to-local.ps1
```

This dumps `catalog_studio`, `catalog_studio_supplier`, and `catalog_studio_support`, then restores them locally. Default local login is `root` / `root`.
