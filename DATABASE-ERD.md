# HomeLense database ER diagram

The diagram covers all 19 application tables defined by [Flyway migrations V1–V15](backend/src/main/resources/db/migration). It shows primary keys, foreign keys, and selected columns. Flyway maintains its own schema history table.

Each `house` row owns one independent home or vehicle. Vehicles store make, model, year, color and license plate in `house_attributes` and share the existing task, history, group icon and document relationships.

```mermaid
erDiagram
    direction LR

    house ||--o{ house_attributes : home_id
    house ||--o{ home_group_names : house_id
    house ||..o{ group_icon : house_id
    house ||..o{ appliance : house_id
    house ||..o{ chore : house_id
    house ||..o{ service_entry : house_id
    appliance |o..o{ chore : appliance_id
    appliance |o..o{ service_entry : appliance_id
    chore ||..o{ service_entry : task_id
    service_entry ||--o| receipt : id
    service_entry ||..o{ service_attachment : entry_id
    house ||..o{ home_record : house_id
    home_record ||--o| record_file : id
    home_record ||..o{ record_attachment : record_id
    house ||..o{ paint_room : house_id
    house ||..o{ paint : house_id
    paint_room ||..o{ room_color : room_id
    paint ||..o{ room_color : paint_id
    paint ||..o{ paint_photo : paint_id
    house ||..o{ utility_bill : house_id
    utility_bill ||--o| utility_bill_file : id

    house {
        bigint id PK
        string name
        string zone
        bigint revision
        boolean configured
        boolean vehicle
    }
    house_attributes {
        bigint home_id PK, FK
        string setting_name PK
        string setting_text
    }
    home_group_names {
        bigint house_id PK, FK
        string original_name PK
        string display_name
    }
    group_icon {
        bigint id PK
        bigint house_id FK
        string group_name
        blob file_bytes
    }
    appliance {
        bigint id PK
        bigint house_id FK
        string name
        string group_name
        text notes
        text notes_format "nullable"
        boolean retired
    }
    chore {
        bigint id PK
        bigint house_id FK
        bigint appliance_id FK "nullable"
        string title
        string group_name
        date due
        integer season_mask
        text notes
        text notes_format "nullable"
    }
    sample_task {
        bigint id PK
        bigint revision
        string task_list
        string title
        integer interval_count "nullable"
        string unit_name "nullable"
        text notes
        text notes_format "nullable"
    }
    service_entry {
        bigint id PK
        bigint house_id FK
        bigint task_id FK
        bigint appliance_id FK "nullable"
        string group_name
        date done
        date previous_due
    }
    receipt {
        bigint id PK, FK
        blob file_bytes
    }
    service_attachment {
        bigint id PK
        bigint entry_id FK
        string file_name
        blob file_bytes
    }
    home_record {
        bigint id PK
        bigint house_id FK
        string kind
        string title
        date recorded
    }
    record_file {
        bigint id PK, FK
        blob content
    }
    record_attachment {
        bigint id PK
        bigint record_id FK
        string file_name
        blob file_bytes
    }
    paint_room {
        bigint id PK
        bigint house_id FK
        string name
        string floor_label
    }
    paint {
        bigint id PK
        bigint house_id FK
        string nickname
        string color_code
    }
    room_color {
        bigint id PK
        bigint room_id FK
        bigint paint_id FK
        string surface
        string surface_label
        integer sort_order
    }
    paint_photo {
        bigint id PK
        bigint paint_id FK
        string file_name
        blob file_bytes
    }
    utility_bill {
        bigint id PK
        bigint house_id FK
        string kind
        date period_start
        date period_end
    }
    utility_bill_file {
        bigint id PK, FK
        string file_hash
        blob content
    }
```

- Each line is labeled with the foreign key on the child table. A dashed line means the foreign key is outside the child's primary key. A solid line means it is part of that key.
- `service_entry` allows one completion per `(task_id, done)`. Its optional appliance link preserves the appliance recorded at completion. An entry can have one legacy `receipt` and multiple `service_attachment` rows.
- `room_color` links rooms to reusable paints. Multiple rows can use the same paint or surface, and `sort_order` records their display order. Maintenance group names come from built-in names, overrides, appliances, and standalone chores.
- `utility_bill` enforces uniqueness on `(house_id, kind, period_start, period_end)`. The bill PDF uses the bill's primary key and is optional.
- `group_icon` stores one PNG thumbnail per custom group and home.
- Database cascades remove `home_group_names` and `group_icon` when their house is deleted, `room_color` when its room is deleted, and attached files when their parent is deleted. The application validates same-home ownership when linking rows.
