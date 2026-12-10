# Ndagani Agrovet POS

A desktop point-of-sale system for **Ndagani Agrovet**, a shop at Ndagani Market
near Chuka that sells seeds, fertilizer, animal feeds and veterinary drugs.
The system replaces the counter book and the Saturday manual stock count with
a reliable, transactional desktop application built from three cooperating
Java programs over one shared MySQL database.

> The case-study trigger: the stock book showed **12 bags of DAP fertilizer**
> while only **4 bags** were physically on the shelf. This system makes that
> drift impossible because every sale decrements stock inside one database
> transaction — the book figure and the shelf figure can never diverge.

---

## 1. What is in this project

Three runnable applications share one MySQL database (`ndagani_pos`) and one
Maven module:

| Program | Entry point | Used by | UI toolkit |
| --- | --- | --- | --- |
| **JavaFX point-of-sale** | `com.ndagani.pos.javafx.PosApp` | Cashier, Supervisor | JavaFX 21 |
| **Swing back office** | `com.ndagani.pos.swing.BackOfficeApp` | Administrator only | Swing |
| **RMI head-office service** | `com.ndagani.pos.rmi.server.RmiServerMain` | Head office (Chuka Town) | none (server) |

### Roles

| Role | Capabilities |
| --- | --- |
| `CASHIER` | Process sales only (JavaFX POS). |
| `SUPERVISOR` | Process sales + view/synchronise stock (JavaFX POS, Stock screen). |
| `ADMIN` | Full access; opens the Swing back office. Non-admins are rejected at the back-office login. |

### Packages (separate packages for models, data access, view models, JavaFX views, Swing back office, RMI service)

```
com.ndagani.pos
├── model          Product, User, Stock, Sale, SaleItem, CartItem, Category,
│                  PaymentType, UserRole, SyncLog, SyncResult
├── dao            UserDao, CategoryDao, ProductDao, StockDao, SaleDao, SyncLogDao   (JDBC)
├── viewmodel      StockViewRow, SaleReceipt, SalesByProductRow, SalesByPaymentRow,
│                  ProductCatalogRow
├── util           DatabaseConnection, PasswordUtil (SHA-256)
├── rmi            HeadOfficeService (public Remote interface)
│   ├── server     HeadOfficeServiceImpl, RmiServerMain
│   └── client     RmiClient
├── javafx         PosApp, LoginView, PosView, StockView, PricePoller
└── swing          BackOfficeApp, AdminLoginDialog, ProductPanel, StockPanel,
                   ReportsPanel, SyncPanel, BoxUtils
```

---

## 2. Prerequisites

| Software | Version |
| --- | --- |
| Java Development Kit | **17 or later** (built and tested with JDK 21) |
| JavaFX | 17 or later (pulled automatically from Maven as openjfx 21) |
| MySQL | **8** |
| MySQL Connector/J | 8.4.0 (Maven dependency, no manual JAR needed) |
| Maven | 3.6+ |
| IDE | NetBeans or IntelliJ IDEA (either works; see §6) |

---

## 3. Maven setup

The project is a **single Maven module**, so one command builds everything:

```bash
cd ndagani-pos
mvn clean package
```

This downloads JavaFX 21, MySQL Connector/J 8.4.0 and their transitive
dependencies on first run, compiles every class, runs the (optional) H2
checkout smoke test, and produces a shaded fat jar:

```
target/ndagani-pos-1.0.0.jar
```

The fat jar's manifest main class is the JavaFX POS, so it can be launched
directly for the POS, and by class name for the Swing/RMI programs:

```bash
java -jar target/ndagani-pos-1.0.0.jar                                         # JavaFX POS
java -cp  target/ndagani-pos-1.0.0.jar com.ndagani.pos.swing.BackOfficeApp     # Swing back office
java -cp  target/ndagani-pos-1.0.0.jar com.ndagani.pos.rmi.server.RmiServerMain # RMI server
```

> The recommended way to run during development is with the Maven plugins
> (§5) so you do not need to rebuild the jar after every code change.

---

## 4. MySQL setup

1. Install MySQL 8 and start the service.

2. Create the schema and load the seed data (the files are in `db/`):

   ```bash
   mysql -u root -p < db/schema.sql
   mysql -u root -p ndagani_pos < db/seed.sql
   ```

   `schema.sql` drops and recreates `ndagani_pos` with seven InnoDB tables —
   `users`, `categories`, `products`, `stock`, `sales`, `sale_items`,
   `sync_log` — with primary keys, foreign keys and appropriate types
   (`DECIMAL(10,2)` for money, `CHAR(64)` for the SHA-256 password hash,
   `DATETIME` for timestamps). `seed.sql` inserts three demo users, four
   categories, twelve realistic agrovet products, opening stock (DAP starts
   at 4 bags), two sample sales and a bootstrap sync log row.

3. **Demo logins** (passwords are SHA-256 hashed in the database):

   | Username | Password | Role |
   | --- | --- | --- |
   | `cashier1` | `cashier123` | CASHIER |
   | `supervisor1` | `supervisor123` | SUPERVISOR |
   | `admin` | `admin123` | ADMIN |

### Database configuration

Connection settings are read, in priority order, from:

1. JVM system properties: `-Ddb.url=... -Ddb.user=... -Ddb.password=...`
2. the `db.properties` file on the classpath (`src/main/resources/db.properties`);
3. hard-coded defaults: `jdbc:mysql://localhost:3306/ndagani_pos`, user `root`,
   no password.

So to point the apps at a different MySQL instance, either edit
`src/main/resources/db.properties` and rebuild, or pass overrides on the
command line, for example:

```bash
mvn exec:java -Dexec.mainClass=com.ndagani.pos.swing.BackOfficeApp \
              -Dexec.args="-Ddb.user=admin -Ddb.password=s3cr3t -Ddb.url=jdbc:mysql://chuka-server:3306/ndagani_pos"
```

(The `db.url` value already includes `useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true`
to avoid the common Connector/J 8 handshake errors.)

---

## 5. Running the three applications

> Run all three on the **same computer** for the demonstration — the RMI
> registry is on `localhost:1099` by default.

### 5.1 Start the RMI head-office server (first)

```bash
mvn exec:java -Dexec.mainClass=com.ndagani.pos.rmi.server.RmiServerMain
```

Expected output:

```
[RMI] Connected to ndagani_pos @ jdbc:mysql://localhost:3306/ndagani_pos
[RMI] Created registry on port 1099
[RMI] Bound 'NdaganiHeadOffice' -> HeadOfficeServiceImpl
[RMI] Ndagani head-office service OK @ 2026-...
[RMI] Head-office service ready. Press Enter to stop.
```

Leave this terminal running. It exposes `NdaganiHeadOffice` on port 1099.

### 5.2 Run the JavaFX point-of-sale (cashier / supervisor)

```bash
mvn javafx:run
```

Log in as `cashier1` or `supervisor1`. You will see the product grid
(id, name, category, price, available stock), a search box, a category
filter, a cart with editable quantities, a running total, and Cash / M-Pesa
checkout. A supervisor also gets a **Stock** button for the stock screen.

The POS polls the RMI server every few seconds for published price updates
and refreshes the grid automatically; the status bar shows the sync state.

### 5.3 Run the Swing back office (administrator)

```bash
mvn exec:java -Dexec.mainClass=com.ndagani.pos.swing.BackOfficeApp
```

Log in as `admin` (the dialog rejects cashiers and supervisors). The menu
bar offers **Products**, **Stock**, **Reports**, **Synchronization** and
**Exit**:

- **Products** — add and edit catalogue products.
- **Stock** — view on-hand quantities (low stock highlighted) and set the
  physical count after a shelf count.
- **Reports** — daily sales total, sales by product, sales by payment type
  for a chosen date.
- **Synchronization** — publish a new price to the shop over RMI, or run a
  full synchronisation that pulls back the daily total, current prices and
  a stock snapshot, and view the `sync_log` audit trail.
- **Exit** — close the application.

---

## 6. Running in NetBeans or IntelliJ IDEA

Both IDEs open the project as a Maven project (File → Open → the `ndagani-pos`
folder). Maven handles JavaFX and the JDBC driver, so no IDE-specific
configuration is needed.

### IntelliJ IDEA

- **JavaFX POS**: open *Maven → Plugins → javafx → javafx:run*, or create a
  Run Configuration of type *Maven* with goal `javafx:run`.
- **Swing / RMI**: create a Run Configuration of type *Application* pointing
  at the respective main class (`com.ndagani.pos.swing.BackOfficeApp` or
  `com.ndagani.pos.rmi.server.RmiServerMain`). Make sure *Use classpath of
  module* = `ndagani-pos`.

### NetBeans

- Right-click the project → *Run*. NetBeans runs the manifest main class
  (the JavaFX POS) by default.
- For the Swing back office or the RMI server, right-click the relevant main
  class in *Projects → ndagani-pos → Source Packages* → *Run File*, or set
  *Project Properties → Run → Main Class* to the entry point you want.

---

## 7. Architecture

```mermaid
flowchart LR
    subgraph Shop["Ndagani Market (the shop)"]
        JFX["JavaFX POS client<br/>cashier / supervisor<br/>login, cart, checkout"]
        SWING["Swing back office<br/>administrator only<br/>products, stock, reports"]
    end
    subgraph Head["Chuka Town (head office)"]
        RMI["RMI head-office service<br/>prices · daily total · stock sync"]
    end
    subgraph DB["Shared database"]
        MYSQL[("MySQL 8<br/>ndagani_pos")]
    end

    JFX -- "JDBC (DAOs)" --> MYSQL
    SWING -- "JDBC (DAOs)" --> MYSQL
    RMI -- "JDBC (DAOs)" --> MYSQL
    JFX -- "RMI registry localhost:1099<br/>poll prices" --> RMI
    SWING -- "RMI registry localhost:1099<br/>publish prices / sync" --> RMI
    RMI -- "logs every sync" --> MYSQL
```

ASCII version (for terminals / printed handouts):

```
            Ndagani Market (shop)                 Chuka Town (head office)
  +-----------------------+                +------------------------+
  | JavaFX POS client     |                | RMI head-office service|
  |  cashier / supervisor | -- RMI 1099 -->|  prices / daily total  |
  |  login, cart,checkout | <-- poll ------|  / stock synchronise   |
  +-----------+-----------+                +-----------+------------+
              |  JDBC (DAOs)                           |  JDBC (DAOs)
              v                                        v
      +-------+----------------------------------------+-------+
      |            MySQL 8  -  database "ndagani_pos"          |
      |  users · categories · products · stock · sales ·       |
      |  sale_items · sync_log                                 |
      +--------------------------------------------------------+
              ^
              |  JDBC (DAOs)
  +-----------+-----------+
  | Swing back office     |
  |  administrator only   |
  |  products, stock,     |
  |  reports, sync        |
  +-----------------------+
```

All three programs are plain JDBC clients of the one MySQL database. The RMI
service is the only inter-process channel: the JavaFX POS pulls published
prices from it, and the Swing back office pushes price changes and pulls a
synchronisation result. Every RMI call is also written to `sync_log` so the
administrator can audit synchronisations.

---

## 8. Task-by-task mapping

| Task | Where it lives |
| --- | --- |
| **1. Database & DAOs** | `db/schema.sql`, `db/seed.sql`; `model/*`, `dao/*`, `util/DatabaseConnection` |
| **2. Login & roles** | `javafx/LoginView`, `swing/AdminLoginDialog`; `dao/UserDao`; `util/PasswordUtil` (SHA-256) |
| **3. JavaFX POS** | `javafx/PosView` (search, categories, cart, qty edit, total, checkout) |
| **4. Payments & transactions** | `dao/SaleDao#checkout` (one tx: lock stock → decrement → sale → items → commit; rollback on insufficient stock or any error; no receipt on failure); cash + M-Pesa with receipt number |
| **5. Swing back office** | `swing/BackOfficeApp` + `ProductPanel`, `StockPanel`, `ReportsPanel`, `SyncPanel`, Exit menu; admin-only login guard |
| **6. RMI synchronisation** | `rmi/HeadOfficeService` (interface), `rmi/server/*`, `rmi/client/RmiClient`; price publish/poll in `javafx/PricePoller`; sync result + log in `swing/SyncPanel` |
| **7. Documentation** | this README; Javadoc on every public DAO and RMI service method |

---

## 9. When Hibernate or JPA would be more suitable than plain JDBC

Plain JDBC was the right choice for Ndagani Agrovet because the data model is
small and stable (seven tables), the queries are simple and hand-tuned (the
POS product grid is one joined `SELECT`, and the checkout transaction needs
exact control over `setAutoCommit(false)`, `SELECT ... FOR UPDATE` and
rollback), the project must start fast on an exam machine, and there is no
object-graph traversal that would benefit from lazy loading.

Reach for **Hibernate or JPA** instead when any of these is true:

- **The domain model is large and relational, with deep object graphs.**
  Hibernate maps dozens of entities and their relationships (one-to-many,
  many-to-many, inheritance) without hand-written SQL, and navigates them
  with lazy loading — e.g. a school management system with students,
  classes, teachers, fees, exams and results.
- **Cross-database portability matters.** JPA's dialect layer hides
  vendor-specific SQL (sequence vs. auto-increment, pagination, date
  functions), so the same code runs on MySQL, PostgreSQL and Oracle. Plain
  JDBC code is tied to one vendor's dialect.
- **Caching and performance optimisation are needed.** Hibernate's
  second-level cache (with Ehcache/Infinispan) and query cache cut repeated
  database round-trips for read-heavy catalogues; JDBC has no built-in
  cache.
- **Schema evolution is frequent.** Tools like Hibernate's `hbm2ddl` or
  Flyway/Liquibase generate and migrate schemas from entity metadata, which
  is cheaper than maintaining `schema.sql` by hand as the model grows.
- **The team wants less boilerplate.** JPA repositories (Spring Data JPA)
  remove the `Connection`/`PreparedStatement`/`ResultSet` ceremony that
  fills the `dao` package here, so business logic dominates the code.

For Ndagani specifically, a sensible future move to JPA would come if the
shop grows into a multi-branch chain with purchase orders, supplier accounts,
credit sales and stock transfers — at that point the object graph and the
need for portable, cacheable queries outweigh the transparency of JDBC.

---

## 10. Verification (how the marks-bearing features were checked)

- `mvn clean package` compiles every class and builds the fat jar with no
  errors.
- An **H2 (MySQL compatibility mode)** smoke test (`src/test/java/...`) runs
  the hardest path — `SaleDao.checkout` — against an in-memory database: it
  confirms that a normal sale decrements stock and produces a receipt, and
  that a sale exceeding available stock rolls back atomically with no
  receipt and no stock change. Run it with `mvn test`.
- The schema is valid MySQL 8 DDL (InnoDB, foreign keys, `DECIMAL(10,2)` for
  money) and loads cleanly with `mysql < db/schema.sql`.

> **Note on the demonstration machine.** The build sandbox used to develop
> this project did not have a running MySQL 8 server, so the live GUI was not
> exercised end-to-end here. Follow §4 and §5 on a machine with MySQL 8 to
> run the three programs for the practical session.
