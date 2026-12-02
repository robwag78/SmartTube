# Selective TV port — browser 1.0.20 (2026-12-02)
Source: uploaded TubeFlow-Shared-1.0.20.zip, README.md, core/content.js, welcome.js and tests. Preserve native SmartTube UI, playback, recommendations and remote navigation. Browser manages; TV discovers and watches.

## Priorities
- P1: nested groups, deduplicated unread counts including descendants, bounded prefetch with explicit stale/loading state; no fake zero during loading.
- P1: Deck ordering by local 90-day video-days, pinned groups first, hidden groups optional, fallback existing order without history; refresh ordering at app startup rather than while navigating.
- P1: Gem Finder profiles hidden/rising/expert/international/surprise, topic/group selection, optional strict DE/EN metadata filter; existing browser profiles are search filters, not measured growth scores. API key and quota handling required; no assumed API permission to calculate derived metrics. Keep advanced configuration in browser where possible.
- P2: Content Cleaner (hide video/channel without unsubscribing), feedback actions in native context menus, forgotten favorites from personal Insights, actionable empty states and optional onboarding.
- P3: Channel Check summaries; keep mass management, Takeout imports, analytics tables, drag/drop, API configuration primarily in browser.

## Sync and compatibility
Browser exportGroup produces tubeflow-groups-v1 with groups and channels in tubeflow-gruppen.json; current TV filename routing only accepts tubeflow-backup*.json. Add explicit support for group exports and validate actual schema; test canonical IDs, handles, empty groups, duplicate imports and ancestor membership. Do not copy OAuth/API keys or whole browser history into group sync. Profile attribution in browser is based on visible avatar, not verified account identity. Google Drive sync still unimplemented.

## Test gate
No major UI changes before first physical TV test. Browser tests are logic/static checks, not live browser evidence. TV port items are proposals, not implemented features. Verify package, sign with persistent key, test original playback and import before expanding.
