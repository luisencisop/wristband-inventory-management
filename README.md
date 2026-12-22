# Wristband Control (Control de Pulseras)

[🇪🇸 Leer en español](README.es.md)

Web application to manage the inventory of access wristbands for an events business: receiving wristbands into stock, delivering them to partner venues, tracking the full movement history and viewing statistics. It includes user management with roles.

Deployed on **Microsoft Azure** (App Service + Azure SQL Database) with automatic deployment from GitHub Actions.

![Main screen](docs/pantalla-principal.png)

## Features

- **Reception** of wristbands into inventory (guests and staff).
- **Delivery** of wristbands to venues, with stock validation: you cannot deliver more than what is available.
- **Venue directory** with categories (bar, nightclub, hostel, etc.).
- **History** of movements with search, filters and pagination. Each movement records who registered it.
- **Voiding** of movements, with a check so the inventory never goes negative.
- **Excel (CSV) export**, plus data backup and restore.
- **Statistics** about inventory and movements.
- **User management** with `ADMIN` and `OPERADOR` (operator) roles: create, edit, enable or disable users, and reset passwords.

## Security

- Authentication with **Spring Security**; passwords stored with **BCrypt**.
- **CSRF** protection on every request that changes data.
- Admin routes restricted by role, enforced both in the security configuration and in each controller.
- Temporary passwords generated with `SecureRandom`; users must change them on first login.
- Session cookies set as `Secure`, `HttpOnly` and `SameSite=Lax`; HTTPS only and TLS 1.2 in production.
- No credentials in the repository: they are read from **environment variables**.
- Deployment to Azure through **OIDC**, with no passwords stored in GitHub.

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4 (Web MVC, Data JPA, Security, Thymeleaf) |
| Database | Microsoft SQL Server / Azure SQL Database |
| Frontend | Plain HTML, CSS and JavaScript (no frameworks) |
| Build | Maven |
| Cloud | Azure App Service (Linux) and Azure SQL Database |
| CI/CD | GitHub Actions |

## Running locally

**Requirements:** Java 25, Maven (or the bundled `mvnw`) and a local SQL Server with a database named `InkaTeamControl`.

1. Clone the repository:

   ```bash
   git clone https://github.com/luisencisop/control-pulseras-GITHUB.git
   cd control-pulseras-GITHUB/control-pulseras-GITHUB
   ```

2. Set the environment variables (secrets are never stored in the code):

   | Variable | Purpose |
   |---|---|
   | `LOCAL_DB_USER` | Local SQL Server user (defaults to `sa`) |
   | `LOCAL_DB_PASSWORD` | Local SQL Server password |
   | `APP_ADMIN_PASSWORD` | Password of the initial admin user |

   On Windows (CMD): `setx LOCAL_DB_PASSWORD "your_password"`, then reopen the terminal.

3. Run the application:

   ```bash
   ./mvnw spring-boot:run
   ```

4. Open <http://localhost:8080>. With the `local` profile, tables are created automatically and the initial admin user is created.

## Deploying to Azure

The `azure` profile is enabled with `SPRING_PROFILES_ACTIVE=azure`. Set these variables in the App Service:

| Variable | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `azure` |
| `SPRING_DATASOURCE_USERNAME` | Database user |
| `SPRING_DATASOURCE_PASSWORD` | Database password |

Every push to the `main` branch triggers the workflow in `.github/workflows`: it builds the project with Maven and deploys the JAR to the App Service.

## Project structure

```
.github/workflows/            Automatic deployment to Azure
control-pulseras-GITHUB/
├── pom.xml
└── src/main/
    ├── java/com/controlpulseras/   Controllers, services, security and entities
    └── resources/
        ├── templates/index.html    Main screen
        ├── static/                 Images and change-password page
        └── application-*.properties  Per-profile configuration (local / azure)
```

## Author

Developed by **Luis Enciso** — [@luisencisop](https://github.com/luisencisop)
