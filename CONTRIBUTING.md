# Contributing / Colaborar

## English

1. Fork the repository and create a focused branch.
2. Open it in Android Studio with JDK 21 and Android SDK 36.1.
3. Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
4. Include tests for parsing, persistence, refresh races or Contacts ownership when changing those behaviors.
5. Update **both** `values/strings.xml` (English) and `values-es/strings.xml` (Spanish). Do not hard-code user-facing text.
6. Use fictitious contacts and tokens in tests and screenshots. Do not commit credentials, private URLs, signing keys, build outputs or `local.properties`.
7. Submit a pull request describing the behavior, validation and device limitations.

This repository is Android-only. Please discuss large features before implementing them. Keep caller redirection independent of network requests, keep one active directory, and never modify personal raw-contact records.

## Español

1. Haz un fork y crea una rama para el cambio.
2. Abre el proyecto con JDK 21 y Android SDK 36.1.
3. Ejecuta las pruebas, lint y compilación indicadas arriba.
4. Añade pruebas cuando cambies importaciones, persistencia, actualizaciones concurrentes o gestión de Contactos.
5. Mantén las traducciones de español e inglés completas.
6. Utiliza datos ficticios. No subas credenciales, URLs privadas, claves de firma ni archivos de configuración locales.
7. Describe el comportamiento, las pruebas realizadas y las limitaciones en el PR.
