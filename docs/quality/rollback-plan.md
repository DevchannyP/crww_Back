# Rollback Plan

Recent commits:
- f261de7 `fix(tts): prevent import-time crash by ensuring log dir`
- b49f557 `fix(tts): exit fast on help to avoid port bind and timeouts`
- 32af7d8 `test(smoke): pin key frontend routes and CLI help exits`
- (docs) architecture mapping/structure/api contracts

How to revert:
- TTS help/log fixes: `git revert b49f557 f261de7` (restores prior behavior: help may bind ports, logs may fail if dir missing).
- Smoke tests: `git revert 32af7d8` (removes route/CLI smoke pytest).
- Docs only: revert respective doc commits (no runtime impact).

Impact of rollback:
- Reverting TTS commits reintroduces import-time crash risk (missing logs dir) and help timeout/port conflicts.
- Reverting smoke tests reduces regression coverage but no runtime change.
- Reverting docs loses architecture/quality traceability only.
