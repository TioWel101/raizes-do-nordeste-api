# Raízes do Nordeste API

Raízes do Nordeste API is the centralized backend management system for a university restaurant-chain project. The initial project setup provides a persistent MySQL 8.4 database for later Spring Boot 3 development.

## Prerequisites

- Windows
- Java 25 (LTS)
- Maven
- Docker Desktop
- Spring Boot 3 (for the application implementation)

## Start Docker Desktop

Open Docker Desktop and wait until it reports that the Docker Engine is running.

## Configure Environment Variables

1. Create `.env` from the example only if it does not already exist:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
```

2. Replace the placeholder values in `.env` with development-only credentials:

```dotenv
MYSQL_ROOT_PASSWORD=change_me_root_password
MYSQL_PASSWORD=change_me_application_password
```

The placeholder `.env` file is ignored by Git. Never commit real passwords or secrets.

## Start MySQL

From the project directory, run:

```powershell
docker compose up -d
```

Docker Compose creates the `raizes-mysql` container, database `raizes_nordeste`, application user `raizes_app`, and persistent volume `raizes_mysql_data`.

## Check Container Status

```powershell
docker ps
docker logs raizes-mysql
```

The container is ready when Docker reports it as healthy.

## Connect to MySQL Through Docker

```powershell
docker exec -it raizes-mysql mysql -u raizes_app -p
```

Enter `MYSQL_PASSWORD` from `.env` when prompted.

To switch to the application database after logging in:

```sql
USE raizes_nordeste;
```

## Stop the Container

```powershell
docker compose down
```

This stops and removes the Compose containers and network. It does not delete the named volume.

## Persistent Database Storage

MySQL data is stored in the named Docker volume `raizes_mysql_data`, mounted at `/var/lib/mysql`. The data remains available after `docker compose down` unless the volume itself is explicitly removed.

No database tables or Flyway migrations are created by this setup.
