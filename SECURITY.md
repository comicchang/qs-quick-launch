# Security Policy

## Reporting a Vulnerability

If you discover a security issue (e.g., unsafe `PendingIntent` mutability or unintended lockscreen bypass), please report privately to the maintainers.

## Scope & Safety Boundaries

- Always use `PendingIntent.FLAG_IMMUTABLE` when launching activities from `TileService`.
- Lockscreen capture strictly uses `android.media.action.STILL_IMAGE_CAMERA_SECURE` so locked gallery access remains protected by the system camera.
- Never commit signing keystores (`*.jks`, `*.keystore`) or `.envs/` config files.
