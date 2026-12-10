# Architecture

- `Formats.kt`: pure CSV/vCard parsing, validation, normalization and CSV export. No network or provider dependency.
- `Models.kt`: immutable directory state and JSON serialization. Tokens are not serialized into the directory cache.
- `Network.kt`: bounded HTTPS transport, conditional download metadata and redirect rules.
- `SecretVault.kt`: AES-GCM encryption of optional source tokens using a device-bound Android Keystore key.
- `AgendaStore.kt`: persistence, active-directory isolation, favorites, source updates and synchronization orchestration. Network requests run outside the write lock; per-directory revisions reject outdated responses. A volatile map serves redirection lookups.
- `ManagedContacts.kt`: optional Contacts bridge. Ownership is stored on local raw contacts using a package-and-directory marker and extension source ID. Provider batches manage only those raw records.
- `Platform.kt`: Android call-redirection service, periodic WorkManager scheduling and language configuration.
- `AppViewModel.kt`, `MainActivity.kt`, `Screen.kt`: lifecycle-aware state, document picker/export, permission requests and localized Compose UI.

A successful import/refresh writes a complete snapshot before publishing it to the UI/lookup map. A valid header-only file deliberately clears a directory; invalid content does not. Contacts provider operations are separate transactions from local app storage. If a provider write partially fails, the directory remains marked as exported so its records can be retried or removed.

Multiple directories can export contacts, but exactly one active directory feeds call redirection. Switching active directories changes the lookup map without a network request. Unknown numbers are left unchanged. Contact names and destinations stay as supplied; only UI labels are translated.

## Runtime permissions

- Internet/network state: configured HTTPS sources and optional Wi-Fi restriction.
- Contacts read/write: requested only when the user explicitly manages exported Contacts.
- Call-redirection role: requested through Android’s RoleManager; the service is protected with `BIND_CALL_REDIRECTION_SERVICE`.

No direct-call permission or broad file-storage permission is needed. The phone icon opens `ACTION_DIAL` with the full destination, requiring the user’s action to place the call.
