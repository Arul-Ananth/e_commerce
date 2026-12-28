# Azure Production Deployment Guide (`prod` Profile)

This guide deploys the monorepo (`backend-services/` + `frontend/`) to Azure using default Azure-managed URLs (`*.azurecontainerapps.io` and `*.azurestaticapps.net`) with zero custom domain, no Cloudflare, no Azure Cache for Redis (in-memory Caffeine cache is used in `prod`), and no Azure Files.

## Prerequisites

- [Azure CLI](https://learn.microsoft.com/cli/azure/install-azure-cli) (`az`) logged in (`az login`)
- `mysql` and `mysqldump` CLI tools installed locally
- Backend container image published to GHCR (`ghcr.io/arul-ananth/e_commerce-api:latest`) by pushing to `main` or running `.github/workflows/deploy-backend.yml`
  - Ensure the GHCR package visibility is **Public** (or configure `--registry-server ghcr.io --registry-username <user> --registry-password <pat>` when creating the Container App).

## 0. Set Common Variables

Choose a single region close to you (`centralindia` or `southeastasia`) so the API and database stay in the same region:

```bash
export LOCATION="centralindia"          # or "southeastasia"
export RG="rg-ecommerce-prod"
export MYSQL_SERVER="mysql-ecommerce-prod-$RANDOM"
export MYSQL_ADMIN="ecomadmin"
export MYSQL_PASS="<STRONG_MYSQL_PASSWORD>"
export DB_NAME="ecommerce_db"

export ACA_ENV="cae-ecommerce-prod"
export ACA_APP="ecommerce-api"
export IMAGE="ghcr.io/arul-ananth/e_commerce-api:latest"
export JWT_SECRET="<AT_LEAST_32_CHAR_RANDOM_JWT_SECRET>"

export SWA_NAME="swa-ecommerce-prod"
export ALERT_EMAIL="you@example.com"
```

## 1. Create the Resource Group

```bash
az group create \
  --name "$RG" \
  --location "$LOCATION"
```

## 2. Create MySQL Flexible Server & Initialize Schema

Creates a burstable `Standard_B1ms` server with 32 GB SSD, high availability disabled, LRS backup, and 7-day retention:

```bash
az mysql flexible-server create \
  --resource-group "$RG" \
  --name "$MYSQL_SERVER" \
  --location "$LOCATION" \
  --admin-user "$MYSQL_ADMIN" \
  --admin-password "$MYSQL_PASS" \
  --sku-name Standard_B1ms \
  --tier Burstable \
  --storage-size 32 \
  --high-availability Disabled \
  --backup-retention 7 \
  --geo-redundant-backup Disabled \
  --version 8.0.21 \
  --yes

# Allow Azure services (including Azure Container Apps) to reach MySQL
az mysql flexible-server firewall-rule create \
  --resource-group "$RG" \
  --name "$MYSQL_SERVER" \
  --rule-name AllowAzureServices \
  --start-ip-address 0.0.0.0 \
  --end-ip-address 0.0.0.0

# Temporarily allow your current public IP to run DatabaseInit.sql
MY_IP=$(curl -s https://api.ipify.org)
az mysql flexible-server firewall-rule create \
  --resource-group "$RG" \
  --name "$MYSQL_SERVER" \
  --rule-name AllowMyClientIP \
  --start-ip-address "$MY_IP" \
  --end-ip-address "$MY_IP"

# Create the ecommerce_db database
az mysql flexible-server db create \
  --resource-group "$RG" \
  --server-name "$MYSQL_SERVER" \
  --database-name "$DB_NAME"
```

**Important:** Run `DatabaseInit.sql` **before** starting the Container App. The backend uses `spring.jpa.hibernate.ddl-auto=validate` with no Flyway/Liquibase migrations, so startup will fail if the schema is missing.

```bash
export MYSQL_HOST="${MYSQL_SERVER}.mysql.database.azure.com"

mysql \
  --host="$MYSQL_HOST" \
  --port=3306 \
  --user="$MYSQL_ADMIN" \
  --password="$MYSQL_PASS" \
  --ssl-mode=REQUIRED \
  < DatabaseInit.sql
```

## 3. Create Azure Static Web App (Free)

Create the Static Web App first (or update `APP_CORS_ALLOWED_ORIGINS` after creation) so you have the `*.azurestaticapps.net` origin ready for CORS:

```bash
az staticwebapp create \
  --name "$SWA_NAME" \
  --resource-group "$RG" \
  --location "eastasia" \
  --sku Free \
  --source "https://github.com/arul-ananth/e_commerce" \
  --branch main \
  --app-location "/frontend" \
  --output-location "dist" \
  --login-with-github

export SWA_HOSTNAME=$(az staticwebapp show \
  --name "$SWA_NAME" \
  --resource-group "$RG" \
  --query "defaultHostname" -o tsv)

export SWA_ORIGIN="https://${SWA_HOSTNAME}"
echo "Static Web App URL: $SWA_ORIGIN"
```

> **Note:** Azure Static Web Apps Free tier is available in select regions (`eastasia`, `westus2`, `centralus`, `eastus2`, `westeurope`). SPA routing is handled automatically by `frontend/public/staticwebapp.config.json`.

## 4. Create Container Apps Environment & Backend App

Create a Consumption environment and deploy the Spring Boot API with scale-to-zero (`--min-replicas 0 --max-replicas 1`):

```bash
az extension add --name containerapp --upgrade

az containerapp env create \
  --name "$ACA_ENV" \
  --resource-group "$RG" \
  --location "$LOCATION"

export JDBC_URL="jdbc:mysql://${MYSQL_HOST}:3306/${DB_NAME}?useSSL=true&requireSSL=true&serverTimezone=UTC"

az containerapp create \
  --name "$ACA_APP" \
  --resource-group "$RG" \
  --environment "$ACA_ENV" \
  --image "$IMAGE" \
  --ingress external \
  --target-port 8080 \
  --min-replicas 0 \
  --max-replicas 1 \
  --cpu 0.5 \
  --memory 1.0Gi \
  --secrets \
    db-url="$JDBC_URL" \
    db-user="$MYSQL_ADMIN" \
    db-pass="$MYSQL_PASS" \
    jwt-secret="$JWT_SECRET" \
  --env-vars \
    SPRING_PROFILES_ACTIVE=prod \
    SPRING_DATASOURCE_URL=secretref:db-url \
    SPRING_DATASOURCE_USERNAME=secretref:db-user \
    SPRING_DATASOURCE_PASSWORD=secretref:db-pass \
    APP_JWT_SECRET=secretref:jwt-secret \
    APP_CORS_ALLOWED_ORIGINS="$SWA_ORIGIN"

export ACA_FQDN=$(az containerapp show \
  --name "$ACA_APP" \
  --resource-group "$RG" \
  --query "properties.configuration.ingress.fqdn" -o tsv)

echo "Backend API URL: https://${ACA_FQDN}"
curl -s "https://${ACA_FQDN}/actuator/health"
```

### Wire Frontend Build Variables to the Container App URL

In your GitHub repository (**Settings -> Secrets and variables -> Actions -> Variables** or inside the generated Static Web Apps workflow `env:` block), set:

- `VITE_API_PREFIX=https://<ACA_FQDN>/api/v1`
- `VITE_AUTH_PREFIX=https://<ACA_FQDN>/auth`

`frontend/src/api/ApiService.ts` reads `VITE_API_PREFIX` and `VITE_AUTH_PREFIX` at Vite build time while keeping local defaults (`/api/v1` and `/auth`) untouched.

### Ephemeral `/images/**` Limitation

Uploaded product images handled by `ImageUploadController.java` and served by `StaticResourceConfig.java` are written to `../imageResource/` inside the container's **ephemeral local filesystem**. Whenever Azure Container Apps scales to zero or deploys a new revision, those uploaded files are lost.

To avoid data loss on scale-to-zero:
- **Short-term (demo/catalog):** Bake seed catalog photos into `frontend/public/images/` so they are served statically by Azure Static Web Apps.
- **Long-term (user/admin uploads):** Migrate `ImageUploadController.java` to upload to **Azure Blob Storage** and return blob URLs.

## 5. Set a `$10` Budget Alert

Create a monthly `$10` Azure Cost Management budget scoped to the resource group:

```bash
export SUBSCRIPTION_ID=$(az account show --query id -o tsv)
export BUDGET_START=$(date -u +%Y-%m-01)
export BUDGET_END=$(date -u -d "+1 year" +%Y-%m-01)

az consumption budget create \
  --budget-name "budget-ecommerce-prod-10usd" \
  --resource-group "$RG" \
  --amount 10 \
  --category cost \
  --time-grain monthly \
  --start-date "$BUDGET_START" \
  --end-date "$BUDGET_END" \
  --notifications '{
    "Actual_80_Percent": {
      "enabled": true,
      "operator": "GreaterThan",
      "threshold": 80,
      "contactEmails": ["'"$ALERT_EMAIL"'"]
    },
    "Actual_100_Percent": {
      "enabled": true,
      "operator": "GreaterThan",
      "threshold": 100,
      "contactEmails": ["'"$ALERT_EMAIL"'"]
    }
  }'
```

> **Note:** Azure Cost Management budget alerts **only send notification emails**—they do **not** automatically stop or delete resources.

## 6. Cost-Saving & Backup

### Pause MySQL Compute When Not Demoing

Stop the MySQL Flexible Server between demos to avoid compute charges, and start it again when needed:

```bash
# Stop compute billing when idle
az mysql flexible-server stop \
  --resource-group "$RG" \
  --name "$MYSQL_SERVER"

# Start again before demoing
az mysql flexible-server start \
  --resource-group "$RG" \
  --name "$MYSQL_SERVER"
```

> **Important caveats:**
> - Provisioned storage (32 GB SSD) and backups continue to bill while the server is stopped.
> - Azure automatically restarts a stopped MySQL Flexible Server after **7 days**.

### Do Not Use External Uptime Pingers

Avoid services like UptimeRobot or Pingdom hitting `/actuator/health` on a schedule. Periodic pings keep the Container App awake continuously, defeating `--min-replicas 0` scale-to-zero and consuming vCPU/memory allowance unnecessarily.

### One-Command Full Backup (`mysqldump`)

Before your 12-month Azure for Students free window ends (or before tearing down the resource group), export the complete schema and data in one command:

```bash
mysqldump \
  --host="${MYSQL_SERVER}.mysql.database.azure.com" \
  --port=3306 \
  --user="$MYSQL_ADMIN" \
  --password="$MYSQL_PASS" \
  --ssl-mode=REQUIRED \
  --single-transaction \
  --routines \
  --triggers \
  --set-gtid-purged=OFF \
  "$DB_NAME" > "ecommerce_db_backup_$(date -u +%Y%m%d).sql"
```
