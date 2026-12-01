# media-class-audits

Session of 2026-12-01 → 12-02, continuing `2026-12-01-views-audit-and-memory-refresh.md`
(same conversation, calendar day rolled over): a class-by-class audit of
`coreUtils/library/media/`, with the fixes applied after approval.

## Objective

Audit each class in `coreUtils/library/media/` for logic correctness, bugs, improvements and
memory leaks; explain the findings in plain language; fix only what the user approves.

## What was done

### `MP4FileUtility` — audited, then fixed

- Read the class, then unzipped the **mp4parser `isoparser-1.1.22` sources jar** out of the
  Gradle cache to establish what the library actually does with memory, rather than guess.
- **Memory: no leak.** Every stream and every `FileDataSourceImpl` is in try-with-resources
  on all paths; the `Movie` graph is method-local. The caveat worth knowing: mp4parser
  **memory-maps** chunks (`FileChannel.map`) and caches the `MappedByteBuffer`s in
  `SoftReference`s inside `Movie` — released only by GC, never explicitly. Single calls are
  fine; a tight loop over thousands of large files would pile up native mappings until a GC
  fires. Not a leak — a batch-loop caveat.
- **Bugs:** the swap deleted `outputFile` *before* renaming the temp over it (and the temp
  lands in `java.io.tmpdir` when the output has no parent, so the rename always fails on
  Android → caller's file gone); expensive validation ran *after* the swap and deleted the
  final file on failure, destroying the in-place case; the `finally` deleted the temp
  unconditionally; `isMp4Seekable`'s box walk required the whole box inside a 64 KB window,
  so a multi-MB `moov` was reported "not seekable"; 7 early returns were silent; the 12-byte
  read trusted one `fis.read`.
- **Fixed** in five steps: non-destructive atomic swap (`Files.move(…, REPLACE_EXISTING,
  ATOMIC_MOVE)` with a plain-replace fallback, **no pre-delete**); validation reordered onto
  the temp file *before* the swap and the final `delete()` removed entirely; canonical
  same-file plus null/`isFile`/no-parent/directory guards; `hasMoovBeforeMdat` box walk that
  needs only the 8-byte header in the window and uses "moov before mdat" instead of an
  arbitrary offset, handling `size == 0`, `size == 1` (64-bit) and ≥2³¹ unsigned; a reason
  logged on every `false` return (`warning` for resource problems, `debug` for expected
  "not an MP4"), a shared looped `readFileHead`, and a truncated temp prefix.

### `Vid2AudioConverter` — audited, then fixed

- Read the class **and `ThreadTask` end to end** first — most findings were about the
  contract between the two.
- **Memory: no leak.** `MediaExtractor`, `MediaMuxer` and the `FileOutputStream` are released
  in `finally` on every path, and `ThreadTask.releaseCallbacks()` nulls the callbacks holding
  the `ConversionListener` on every terminal path. The 4 MB buffer was method-local.
  Two caveats live **outside** this class: `ThreadTask` catches `Exception`, not `Throwable`
  (see open items), and its static `SHARED_EXECUTOR` keeps ≥2 threads for the process
  lifetime by design.
- **Bugs:** progress accumulated *audio* bytes against the *whole video*'s length, so the bar
  crawled to ~10% then jumped to done; identical input/output paths truncated the source
  while the extractor was still reading it; cancellation stopped working from the second call
  on, because the loop polled the `conversionTask` *field* — which by then pointed at the
  newest run — and the field was not `volatile`; unguarded `release()` calls in `finally`
  could mask the real error; the partial file was deleted while the muxer still held it open;
  `extractor.advance()`'s return was ignored; `onFailure` could receive `null` or a
  `java.io.IOException: …`-style string.
- **Fixed:** time-based progress from `getSampleTime()` against `KEY_DURATION`, clamped to
  100 plus a final 100; canonical-path input/output guard; single-flight (cancel the previous
  run first) + `volatile` field + a per-run `AtomicReference` set before `start()`; guarded
  `releaseQuietly`/`closeQuietly`; a `success` flag with release-then-delete ordering in
  `finally`; `if (!extractor.advance()) break;`; a message-preserving `wrap()`/`describe()`;
  buffer sized from `KEY_MAX_INPUT_SIZE` with a 1 MB floor; a `SAMPLE_FLAG_ENCRYPTED` check;
  a destroyed-`LifecycleOwner` refused up front via `ThreadTask.executeOnMainThread`.
- Two additions beyond the agreed list, both to keep the cancellation fix honest: an
  `extractionLock` (cancelling is asynchronous, so run #2 could otherwise start while run #1
  was still in its `finally` on the same output path — and would then have its fresh file
  deleted by run #1), and a pre-flight cancel check before the output is opened (so a run
  cancelled while waiting cannot truncate a file the previous run finished).

### Verification

- `./gradlew :app:compileDebugJavaWithJavac --offline` → **BUILD SUCCESSFUL** after each
  change (the `verify` skill).
- Standalone `javac` copies in `/tmp/opencode/` for the parts that need no Android: the
  `MP4FileUtility` box walk **10/10** (huge `moov`, 64-bit extended size, 2 GB `mdat`
  overflow, garbage, truncated header), and `progressAt`/`wrap`/`describe` plus the
  own-task-reference reasoning **20/20** (including a case pinning the *old* `onFailure`
  string as the behaviour that was replaced).
- `.opencode/skills/verify/SKILL.md` was still telling sessions "the build is expected to
  fail" with a table of error categories that are all closed — rewritten to say green is the
  expected result and to point at `facts/build.md`.

### Method

No audit skill and no subagents: read the file, read its collaborator, then **check claims
against real source** — the Android SDK sources on disk (`MediaMuxer.release()` stops a
started muxer itself, `MediaFormat.getLong(key, default)` exists, `readSampleData`'s
too-small-buffer case is undocumented) and the mp4parser sources jar. Callers grepped in this
repo **and** the sibling: both classes have **zero callers**, so every finding is latent.
One skill used: `verify`.

## Decisions

- **Validate before the swap, never after.** A validation failure after the swap could only
  be answered by deleting the caller's file; moving it before the swap makes the failure
  free.
- **`Files.move` with `ATOMIC_MOVE`, no pre-delete.** Replaces the delete-then-rename pair
  that was the file-loss bug. minSdk 30, so it is available; a plain replace is the fallback
  for filesystems that refuse atomic moves.
- **Single-flight plus a lock, not just a `volatile` field.** The field fixes *which* task the
  loop polls; the lock fixes the window where a cancelled run's cleanup overlaps its
  replacement. Both were needed — the lock alone would still poll the wrong task.
- **Progress from presentation time, not bytes.** Byte counts are only meaningful for
  audio-only inputs; presentation time works for every supported MIME type.
- **Refuse to start on an already-`DESTROYED` `LifecycleOwner`** rather than run unobserved:
  such an owner has passed `onDestroy`, so nothing would ever cancel the task.
- **Javadoc and comments were added to both classes and then stripped by the user** in the
  commits that followed. The tree is back to 0 `/**` blocks; `conventions.md` now records the
  strip as evidence, not just the count.

## Verified facts

Things measured this session that now live in `facts/`:

- **`LoggerUtils`' overloads are not uniform** — this corrected a false statement in
  `conventions.md`. `error` has `(String)`, `(Throwable)`, `(String, Throwable)`; `warning`
  has `(String)` and `(String, Throwable)` but **no `(Throwable)`**; `debug`, `info` and
  `verbose` have `(String)`, `(Throwable)` and a **`(String, String)`** `(methodName, message)`
  pair that concatenates — **not** `(String, Throwable)`. So `logger.debug("m", error)` does not
  compile while `logger.error("m", error)` does.
- `LoggerUtils.from(getClass())`: **4 occurrences** (was 5 — `Vid2AudioConverter` moved to the
  static form); `LoggerUtils.from(X.class)`: **18**.
- Indentation with an explicit rule — *classify by the first indented line of each file* — is
  **34 tab-led / 20 space-led** as of 2026-12-02 (was recorded 33/21 as of 2026-12-01;
  `MP4FileUtility` went space-led → tab-led in commit `a7e33a1`).
- **0 of 54 files contain a `/**` block** as of 2026-12-02 — still true after this session
  added some, because they were stripped again.
- `MediaFormat.getLong(String, long)` and `getInteger(String, int)` both exist, so no
  `containsKey` guard is needed. `MediaExtractor.SAMPLE_FLAG_ENCRYPTED` is `2`.
- `MediaMuxer.release()` calls `stop()` itself when the muxer is `STARTED` (SDK source), so a
  missing explicit `stop()` in a cleanup path is not a bug — but an explicit `stop()` in the
  `try` is what turns "nothing was written" into a failure instead of a success.
- Counts as of 2026-12-02: 54 Java, 0 `.kt`, 46 files with `public final class`, 0 `/**`
  blocks, 34 tab-led / 20 space-led.

## Open items

Recorded in `docs/memory/INDEX.md` where the list is canonical, rather than duplicated:

1. **`ThreadTask` catches `Exception`, not `Throwable`.** If the background work dies with an
   `Error` (an OOM, say), `onFailure` is never delivered **and** the listener stays
   referenced — until `onDestroy` fires `cancel()`, or forever if the owner was `null`. Found
   while auditing `Vid2AudioConverter`; the fix belongs in `process/ThreadTask.java`, which
   no audit has covered yet.
2. **`audio/flac`, `audio/ac3` and `audio/eac3` are unsupported** by `Vid2AudioConverter` and
   fall through to the MIME error. The message is clear, so this is a feature gap rather than
   a defect — noted, not fixed.

Plus the rest of the list in `docs/memory/INDEX.md`.

## Commits

None by the agent. User commits observed, newest first: `6f5f687` and `bd21b65`
(`Vid2AudioConverter` — the second also stripped the comments and re-wrapped lines),
`a7e33a1` (`MP4FileUtility` + `verify` skill; the class was reformatted to tabs and its
comments stripped), `30350d1` (the memory refresh). The memory edits from this entry are
working-tree changes.
