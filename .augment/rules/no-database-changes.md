---
type: always_apply
---

# Database safety: the assistant never touches a real database

The dev, Render and Neon databases are shared and hold real data. The assistant must **never** read, create, update or delete data in them, and never change their structure.

## Never run (not even "to check")
- Any SQL client or command against a real database: `psql`, `pg_dump`, `pg_restore`, `createdb`, `dropdb`, `sqlcmd`, `mysql`, Neon CLI (`neonctl`), or any `curl` or script that calls a database or Neon API.
- Any statement: `SELECT`, `INSERT`, `UPDATE`, `DELETE`, `TRUNCATE`, `DROP`, `ALTER`, `CREATE`, `GRANT`.
- Maven or Gradle goals that touch a real database: `flyway:migrate`, `flyway:clean`, `flyway:repair`, `flyway:baseline`, `flyway:undo`, `flyway:info`.
- Starting the application with a profile or environment that points at a real database (`prod`, Render, Neon, or `SPRING_DATASOURCE_URL` set to a remote host), including `spring.jpa.hibernate.ddl-auto=create|update|create-drop` or `spring.sql.init.mode=always` against it.
- Reading `.env` files or printing connection strings, usernames or passwords.

## Allowed
- Writing migration files and SQL scripts as files only. The user runs or deploys them.
- Tests on **local temporary databases only**: H2 in memory, or an in-memory PGlite, never a remote host.
- Reading code, docs and migration files.

## When a task needs real data
Stop and ask the user to run the query themselves, and give the exact statement for them to copy.

## Before running any command
If it could connect to a database that is not clearly local and temporary, do not run it.
