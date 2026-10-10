# Contributing to NoteForge

Thank you for your interest in contributing to NoteForge. This document outlines the process for submitting contributions and the standards expected for code quality.

## Core Project Guidelines

1. **Zero Invasive Permissions**: NoteForge strictly avoids `SYSTEM_ALERT_WINDOW` (floating overlays) and `BIND_ACCESSIBILITY_SERVICE` (accessibility keyloggers). Pull requests introducing these permissions will be rejected.
2. **Text Readability and Anti-Overflow**: All UI elements must adhere to Material 3 type scales with readable font sizes and safe margins (`ellipsize="end"`, `maxLines`). Layouts must never clip or overflow boundaries.
3. **Local-First I/O Performance**: Large text content must reside in the private filesystem. All disk I/O operations must run asynchronously on background coroutines (`Dispatchers.IO`).

## Getting Started

1. Fork the repository
2. Clone your fork locally: `git clone https://github.com/your-username/NoteForge.git`
3. Create a feature branch: `git checkout -b feature/your-feature-name`
4. Implement your changes following `.editorconfig` conventions
5. Build and verify locally:
   ```bash
   ./gradlew assembleDebug
   ```
6. Submit a Pull Request with a clear description of the problem and solution
