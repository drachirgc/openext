# OpenExt

**Short codes. Real connections.** An independent, offline-first Android extension dialer.

[Español](README.es.md) · [Contributing](CONTRIBUTING.md) · [Privacy](PRIVACY.md) · [Security](SECURITY.md)

OpenExt imports a directory from a file or an HTTPS URL, then resolves short extensions to full telephone numbers when you dial from your usual Android phone app. No account, vendor API, analytics or built-in cloud service is required.

## Features

- English and Spanish UI, following the device language by default, with an in-app language selector.
- UTF-8 CSV and vCard file import using Android’s document picker; no broad storage permission.
- HTTPS sources, optional encrypted Bearer tokens, ETag / Last-Modified conditional downloads, and optional Wi-Fi-only refresh.
- Preview and validation before import. Invalid rows and conflicting extensions block the import instead of silently losing contacts.
- Multiple directories with **one active directory** for call redirection. The same extension may exist in separate directories without being merged.
- Search by name, extension or phone; persistent per-directory favorites; CSV export.
- Local lookup while calling. Downloaded rules work without Internet; calls still require SIM/carrier voice service.
- Optional export to Android Contacts, named `3000 · Reception`, storing the **full phone number**. Repeated synchronization updates app-managed records, with cleanup scoped to the app’s own raw contacts.
- Manual refresh, configurable automatic refresh (15 min, 1 h, 6 h, 12 h, 24 h, or manual only), last-check timestamps and per-directory errors.
- Built-in redirection status and a rule checker that does not place calls.
- Light and dark themes. MIT-licensed source and a GitHub Actions build workflow.

## Quick start

1. Install the debug APK or build the project in Android Studio. Android **10 (API 29) or newer** is required.
2. Add a directory, give it a name, and choose a file or an HTTPS source.
3. Review the preview and confirm the import. Select the directory you want active.
4. Tap **Activate in Android** and grant the call-redirection role to OpenExt.
5. Dial a known short extension in the usual phone app. Unknown numbers are left unchanged.

The call icon in the OpenExt directory opens the system dialer with the full destination, so you can also use the directory without granting redirection. It does not place a call without your action.

In directory settings, enable optional export to device Contacts. To remove an export, use **Remove app-managed contacts**. Deleting a directory also removes its exported records, requiring Contacts permission if necessary. Personal contacts are not deleted.

## CSV format

```csv
name,extension,phone
Reception,3000,+12025550123
"Office, North",0301,+12025550124
```

[Download an example](examples/team.csv).

- Three columns and a header are required. Accepted headers include `name,extension,phone` and `nombre,extension,telefono`; column order may vary.
- Standard comma-separated quoting, escaped quotes, quoted multiline names, CRLF and UTF-8 BOM are supported. A semicolon-separated header is also recognized.
- Extensions are text, **1–8 ASCII digits**; `0301` stays `0301`.
- Destination phones have **5–15 digits**, optionally prefixed with `+`. Spaces, hyphens and parentheses are normalized. Dialing scripts, USSD and pause sequences are not supported.
- Blank names, malformed fields and one extension pointing to different destinations are errors. Repeated extensions with the same destination are deduplicated and reported.
- A valid, header-only CSV explicitly represents an empty directory; replacing or refreshing with it removes old rules. An empty body, HTML page or invalid file never replaces a good directory.
- The download/import size limit is **2 MB**. Export is UTF-8 CSV and contains contacts only, never URL tokens or source settings.

For online imports, supply a **direct download URL**, not an HTML sharing page. A file source is a snapshot: to update it, import the file again using **Replace this directory**.

## vCard format

UTF-8 vCard 3.0/4.0 with one distinct telephone number per card is supported:

```text
BEGIN:VCARD
VERSION:3.0
FN:Reception
X-OPENEXT-EXTENSION:3000
TEL;TYPE=WORK:+12025550123
END:VCARD
```

[Example](examples/team.vcf). Alternatively, put the extension in the display name, such as `3000 · Reception`. Folded lines and basic escaped values are supported. Quoted-printable / base64 fields, ambiguous multi-phone cards and cards without an extension require correction.

## Refresh behavior

Android WorkManager checks for due online directories approximately every 15 minutes. Each directory’s chosen interval and Wi-Fi preference are then applied. **These are not exact timers:** Android battery management, Doze, connectivity and force-stop affect scheduling. Force-stopping the app prevents scheduled work until it is opened again.

Valid refreshes replace the directory atomically, removing deleted rules and updating exported app contacts if enabled. Failed or invalid downloads retain the last valid directory. A `304 Not Modified` retains entries and updates the check timestamp. Deleting a directory or replacing its settings invalidates older in-flight downloads.

Favorites are scoped to a directory and survive number changes while their extension remains present.

## Build and test

Requirements: JDK **21**, Android SDK **36.1**, Build Tools **36.0.0**, Internet access for dependencies. Gradle wrapper **9.3.1**, Android Gradle Plugin **9.1.1**; Kotlin / Compose configuration is in `app/build.gradle.kts`.

```sh
chmod +x gradlew
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The APK is at `app/build/outputs/apk/debug/app-debug.apk`. Tests cover parsing, invalid updates, conditional requests, directory isolation, favorites, offline lookup, deletion races, Contacts ownership and localized UI rendering.

The debug variant is `org.openext.app.debug`; release uses `org.openext.app`. Debug builds use a local development signing key and are not an official production release. Configure your own private release signing outside the repository. No signing keys, server keys or service credentials are included.

See [architecture](docs/ARCHITECTURE.md), [manual device checks](docs/TESTING.md) and [contribution guidance](CONTRIBUTING.md). The CI workflow builds and uploads the debug APK; it does not publish to Google Play.

## Limitations

- This is an **Android** app using `CallRedirectionService`, not an iOS implementation or a SIP softphone.
- The user must grant the redirection role. Some devices, dialers, managed profiles or carrier configurations may behave differently. Validate a real call on the target device before deployment.
- Android Telecom excludes emergency calls from the redirection service. OpenExt does not replace the emergency dialer.
- Contacts export requires optional read/write permission. Android can aggregate equivalent contacts in its UI; OpenExt changes only raw records it owns.
- No built-in directory server or authentication endpoint. Source access is limited to URLs you explicitly configure. HTTPS tokens are encrypted using Android Keystore and never included in CSV exports.

## License

[MIT](LICENSE). Third-party libraries retain their own licenses; see [notices](THIRD_PARTY_NOTICES.md).

## Screenshots

Rendered with fictitious directory data.

<p><img src="docs/screenshots/openext-es-light.png" width="240" alt="Español · claro"/> <img src="docs/screenshots/openext-en-dark.png" width="240" alt="English · dark"/></p>
