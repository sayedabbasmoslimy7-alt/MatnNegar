# Release validation checklist

This checklist is the release gate for the feature-completion branch.

- [ ] Unit tests pass on the exact release candidate commit.
- [ ] Debug APK assembles successfully.
- [ ] Legacy SharedPreferences migration is verified with documents, revisions, theme and editor settings.
- [ ] Backup export/import round-trip is verified; restore must never delete existing data.
- [ ] Persian RTL, embedded English LTR, code blocks, tables and tree structures are checked.
- [ ] Multi-stage selection, line numbers, go-to-line, find/replace and focus mode are checked.
- [ ] Every edit is committed to the private Room working copy and survives force-stop/restart without writing to the source file.
- [ ] Imported document source URI is retained; explicit Save updates only that URI, and Save As changes the tracked destination.
- [ ] No timed, lifecycle-triggered, navigation-triggered or exit-triggered write reaches an external destination.
- [ ] Failed destination writes preserve the working copy, dirty marker and Undo/Redo state.
- [ ] File open, UTF-8 export and Android share intents are checked.
- [ ] Install/upgrade and real-device smoke test are completed.
- [ ] No unresolved data-loss or crash issue remains.

A successful CI build is necessary but is not sufficient to call the app release-ready.
