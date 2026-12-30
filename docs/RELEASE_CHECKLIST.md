# Release validation checklist

This checklist is the release gate for the feature-completion branch.

- [ ] Unit tests pass on the exact release candidate commit.
- [ ] Debug APK assembles successfully.
- [ ] Legacy SharedPreferences migration is verified with documents, revisions, theme and editor settings.
- [ ] Backup export/import round-trip is verified; restore must never delete existing data.
- [ ] Persian RTL, embedded English LTR, code blocks, tables and tree structures are checked.
- [ ] Multi-stage selection, line numbers, go-to-line, find/replace and focus mode are checked.
- [ ] File open, UTF-8 export and Android share intents are checked.
- [ ] Install/upgrade and real-device smoke test are completed.
- [ ] No unresolved data-loss or crash issue remains.

A successful CI build is necessary but is not sufficient to call the app release-ready.
