# Product parity roadmap

Status codes: **P3** = public Preview 3 source (device had earlier user feedback; newer acceptance not complete); **A** = local candidate A (not a published APK; includes v2 and completed-day history); **GAP** = missing, disconnected, or not verified. Don't present candidates as shipped.

## Source-grounded inventory

| Capability | ReelGuard status / evidence | Strongest comparison | Priority |
|--|--|--|--|
| Android core tracking | P3 per-app target packages and scroll heuristic; A finite diagnostic reason codes; actual counts are estimates | NoReels, Curbox | P0 |
| Selective feed, not entire app | **GAP:** `ReelTrackerAccessibilityService.onAccessibilityEvent` handles target `TYPE_WINDOW_STATE_CHANGED` by starting tracking before positive feed evidence. If overlay permission is denied and cooldown is active, it can perform Home on entry. Generic `ViewPager` in `ReelScrollGate.isPager` is not enough to identify a reel. | AwayDoomscrollin', NoReels, ScrollGuard | P0 |
| Comment/back and duplicate handling | P3 guard and A reason codes. A host tests exercise source key, movement, navigation guard and duplicate delay. Actual third-party screen transitions not proven. | Mindful Guard, AwayDoomscrollin' | P0 |
| Overlay, Vesper, counters | P3 two themes and draggable/edge-snapping counter, state-dependent mascot, cooldown UI and toggle. Test visibility in real feed only. | NoReels ring, Curbox counter | P0 polish |
| Per-app allowances | Real `GuardScreens.LimitsPage` edits counts/switches; repo stores per-app. | NoReels/Curbox | P0 |
| Shared daily budget | `ReelRepository.globalLimit` exists, but current live `GuardScreens.LimitsPage` exposes only per-app; total on dashboard is sum of enabled app budgets, not an enforced shared cap. **GAP.** | NoReels/Curbox | P1 |
| Time and per-session budgets | Session records exist; no demonstrated feed-time limit mode. Actual dwell requires positive feed start/end and monotonic duration, not package-open duration. | Scrolless, NoReels, Mindful Guard | P1 |
| Hard limit / voluntary pause / finish session | Existing cooldown choices 5/10/15/30 min, biometric optional override. No verified choose-intent pass and scheduled expiry in active UI. Earlier standalone policy prototype is not integrated. | Nudge, one sec | P1 |
| History & streak | P3 daily count + 7/30 history; A completed-day summary distinguishes unknown missing days; verify existing legacy chart where missing keys currently render zero. Dashboard streak and widget exist. | NoReels, StayFree, Curbox | P1 |
| Insight and transparency | `ScrollDiagnosticsPanel` in legacy `SettingsScreen.kt` is not reached by `MainActivity`, which calls `GuardScaffold` in `GuardScreens.kt`; actual `SettingsPage` lacks it. Collector alone is insufficient. | NoReels detector status | P0 |
| Local data control | Active settings CSV action and destructive reset confirmation; A manifest disables backup, but verify merged manifest selected dependencies/actual exports before claim. | Nudge, Curbox, NoReels | P0 |
| No Internet/privacy | A source manifest lacks INTERNET, no network permission proof until merged binary inspected; don't promise no telemetry based solely on source. | Curbox/Nudge/NoReels | P0 |
| Study scheduling and focus | No verified native focus/Pomodoro scheduler in real flow. | Curbox, ScreenZen | P2 |
| Website blocker / full app suite | Not core; not planned for initial scope. Browser blocking and anti-removal are distinct systems with permissions and product-policy implications. | Curbox broad suite | P3 only after demand |
| Accessibility, devices and policy | Preview3 target35, compile36, min24; Play current new submissions require target36. Permission disclosure exists in onboarding but affirmative separate consent needs verification. | Google Play requirements | P0-release |
| Distribution and updates | APK prerelease exists. Native candidate unshipped; no Google Play listing, measured retention or verified pricing. | Competitors have store distribution | P0-release |

## Delivery sequence

### P0 — a reliable reel guard (first release gate)
1. Build the exact known candidate A, run unit tests, lint, assemble debug and verify signature/package; install only on consented test device with distinct review app ID.
2. Decouple foreground-app presence from feed admission. No Home action on app-entry solely because of old cooldown. Only count positively identified feed transitions; unknown/unsupported layouts should fail open, hide counter/protection, expose reason. Structural resource/class/bounds signals only; no message or caption text storage. Require valid active-window/package before any intervention and invalidate stale inference on window/panel/foreground changes. Preserve intentional messaging/search/long-video use.
3. Route bounded diagnostics into **actual** Guard settings. Start/stop/clear, expiry cap, aggregate accepted/duplicate/comment/unknown reason codes; show detector and permission state; no logs of IDs, conversation content, screenshot, or raw accessibility nodes.
4. Verify no persistent overlay job, polling, wake locks/FGS outside confirmed supported content. No surprise enforcement if overlay unavailable: explain limited protection and offer settings at user's request. Count-only degradation must be explicit.
5. Proper onboarding/resume tests, Play target36 migration and accessibility consent/revocation. A signed APK is not release certification. Apply approved Android update requirements without disabling security controls.

### P1 — match the direct competitors
- Count mode (global total OR per-app), time mode and separate session limits; make semantics clear. A shared budget is one combined ledger, not sum of per-app settings. Decide how mid-day changes affect budget; no historical rewrite.
- Intentional one-off passes: choose 5/10/15 minutes or a limited number of additional reels, choose reason from optional local chips; visible expiry; cancel now; no auto-pause renewal or background poll. Deny wrong-app pass, preserve after process restart and clock change with documented behavior; accessible emergency exit.
- Feed-only end-of-session card: clear reason/used/remaining, actions to leave, extend within chosen rules, view current day, and safely return. No manipulative copy, medical promises or coercive lockouts.
- Complete-day local reports: 7/30 days, per-app split, missing data explicitly unknown, meaningful trend and session duration, optional on-device CSV/JSON with exact preview and confirmed share. Keep raw app-specific evidence local and delete/export by explicit action.
- Onboarding lets user choose one real target, make a first test, explain estimated counting, optional overlay and usage permissions, how to turn protection off; useful UI even if permission missing.

### P2 — differentiate, not feature bloat
- Selected-app study/bedtime schedules with overnight weekday logic, temporary focus sessions and limited shortcuts to healthy alternatives; no anti-uninstall or permission bypass.
- A compact Vesper coach: calm → nearing limit → reached → paused; purposeful Vesper summary and numeric-only mode. Human-control interactions; no idle animations affecting battery.
- Optional aggregated insight: interruptions that actually prompted leaving, sessions ended intentionally, and estimates of feed minutes; label unknown evidence; do not invent time-saved or attention-span measures.
- Friends/accountability only as optional explicit sharing of summary, never contacts or raw usage upload. Consider widget improvements after native validation.
- English first, then Telugu/Hindi after real translation, large text and RTL tests. Focus on Android 8–16 compatible behavior, especially low memory.

### P3 — only after genuine demand
Browser extension, cross-device sync, general website blocker, broader analytics, other app ecosystems. Preserve the lightweight/privacy position; every additional capability needs a permission/data/battery threat model. No copying paid unlocks or restrictions, anti-uninstall tricks, account surveillance, or security bypass.

Each issue should contain a reproducible failing test first, a minimal implementation, an accessibility/privacy check and device acceptance. Land separate PRs only with owner approval. No feature count is success without reliability.
