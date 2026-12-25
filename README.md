# HomeLense

HomeLense keeps maintenance plans, service history and documents for homes and vehicles, plus an appliance register for each home. [DOCS.md](DOCS.md) covers daily use.

## Project layout

- `frontend/` contains React, Vite, CSS and the REST client in `src/api.js`. The UI uses relative URLs so Home Assistant can host it under an Ingress prefix.
- `backend/` contains the Java 21 Spring Boot application, Flyway migrations and existing Java tests. Maven copies the built React app from `frontend/dist` into the executable JAR.
- `repository.yaml`, `homelense/config.yaml`, and `Dockerfile` package the application for Home Assistant. The final container runs Java only.

## Build from the repository root

Use a Java 21 or newer JDK, Maven 3.9+ and Node.js 24 with npm.

```powershell
npm --prefix frontend ci
npm --prefix frontend run build
mvn -f backend/pom.xml clean package
```

The output is `backend/target/homelense.jar`. Rebuild the UI before packaging if frontend files change. The existing Java tests use in-memory H2. Building the backend alone without a frontend build produces an API-only JAR.

## Run locally with persistent H2

Reload Maven in IntelliJ IDEA, select **HomeLense Dev** and click Run or Debug.
Open [HomeLense](http://127.0.0.1:8099/). Build the frontend first using the steps above.
To run the packaged app from the repository root, use:

```powershell
java -jar backend/target/homelense.jar --spring.profiles.active=dev
```

Both commands use `data/homelense-dev.mv.db` relative to the working directory.
The IntelliJ configuration uses the repository root. Run only one instance at a time.
The old `homelense-db.mv.db` file remains separate.

## Run against MariaDB

Create an empty database named `homelense` and a dedicated login with schema and data privileges on that database only. Supply `DB_PASSWORD` through your local environment or IDE run configuration. Keep credentials out of source control. These examples assume PowerShell.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'mariadb'
$env:DB_HOST = '127.0.0.1'
$env:DB_PORT = '3306'
$env:DB_NAME = 'homelense'
$env:DB_USER = 'homelense'
java -jar backend/target/homelense.jar
```

Open [HomeLense](http://127.0.0.1:8099/). The standalone app accepts loopback connections. It has no separate login. Keep it on loopback outside Home Assistant.

For frontend development, run `npm --prefix frontend run dev` in another terminal. Vite proxies requests under `/api` to the backend at `127.0.0.1:8099`. The backend can also run from the IDE or with `mvn -f backend/pom.xml spring-boot:run`.

## Database profiles

**Upgrading to V10** permanently removes saved task budgets and estimated minutes on startup. It preserves existing task notes and recorded maintenance costs and time. Back up the database before upgrading if you need the old estimates.

| Spring profile | Purpose | Data lifetime |
| --- | --- | --- |
| `mariadb` | Default and Home Assistant | Persistent MariaDB database |
| `dev` | Local development | Persistent H2 file under `data/` |
| `h2` | Test classpath only, in MariaDB compatibility mode | In memory for the current JVM |

Run the existing tests with `mvn -f backend/pom.xml test`. For an interactive test session, use `mvn -f backend/pom.xml spring-boot:test-run "-Dspring-boot.run.profiles=h2"`. The JAR includes the H2 driver and the dev profile. The in-memory h2 profile is test-only.

Flyway creates the schema from `backend/src/main/resources/db/migration/V1__create_home_schema.sql`. The initial migration reserves an unconfigured house for the existing single-home API. The dashboard stays empty until you save a home or vehicle. No data is imported from an H2 database. Hibernate validates the schema at startup. For future changes, add a new numbered migration and leave previously applied files unchanged.

### Reset HomeLense data

[scripts/db/reset-data.sql](scripts/db/reset-data.sql) works with both H2 and MariaDB. It permanently deletes all home and vehicle data, uploaded files, and the shared Sample Tasks list from the selected database. It preserves the schema, Flyway migration history, and generated ID counters. After the reset, the dashboard is empty and you can add a new home or vehicle.

Stop HomeLense and back up the database first. In IntelliJ's Database tool window or another SQL client, connect to the intended HomeLense database and select its schema. For local H2, check that the connection points to `data/homelense-dev.mv.db`. Run the whole SQL file on one connection with execution set to stop on the first error. If a statement fails before `COMMIT`, run `ROLLBACK` on the same connection. Disconnect the H2 client before restarting HomeLense.

## Backend conventions

The base package is `com.dan.homelense`. Controllers translate HTTP requests and delegate to service interfaces. The transactional implementations in `service.impl` use Spring Data JPA repositories. The four service areas are homes, appliances, tasks and records. Request types are in `dto`. JPA entities are in `entity`.

- `HouseAccess` checks the home revision and takes a write lock for changes. Use it before modifying records belonging to a home.
- `TaskWriter` validates and saves manually created or edited tasks.
- `ServiceEntry.forTask` creates a snapshot before a task advances. Undo uses the original dates from this snapshot.
- `GET api/homes` returns the configured homes and their data. Existing edits send `houseId` and `rev`. The client reloads data following a successful write. The Ingress filter requires the `X-HomeLense: 1` header on writes.

## Home Assistant

1. After publishing a release, go to **Settings → Apps → Install app → Repositories** and add `https://github.com/dan2thi/HomeLense#home-assistant`. Install **HomeLense** from that repository.
2. On the **Configuration** tab, enter the dedicated MariaDB credentials. The defaults are `core-mariadb` on port `3306`, database `homelensedb`, and user `homelense_user`. Change these if your MariaDB app uses different values. The database user needs schema and data privileges on the HomeLense database for Flyway and normal operation. Enter the password directly in Home Assistant.
3. Start MariaDB first, then HomeLense. Check the HomeLense log for successful Flyway migrations, then open **Open Web UI**. Add a test home, restart HomeLense, and verify that the record persists.
4. Include the MariaDB database and HomeLense configuration in your backups.

The container reads Home Assistant options from `/data/options.json` and uses the MariaDB profile. Home Assistant Ingress serves the UI on internal port 8099. MariaDB stores the application data and uploads.

### Prepare and release an update

1. Update `version` in [homelense/config.yaml](homelense/config.yaml) to a new version on the default development branch. The [Home Assistant app workflow](.github/workflows/home-assistant.yml) tests the frontend and backend, then starts the built image against a disposable MariaDB database. The smoke test checks UI assets, home creation, and persistence across an app restart.
2. From the default branch, run **Home Assistant app** in GitHub Actions with **Publish the tested version to GitHub Container Registry** checked. The publish job builds and pushes Linux amd64 and arm64 images under the manifest version. When publishing the first release, set the GHCR package to Public and verify the version can be pulled without GitHub credentials.
3. After the image is available, advance the `home-assistant` branch to the exact tested release commit. Home Assistant follows that branch for available versions. Back up MariaDB before applying updates that change the schema.

To run the container smoke test locally from a Bash shell with Docker, run `docker build -t homelense:smoke .` followed by `bash scripts/ci/smoke-container.sh homelense:smoke`.

## Before publishing

Commit the source, Maven project, npm lockfile, Docker and Home Assistant configuration, and documentation. The ignore files exclude generated builds, dependency folders, local databases and credentials. Review staged files for private data before publishing.
