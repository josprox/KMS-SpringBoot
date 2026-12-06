# Guía de desarrollo

## Requisitos

- Java 21.
- MySQL 8.0 o superior.
- Docker para ejecutar la imagen completa con `vlmcsd`.

## Ejecución local

1. Copia `.env.example` como `.env` y configura únicamente las variables `DB_*`.
2. Crea una base MySQL vacía; Flyway aplica `V1` y `V2` automáticamente.
3. Ejecuta:

```powershell
.\gradlew.bat bootRun
```

Sin el contenedor, Spring utiliza `8081`; el multiplexor intenta utilizar `80` y el emulador sólo se inicia cuando encuentra el binario configurado por `KMS_VLMCSD_PATH`.

## Primer acceso y seguridad

- Abre `/setup` cuando no exista un administrador activo.
- Las contraseñas se almacenan con BCrypt, factor 12.
- Las claves API se muestran una sola vez y sólo se conserva su SHA-256.
- Requiem demuestra posesión de la clave mediante HMAC y un `nonce`; la clave completa no viaja al servidor.
- No agregues credenciales administrativas ni claves API a `.env`.
- El host público se deriva de `X-Forwarded-Host`; en Coolify sólo configura `KMS_EXTERNAL_PORT` si el puerto TCP exterior no es `1688`.

## Verificación

```powershell
.\gradlew.bat test
```

La suite valida las migraciones MySQL, la creación única del administrador, BCrypt, la autorización HMAC con una clave API revocable y la resolución segura del endpoint público detrás de Coolify.

La arquitectura, los puertos y el despliegue en Coolify se documentan en [README.md](README.md).
