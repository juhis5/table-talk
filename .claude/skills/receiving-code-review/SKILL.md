---
name: receiving-code-review
description: Use when handling review feedback from CodeRabbit, a reviewer agent or a person, before changing code. Check each point against the code, then fix it or push back.
---

Review comments are claims to check against the code. The reviewer and you both answer to the owner.

1. **Read all of it first.** Items can depend on each other. If any item is unclear, ask about it before changing anything.
2. **Check each item** against this codebase: is it correct here, would it break something, is there a reason for the current code, does it hold on both iOS and Android, did the reviewer have the context?
3. **Decide each item:** fix it, push back with evidence (a test, the code, an ADR), or say what you would need to verify it.
4. **Fix in order:** blocking issues (breakage, security), then simple fixes, then larger ones. Test after each.

**YAGNI.** When a reviewer asks to build something out "properly", grep for callers first. If nothing uses it, propose deleting it.

**Owner decisions win.** If feedback conflicts with an ADR in `docs/adr/` or a decision the owner made, raise it with the owner instead of changing the code.

**Replies** say what changed, or why not, in one or two sentences, in the comment's own thread (see `docs/WRITING.md`). Correct feedback gets the fix, without praise or thanks.
