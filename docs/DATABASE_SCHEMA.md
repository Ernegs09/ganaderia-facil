# Esquema de Base de Datos Local (Room / SQLite)

**Base de datos:** `ganaderia_facil.db` (Room v1, esquema exportado en `app/schemas/`).

## Convención de IDs únicos (para *upsert* sin duplicados)
- **Animales:** `ANM-YYYYMMDD-XXXXXX`
- **Operaciones (Compra / Venta):** `OP-YYYYMMDD-XXXXXX`
- **Líneas de operación:** `OP-YYYYMMDD-XXXXXX#ANM-YYYYMMDD-XXXXXX`
- **Rentas:** `RNT-YYYYMMDD-XXXXXX`
- **Corrales:** `COR-XXXXXX`

## Tablas SQLite

### 1. `corrals`
Catálogo editable de corrales/grupos (sembrado inicialmente con `Corral 1` y `Corral grande`).
```sql
CREATE TABLE IF NOT EXISTS corrals (
    id TEXT NOT NULL PRIMARY KEY,
    name TEXT NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL
);
CREATE UNIQUE INDEX IF NOT EXISTS index_corrals_name ON corrals(name);
```

### 2. `animals`
Maestro de cada animal con foto local, respaldo en Drive, historial de compra, corral actual y cierre de venta/evento.
```sql
CREATE TABLE IF NOT EXISTS animals (
    id TEXT NOT NULL PRIMARY KEY,
    sex TEXT NOT NULL,                    -- MACHO | HEMBRA | OTRO
    ear_tag TEXT NOT NULL DEFAULT '',     -- Arete opcional
    identifying_mark TEXT NOT NULL DEFAULT '', -- Seña opcional
    local_photo_path TEXT,                -- Ruta local en files/animal_photos/
    drive_photo_url TEXT,                 -- Enlace en Google Drive tras subir foto
    photo_sync_status TEXT NOT NULL,      -- NONE | PENDING | SYNCED | FAILED
    status TEXT NOT NULL,                 -- IN_CORRAL | IN_TRANSIT | SOLD | SOLD_IN_EVENT
    corral_id TEXT,                       -- FK corrals(id) ON DELETE SET NULL
    purchase_operation_id TEXT,
    purchase_date TEXT NOT NULL,          -- ISO yyyy-MM-dd
    purchase_seller TEXT NOT NULL DEFAULT '',
    purchase_pricing_mode TEXT NOT NULL,  -- BY_WEIGHT | LUMP_SUM
    purchase_weight_kg REAL,
    purchase_price_per_kg REAL,
    purchase_cost REAL NOT NULL DEFAULT 0.0,
    sale_operation_id TEXT,
    sale_date TEXT,
    sale_buyer TEXT,
    sale_pricing_mode TEXT,
    sale_weight_kg REAL,
    sale_price_per_kg REAL,
    sale_total REAL,
    event_rental_id TEXT,
    sync_status TEXT NOT NULL,            -- PENDING | SYNCING | SYNCED | FAILED
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY(corral_id) REFERENCES corrals(id) ON DELETE SET NULL
);
```

### 3. `operations`
Encabezados de lotes de **Compra** y **Venta** (persona/día, totales, abonos y saldos pendientes).
```sql
CREATE TABLE IF NOT EXISTS operations (
    id TEXT NOT NULL PRIMARY KEY,
    type TEXT NOT NULL,                   -- PURCHASE | SALE
    date TEXT NOT NULL,                   -- ISO yyyy-MM-dd
    counterparty_name TEXT NOT NULL,      -- Vendedor o Comprador
    destination TEXT,                     -- CORRAL | DIRECT_SALE (solo Compra)
    corral_id TEXT,
    animal_count INTEGER NOT NULL,
    total_amount REAL NOT NULL,
    paid_amount REAL NOT NULL,
    remaining_amount REAL NOT NULL,       -- Total - Abonado (>= 0)
    sync_status TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);
```

### 4. `operation_animals`
Detalle por animal dentro de una Compra o Venta (`id = OP-xxx#ANM-xxx`).
```sql
CREATE TABLE IF NOT EXISTS operation_animals (
    id TEXT NOT NULL PRIMARY KEY,
    operation_id TEXT NOT NULL,
    animal_id TEXT NOT NULL,
    pricing_mode TEXT NOT NULL,           -- BY_WEIGHT | LUMP_SUM
    weight_kg REAL,
    price_per_kg REAL,
    line_total REAL NOT NULL,             -- Peso × Precio × 0.93 o monto a bulto
    used_same_day_weight INTEGER NOT NULL DEFAULT 0,
    FOREIGN KEY(operation_id) REFERENCES operations(id) ON DELETE CASCADE,
    FOREIGN KEY(animal_id) REFERENCES animals(id) ON DELETE CASCADE
);
```

### 5. `rentals`
Historial de rentas y ventas/quiebres en evento.
```sql
CREATE TABLE IF NOT EXISTS rentals (
    id TEXT NOT NULL PRIMARY KEY,
    date TEXT NOT NULL,
    animal_id TEXT NOT NULL,
    place_name TEXT NOT NULL,
    rental_price REAL NOT NULL,
    sold_in_event INTEGER NOT NULL DEFAULT 0,
    event_sale_price REAL,
    sync_status TEXT NOT NULL,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL,
    FOREIGN KEY(animal_id) REFERENCES animals(id) ON DELETE CASCADE
);
```

### 6. `sync_queue`
Cola de sincronización con separación estricta de prioridad:
- `priority = 1`: Registros de texto (`PURCHASE_OPERATION`, `SALE_OPERATION`, `RENTAL`, `ANIMAL_SUMMARY`).
- `priority = 2`: Fotos hacia Google Drive (`ANIMAL_PHOTO`).
- `queue_key = "<entity_type>:<entity_id>"` reemplaza la tarea si el usuario corrige el mismo registro, evitando envíos y filas duplicadas.
```sql
CREATE TABLE IF NOT EXISTS sync_queue (
    queue_key TEXT NOT NULL PRIMARY KEY,
    entity_type TEXT NOT NULL,
    entity_id TEXT NOT NULL,
    priority INTEGER NOT NULL,            -- 1 = TEXTO, 2 = FOTO
    payload_json TEXT NOT NULL,
    status TEXT NOT NULL,                 -- PENDING | SYNCING | SYNCED | FAILED
    retry_count INTEGER NOT NULL DEFAULT 0,
    last_error TEXT,
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);
```
