# Working on HomeLense

This guide applies to the project root, `frontend/` and `backend/`. It describes the existing conventions and how to verify changes. Follow the user's requested scope. If asked for brainstorming, diagnosis or instructions only, leave the project unchanged.

## Start here

1. Read the relevant section of [ARCHITECTURE.md](ARCHITECTURE.md). [README.md](README.md) covers local setup and deployment. [DOCS.md](DOCS.md) describes what the user sees.
2. Check for more specific instructions in the directories being edited. Inspect existing changes before writing. If this copy has no Git metadata, compare the affected files directly. Preserve unrelated work and local settings.
3. Trace one existing feature end to end. Start at the visible React component, follow `App.submit` and `api.js` to the controller, service interface, implementation, repository and migration. Check how the result gets back into `HomeSnapshot`. Read the nearest tests before changing the contract.
4. Keep changes focused. Reuse the current React and Spring Boot structure. Explain any required migration, dependency, new data exposure or behavior change. Do not silently import, reset or rewrite existing household data.

### Project boundaries

- Open the root [pom.xml](pom.xml) in IntelliJ IDEA. It aggregates the Maven backend. The client is a separate npm project. Keep the shared [.run configuration](.run/HomeLense%20Dev.run.xml) working.
- Java source lives under [backend/src/main/java/com/dan/homelense](backend/src/main/java/com/dan/homelense). Use Java 21 language and API compatibility. Put Java tests in [backend/src/test/java/com/dan/homelense](backend/src/test/java/com/dan/homelense).
- Client source lives in [frontend/src](frontend/src). Use React function components, plain JavaScript/JSX, CSS and the existing npm lockfile. Pure helper tests live in [frontend/test](frontend/test).
- Treat `frontend/dist/`, `frontend/node_modules/` and `backend/target/` as generated. Edit source files only. Never use build output as the canonical implementation.
- Leave `data/`, `*.mv.db`, `*.trace.db`, credentials, `options.json` and private attachments out of version control, logs, fixtures and examples. Use synthetic data for tests. Keep uploaded bills and their extracted text local. Do not add cloud parsing, AI services or paid APIs to the bill flow.

## Build and run

Run these commands from the project root. Use a JDK with Java 21 support, Maven 3.9+ and Node.js 24 with npm, matching the build configuration. There is no Maven wrapper. Use `npm ci` on a fresh checkout or after lockfile changes. It replaces the installed dependency tree.

```powershell
npm --prefix frontend ci
npm --prefix frontend run build
mvn -f backend/pom.xml clean package
java -jar backend/target/homelense.jar --spring.profiles.active=dev
```

Open `http://127.0.0.1:8099/`. Alternatively, reload Maven and run **HomeLense Dev** in IntelliJ from the project root. The dev profile uses persistent H2 at `data/homelense-dev.mv.db`. Only one instance should open it. Check for an existing process before starting another. Never stop the user's running app without permission.

For client work, start the backend first, then run `npm --prefix frontend run dev` in a second terminal. Open the URL Vite prints. Its proxy targets port 8099. When checking the packaged UI, rebuild the frontend **before** Maven processes resources, then restart the packaged app. A browser refresh cannot update an old bundled JAR.

For an isolated interactive check, build the frontend and run the test-classpath app instead of starting persistent dev H2.

```powershell
mvn -f backend/pom.xml spring-boot:test-run "-Dspring-boot.run.profiles=h2"
```

Without an explicit profile, the app defaults to MariaDB and requires `DB_PASSWORD`. Use [README.md](README.md) for connection settings. Avoid pointing tests at a real home database. Switching profiles never migrates existing data.

## Implementation rules

### Backend

- Keep controllers thin. Bind HTTP fields in `controller/`, use records in `dto/` for request shapes, and delegate through an interface in `service/`. Put transactional business logic in `service/impl/*ServiceImpl.java` and database queries in `repository/`. Use constructor injection. Prefer existing helpers over new abstractions.
- For a mutation of an existing house or its children, call `HouseAccess.change(houseId, revision)` once in the transaction before writing. Check `configured` for features that require a configured home. Never bypass the parent lock, increment `revision` manually or retry a stale write automatically.
- Scope every lookup to its home. Use `findByIdAndHouseId` or verify ownership through the parent. When linking two objects, validate both. For a nested file, check the parent in the home and the file under that parent. A guessed ID from another home must not read or change that row.
- Reuse `Rules.check`, `Rules.missing`, `Rules.valid` and related helpers where their limits match. Provide useful validation messages through `ResponseStatusException`. Keep HTTP 409 for stale revisions. Use `BigDecimal` for amounts and `LocalDate` for calendar dates. Compute today with the home's zone.
- For new read data, update both `dto/HomeSnapshot.java` and `HomeServiceImpl.snapshot` as needed. Keep ordering explicit, return empty collections consistently and avoid a query for each row. Load file metadata separately from bytes. Check serialization of public entity fields.
- Existing save endpoints accept a null ID for creation and an ID for editing. Match the controller's expected JSON or multipart representation. Changes to DTO field names or enum-like strings require coordinated client, persistence and test changes.

### Database

- Inspect [db/migration](backend/src/main/resources/db/migration) before choosing the next version. Add `V<number>__descriptive_name.sql` using the next unused number. Never change the contents or checksums of previously applied migrations.
- Keep SQL compatible with both MariaDB and the H2 MariaDB mode. Use `${largeText}` and `${largeBinary}` for large columns. Align Java names, nullability, lengths, numeric precision and scales with SQL. Plan defaults or a backfill for existing rows before adding a required column.
- Extend `HomeServiceImpl.delete` and its tests for new home-owned tables. Decide which children cascade from their parents and which require explicit ordered deletes. Check file cleanup and preservation of a second home.
- Leave Flyway enabled and Hibernate in `validate` mode. Do not repair, clean, drop or recreate the user's database to make tests pass. Verify upgrades on a disposable database when schema changes affect existing rows.

### Frontend

- `App.jsx` owns page, house, group, task, dialog, busy and error state. For an Overview child page, follow `PaintPage` or `UtilityPage`. Wire the tile in `HomeDetails.jsx`, `inside` and active-tab logic, page rendering, back navigation and error placement in `App.jsx`. Key local state by home or item when switching should reset drafts.
- Use `api.js` and the parent's `submit` callback for saves. Keep URLs relative, including downloads. Preserve `X-HomeLense: 1` on non-GET/HEAD requests. Let the browser set multipart boundaries. Use the existing reload-after-save flow and display failures where the user is editing.
- Reuse `Dialog`, `TaskFields`, `taskPayload`, `DatePicker`, `AttachmentPicker` and `Icon` when applicable. Preserve ISO date-only values, CAD formatting, the green theme, existing layout and responsive behavior. Scope feature styles to avoid affecting other pages. Keep keyboard navigation, accessible labels, focus behavior and visible errors.
- Keep calculations in testable helpers such as `calendar.js`, `groups.js` and `utilities.js`. The server remains authoritative for validation, persistence and due dates. Avoid a new UI dependency for a feature the existing components handle.

## Common change paths

| Request | Files and rules to check |
| --- | --- |
| Add a home question | Update `property.js` defaults, attribute list and conditions, then `HomeForm.jsx` rendering and `visible` submission filtering. Check edit round trips and whether the value warrants a typed field instead of a map entry. |
| Change groups or appliance linking | Keep `groups.js` and `HomeServiceImpl.DEFAULT_GROUPS` synchronized. Test an empty renamed built-in, a custom group, a device move, standalone tasks and historical labels. |
| Add a task field | Follow `TaskFields` and `taskPayload` in `Editor.jsx` through `TaskRequest`, `TaskWriter` and `Chore`. Verify the dialog and `TaskPage`. If history needs the original value, snapshot it in `ServiceEntry.forTask` before the task changes. |
| Change recurrence | Update `Chore.after`, `inSeason`, `rollForward` and `calendar.js` projections together. Check fixed and floating timing, overdue skips, leap years, month ends, zero mask, one-time completion, off-season dates and undo. |
| Change files or receipts | Trace `api.js`, multipart names, `Attachments`, service validation, metadata queries, download checks and delete cascades. Preserve legacy `file` receipts and multiple `attachments`. Check aggregate and per-file limits. |
| Add a paint surface or finish | Check `PaintPage.jsx`, `PaintServiceImpl` and room mapping tests. A mapping save replaces the complete ordered list. Duplicate surfaces with separate labels are valid. |
| Add a bill provider | Implement `BillParser` under `service/utility`, register it explicitly in `BillParserFactory`, and add synthetic PDFBox tests. Verify ambiguous recognition fails, wrong totals are rejected, and manual review works. A new utility kind also needs validation, storage, UI and chart changes. |
| Change reporting | Distinguish `Workspace.jsx` legacy Records from dedicated `PaintPage` and `UtilityPage`. Preserve end-year assignment, separate billing periods, gas usage only and water's three cost groups unless the request changes them. |

Keep the current navigation intentional. Task editing and per-task logs remain available without standalone Tasks or History tabs. Home Properties Documents is currently a placeholder. Records already has working Documents, Utilities and Paint sections. Inspect which path the user means before changing or combining any of these.

## Verification

Run the checks relevant to the change. For a cross-layer change, run all three commands. There is no `npm test` script.

```powershell
node --test frontend/test/*.test.js
npm --prefix frontend run build
mvn -f backend/pom.xml test
```

For focused work, use commands such as `mvn -f backend/pom.xml "-Dtest=PlannerTest,SeasonTest" test` or `node --test frontend/test/utilities.test.js`. Run the broader suite before handing off changes to shared logic. Maven tests use in-memory H2 where a database is needed.

| Concern | Existing tests to read or extend |
| --- | --- |
| Setup, multi-home isolation, removal | `HomesTest`, `HomeDeletionTest` |
| Group names, device moves and grouping | `GroupRenameTest`, `GroupIconTest`, `GroupMigrationTest`, `RecordsTest`, `groups.test.js` |
| Recurrence, logging and undo | `PlannerTest`, `SeasonTest`, `ServiceAttachmentTest` |
| Records and paint | `RecordsTest`, `PaintCatalogTest` |
| Bill parsing, persistence and charts | `UtilityParserTest`, `UtilityBillTest`, `utilities.test.js` |
| Peer checks, headers and MVC behavior | `WebTest` |

For a new mutation, cover success, invalid data, stale revision, wrong-home IDs and rollback. Use two homes to catch accidental cross-home reads or deletes. For file features, include download and parent removal. For a parser, include missing fields, inconsistent totals and realistic line layouts. Never commit real bills.

For a UI change, verify the relevant journey in a browser with disposable data. Check the empty state, creation, cancellation, validation, editing, successful reload, back navigation and a narrow viewport. For a shared form, test every entry point. The current Node tests cover helpers, so a passing run does not verify rendering.

Before finishing, review the changed files, remove only temporary artifacts created for the task, and update the appropriate documentation. Report what changed, checks actually run, any untested environments and whether the user must rebuild or restart. Distinguish synthetic PDF tests from provider originals and H2 checks from MariaDB or Home Assistant verification.
