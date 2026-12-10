# Privacy / Privacidad

## English

OpenExt has no account system, advertising SDK, analytics SDK or built-in directory server. Directories, favorites, settings and cached contacts are stored in the app’s private Android storage. Source Bearer tokens are encrypted with an Android Keystore key. App backup is disabled.

The app connects only to the HTTPS URLs configured by the user and follows permitted HTTPS redirects. It sends optional Bearer credentials only to the same origin; authenticated cross-origin redirects are refused. Configured URLs may themselves contain sensitive query parameters, so use care when sharing them. Phone numbers are not sent to a lookup service when placing calls.

Read/write Contacts permission is optional and requested only for device-contact management. OpenExt queries and modifies its own marked raw contacts. Other contacts are not exported or uploaded. Android’s Contacts provider may aggregate matching records for display.

CSV exports contain the directory’s names, extensions and phone numbers. Anyone receiving an exported CSV can read these data. Source tokens and settings are not included.

Deleting a directory removes its cache and encrypted token, and its exported app-managed contacts if enabled (Contacts permission is required for cleanup). Clearing app data removes internal storage but cannot clean contacts already written to the system provider; use the in-app removal option first if you want to remove those contacts too.

## Español

OpenExt no tiene cuentas, publicidad, analítica ni servidores integrados. Guarda agendas, favoritos y ajustes en el almacenamiento privado de Android; los tokens se cifran con Android Keystore. Las copias de seguridad de la app están desactivadas.

Solo consulta las URLs HTTPS configuradas y las redirecciones permitidas. Las credenciales Bearer no se envían a otro origen. Las URLs pueden contener parámetros sensibles; no las compartas si incluyen secretos. Al llamar no se envían los números a un servidor de consulta.

El permiso de Contactos es opcional. Se utilizan únicamente los registros identificados como creados por la app y no se suben contactos a servidores. Android puede agregar registros equivalentes en la vista de Contactos.

Los CSV exportados contienen nombres y teléfonos que quien reciba el archivo podrá leer. No incluyen tokens ni ajustes de fuentes.

Eliminar una agenda retira su caché, token y contactos exportados de la app, si los tiene y se concede el permiso. Borrar los datos de la aplicación no puede retirar registros ya escritos en Contactos: utiliza primero la retirada desde la app si quieres eliminarlos también.
