# TubeFlow Sync — design draft

## Goal
One Google account, shared group tree and channel membership across Firefox, Chrome and Android TV. No external hosting initially.

## Existing code
Firefox 1.0 stores groups, channels, videos, watched, playlists and dismissed in browser.storage.local under tubeflow. Groups have id, name, icon, parent. Channel membership uses group IDs.
SmartTube GDriveBackupManager archives app directories; restore deletes existing local directories. Do not reuse full backup/restore for sync. GDriveBackupWorker is single-writer backup scheduling, not bidirectional sync.

## Authentication
Register our own Google Cloud OAuth project and appropriate browser and TV clients. Enable Drive API. Test drive.appdata scope with all clients of the same project and same Google account; confirm cross-client visibility. Do not reuse upstream OAuth credentials. Browser and TV use platform-appropriate authorization flows. Never store Google passwords, OAuth tokens or API keys in the shared data.

## First milestone
Versioned portable JSON for group IDs, names, icons, parent IDs, explicit ordering and canonical YouTube channel IDs with group memberships. Import validates all records and parent cycles before applying. Preserve empty groups, reject ambiguous channel identifiers and report skipped entries. Never overwrite SmartTube settings. Keep original browser backup untouched.
Use local cache and a manual sync prototype before automatic sync. Test on a dedicated test account.

## Conflict handling
Prefer immutable uniquely identified operations (create, rename, move, membership add/remove, delete), with device ID, operation ID and deterministic ordering; merge independent operations, retain deletion markers, validate cycles after merge, surface conflicts rather than silently lose data. No blind replacement of a shared JSON snapshot. Test concurrent edits, offline reconnect, deletion, account switching and interrupted uploads before enabling automatic sync.
 
## Scope
Groups first. Watched history and filters later, respecting YouTube data policies. Existing recommendations, playback and SponsorBlock are not changed by this work.
 
## Status
Design only. OAuth project and cross-client authorization not yet configured or tested; no cloud writes or sync worker enabled.
