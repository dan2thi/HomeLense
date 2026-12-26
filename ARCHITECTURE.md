# HomeLense architecture

HomeLense is a shared household maintenance application for multiple homes and vehicles. A React client reads a snapshot of each home and sends changes to a Spring Boot service. One relational database holds the business data and uploaded files. The application can run locally or inside Home Assistant Ingress.

This document describes the implementation at schema version V15. Use [AGENTS.md](AGENTS.md) for change instructions and test commands, [README.md](README.md) for setup, and [DOCS.md](DOCS.md) for user workflows. When these diverge, trace the running code, migrations and tests before editing.

## Where to start

| If you are changing… | Client entry points under [frontend/src](frontend/src) | Backend entry points under [com.dan.homelense](backend/src/main/java/com/dan/homelense) |
| --- | --- | --- |
| Navigation, refresh, conflicts | `main.jsx`, `App.jsx`, `api.js` | `config/Ingress`, `controller/ApiErrors`, `service/impl/HouseAccess` |
| Dashboard, home management, property questions | `Dashboard.jsx`, `HomeForm.jsx`, `property.js`, `calendar.js` | `HomeController`, `Profile`, `HomeServiceImpl`, `House` |
| Overview, groups, devices | `HomeDetails.jsx`, `groups.js`, `Workspace.jsx`, `Editor.jsx` | `HomeServiceImpl.renameGroup`, `ApplianceServiceImpl`, `TaskWriter` |
| Task editing, history, scheduling | `TaskPage.jsx`, `Editor.jsx`, `Plan.jsx`, `calendar.js`, `Workspace.jsx` | `TaskController`, `TaskServiceImpl`, `Chore`, `ServiceEntry` |
| Sample Tasks | `SampleTasks.jsx`, `App.jsx`, `api.js` | `SampleTaskController`, `SampleTaskServiceImpl`, `SampleTask` |
| Documents and older record types | `Workspace.jsx`, `Editor.jsx` | `RecordServiceImpl`, `HomeRecord`, `RecordFile` |
| Rooms, paint finishes and photos | `PaintPage.jsx`, `paint.css` | `PaintServiceImpl`, `PaintRoom`, `Paint`, `RoomColor`, `PaintPhoto` |
| Bill import, review and charts | `UtilityPage.jsx`, `utilities.js`, `utilities.css` | `UtilityBillServiceImpl`, `service/utility/`, `UtilityBill`, `UtilityBillFile` |
| File handling | `AttachmentPicker.jsx`, `api.js`, relevant feature form | `controller/Attachments`, feature controller and service, metadata queries |
| Schema and profiles | Build and run configuration | [Application resources](backend/src/main/resources), [test profile](backend/src/test/resources/application-h2.properties) |

## Runtime and build boundaries

```text
Browser
  React 19 + plain JS/JSX + CSS
  App state -> api.js -> relative api/... requests
                  |
Spring Boot 4.1.2 | embedded HTTP server on 8099
  Ingress filter -> static resources OR MVC controller
  controller -> service interface -> transactional implementation
                                  -> Spring Data JPA repositories
                                  -> local PDFBox parser on bill preview
                  |
  MariaDB (default) or H2 (development / tests)
  Flyway migrates schema, Hibernate validates mappings
```

- The root [pom.xml](pom.xml) aggregates `backend`. The [backend POM](backend/pom.xml) inherits the Spring Boot parent and targets Java 21. The main class is `HomeLense.java`. Opening the root POM keeps the IntelliJ project structure.
- [frontend/package.json](frontend/package.json) and `package-lock.json` define a separate npm build. [Vite](frontend/vite.config.js) uses `base: './'` and emits `frontend/dist`. Maven copies that directory to classpath `static/` when processing resources. It never runs npm. A clean backend build with no `dist` can pass tests while serving no UI. An old `dist` can silently ship stale screens.
- For fast UI iteration, Vite serves the client on loopback and proxies `/api` to `127.0.0.1:8099`. The packaged JAR serves both UI and API from one origin. Use relative browser URLs for scripts, fetches, images and downloads so the Home Assistant prefix survives.
- [Dockerfile](Dockerfile) builds the UI with Node 24, packages the JAR with Maven and JDK 21, then runs only Java. [.dockerignore](.dockerignore) explicitly includes the required source paths. New assets outside them need review. Container packaging skips tests.
- [repository.yaml](repository.yaml) makes the Git repository discoverable by Home Assistant. The [app manifest](homelense/config.yaml) declares a versioned GHCR image and Ingress on port 8099 for amd64 and aarch64. The container binds to `0.0.0.0`, sets `HOMELENSE_PEER=172.30.32.2`, activates MariaDB and imports Home Assistant options through `optional:file:/data/options.json[.yaml]`. There is no published host port in the manifest.

### Profiles and data lifetime

| Profile | Connection and lifetime | Selection |
| --- | --- | --- |
| `mariadb` | Persistent MariaDB, default `127.0.0.1:3306/homelense`. Set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER` and `DB_PASSWORD`. | Default profile and Home Assistant. No automatic fallback. |
| `dev` | Persistent H2 in MariaDB compatibility mode at `./data/homelense-dev.mv.db` relative to the process working directory. | [HomeLense Dev](.run/HomeLense%20Dev.run.xml) runs from the project root. Use one instance per file. |
| `h2` | In-memory H2 in MariaDB compatibility mode on the test classpath. Integration tests can override the URL to isolate databases. | Spring tests and `spring-boot:test-run`. The packaged JAR does not include the test properties. |

Changing profiles changes the database. It does not copy data. The older root `homelense-db.mv.db` is separate. Treat all real database files and backups as private. H2 tests cannot establish that a change works on MariaDB.

### Access boundary

[Ingress.java](backend/src/main/java/com/dan/homelense/config/Ingress.java) compares the actual remote address to `homelense.peer`. The standalone default accepts `127.0.0.1` with server name `localhost` or `127.0.0.1`. Forwarded headers are disabled. Every method except GET and HEAD requires `X-HomeLense: 1`, including a read-only POST preview. Rejection returns 403 before MVC. The filter also sets no-store, no-sniff, referrer and content security headers. Keep scripts, fonts and other resources local.

All people with access share the same homes and write permissions. The browser display name is cosmetic. House scoping protects data consistency across homes and is not user authorization. There is no application login, per-user ownership or application-level encryption of stored files. Keep standalone access on loopback and restrict access to the database and backups.

## Request lifecycle

### Read model

[App.jsx](frontend/src/App.jsx) calls `loadHomes()` on mount. `GET api/homes` returns configured homes and vehicles ordered by ID, each as a [HomeSnapshot](backend/src/main/java/com/dan/homelense/dto/HomeSnapshot.java).

```text
HomeSnapshot
  home          House including id, revision, vehicle, zone, attributes, groupNames, coverPhoto
  today         ISO date in this home's time zone
  tasks         Chore[] ordered by due date then title
  appliances    Appliance[] ordered by name
  groupIcons    GroupIconInfo[] with id and groupName, ordered by ID
  records       HomeRecord[] ordered by recorded date then ID, newest first
  entries       ServiceEntry[] newest done date then highest ID, with attachment metadata
  rooms         PaintRoom[] by ID, with ordered color mappings
  paints        Paint[] by ID, with photo metadata
  utilityBills  UtilityBill[] newest period end then highest ID
```

[HomeServiceImpl.snapshot](backend/src/main/java/com/dan/homelense/service/impl/HomeServiceImpl.java) assembles lists inside the transaction. House reads use pessimistic read locks. Separate per-house queries group attachment metadata, room mappings and paint photo metadata by parent. These are transient view fields on entities. Open Session in View is disabled. Public fields on returned entities can become API fields, so review changes for unintended serialization.

The client loads all configured homes together, with no pagination or background refresh. Binary attachments stay out of snapshots. The JPEG cover data URL is an exception. Adding a large collection increases the cost of every refresh. Prefer a metadata query and an explicit download endpoint for large content. `GET api/state?houseId=…` is the older single-home read and can expose the initial unconfigured row.

### Write model and conflict handling

1. A form calls `App.submit(path, body)`. `api.js` sends JSON for objects and browser-encoded multipart for `FormData`. The selected home's `id` and `revision` become `houseId` and `rev` query parameters on normal edits. The client disables competing submissions with `busy`.
2. A controller binds the request DTO, converts files and calls a service interface. The implementation in `service/impl` owns the transaction. `Rules` contains common validation, dates and error helpers.
3. [HouseAccess.change](backend/src/main/java/com/dan/homelense/service/impl/HouseAccess.java) locks the existing house with `PESSIMISTIC_WRITE`, compares the supplied revision and increments `House.changes`. This dirties the parent even for child-only changes. JPA manages `House.revision` via `@Version`. A stale edit receives 409. Never increment the version by hand.
4. The service checks ownership of every referenced row, validates domain rules and persists the change in the same transaction. A failed operation rolls back the parent change as well. The new-home path and read-only PDF preview have different contracts.
5. On a successful write the client reloads all homes, resolves the selected home by ID and updates navigation as needed. A failed reload after a successful save is a refresh problem. Replaying the write can duplicate work. Two browser tabs editing different children of the same house can legitimately conflict.

`ApiErrors` serializes `ResponseStatusException` as `{"message":"…"}`. Typical responses are 400 for invalid input, 404 for missing or wrong-home resources, and 409 for a stale revision. `api.js` also handles 413 for oversized uploads. Filter, binding and transport failures may return a different body.

### HTTP reference

Paths below are relative to `api/`. Always send explicit `houseId` for scoped reads and writes, even where older controllers default to 1. All existing-home mutations require `rev`. Home deletion takes the home ID in the path. Preview takes only `houseId` and a file. Sample Tasks uses a shared endpoint with revisions on each item. Save DTOs generally use an omitted or null `id` to create and an existing ID to edit. See [controllers](backend/src/main/java/com/dan/homelense/controller) and [DTOs](backend/src/main/java/com/dan/homelense/dto) for binding details.

| Method and path | Body or result |
| --- | --- |
| `GET homes`, `GET state` | Snapshot list or individual snapshot |
| `POST homes`, `POST home` | JSON `Profile`. Creation returns `{id}` and takes no house or revision query. |
| `POST vehicles`, `POST vehicle` | JSON `VehicleProfile`. Creation returns `{id}`. Editing uses `houseId` and `rev`. |
| `DELETE homes/{id}` | Permanently deletes one home or vehicle, returns 204 |
| `POST home/group/rename` | JSON `{currentName, newName}` |
| `POST home/group/delete` | JSON `{groupName}` for an empty group in the selected home |
| `POST home/group/icon` | Multipart `groupName` and one `file` for a custom group |
| `GET home/group/icon/{id}` | PNG thumbnail scoped by `houseId` |
| `POST appliance`, `POST task` | JSON `ApplianceRequest` or `TaskRequest` |
| `POST task/{id}/delete` | Permanently delete a task only when it has no linked service entries. Remove an unused custom group icon in the same transaction. |
| `GET sample-tasks`, `POST sample-tasks` | Shared list or JSON `SampleTaskRequest`. The optional `list` query is `SAMPLE` (default), `LANDLORD` or `TENANT`. Edits include the task's `revision`. |
| `POST sample-tasks/{id}/delete` | JSON `{revision}` for the task. Uses the same `list` query. |
| `POST complete/{taskId}` | Multipart `Completion` with optional repeated `attachments` and legacy `file` |
| `POST undo/{entryId}` | Latest completion for the task only. The ID identifies the service entry. |
| `GET files/{entryId}`, `GET files/{entryId}/{attachmentId}` | Legacy receipt or individual service attachment |
| `POST record` | Multipart `RecordRequest` with optional repeated `attachments` and legacy `file` |
| `GET record/{id}/file`, `GET record/{id}/file/{attachmentId}` | Download a legacy file or an individual record attachment |
| `POST paint-room`, `POST paint-room/{id}/colors` | JSON `PaintRoomRequest` or complete ordered array of `RoomColorRequest` |
| `POST paint`, `POST paint/{id}/photos` | Multipart `PaintRequest` with optional `photos`, or append repeated `photos` |
| `GET paint/{id}/photos/{photoId}` | Image bytes with stored media type |
| `POST paint-room/{id}/delete`, `POST paint/{id}/delete`, `POST paint/{id}/photos/{photoId}/delete` | Remove the specified item |
| `POST utility/preview` | Multipart `file` returns extracted `UtilityBillInput` without saving |
| `POST utility` | Multipart reviewed or manual `UtilityBillInput` and optional `file` |
| `GET utility/{id}/file`, `POST utility/{id}/delete` | Download original PDF or delete bill and PDF |

## Data model and lifecycle

The [Flyway migrations](backend/src/main/resources/db/migration) define the database. V1 establishes the home, maintenance and record tables. V2 removes the former equipment field. V3 adds built-in name overrides, V4 seasonal scheduling, V5 multiple service attachments, V6 rooms and paint, and V7 utility bills. V8 renames the overrides table to `home_group_names` and the appliance, chore and service entry columns to `group_name`. It adds `group_icon` and renames the home attribute key `sizeM2` to `sizeSqFt` without changing the stored text. Hibernate validates the result at startup. Flyway clean is disabled. Large columns use `${largeText}` and `${largeBinary}` placeholders mapped to CLOB/BLOB on H2 and LONGTEXT/LONGBLOB on MariaDB.

V9 adds `sample_task` for shared, unscheduled ideas. V10 permanently drops `chore.budget` and `chore.estimate`, widens `chore.notes` and adds nullable `chore.notes_format`. Actual costs and minutes belong to `service_entry`. V11 widens notes and adds the same optional formatting column on appliances and sample tasks. The [database ER diagram](DATABASE-ERD.md) shows each table's keys, foreign keys, and relationship cardinality.

`PerHouse` supplies the scalar `houseId` for direct child entities. Parent IDs on files and mapping rows establish indirect ownership. Foreign keys alone do not enforce that two referenced objects belong to the same house. Services must check both sides of every link.

V1 inserts a placeholder home. `HomeServiceImpl.add` can reuse ID 1 only while it exists and is unconfigured. The dashboard filters by `configured`. Once removed, ID 1 may never be present again. Never assume the first visible home has a particular ID.

`HomeServiceImpl.delete` locks and checks the home, then removes service entries, records, chores, appliances, rooms, paints and bills before removing the house. Room mappings must go before referenced paints. Database cascades remove dependent files, photos and room mappings. JPA manages house maps. Bulk repository deletes bypass entity lifecycle callbacks. Check explicit deletion order and SQL cascades together whenever adding storage.

V12 adds a non-null `house.vehicle` flag with a false default for all existing rows. Creating a vehicle allocates a new ID, leaving the legacy setup row available. The flag stays fixed. Each vehicle stores make, model, year, color and licensePlate as validated attributes. The shared snapshot includes these details and the cover for everyone with app access. Separate profile endpoints reject edits for the other type.

## Feature behavior

### Navigation, home setup and dashboard

`main.jsx` mounts `App` into `#root`. The selected `page`, `houseId`, `group`, `taskId` and `editor` live in React state. There is no URL router or persisted navigation. A hard reload returns to the dashboard. The left rail opens Home, Notifications, Sample Tasks or a Profile dialog and contains the theme controls. Browser local storage holds the display label in `homelense.display` and the color theme in `homelense.theme`. Notifications are computed in the browser from loaded tasks.

The in-home tabs are Overview, Plan and Appliances. Overview renders `HomeDetails` and optionally `GroupDetails`. Task, Paint, Utilities and Home records are child pages under Overview. The Documents tile under Home Properties opens Home records. `Workspace` renders Plan, Appliances and Home records.

`HomeForm` handles Add and Edit. Creation needs address and year built. Name defaults to the address, zone defaults to `America/Regina`. `property.js` supplies settings and applicability rules. `HomeForm.visible` removes hidden answers from the submitted attribute map. Supplying a map replaces the previous map, so adding a field requires checking both hydration and submission. Home details never generate a task list. Manage opens editing and the permanent-delete confirmation.

Dashboard counts use active chores. Overdue means `due < today`. Due soon includes today through `today + 7 days`. Care is the rounded percentage of active chores that are not overdue. A home without active chores has no score. The dashboard averages available scores across homes and vehicles, with equal weight per entry. The greeting uses the device clock. Scheduling uses the server's per-home `today`, which remains unchanged until data is refreshed.

### Vehicles

The dashboard splits snapshots by `home.vehicle`. Vehicles use the same cover, notes, time zone, revision check, Plan, group icons, task history, document and deletion flows as homes. Only Overview and Plan appear in vehicle navigation. Groups come from vehicle tasks alone. Even names that match a built-in home group are custom. Vehicle snapshots return empty appliance, paint, room and utility collections. Those features reject vehicle writes.

### Groups, appliances and chores

- Groups are derived from built-in names, appliance groups and standalone task groups. There is no group entity. `groups.js` and `HomeServiceImpl.DEFAULT_GROUPS` share the built-in list. `House.groupNames` maps original keys to new labels so an empty renamed group keeps its icon. Tasks, appliances and service entries expose the label as `groupName`.
- Custom groups start with a tag. `GroupIcons` follows explicit renames and removes the icon when the last appliance or standalone task moves out of a group. Deleting a house cascades to its icons.
- Inline rename rejects duplicate names ignoring case, updates the built-in map where applicable, synchronizes device and task groups, and rewrites matching historical entry group labels for that home. This is an explicit exception to ordinary historical snapshots.
- A chore has zero or one appliance. `TaskWriter` derives linked chore groups from the same-house appliance. `ApplianceServiceImpl` updates linked chores when the device moves. Retiring a device keeps its tasks. Standalone tasks use their own group.
- Group pages show grouped devices first and standalone jobs below. `groups.js` distinguishes archived one-time tasks with a completion from other archived tasks. All includes active and completed jobs. The Archived filter appears when relevant.
- Empty defaults can be removed per home. The original slot maps to an empty display name in `home_group_names`, including after a rename. The server and client skip these slots. Custom groups disappear with their last item. Archived and completed tasks and retired appliances still count as linked items.
- A task card in a group or Needs attention opens `TaskPage`. Other entry points can still open the task dialog. Both reuse `TaskFields` and `taskPayload` from `Editor.jsx`. Task history filters by task ID and uses `HistoryRow` from `Workspace.jsx`, newest first.
- Tasks, appliances and sample tasks use the shared `RichNotes` field and ProseMirror schema. `notes` holds searchable text up to 10,000 UTF-16 units. Plain notes use null for `notesFormat`. Inline styles use a digit per unit combining bold (1), italic (2) and underline (4). Lists and links use a JSON string with optional `marks`, `lists` (one character per line for plain, bullet, numbered or continuation), and `links` (ordered ranges with an exclusive end and a web URL). `FormattedNotes` validates the metadata. Previews render through the same schema.

### Sample Tasks

Sample tasks store a title, optional notes and an optional frequency. V13 adds nullable `interval_count` and `unit_name` columns. Both are null for existing ideas. When supplied, both fields must pass the same validation as scheduled tasks. The sidebar page loads the shared list separately, ordered by title and ID. Edits and deletes lock the sample row and check its revision. The list is available before home setup, stays outside plans and notifications, and survives individual home deletion.

Rental Reference reuses the Sample Tasks editor and API. V14 adds a `task_list` discriminator to `sample_task` with a `SAMPLE` default for existing rows. Landlord and tenant lists start empty. Reads, edits and deletes are scoped to the selected list.

### Scheduling, completion and undo

[Chore.java](backend/src/main/java/com/dan/homelense/entity/Chore.java) computes persisted recurrence. [calendar.js](frontend/src/calendar.js) projects future dates for Plan. A projection is a client estimate, never a separate task or service entry. Plan assumes overdue work is completed today and future work on time. The browser-generated ICS export contains each active job's current due date and a reminder. It is a one-time download.

| Input | Effect |
| --- | --- |
| `unitName` | `once` ends after completion. `days`, `weeks`, `months` and `years` use `intervalCount` from 1 through 3650. |
| `timing=floating` | Advance from the actual completion date. |
| `timing=fixed` | Advance from the scheduled due date, skipping missed intervals until the result is after completion. |
| `seasonMask` | January is bit 0, December bit 11. Zero allows all months. An omitted mask on edit preserves the previous mask. |
| `due` | On save and after recurrence, advance an off-season result to the next selected month. Keep the candidate day when possible, clamping at month end. |

For a monthly floating June–August task completed August 15, the next candidate is September 15. The seasonal adjustment yields June 15 of the next year. Do not simply advance to the first day of June.

1. `TaskServiceImpl.completeWithAttachments` requires an active task with a due date. Completion must be in season, strictly after the previous completion and no later than today in the home zone. SQL also enforces unique `(task_id, done)`.
2. `ServiceEntry.forTask` captures title, group, appliance, previous due date and previous completion **before** schedule changes. The service records who, cost, minutes and notes. It updates `lastDone` and advances the due date or archives a one-time job.
3. Saving the log and any attachments belongs to the same transaction. Undo accepts only the entry whose date matches the task's current `lastDone`. It restores `previousDone`, rolls `previousDue` into the current seasonal window, unarchives the task and deletes the entry and dependent files. Undo does not revert arbitrary task edits.

Use ISO date-only strings and `LocalDate`. Client helpers use UTC calendar arithmetic to avoid day shifts. `DatePicker.jsx` posts a hidden form value. Keep picker constraints, forecast behavior and server validation aligned. Standard monetary values use `BigDecimal` with up to two decimal places and CAD display. Utility credits have different sign rules.

### Records and Colors & paint

`HomeRecord.kind` is one of `Documents`, `Utilities` or `Paint`. The kind cannot change on edit. Home records shows current or archived documents and, in the current view, matching service entries with files. Legacy Utilities and Paint rows remain stored and available through the records API. The dedicated Utilities and Colors & paint pages use their own tables.

`PaintPage` starts on Rooms. Paint rooms are independent of maintenance groups. A paint can be reused across rooms and surfaces. Mapping a room validates every paint against the home and replaces all mappings in submitted order, up to 100 rows. Repeated surfaces and optional labels support accent colors. An empty array clears the mapping. Removing a room deletes its mappings. A paint in use cannot be deleted until unmapped.

### Utilities and PDF import

The [local parser package](backend/src/main/java/com/dan/homelense/service/utility) has no AI, OCR, external upload service or background agent. `UtilityPage` supports manual entry and a separate preview/review/save workflow.

1. `previewUtilityBill` submits the PDF with the selected home ID. `PdfBillReader` checks the PDF header, size, page count and encryption. PDFBox extracts text sorted by position. Blank text and results above 200,000 characters are rejected.
2. `BillParserFactory` requires exactly one matching `supports` predicate from its explicit parser list. `BillText` centralizes dates, numbers and charges. The selected parser produces `UtilityBillInput`. The service validates it and returns a preview without persisting the file or advancing the revision.
3. The user reviews and can correct the result. Parsing failure allows manual entry. Save sends the reviewed fields and optional PDF again. Save validates fields and opens an attached PDF independently. It does not require the extracted values to match the corrections.
4. A bill's kind is immutable after creation. End must follow start. Usage is nonnegative with up to four decimals. Required costs accept credits. The database rejects duplicate home/kind/start/end combinations. Partially overlapping periods are not the same key. The service checks SHA-256 of the file bytes per home across kinds. An existing PDF cannot be overwritten on edit.

| Provider and kind | Extraction and reporting rule |
| --- | --- |
| SaskPower, `ELECTRICITY` | Read billed kWh and sum electrical charges, surcharge and taxes, and any separate federal carbon tax subtotal. Treat CR as a credit on subtotals and New Charges. Cross-check the signed sum against New Charges when present. Exclude past balances. Show separate usage and CAD cost charts. |
| SaskEnergy, `GAS` | Read meter dates in current-then-previous order. Delivery and consumption quantities must agree. Store `m3` usage only. Ignore installment amounts and omit cost charts. |
| City of Saskatoon, `WATER` | Limit parsing to the water, sewer and infrastructure section. Keep original `ft3` or `m3`. Show usage in m³ and three cost bars per period for water plus its service charge, sewer plus its service charge, and infrastructure. Exclude stormwater and waste. |

`utilities.js` assigns the **entire period to its end year**, sorts periods chronologically and converts ft³ to m³ using 0.028316846592 for display. Distinct periods in a month stay separate. A missing bill creates no zero bar. The series start on the current year and can display previous years.

### File contracts

Spring multipart limits are 5 MB per file and 51 MB per request. Check `api.js`, controller field names and service validation together.

| Feature | Storage and constraints |
| --- | --- |
| Group icon | One JPG or PNG up to 5 MB and 40 megapixels. The server saves a PNG thumbnail up to 120 pixels on the longest side. Built-in groups retain their icons after renaming. |
| Home cover | The browser accepts JPEG/PNG/WebP up to 15 MB and center-crops to 800 × 500 JPEG. JSON carries the data URL. The backend checks JPEG markers and a 900,000-character limit. Null preserves, blank clears. |
| Service log | Up to ten PDF/JPEG/PNG uploads across repeated `attachments` and legacy `file`. Old receipts share entry IDs. New attachments have their own IDs. |
| Home record | Up to ten PDF/JPEG/PNG files per record, including any legacy `record_file`. V15 adds `record_attachment` rows that cascade from their parent records. Snapshots include file metadata only. |
| Paint | Up to ten JPEG/PNG photos per paint across uploads. ImageIO checks format and dimensions up to 40 million pixels. Photos render via an image endpoint. |
| Bill | One optional unlocked PDF with 1–20 pages. Scans without usable text require manual values. The original file lives in `utility_bill_file`. |

Service and record uploads use declared media types for extension selection. Paint and utility uploads have extra format checks. `Attachments.download` sends an attachment response as octet-stream. Resolve the home-scoped parent before loading file bytes and check the secondary ID where applicable. Never log full snapshots, PDF text or binary payloads.

Downloads for maintenance, records and utility bills accept an optional one-based `previewPage` parameter. The same ownership checks apply. JPEG and PNG previews use the original image bytes. PDFBox renders the requested PDF page as a bounded PNG and returns the page count in `X-Preview-Pages`. The browser shows the preview in a shared dialog. Paint photos use their existing image endpoint.

## Verification and known boundaries

See [AGENTS.md](AGENTS.md) for the test map and example change paths. Integration tests use H2 and mock HTTP requests. Parser tests use generated PDFs that exercise expected layouts. Real provider layout and text-order changes can still require parser updates. The Node tests exercise pure helpers. Browser behavior, actual MariaDB migrations and Home Assistant Ingress require their own checks. A successful build alone does not verify these environments.
