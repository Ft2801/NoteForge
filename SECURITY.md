# Security Policy

## Supported Versions

| Version | Supported |
| ------- | --------- |
| 1.0.x   | Yes       |

## Reporting a Vulnerability

If you discover a security vulnerability in NoteForge, please report it via GitHub Security Advisories or by contacting the maintainers directly.

## Security Architecture

- **Zero Invasive Permissions**: NoteForge does not request overlay or accessibility permissions.
- **No Telemetry or Network Calls**: The application contains no tracking SDKs, analytics, or advertising libraries. It operates entirely offline.
- **Sandboxed Storage**: Note files are stored within the application's private internal storage directory (`context.filesDir/notes_storage/`), protected by Android Linux user sandbox isolation.
- **Storage Access Framework (SAF)**: Exporting to external storage is mediated through the system document picker with explicit user consent per operation.
