# Opt-in, deferred crash and error reports with Sentry

Hard requirement 1 now reads: the app works with no internet; optional, opt-in crash and error
reports are sent later, when the phone is back online. Reports go to Sentry, which the owner
already uses. They never contain audio, voice-derived data or personal data, and nothing is sent
without the user's consent. Core code reports through a `Diagnostics` port, so core modules don't
depend on the Sentry SDK. Owner decision F5, 2026-11-29. Design: `docs/research/HARNESS.md` §10.

## Consequences

- The Sentry SDKs attach a persistent installation ID by default. The integration strips it
  before sending, and a test checks that no event carries it.
- Turning reports off deletes reports already queued on the phone, so nothing collected before
  the opt-out is sent after the phone reconnects. A test covers this too.
