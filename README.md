# 🚀 KMS Corporate Management System

[![Spring Boot](https://img.shields.io/badge/Spring--Boot-4.0.6-brightgreen)](https://spring.io/projects/spring-boot)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.x-blue)](https://kotlinlang.org/)
[![Docker](https://img.shields.io/badge/Docker-Enabled-blue)](https://www.docker.com/)

> [!CAUTION]
> **⚠️ DESCARGO DE RESPONSABILIDAD**: Este proyecto ha sido desarrollado exclusivamente con fines **educativos, de investigación y de prueba** en entornos controlados. El autor no se hace responsable del uso indebido de esta herramienta. Se recomienda cumplir siempre con los términos de licencia de software de los proveedores correspondientes.

Una solución integral y moderna para la gestión de activaciones KMS corporativas. Este sistema combina la potencia del emulador `vlmcsd` con un Dashboard administrativo premium bajo una arquitectura de **puerto unificado**.

---

## 🧠 ¿Cómo funciona? (Arquitectura)

A diferencia de otros servidores KMS, este sistema utiliza un **TCP Multiplexer** avanzado que permite que todo funcione bajo el puerto **80**:

```mermaid
graph TD
    A[Coolify HTTPS o cliente TCP] --> B[Multiplexor: contenedor 80]
    B -- ¿Es tráfico HTTP? --> C[Dashboard Web - Puerto 8081]
    B -- ¿Es tráfico Binario/RPC? --> D[Emulador KMS - Puerto 1688]
    D --> E[Lector de Logs]
    E --> F[(Base de Datos MySQL)]
    F --> C
```

1.  **Tráfico Web**: Si entras desde un navegador, el sistema detecta HTTP y te muestra el **Dashboard**.
2.  **Tráfico de Activación**: El tráfico KMS sólo se redirige al emulador si la IP fue autorizada temporalmente con una clave API activa de un usuario corporativo.
3.  **Monitoreo**: Un servicio inteligente lee los logs del emulador en tiempo real y guarda cada activación exitosa en la base de datos.

El multiplexor cierra cada respuesta HTTP del puerto unificado para inspeccionar la siguiente solicitud e inyectar nuevamente la IP real. Esto mantiene el `challenge` y el `authorize` ligados al mismo equipo incluso cuando el cliente HTTP intenta reutilizar conexiones.

---

## 🌐 Esquema de Conectividad y Puertos

Para que el sistema sea accesible desde el exterior, la red debe estar configurada siguiendo este esquema:

```mermaid
graph LR
    User((Usuario)) -- Puerto 443 --> Coolify[Proxy HTTPS de Coolify]
    Coolify --> App[KMS App: 80]
    
    PC((Windows Client)) -- Puerto 1688 --> Oracle[Oracle Cloud Firewall]
    Oracle -- TCP --> App
    
    subgraph "Configuración Correcta"
    App
    end
```

> [!IMPORTANT]
> **⚠️ REGLA DE ORO**: Para la activación (puerto 1688), el tráfico **NO** puede pasar por el proxy de Cloudflare. Debe ir directo del cliente al firewall de tu VPS.

---

## ✨ Características Principales

- 🪟 **Dashboard Glassmorphism**: Visualización de datos con gráficas interactivas (Chart.js).
- 🛡️ **Seguridad Corporativa**: Acceso protegido con Spring Security y BCrypt.
- 🔐 **KMS con autorización previa**: claves API individuales y revocables, reto HMAC de un solo uso, límite de intentos y apertura temporal por IP; la clave no viaja por la red.
- 🔄 **Log Sniffing**: Captura automática de nombre de máquina y tipo de software.
- 📦 **Docker Unified**: Un solo contenedor para App y Emulador.
- 🚀 **Despliegue Rápido**: Dockerfile listo para Coolify y otros entornos de contenedores.

---

## 🛠️ Guía de Setup (Paso a Paso)

### 1. Preparación de red

Abre `80/TCP` y `443/TCP` para el proxy HTTPS de Coolify, y `1688/TCP` para Requiem/KMS. Mantén MySQL `3306` y los puertos internos `8081` y `1688` sin publicar. Si utilizas UFW:

  ```bash
  sudo ufw allow 80/tcp
  sudo ufw allow 443/tcp
  sudo ufw allow 1688/tcp
  ```

### 2. MySQL en Coolify

1. Crea un recurso MySQL en el mismo proyecto, entorno y destino de red que la aplicación.
2. Define la base `kms` y un usuario de aplicación.
3. Mantén la base privada y copia su URL interna.
4. Separa la conexión en `DB_HOST=host:3306`, `DB_NAME`, `DB_USER` y `DB_PASSWORD`.

Para desarrollo local copia [`.env.example`](.env.example) como `.env`. El archivo contiene exclusivamente variables `DB_*`; los usuarios, contraseñas del panel y claves API se almacenan en MySQL.

### 3. Aplicación en Coolify

Usa el método de compilación **Dockerfile** y configura:

```text
Ports Exposes: 80
Port Mappings: 1688:80
Domain: https://kms.tudominio.com
Internal domain port: 80
Health check: GET /api/v1/status en el puerto 80
```

El puerto `80` del contenedor es el multiplexor. Spring escucha únicamente dentro del contenedor en `8081` y `vlmcsd` en `1688`; no publiques esos dos puertos internos.

Variables de ejecución recomendadas en Coolify:

```env
DB_HOST=mysql-internal:3306
DB_NAME=kms
DB_USER=kms
DB_PASSWORD=una_contrasena_larga
DB_USE_SSL=false
PORT=80
WEB_PORT=8081
SESSION_COOKIE_SECURE=true
KMS_EXTERNAL_PORT=1688
KMS_AUTHORIZATION_MINUTES=10
```

Marca `DB_PASSWORD` como secreto bloqueado. `entrypoint.sh` sólo copia `DB_*` al `.env` interno; el resto se lee directamente del entorno del proceso.

El host público no se configura ni se compila dentro de la aplicación: se obtiene dinámicamente de la petición y de los encabezados `X-Forwarded-*` que envía Coolify. El dashboard, el botón **Copiar endpoint** y cada descarga de `activate.ps1` usan el dominio con el que se abrió el panel. `KMS_EXTERNAL_PORT` sólo informa el puerto TCP público, que no puede deducirse de una petición HTTPS; su valor predeterminado es `1688`.

> [!IMPORTANT]
> **Cloudflare Warning**: el host usado para `1688/TCP` debe estar en **DNS only** (nube gris), salvo que dispongas de un proxy TCP compatible. El proxy HTTP normal de Cloudflare no transporta KMS.

---

## 🔑 Guía de Activación

### Activación automática (recomendada)

Desde el dashboard descarga `activate.ps1` y ejecútalo una sola vez en PowerShell como administrador:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\activate.ps1
```

El asistente se genera al descargarlo con el host público actual y `KMS_EXTERNAL_PORT`. Después pide la clave API de Requiem de forma oculta, completa el reto HMAC y abre temporalmente KMS para la IP del cliente. Detecta la edición instalada, selecciona únicamente su GVLK oficial y usa ese endpoint dinámico. También busca Office de 32 o 64 bits y configura sus instalaciones por volumen sin adivinar ni reinstalar una clave de otra suite. Windows Home/Core y las ediciones Evaluation se reportan como no compatibles y no se convierten a Pro.

> [!NOTE]
> El protocolo KMS estándar no incluye credenciales. El control se aplica en la puerta TCP por IP después de autorizarse desde Requiem o `activate.ps1`. Equipos que comparten la misma IP pública también comparten esa ventana breve. Las renovaciones programadas no guardan la clave API; hay que volver a autorizar cuando corresponda.

> [!IMPORTANT]
> KMS sólo activa ediciones amparadas por licenciamiento por volumen de la organización. Una GVLK pública identifica el producto, pero no sustituye la licencia por volumen ni convierte una edición Retail/OEM/Home en una edición licenciada.

### 💻 Windows 10 / 11 Pro
Ejecuta como Administrador:
```powershell
slmgr.vbs /ipk W269N-WFGWX-YVC9B-4J6C9-T83GX
slmgr.vbs /skms tu-dominio.com
slmgr.vbs /ato
```

### 📂 Microsoft Office (LTSC / Volume)
Navega a la carpeta de Office (ej: `C:\Program Files\Microsoft Office\Office16`):
```powershell
cscript ospp.vbs /sethst:tu-dominio.com
cscript ospp.vbs /act
```

---

## 📊 Dashboard Administrativo

En el primer inicio, si no existe un administrador activo, el sistema redirige a `/setup` para crear el administrador propietario. La contraseña debe tener al menos 12 caracteres y se almacena con BCrypt (factor 12). Después, el administrador puede abrir **Usuarios y API** para dar de alta empleados, conceder el rol administrador y emitir o revocar claves API vinculadas a cada cuenta. La clave completa se muestra una sola vez; MySQL conserva únicamente su hash SHA-256.

Accede vía `https://tu-dominio.com` para ver:
- **Estadísticas Globales**: Total de activaciones y estado del sistema.
- **Gráfica de Historial**: Tendencia de activaciones por día.
- **Distribución**: Qué software se activa más (Windows vs Office).
- **Logs Detallados**: Nombre de la máquina, software y fecha exacta.

---

## 🛠️ Desarrollo y Estructura

- `src/main/kotlin`: Lógica central en Kotlin.
- `src/main/resources`: UI con Thymeleaf y CSS moderno.
- `TcpMultiplexerService.kt`: El selector inteligente de tráfico.
- `KmsEmulatorService.kt`: El motor de escucha y persistencia de activaciones.
- `.env.example`: Plantilla local que contiene únicamente la conexión MySQL.

### Migración desde PostgreSQL

La configuración y las migraciones nuevas están destinadas a MySQL 8.0+. Flyway no copia datos entre motores. Para conservar una instalación PostgreSQL existente, exporta `admin_users` y `activations`, crea una base MySQL vacía y transforma/importa los datos antes de desplegar esta versión. No reutilices en MySQL una tabla `flyway_schema_history` proveniente de PostgreSQL.

---
Desarrollado con fines educativos y de investigación. 🛡️
