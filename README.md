# Hospital Management and Appointment System

A web-based clinic management application built with Java 17, Spring Boot, Spring Security, JPA, MySQL, and a responsive HTML/CSS/JavaScript frontend.

## Features

- Patient registration and JWT login with BCrypt password hashing.
- Role-aware Admin, Doctor, and Patient workflows.
- Doctor and department directory with consultation fees.
- Appointment booking with available-slot lookup and protection against concurrent double-booking.
- Appointment status management, digital prescriptions, and itemised bills.
- Admin dashboard metrics and patient/appointment search.
- Spring Boot serves both the REST API and frontend from one application.

This is an academic/demo application, not a certified clinical system. Do not enter real patient information or expose it to the public internet.

## Requirements

- JDK 17+
- Maven 3.8+
- MySQL 8+

## Run locally

1. Create a MySQL database and user (or start the included database container):

   ```sh
   export DB_NAME=hms_db
   export DB_USER=hms
   export DB_PASSWORD='replace-with-a-local-password'
   docker compose up -d db
   ```

2. Set an application signing secret of at least 32 characters and (optionally) seed an initial administrator:

   ```sh
   export JWT_SECRET="$(openssl rand -base64 48)"
   export HMS_ADMIN_EMAIL=admin@localhost
   export HMS_ADMIN_PASSWORD='replace-with-a-strong-password'
   ```

   The initial administrator is only created when both admin variables are set and the configured email does not already exist. Never use sample credentials in a deployed environment.

3. Start the server:

   ```sh
   mvn spring-boot:run
   ```

4. Open [http://localhost:8080](http://localhost:8080), create a patient account, or sign in with the administrator account you seeded.

The database connection uses `DB_HOST` (default `localhost`), `DB_PORT` (default `3306`), `DB_NAME` (default `hms_db`), `DB_USER` (default `root`) and `DB_PASSWORD`. `JWT_SECRET` is required at startup. Hibernate uses `ddl-auto=update`; use a migration tool before any production deployment.

## API overview

| Method | Path | Access |
| --- | --- | --- |
| POST | `/api/auth/register`, `/api/auth/login` | Public |
| GET | `/api/departments`, `/api/doctors`, `/api/doctors/{id}/slots?date=YYYY-MM-DD` | Public |
| POST / GET | `/api/appointments`, `/api/appointments/mine` | Patient / Patient or Doctor |
| PATCH | `/api/appointments/{id}/status` | Doctor or Admin |
| POST | `/api/appointments/{id}/prescription` | Doctor |
| GET | `/api/prescriptions/mine`, `/api/bills/mine` | Patient |
| GET/POST/PUT/PATCH | `/api/admin/patients`, `/api/admin/patients/{id}`, `/api/admin/patients/{id}/status` | Admin |
| GET/POST/PUT/PATCH | `/api/admin/doctors`, `/api/admin/doctors/{id}`, `/api/admin/doctors/{id}/status` | Admin |
| POST | `/api/admin/departments` | Admin |
| GET | `/api/admin/appointments`, `/api/admin/bills`, `/api/admin/dashboard` | Admin |
| POST | `/api/admin/appointments/{id}/bill` | Admin |
| PUT | `/api/admin/bills/{id}/payment` | Admin |
| GET/PUT | `/api/patients/me` | Patient |

Protected API requests use `Authorization: Bearer <token>`. Public patient registration cannot create administrator or doctor accounts; the admin creates doctor accounts using the admin doctor endpoint.

## Development and testing

Run the test suite with:

```sh
mvn test
```

Tests use an in-memory H2 database and do not require MySQL. The application defaults to MySQL.

## Limitations

No online payments, insurance, notifications, laboratory/pharmacy inventory, ward management, or healthcare interoperability are included. JWTs are kept in browser session storage for this demo; production deployment requires a security review, HTTPS, audit logging, managed secrets, database backups, and applicable healthcare privacy compliance.
