# Changelog

All notable changes to this project will be documented in this file.

The format is based on Keep a Changelog, and this project adheres to Semantic Versioning.

## [1.0.0] - 2026-10-10

### Added
- Direct filesystem storage architecture for notes to bypass Android SQLite 2MB CursorWindow limit.
- Indexed SQLite database for fast full-text search, tag filtering, and metadata queries.
- Material Design 3 interface with dark color palette and responsive type scale.
- Note card list with single 3-dots overflow menu, line wrapping, and dynamic width allocation.
- Synchronized line number gutter for code and long-form writing.
- Developer text tools strip: case conversion, line sort (A-Z, Z-A), deduplication, and document inspector.
- In-editor search and replace bar with real-time match counter and navigation controls.
- Multi-format export engine supporting PDF (A4 paginated), Markdown (YAML frontmatter), standalone HTML, plain text, and 20+ programming language extensions.
- Storage Access Framework (SAF) integration for file import and export.
- Massive benchmark generator (3500 blocks) to test system resilience against OOM and ANR.
- Strict zero-permission policy: no SYSTEM_ALERT_WINDOW and no BIND_ACCESSIBILITY_SERVICE.
