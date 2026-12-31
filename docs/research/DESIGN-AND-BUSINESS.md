# Design and commercial strategy

## Product north star
Help someone open Instagram to answer a message and leave when they meant to. A memorable mascot is a cue, not an excuse to overengineer. Users should see their count, remaining budget and why the guard intervened at a glance. The safest, least disruptive action should be prominent.

### Original experience
- **Today:** actual counts and remaining allowance, a quiet ring with per-app segments, optional Vesper beside progress. Surface permission/detector status only when useful, not fake live dashboards. No celebratory claims about unmeasured saved time.
- **Protection:** clear app/feed toggle, choose total count/per-app/time/session mode, one simple primary action, advanced options progressively disclosed. Avoid multiple overlapping rule modes that are difficult to reason about.
- **In-feed:** small movable overlay with count/limit, optional mascot, large text and accessible labels, edge snapping and safe margins. Show only on confirmed supported surface. No constant decorative animation. A collapse/hide and accessible return to settings.
- **Finish card:** simple progress, plain-language reason, intentional continue or leave depending on user-chosen rules, optional voluntary exception. Retain Tracery (forest/brass) and Nocturne (charcoal/silver), both already a direction. Keep solid contrast, restraint, type hierarchy and real feedback rather than visual gimmicks. Do not imitate proprietary screenshots.
- **History:** 7/30 completed days, meaningful totals and missing-data state, trend explanation with measurement caveat, optional explicit share. No guilt or punitive badges.
- **Settings:** permission system status, clear privacy explanation, local data controls, detector diagnostics, pause, restore safeguards; never bury disable/uninstall. Preserve consistent design tokens, motion guidelines and reusable components.

### Feature soundness
Use native Compose semantics and Android platform conventions; focus on reliable state recovery from permission refusal/open-settings/result, loading/empty/error, offline and unsupported versions. Test one-handed use and Android low-memory conditions. Competitor design lessons: clearly communicate feed-only value like ScrollGuard, gentle choices like Nudge/one sec, understandable usage history like StayFree/Curbox, and compact live count like NoReels. The appearance alone cannot make a correct detector.

## Money and launch
The strongest competitor Curbox and Nudge are free and open source. **Zero-ad core + better reliability + a distinct user experience** is a plausible starting point, not a revenue forecast. No personal usage/Accessibility event data for ad targeting, no hidden subscription, no charged privacy controls. Avoid a paywall on permission explanations, basic count, basic limit, export/delete or emergency disable.

1. Validate with a few consenting testers on supported Android devices. Collect only opted-in, redacted bug descriptions. Offer a feedback survey and public issue tracker; no spam or external contact without approval.
2. Open-source-compatible options: donation/supporter, optional theme pack, optional paid advanced local charts or schedule/personalization after evidence. First verify source license and distribution obligations. Don't claim a specific viable price without India store checks and small consented research.
3. Launch page: show actual screen recording of messaging remaining usable, an actual verified count session and actual diagnostics. Include exact supported versions and known limitations; state count is estimate, no battery savings claim absent benchmarks. No promise of cure, attention assessment or instant income.
4. Track activation and willingness to pay ethically; avoid new data collection by default. Revisit monetization only with genuine users and a measurable advantage over free alternatives.
