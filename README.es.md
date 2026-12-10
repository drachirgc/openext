# OpenExt

**Extensiones cortas. Conexiones reales.** Marcador Android independiente que funciona con una agenda local.

[English](README.md) · [Colaborar](CONTRIBUTING.md) · [Privacidad](PRIVACY.md)

Importa una agenda desde un archivo o una URL HTTPS y convierte las extensiones cortas en teléfonos completos al marcar desde la app de teléfono habitual. No requiere cuentas, APIs de proveedores ni servidores propios.

## Características

- Interfaz en **español e inglés**, según el idioma del móvil y con selector dentro de la app.
- Importación CSV UTF-8 y vCard desde archivos mediante el selector de Android.
- Fuentes HTTPS con token Bearer opcional cifrado, comprobación ETag/Last-Modified y actualización opcional solo por Wi-Fi.
- Vista previa antes de importar. Las filas incorrectas y extensiones con destinos contradictorios bloquean la importación.
- Varias agendas, **una activa para marcar**, búsqueda por nombre/extensión/teléfono y favoritos por agenda.
- Exportación CSV; las extensiones conservan sus ceros iniciales.
- Marcación resuelta localmente, sin consultar Internet durante la llamada.
- Añadir la agenda a Contactos de Android como opción independiente, con nombres como `3000 · Recepción` y el número completo.
- Actualización y retirada de los contactos creados por la app, evitando duplicados y sin borrar contactos personales.
- Actualización manual y automática configurable: 15 minutos, 1, 6, 12 o 24 horas, o solo manual.
- Estado del permiso de redirección, comprobador de equivalencias sin llamar, modo claro y oscuro.
- Sin publicidad, seguimiento ni integración con proveedores. Código abierto con licencia MIT y compilación automática para GitHub.

## Primeros pasos

1. Instala el APK de pruebas o compila el proyecto. Requiere **Android 10 o superior**.
2. Pulsa **Añadir agenda**, introduce un nombre y selecciona un archivo o una fuente online.
3. Revisa la vista previa y confirma. Selecciona la agenda que quieras utilizar.
4. Pulsa **Activar en Android** y concede a OpenExt el rol de redirección.
5. Marca una extensión desde el teléfono habitual. Los números que no estén en la agenda no se modifican.

El botón de llamada de cada contacto abre el marcador con el número completo; todavía debes confirmar la llamada. Puedes usar el directorio así aunque no actives la redirección.

En **Ajustes de la agenda** puedes exportar a Contactos del móvil, retirar esos contactos, cambiar la actualización o reemplazar la agenda. Al eliminarla se retiran también sus contactos exportados, si los tiene, solicitando permiso cuando sea necesario.

## CSV

```csv
nombre,extension,telefono
Recepción,3000,+12025550123
"Administración, Norte",0301,+12025550124
```

[Ejemplo descargable](examples/equipo.csv).

- Cabecera obligatoria y tres columnas. Se admiten también `name,extension,phone` y cambios de orden.
- CSV separado por comas; nombres entrecomillados, comillas escapadas, campos multilínea, CRLF y BOM UTF-8. También se reconoce cabecera separada por punto y coma.
- Extensiones de **1 a 8 cifras** tratadas como texto: `0301` mantiene el cero inicial.
- Teléfonos de **5 a 15 cifras** con `+` inicial opcional. Se limpian espacios, guiones y paréntesis. No se admiten secuencias USSD, pausas ni scripts de marcación.
- Los nombres vacíos, datos incorrectos o destinos contradictorios se señalan en la vista previa. Las repeticiones de una misma extensión y destino se unifican y se informa de ello.
- Un CSV válido con solo la cabecera representa una agenda vacía y elimina sus reglas anteriores al reemplazar o actualizar. Una descarga vacía, una página HTML o un archivo defectuoso conservan la última agenda válida.
- Límite de **2 MB**. La exportación solo contiene contactos, sin tokens ni configuración de fuentes.

La URL debe descargar directamente el CSV o vCard. No sirve el enlace a una página de visualización. Las agendas importadas desde archivo son una copia local: para cambiarlas, importa de nuevo usando **Reemplazar esta agenda**.

## vCard

Se admite vCard UTF-8 con un teléfono distinto por contacto y un campo `X-OPENEXT-EXTENSION`:

```text
BEGIN:VCARD
VERSION:3.0
FN:Recepción
X-OPENEXT-EXTENSION:3000
TEL;TYPE=WORK:+12025550123
END:VCARD
```

[Ejemplo](examples/team.vcf). También se puede extraer la extensión de nombres como `3000 · Recepción`. Se admiten líneas plegadas y escapes básicos; los campos quoted-printable/base64, varios teléfonos distintos o las tarjetas sin extensión deben corregirse.

## Actualización y uso sin conexión

WorkManager comprueba aproximadamente cada 15 minutos qué fuentes online tienen una actualización pendiente, respetando el intervalo de cada agenda y la opción Wi-Fi. Android puede retrasar estas tareas por ahorro de batería o falta de conexión; **no son horarios exactos**. Forzar la detención impide las tareas hasta abrir la aplicación otra vez.

Las equivalencias descargadas funcionan sin Internet; para llamar sigue siendo necesaria la red de voz de la SIM. Las actualizaciones válidas sustituyen la agenda, retiran reglas eliminadas y sincronizan sus contactos exportados. Una descarga fallida conserva los datos anteriores. Eliminar una agenda invalida sus descargas pendientes.

Los favoritos se mantienen si continúa existiendo su extensión, aunque cambie el número completo.

## Compilar

JDK 21, Android SDK 36.1 y Build Tools 36.0.0. Gradle wrapper 9.3.1 y AGP 9.1.1.

```sh
chmod +x gradlew
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`. La variante de pruebas usa `org.openext.app.debug`; la de distribución, `org.openext.app`. La clave de desarrollo se genera localmente. Para distribuir una versión final configura tu propia firma privada; el repositorio no incluye claves de firma ni credenciales.

Consulta [arquitectura](docs/ARCHITECTURE.md) y [pruebas manuales](docs/TESTING.md). El workflow de GitHub genera un APK de pruebas y no publica en Google Play.

## Límites

- Aplicación **Android**, no versión iOS ni softphone SIP.
- El usuario debe conceder el rol de redirección. Hay que validar una llamada real en los móviles de destino; el fabricante, el marcador y el operador pueden influir.
- Android Telecom excluye las llamadas de emergencia de este servicio.
- El acceso a Contactos es opcional. Android puede mostrar contactos agregados; la app solo modifica sus propios registros internos, no los contactos personales.
- No hay cuentas ni endpoints integrados. Solo se consulta la URL configurada por el usuario. Los tokens se cifran con Android Keystore y no se exportan.

## Licencia

[MIT](LICENSE). Las bibliotecas conservan sus respectivas licencias; consulta [avisos de terceros](THIRD_PARTY_NOTICES.md).

## Capturas

Pantallas renderizadas con datos ficticios.

<p><img src="docs/screenshots/openext-es-light.png" width="240" alt="Español · claro"/> <img src="docs/screenshots/openext-en-dark.png" width="240" alt="English · dark"/></p>
