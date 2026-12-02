Auris 1.0.5 — Cross-Device Library Sync & Security Hardening (Android 8.0 or newer).

- Deletes Now Sync Across Devices: Removing a title from your Library now syncs to every device signed into your account. A title deleted on one device no longer reappears from another device's stale offline edits, and re-adding a previously deleted title starts fresh instead of colliding with the old entry.
- Preview & Detail Navigation Cleanup: Backing out of an unsaved preview now clears its in-progress state completely, and playlist detail back navigation returns you to the Library instead of leaving you on the Music Home screen.
- Security Hardening: Media source traffic is now forced to HTTPS, downloaded responses are size-capped, external links open only from an allowlisted domain, and server-side row-level security on the sync backend was verified independently.

The authentication, navigation, and playback changes from previous releases remain included. Older debug previews (`com.auris.app.debug`) are a separate installation; local data is not automatically transferred between packages.

This remains a preview. Provider availability varies by network; backend authorization and broader playback/device checks remain separate from the regression checks.
