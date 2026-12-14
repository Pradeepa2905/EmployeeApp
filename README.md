# EmployeeApp

A Java web application for managing employee records, with per-user logins and role-based access. Built on plain Servlets (no framework), Apache Tomcat 9 and MySQL.

## Features

- **Per-user logins** with passwords stored as PBKDF2 hashes
- **Three roles**, each seeing only what it is allowed to:

  | Role | Can do |
  |---|---|
  | **Administrator** | Everything: manage login accounts, add, edit and delete employees |
  | **HR Manager** | View, search, add and edit employees |
  | **Employee** | Own profile only: view their details, update email and contact number, change password |

- **Dashboard**: employee count, average age, head count by designation, recently added employees
- **Employees**: search, pagination, add/edit forms with validation, delete (admins only)
- **Users** (admins only): create logins, set roles, link a login to an employee record, reset passwords, disable accounts
- **My Profile**: every user can change their own password

## Requirements

| Tool | Version |
|---|---|
| Java (JDK) | 17 or newer |
| Apache Tomcat | 9.x (uses `javax.servlet`; Tomcat 10+ will not work) |
| MySQL | 8.x |

The MySQL JDBC driver is already included in `src/main/webapp/WEB-INF/lib/`.

## Getting started

### 1. Start MySQL

The app expects a database called `my_new_db` on `localhost:3306`, user `root`, password `Root`.

The easiest way is Docker:

```bash
docker run -d --name employeeapp-mysql -p 3306:3306 \
  -e MYSQL_ROOT_PASSWORD=Root -e MYSQL_DATABASE=my_new_db \
  -v employeeapp-mysql-data:/var/lib/mysql mysql:8.4
```

Or with an existing MySQL server:

```sql
CREATE DATABASE my_new_db;
```

You don't need to create any tables. The app creates them when it starts.

### 2. Get Tomcat 9

Download the Tomcat 9 `tar.gz` from <https://tomcat.apache.org/download-90.cgi> and extract it anywhere.

### 3. Build and run

```bash
TOMCAT_HOME=/path/to/apache-tomcat-9.0.x ./run.sh
```

`run.sh` compiles the code, deploys it to Tomcat and restarts Tomcat. If you leave out `TOMCAT_HOME`, it looks in `~/Desktop/Employee/tools/tomcat9`. Run it again after every code change.

Open **http://localhost:8080/EmployeeApp/**

### 4. First login

On first start, when there are no users yet, the app creates one administrator:

| Username | Password |
|---|---|
| `admin` | `admin123` |

**Change this password straight away** under *My Profile*. Then create logins for other people under *Users*.

### Running from Eclipse

Import the project as an existing Eclipse project. Add a Tomcat v9.0 server under *Servers*, add EmployeeApp to it and start it. The URL is the same.

## Configuration

Database settings can be overridden with environment variables. Set them before starting Tomcat:

| Variable | Default |
|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/my_new_db` |
| `DB_USER` | `root` |
| `DB_PASSWORD` | `Root` |

Sessions expire after 30 minutes of inactivity (set in `web.xml`).

## How access works

- Every page except the login page requires a signed-in user. `AuthFilter` enforces this.
- The signed-in user is re-loaded from the database on every request. Disabling an account or changing someone's role takes effect immediately, even if they are already logged in.
- A login with the **Employee** role must be linked to an employee record, since that record is their profile.
- An administrator cannot remove their own admin role, disable their own account or delete themselves. This guarantees there is always at least one admin.
- Deleting an employee keeps their login but unlinks it. Deleting a login keeps the employee record.

## Security

- Passwords are hashed with PBKDF2-HMAC-SHA256 (120,000 iterations, random salt)
- All output is HTML-escaped to prevent cross-site scripting
- Every form carries a CSRF token. Logout is a POST request, so other sites can't log users out.
- A new session ID is issued at login, and session cookies are HTTP-only
- All SQL uses prepared statements

## Database

Both tables are created automatically by `AppInitializer` on startup.

**`employees`**

| Column | Type | Notes |
|---|---|---|
| `id` | INT, auto-increment | Primary key |
| `name` | VARCHAR(100) | |
| `email` | VARCHAR(150) | Unique (checked by the app) |
| `contact` | VARCHAR(20) | |
| `age` | INT | 18–100 |
| `role` | VARCHAR(100) | The job title, shown as *Designation* in the UI |

**`users`**

| Column | Type | Notes |
|---|---|---|
| `id` | INT, auto-increment | Primary key |
| `username` | VARCHAR(50) | Unique |
| `password_hash` | VARCHAR(255) | PBKDF2 hash |
| `role` | VARCHAR(20) | `ADMIN`, `HR` or `EMPLOYEE` |
| `employee_id` | INT, nullable | Links to `employees.id`. Set to NULL if the employee is deleted. |
| `active` | BOOLEAN | Disabled users cannot sign in |
| `created_at`, `last_login` | TIMESTAMP | |

## Project structure

```
src/main/java/com/app/
├── AppInitializer.java      Creates tables and seeds the first admin on startup
├── DBConnection.java        JDBC connections (reads DB_* env vars)
├── model/                   Employee, User, Role (+ field validation)
├── dao/                     EmployeeDao, UserDao (all SQL lives here)
├── web/                     AuthFilter, page layout (Html), helpers (Web), PasswordUtil
└── servlet/                 One servlet per page: Login, Logout, Home, Dashboard,
                             Employee, User, Profile
src/main/webapp/
├── css/app.css              All styling
├── error.html               404 / 500 page
└── WEB-INF/
    ├── web.xml              Session and error-page settings
    └── lib/                 MySQL JDBC driver (deployed with the app)
src/main/compile-lib/        servlet-api.jar for compiling only (Tomcat provides it at runtime)
run.sh                       Build, deploy and restart script
```

## URLs

| Path | Who | Purpose |
|---|---|---|
| `/login` | Everyone | Sign in |
| `/dashboard` | All roles | Overview |
| `/employees` | Admin, HR | List and search employees |
| `/employees/new`, `/employees/edit?id=` | Admin, HR | Add or edit an employee |
| `/users`, `/users/new`, `/users/edit?id=` | Admin | Manage logins |
| `/profile` | All roles | Own details and password |

## Troubleshooting

**"The database is unavailable" on login, or the error page after signing in.** MySQL isn't running or the settings are wrong. Check that the container is running with `docker ps`, or start it with `docker start employeeapp-mysql`. Then check the `DB_*` settings above.

**Port 8080 is already in use.** Another Tomcat is running, for example one started from Eclipse. Stop it first.

**`javax.servlet` errors in VS Code.** The project's `.classpath` references `src/main/compile-lib/servlet-api.jar`. If the errors stay, run *Java: Clean Java Language Server Workspace* from the command palette.

**Tomcat logs:** `$TOMCAT_HOME/logs/catalina.<date>.log` and `localhost.<date>.log`.
