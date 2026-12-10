# Security

Do not include real directory URLs, phone books, passwords, tokens or signing keys in public issues. Report vulnerabilities privately to the repository maintainer using GitHub private vulnerability reporting if enabled. No public security contact is configured in this template; the owner should configure one when publishing.

Important boundaries:

- HTTPS-only downloads, no URL userinfo, at most five redirects, no cross-origin Bearer forwarding.
- Two-megabyte input limit; no HTML imports; conflicts and invalid rows block replacement.
- One directory’s extensions never merge with another directory’s rules.
- Cached lookups are independent of network requests; deletion invalidates pending downloads.
- Contacts cleanup is constrained to app-owned **raw contact** IDs/ownership markers, never aggregated personal-contact IDs.
- Tokens use Android Keystore. They are intentionally absent from exports and logs.

This is not a trusted directory service or a server-side authorization system. The source owner controls the numbers downloaded. Users must trust their configured source. Treat CSV files as data, and use your spreadsheet’s safe import/text-column options when editing externally (especially for leading-zero extensions).

Before distributing production APKs, configure private signing and validate real carrier calls, permissions and Contacts behavior on supported devices. Do not publish private signing keys.
