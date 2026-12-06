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
    A[Cliente: Puerto 80] --> B{Multiplexor Inteligente}
    B -- ¿Es tráfico HTTP? --> C[Dashboard Web - Puerto 8081]
    B -- ¿Es tráfico Binario/RPC? --> D[Emulador KMS - Puerto 1688]
    D --> E[Lector de Logs]
    E --> F[(Base de Datos MySQL)]
    F --> C
```

1.  **Tráfico Web**: Si entras desde un navegador, el sistema detecta HTTP y te muestra el **Dashboard**.
2.  **Tráfico de Activación**: El tráfico KMS sólo se redirige al emulador si la IP fue autorizada temporalmente con la contraseña empresarial.
3.  **Monitoreo**: Un servicio inteligente lee los logs del emulador en tiempo real y guarda cada activación exitosa en la base de datos.

---

## 🌐 Esquema de Conectividad y Puertos

Para que el sistema sea accesible desde el exterior, la red debe estar configurada siguiendo este esquema:

```mermaid
graph LR
    User((Usuario)) -- Puerto 443 --> CF{Cloudflare Proxy}
    CF -- HTTP --> Dokploy[Dokploy Proxy]
    Dokploy --> App[KMS App: 80]
    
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
- 🔐 **KMS con autorización previa**: reto HMAC de un solo uso, límite de intentos y apertura temporal por IP; la contraseña no viaja por la red.
- 🔄 **Log Sniffing**: Captura automática de nombre de máquina y tipo de software.
- 📦 **Docker Unified**: Un solo contenedor para App y Emulador.
- 🚀 **Despliegue Rápido**: Totalmente compatible con Dokploy y entornos de nube.

---

## 🛠️ Guía de Setup (Paso a Paso)

### 1. Preparación de la Nube (Oracle Cloud / VPS)
El sistema utiliza el puerto **1688 (TCP)** para las activaciones externas.
- **Firewall de la Nube**: Abre el puerto `1688` en las reglas de entrada (Ingress Rules) de tu red virtual.
- **Firewall del Sistema**: Ejecuta estos comandos vía SSH:
  ```bash
  sudo iptables -I INPUT -p tcp --dport 1688 -j ACCEPT
  sudo netfilter-persistent save
  ```

### 2. Configuración en Dokploy / Docker
1.  **Variables de Entorno**: Configura en tu panel de control:
    - `DB_HOST`, `DB_PORT` (por defecto `3306`), `DB_NAME`, `DB_USER`, `DB_PASSWORD`
    - `DB_USE_SSL` (`true` en producción si el proveedor MySQL ofrece TLS)
    - `ADMIN_USERNAME`, `ADMIN_PASSWORD` (obligatoria, sin valor predeterminado, para acceder al Dashboard)
    - `KMS_ACTIVATION_PASSWORD_SHA256` (SHA-256 hexadecimal de la contraseña empresarial)
    - `KMS_AUTHORIZATION_MINUTES` (opcional, `10` por defecto; máximo `1440`)

   Genera el hash sin guardar la contraseña en el repositorio:
   ```bash
   printf '%s' 'TU_CONTRASEÑA' | sha256sum
   ```

   La aplicación no arranca una clave por defecto: si `KMS_ACTIVATION_PASSWORD_SHA256` está vacío o no contiene exactamente 64 caracteres hexadecimales, todas las conexiones KMS quedan bloqueadas.
2.  **Mapeo de Puertos**: Añade el siguiente mapeo:
    - `Published: 1688` -> `Target: 80` (Protocolo: TCP)
    O directamente `80:80` para tráfico HTTP.
3.  **Dominio**: Configura tu dominio apuntando al puerto `8081` interno (HTTP).

> [!IMPORTANT]
> **Cloudflare Warning**: Si usas Cloudflare, el registro DNS **DEBE ESTAR EN MODO DNS ONLY** (Nube Gris). El proxy de Cloudflare no es compatible con el protocolo KMS.

---

## 🔑 Guía de Activación

### Activación automática (recomendada)

Desde el dashboard descarga `activate.ps1` y ejecútalo una sola vez en PowerShell como administrador:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\activate.ps1
```

El asistente pide la contraseña empresarial de forma oculta, completa el reto HMAC y abre temporalmente KMS para la IP del cliente. Después detecta la edición instalada, selecciona únicamente su GVLK oficial y usa `kms.joss.red:1688`. También busca Office de 32 o 64 bits y configura sus instalaciones por volumen sin adivinar ni reinstalar una clave de otra suite. Windows Home/Core y las ediciones Evaluation se reportan como no compatibles y no se convierten a Pro.

> [!NOTE]
> El protocolo KMS estándar no incluye contraseñas. El control se aplica en la puerta TCP por IP después de autorizarse desde Requiem o `activate.ps1`. Equipos que comparten la misma IP pública también comparten esa ventana breve. Las renovaciones programadas no deben guardar la contraseña; hay que volver a autorizar cuando corresponda.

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

### Migración desde PostgreSQL

La configuración y las migraciones nuevas están destinadas a MySQL 8.0+. Flyway no copia datos entre motores. Para conservar una instalación PostgreSQL existente, exporta `admin_users` y `activations`, crea una base MySQL vacía y transforma/importa los datos antes de desplegar esta versión. No reutilices en MySQL una tabla `flyway_schema_history` proveniente de PostgreSQL.

---
Desarrollado con fines educativos y de investigación. 🛡️
