# Academic ERP – Use Case 6.2: CRUD Fee Details

> **Module:** Accounts  **Use case:** 6.2 – CRUD Fee Details
>
> *"Allow the employee of accounts department to login and create, read, update and delete fee details of a
> student. That included adding fee to student separately as well as to a certain domain (it would be added to all
> students of that particular domain)."*

A standalone web application that implements **only** Use Case 6.2. It includes just enough Student, Domain and
Employee data to demonstrate it.

| Layer    | Technology |
|----------|------------|
| Frontend | React 18, React Router 6, Bootstrap 5 + custom CSS, Vite 6 |
| Backend  | Java 17, Spring Boot 3.5.6, Spring Web, Spring Data JPA / Hibernate, Spring Security (JWT), Bean Validation |
| Database | MySQL 8 (InnoDB) |
| Build    | Maven (via the bundled Maven Wrapper `mvnw` / `mvnw.cmd`), npm |

---

## 1. Project structure

```
ESD Project/
├── database/
│   ├── 00_setup_database.sql     # creates the databases + the application user (run as root once)
│   ├── 01_schema.sql             # tables, keys, constraints (re-runnable)
│   └── 02_sample_data.sql        # domains, students, employees, a few fee records
├── backend/                      # Spring Boot REST API
│   ├── pom.xml, mvnw, mvnw.cmd, .mvn/
│   └── src/
│       ├── main/java/com/academicerp/fees/
│       │   ├── FeeManagementApplication.java
│       │   ├── entity/       Domain, Student, Employee, Fee, FeeCategory, Department, AssignmentScope
│       │   ├── repository/   DomainRepository, StudentRepository, EmployeeRepository, FeeRepository
│       │   ├── dto/          AuthDtos, LookupDtos, FeeDtos (request/response records + validation rules)
│       │   ├── service/      AuthService, LookupService, FeeService (business rules + transactions)
│       │   ├── controller/   AuthController, LookupController, FeeController
│       │   ├── security/     SecurityConfig, JwtService, JwtAuthenticationFilter, AuthenticatedEmployee
│       │   └── exception/    ApiException, ErrorResponse, GlobalExceptionHandler
│       ├── main/resources/application.properties
│       └── test/             integration tests (MockMvc + real MySQL test database)
├── frontend/                     # React single-page app
│   ├── package.json, vite.config.js, index.html
│   └── src/
│       ├── api/client.js         # fetch wrapper + all API calls
│       ├── context/              AuthContext (login state), ToastContext (notifications)
│       ├── components/           Layout (sidebar/topbar), FeeTable, FeeFields, ConfirmDialog, Spinner, ProtectedRoute
│       └── pages/                LoginPage, DashboardPage, FeeRecordsPage, AddFeePage, EditFeePage, StudentFeesPage
└── ui-tests/                     # optional browser end-to-end test (Playwright driving local Chrome)
```

---

## 2. Setup and running

### Prerequisites
* **Java 17+** (JDK). `JAVA_HOME` must point to it.
* **MySQL 8** running on `localhost:3306`.
* **Node.js 18+** and npm.
* Maven does **not** need to be installed: use the wrapper (`mvnw.cmd` on Windows, `./mvnw` on Linux/macOS).

### Step 1: Create the database (one time)
From the `database` folder (Windows: use `"C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe"`):

```bash
mysql -u root -p < 00_setup_database.sql                                       # databases + user erp_app
mysql -u erp_app -pErpApp@2026 academic_erp_fees < 01_schema.sql               # tables
mysql -u erp_app -pErpApp@2026 academic_erp_fees < 02_sample_data.sql          # sample data
```

To **reset** the demo data at any time, re-run `01_schema.sql` and then `02_sample_data.sql`.

The application connects as `erp_app` / `ErpApp@2026`, not as root. To use different credentials, set the
environment variables `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`. Change `JWT_SECRET` (a Base64-encoded 256-bit key)
for anything other than a demo.

### Step 2: Run the backend (port 8080)
```powershell
cd backend
.\mvnw.cmd spring-boot:run          # Windows
./mvnw spring-boot:run              # Linux / macOS
```
On startup Hibernate validates the JPA mapping against the MySQL schema (`ddl-auto=validate`). The app does not
create or alter tables; the SQL scripts own the schema.

### Step 3: Run the frontend (port 5173)
```bash
cd frontend
npm install
npm run dev
```
Open **http://localhost:5173**. The Vite dev server proxies `/api/*` to `http://localhost:8080`.

### Demo login credentials

| Employee | Email | Password | Department | Result |
|---|---|---|---|---|
| Suresh Kumar (ACC001) | `suresh.kumar@erp.local` | `Accounts@123` | ACCOUNTS | ✅ full access |
| Lakshmi Narayan (ACC002) | `lakshmi.narayan@erp.local` | `Accounts@123` | ACCOUNTS | ✅ full access |
| Dr. Ramesh Iyer (FAC001) | `ramesh.iyer@erp.local` | `Faculty@123` | ACADEMICS | ⛔ rejected (403) |
| Farah Khan (ADM001) | `farah.khan@erp.local` | `Faculty@123` | ADMINISTRATION | ⛔ rejected (403) |

---

## 3. Database design

```
 domains 1 ──────< students 1 ──────< fees >────── 1 employees
 (domain_id PK)    (student_id PK)      (fee_id PK)       (employee_id PK)
                   domain_id FK         student_id FK     department
                                        created_by FK ────┘
```

| Table | Columns | Keys / constraints |
|---|---|---|
| **domains** | `domain_id INT`, `domain_name VARCHAR(100)` | PK `domain_id`; UNIQUE `domain_name` |
| **students** | `student_id INT`, `roll_number VARCHAR(20)`, `student_name VARCHAR(100)`, `domain_id INT` | PK; UNIQUE `roll_number`; FK `domain_id → domains` (ON DELETE RESTRICT); all NOT NULL |
| **employees** | `employee_id INT`, `employee_code VARCHAR(20)`, `full_name`, `email VARCHAR(120)`, `password_hash VARCHAR(100)` (BCrypt), `department VARCHAR(30)`, `active BIT(1)` | PK; UNIQUE `employee_code`, UNIQUE `email`; CHECK `department IN (…)` |
| **fees** | `fee_id BIGINT`, `student_id INT`, `fee_category VARCHAR(30)`, `description VARCHAR(150)`, `amount DECIMAL(10,2)`, `assignment_scope VARCHAR(12)`, `created_by INT`, `created_at DATETIME(6)`, `updated_at DATETIME(6) NULL` | PK; FK `student_id → students`; FK `created_by → employees`; **UNIQUE (`student_id`, `fee_category`, `description`)**; CHECK `amount > 0`; CHECK on category and scope values |

**Relationships**
* **Domain 1 : N Student.** Every student belongs to exactly one domain.
* **Student 1 : N Fee.** A student can have any number of fee records.
* **Employee 1 : N Fee.** Each fee records the Accounts employee who created it (`created_by`).

**Design decisions**
* **One row per student per fee.** A domain-wide assignment does *not* store a list of students. It inserts one
  normal `fees` row for each student of the domain, so each copy can later be read, edited or deleted
  independently. `assignment_scope` (`INDIVIDUAL` / `DOMAIN`) only records how the row was created.
* **Duplicate prevention.** The UNIQUE key `(student_id, fee_category, description)` makes the database itself refuse
  to give the same fee to a student twice. The service checks this first so it can return a clear message, and the
  `utf8mb4_0900_ai_ci` collation plus whitespace normalisation treat `"Tuition Fee"` and `" tuition  fee "` as the
  same fee.
* **Money** is `DECIMAL(10,2)` (exact), never floating point. The amount must be > 0 (CHECK constraint plus
  validation), at most ₹10,00,000, with at most 2 decimals.
* **Referential integrity.** Foreign keys use `ON DELETE RESTRICT`, so a student or domain that still has fee
  records cannot be removed by accident.
* The schema is in 3NF: student name and domain are stored once, and fee rows refer to them by key.
* **Fee categories:** Tuition, Hostel, Mess, Library, Examination, Laboratory, Transport, Miscellaneous.

**Sample data:** 5 domains (M.Tech CSE: 6 students, M.Tech ECE: 5, iM.Tech CSE: 7, iM.Tech ECE: 5, and
*M.Sc Digital Society* with **0 students** for the empty-domain case), 23 students, 4 employees and 9 fee records.

---

## 4. REST API

Base URL: `http://localhost:8080`. Every endpoint except login needs the header
`Authorization: Bearer <token>`. All endpoints except `/api/auth/*` also require an employee of the
**ACCOUNTS** department; the server checks this on every request by reloading the employee from the database.

| Method | Endpoint | Description | Success | Errors |
|---|---|---|---|---|
| POST | `/api/auth/login` | Log in. Body `{email, password}`. Returns `{token, expiresInMinutes, employee}` | 200 | 400 invalid input, 401 wrong credentials, 403 not an Accounts employee |
| GET | `/api/auth/me` | Currently logged-in employee | 200 | 401 |
| GET | `/api/domains` | All domains with `studentCount` | 200 | 401, 403 |
| GET | `/api/students?domainId=&q=` | Students, optionally filtered by domain / name-or-roll search | 200 | 401, 403 |
| GET | `/api/students/{id}` | One student | 200 | 404 |
| GET | `/api/fee-categories` | Fee categories `[{code, label}]` | 200 | |
| GET | `/api/fees?studentName=&rollNumber=&domainId=&category=&studentId=` | List / search / filter fee records (all parameters optional and combinable; text search is partial and case-insensitive) | 200 | 400 bad category |
| GET | `/api/fees/{id}` | One fee record | 200 | 404 |
| GET | `/api/fees/summary` | Dashboard totals (by domain, by category, recent) | 200 | |
| POST | `/api/fees/student` | **Method 1:** add a fee to one student. Body `{studentId, category, description, amount}` | 201 | 400 validation, 404 student, 409 duplicate |
| POST | `/api/fees/domain` | **Method 2:** add a fee to every student of a domain. Body `{domainId, category, description, amount, skipExisting}` | 201 | 400 validation, 404 domain, 409 duplicate(s), 422 domain has no students |
| PUT | `/api/fees/{id}` | Update category / description / amount of **one** record | 200 | 400, 404, 409 would duplicate |
| DELETE | `/api/fees/{id}` | Delete **one** record | 204 | 404 |

**Errors** always use one JSON format:
```json
{ "timestamp": "...", "status": 409, "error": "Conflict",
  "message": "2 of 5 students already have this fee. No fee records were created. ...",
  "details": ["ME2025002", "ME2025004"] }
```

**Domain-wide assignment rules** (`POST /api/fees/domain`)
1. The whole operation runs in **one database transaction** (`@Transactional`). If any insert fails, every row
   already inserted is rolled back: the domain gets the fee for all students or for none.
2. If the domain has no students the request is rejected with **422**, and nothing is created.
3. If some students already have a fee with the same category and description:
   * `skipExisting=false` (default): the request is rejected with **409**. `details` lists their roll numbers and
     nothing is created.
   * `skipExisting=true`: the fee is created for the remaining students. The response lists the skipped roll numbers.
   * If *every* student already has it, the response is always 409.

Example:
```bash
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"email":"suresh.kumar@erp.local","password":"Accounts@123"}' | jq -r .token)

curl -X POST localhost:8080/api/fees/domain -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"domainId":3,"category":"TUITION","description":"Semester 2 Tuition Fee 2025-26","amount":110000}'
# 201 → {"domainName":"iM.Tech CSE","totalStudents":7,"createdCount":7,"skippedCount":0, ...}
```

---

## 5. Screens

| Screen | Route | What it does |
|---|---|---|
| Employee Login | `/login` | Email + password, client-side validation, server error messages (wrong password / non-Accounts employee), demo credentials hint |
| Fee Management Dashboard | `/dashboard` | Totals, fees by domain and by category, recent fees, quick actions |
| Fee Records | `/fees` | Table of all fee records. Search by student name and roll number (debounced), filter by domain and category, filters kept in the URL, paging, edit/delete actions, total amount |
| Student Fee Records | `/students/:id/fees` | All fees of one student (click a student name in the records table) |
| Add Fee | `/fees/new` | Two tabs. **Individual student:** pick a student (filter by domain or search); the name, roll number and domain are shown. **Entire domain:** pick a domain (shows its students), confirmation dialog with record count and total, option to skip students who already have the fee, result summary |
| Edit Fee | `/fees/:id/edit` | Change category / description / amount of one record. The student details are read-only |

All screens include loading spinners, success/error toast notifications and confirmation dialogs (delete, domain
apply), and the layout is responsive (the sidebar collapses into a menu button on small screens).

---

## 6. Testing

### Automated backend tests (`backend/src/test`)
These run against a separate MySQL database, `academic_erp_fees_test`. It is rebuilt from
`database/01_schema.sql` and `02_sample_data.sql` when the test context starts, so the real data is never touched.

```powershell
cd backend
.\mvnw.cmd test
```

| # | Requirement | Test |
|---|---|---|
| 1 | Accounts employee login | `t01_accountsEmployeeCanLogin`, `t01b_wrongCredentialsRejected` |
| 2 | Unauthorized access rejected | `t02_nonAccountsEmployeeCannotLogin`; `t02b_…`: no token → 401, forged token → 401, a **validly signed token of a non-Accounts employee → 403** on read, create and delete |
| 3 | Fee for individual student | `t03_addFeeToIndividualStudent` (exactly one row, for that student only) |
| 4, 5 | Fee for an entire domain; every student receives it | `t04_…`: 7 rows for iM.Tech CSE, one per student, none for other domains |
| 6 | View fee records | `t06_viewFeeRecords` (list, single record, per-student view, 404) |
| 7 | Search by student name | `t07_searchByStudentName` |
| 8 | Search by roll number | `t08_searchByRollNumber` |
| 9 | Filter by domain (and category) | `t09_filterByDomainAndCategory` |
| 10 | Update | `t10_…`: only the selected row changes; every other row is compared before and after |
| 11 | Delete | `t11_…`: only the selected row is removed; 404 afterwards |
| 12 | Invalid amounts | `t12_…`: 0, negative, 3 decimals, > 10 lakh, text, null → 400, and no rows are written |
| 13 | Duplicate assignment | `t13_…`: individual duplicate (including case/space variants), whole-domain duplicate, partial overlap (rejected, or skipped with `skipExisting`), update causing a duplicate |
| 14 | Domain with no students | `t14_domainWithNoStudents` → 422, unknown domain → 404 |
| 15 | Transaction rollback | `DomainFeeRollbackTest`: a failure is injected on the 4th insert of a 6-student domain. The first 3 inserts reach MySQL and all are rolled back (0 rows remain); retrying then creates all 6 |

Result: **16 tests, 0 failures** (`BUILD SUCCESS`).

### Browser end-to-end test (`ui-tests/`)
`ui-e2e.mjs` drives Google Chrome through the real UI and checks 27 steps. It covers login rejection and success,
individual and domain fees, the empty-domain error, duplicate handling, search and filters, the per-student view,
edit, delete (including cancel) and the mobile layout. It needs both servers running and a freshly loaded sample
database:
```bash
cd ui-tests && npm install && npm test
```

---

## 7. Scope and limitations

* Only Use Case 6.2 is implemented. Fee payment (6.1), bill history (6.3), salary (6.4), student admission, and
  domain or employee management are deliberately **not** included. Students, domains and employees are seeded by
  SQL and are read-only in the app.
* Authentication uses a stateless JWT (8-hour expiry), stored in `sessionStorage`, so closing the tab logs you out.
  There is no refresh token and no password change or reset screen.
* The demo DB password and JWT secret are in `application.properties` as overridable defaults. Replace them through
  environment variables for anything other than local demonstration.
* Fee records are filtered on the server and paged in the browser (15 per page). This is fine for a demo-size
  dataset; very large datasets would need server-side paging.
