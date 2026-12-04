# RegisterBook handoff / master prompt

You are continuing work in the existing `Mahicouragw/Register-book` repository. Preserve the current branch and the user's requirements below. Do not claim a deploy, device verification, or APK signing continuity unless actually performed and evidenced.

## User's acceptance criteria
- Every saved register line reliably plays the existing recorded sound `sounds/line-saved.wav`; manual/automatic page changes play the distinct recorded `sounds/page-turn.wav`.
- Add suitable typing, message-sent, and message-delivered effects. User prefers genuine recorded effects rather than synthesized sounds. Search for or request approved recorded assets; do not invent recordings or silently substitute synthesized tones.
- Support scheduled messages at a chosen time. A client timer is not adequate for delivery with the app closed: design a server-side queue/worker or clearly scope a truthful app-active-only feature. Keep RLS, recipient/conversation authorization, cancellation/edit rules, time zone behavior, retries, and duplicate prevention in mind.
- Auto-refresh must not unexpectedly rerender, steal focus, or disrupt TalkBack. Keep refresh safe and graceful; do not trade correctness for blind `renderAll()` calls.
- Investigate the Android Google OAuth return-to-app path. Explain project configuration and tested findings. The related game is a separate app; changes here cannot fix it.
- Improve code quality and add regression tests. Supply a concise master prompt/handoff that tells the next agent what changed and what remains.
- Existing product constraints: no plus/add-line button; writing proceeds without clicking it; 15 register lines per page; Previous/Next, page-number entry and jump; public deployment only when explicitly performed and verified; update APKs with the same signing key; never require all users to uninstall.

## Architecture and key files
- Static web app with `app.js` UI, `store.js` Supabase/demo data layer, `auth.js` Supabase authentication, `config.js`, `supabase/migrations.sql`, service worker `sw.js`, Capacitor Android app.
- Supabase project ref: `tmkpdvljhnlnvbckbnsc` (configured URL is in `config.js`). Never expose service-role secrets.
- Native package / scheme: `com.registerbook.community`; native redirect `com.registerbook.community://auth`; public HTTPS callback `auth-callback.html`; site URL in `config.js` points to GitHub Pages.
- OAuth currently uses PKCE, Capacitor Browser, callback bridge, `appUrlOpen`, cold-start `getLaunchUrl`, and resume/session watchers. Existing automated tests assert these behaviors but do not reproduce real Chrome/Android behavior. Provider redirect allowlists, Google OAuth callback URI, Android intent resolution, and warm/cold launch still require end-to-end device validation.
- Existing recorded WAVs are already in `sounds/`; service worker caches app assets. `app.js` audio helper calls `load()` when the editor receives focus; this is not proof that a browser has unlocked playback. Test actual save/page actions on Android Chrome and APK.
- `LINES_PER_PAGE` is 15. Chat send handlers and immediate store insert paths are in `app.js` and `store.js`; no scheduled-message persistence/delivery API was present when this task began.
- Tests: `npm test` (Node test runner, jsdom). SQL/RLS tests include `tests/schema.rls.test.js`.

## Work completed in this continuation
- In `app.js`, auto-refresh now prevents overlapping refreshes, avoids refresh while state is busy, skips while any non-body element is focused (not just text inputs), and rechecks idle/visibility/modal state before rerendering. This reduces accidental focus disruption but cannot reliably observe TalkBack's virtual cursor; device testing and possibly a safer targeted DOM update strategy remain necessary.
- No scheduled-message feature, additional audio assets, OAuth code changes, migration, deployment, or live Android verification has been completed in this continuation.

## Recommended next steps
1. Run `npm test`; add tests for auto-refresh overlap, focus guards, audio playback failure behavior, and scheduled queue semantics.
2. Audit `app.js` message composer input events and send-success paths. Obtain genuine recorded effect assets if required; coordinate deduplicated playback and include in `sw.js` precache.
3. Design schedule persistence plus a dependable server-side delivery mechanism. Check existing Supabase Edge Functions, cron/queue capabilities, and RLS before implementing; do not execute a live database migration without an explicit, understood deployment plan.
4. Review `auth.js`, `auth-callback.html`, manifest, Capacitor plugin versions, Supabase redirect allowlist and Google OAuth callback config. Add detailed diagnostics/tests; reproduce on Android device. Current evidence is source inspection and mocks only.
5. Produce a clear setup/troubleshooting guide for Firebase/Supabase as applicable, specifying exact console settings and noting what the repository cannot configure itself. Do not imply Firebase is the auth backend unless verified.
6. Report remaining constraints explicitly. Do not deploy or publish without user authorization and successful verification.
