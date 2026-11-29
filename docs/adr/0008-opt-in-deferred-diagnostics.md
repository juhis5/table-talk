# Opt-in, deferred crash and error reports with Sentry

Hard requirement 1 now reads: the app works with no internet; optional, opt-in crash and error
reports are sent later, when the phone is back online. Reports go to Sentry, which the owner
already uses. They never contain audio, voice-derived data or personal data, and nothing is sent
without the user's consent. Core code reports through a `Diagnostics` port, so core modules don't
depend on the Sentry SDK. Owner decision F5, 2026-11-29. Design: `docs/research/HARNESS.md` §10.
