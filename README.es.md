# Control de Pulseras

[🇬🇧 Read in English](README.md)

Aplicación web para controlar el inventario de pulseras de acceso de un negocio de eventos: recepciones de pulseras, entregas a establecimientos aliados, historial de movimientos y estadísticas. Incluye administración de usuarios con roles.

Desplegada en **Microsoft Azure** (App Service + Azure SQL Database) con publicación automática desde GitHub Actions.

![Pantalla principal](docs/pantalla-principal.png)

## Funcionalidades

- **Recepción** de pulseras al inventario (invitados y staff).
- **Entrega** de pulseras a establecimientos, con validación de inventario disponible: no se puede entregar más de lo que hay.
- **Directorio de establecimientos** con categorías (bar, discoteca, hostel, etc.).
- **Historial** de movimientos con búsqueda, filtros y paginación. Cada movimiento guarda quién lo registró.
- **Anulación** de movimientos, con control para que el inventario nunca quede en negativo.
- **Exportación a Excel (CSV)**, y respaldo y restauración de los datos.
- **Estadísticas** del inventario y de los movimientos.
- **Administración de usuarios** con roles `ADMIN` y `OPERADOR`: crear, editar, activar o desactivar usuarios y restablecer contraseñas.

## Seguridad

- Inicio de sesión con **Spring Security**; contraseñas almacenadas con **BCrypt**.
- Protección **CSRF** en todas las operaciones que modifican datos.
- Rutas de administración restringidas por rol, validadas en la configuración y en cada controlador.
- Contraseñas temporales generadas con `SecureRandom`; el usuario debe cambiarlas en su primer ingreso.
- Cookies de sesión `Secure`, `HttpOnly` y `SameSite=Lax`; solo HTTPS y TLS 1.2 en producción.
- Ninguna credencial en el repositorio: se leen de **variables de entorno**.
- Despliegue con **OIDC** hacia Azure, sin contraseñas guardadas en GitHub.

## Tecnologías

| Capa | Tecnología |
|---|---|
| Lenguaje | Java 25 |
| Framework | Spring Boot 4 (Web MVC, Data JPA, Security, Thymeleaf) |
| Base de datos | Microsoft SQL Server / Azure SQL Database |
| Interfaz | HTML, CSS y JavaScript sin frameworks |
| Build | Maven |
| Nube | Azure App Service (Linux) y Azure SQL Database |
| CI/CD | GitHub Actions |

## Cómo ejecutarlo en local

**Requisitos:** Java 25, Maven (o el `mvnw` incluido) y un SQL Server local con una base llamada `InkaTeamControl`.

1. Clona el repositorio:

   ```bash
   git clone https://github.com/luisencisop/control-pulseras-GITHUB.git
   cd control-pulseras-GITHUB/control-pulseras-GITHUB
   ```

2. Define las variables de entorno (nunca se guardan en el código):

   | Variable | Para qué sirve |
   |---|---|
   | `LOCAL_DB_USER` | Usuario de tu SQL Server local (por defecto `sa`) |
   | `LOCAL_DB_PASSWORD` | Contraseña de tu SQL Server local |
   | `APP_ADMIN_PASSWORD` | Contraseña del administrador inicial |

   En Windows (CMD): `setx LOCAL_DB_PASSWORD "tu_clave"` y reinicia la terminal.

3. Ejecuta la aplicación:

   ```bash
   ./mvnw spring-boot:run
   ```

4. Abre <http://localhost:8080>. Con el perfil `local`, las tablas se crean solas y se crea el administrador inicial.

## Despliegue en Azure

El perfil `azure` se activa con `SPRING_PROFILES_ACTIVE=azure`. En el App Service se configuran estas variables:

| Variable | Valor |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `azure` |
| `SPRING_DATASOURCE_USERNAME` | Usuario de la base de datos |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña de la base de datos |

Cada `push` a la rama `main` ejecuta el workflow `.github/workflows`: compila el proyecto con Maven y publica el JAR en el App Service.

## Estructura del proyecto

```
.github/workflows/            Publicación automática a Azure
control-pulseras-GITHUB/
├── pom.xml
└── src/main/
    ├── java/com/controlpulseras/   Controladores, servicios, seguridad y entidades
    └── resources/
        ├── templates/index.html    Pantalla principal
        ├── static/                 Imágenes y página de cambio de contraseña
        └── application-*.properties  Configuración por perfil (local / azure)
```

## Autor

Desarrollado por **Luis Enciso** — [@luisencisop](https://github.com/luisencisop)
