# networks-audit-and-fixes

Session of 2026-12-02: audited `coreUtils/library/networks/` (`HttpClientProvider`,
`NetworkUtils`, `URLDomains`, `URLUtility`), fixed all identified bugs, and updated
`LogSanitizer` adoption facts.

## Objective

Audit the `coreUtils/library/networks/` package for bugs, resource leaks, and logic errors;
apply clean fixes preserving public contracts and 2-space conventions; verify compilation.

## What was done

- **Audited `coreUtils/library/networks/` and callers** (`DeviceInfoUtils`,
  `IntentLinkHelper`, `StylizedToastView`, `FileStorageUtility`).
- **Fixed `HttpClientProvider.java`**: synced `writeTimeout` with `finalReadTimeout` on
  customized clients, used `TimeUnit.SECONDS.toMillis`, added `@NonNull`.
- **Fixed `URLDomains.java`**: removed 4 duplicate TLDs (`.io`, `.co`, `.eu`, `.asia`) and
  `.com.uk`, added private constructor, and converted `TOP_LEVEL_DOMAINS` to an immutable
  `List<String>` (`299` unique entries).
- **Fixed `NetworkUtils.java`**: added `null` guards for `BaseApplication.getInstance()` and
  system services (`ConnectivityManager`, `WifiManager`, `TelephonyManager`); updated
  `isNetworkAvailable()` to check `NET_CAPABILITY_INTERNET` plus `TRANSPORT_ETHERNET` and
  `TRANSPORT_VPN`; switched `isInternetConnected()` to `HEAD` with `finally { disconnect(); }`;
  fixed `getMimeTypeFromUrl()` (`Locale.ROOT` + URI path fallback) and
  `extractUniqueDomains()` (`LinkedHashSet`, lowercase, skip null/empty); delegated
  `getOriginalUrlFromRedirectedUrl`, `isUrlAccessible`, and `normalizeUrl` to `URLUtility`.
- **Fixed `URLUtility.java`**:
  - Routed `getFileSizeFromURL_OkHttp()` through `HttpClientProvider` + `fetchFileSize()` to
    stop per-call `OkHttpClient` thread/pool leaks.
  - Fixed `fetchWebPageContent()`'s `|| htmlBody != null` loop bug by delegating to
    `fetchMobileWebPageContent()`; added URL validation, `response.body()` null guard, and
    `Thread.currentThread().interrupt()` restoration on `InterruptedException`.
  - Added 5s connect/read timeouts and `finally { disconnect(); }` across all
    `HttpURLConnection` calls (`openConnection`), switched `getFileSizeFromUrl()` to
    `getContentLengthLong()`, added `2xx` status checks and `405` `GET` fallbacks, and
    implemented multi-hop relative redirect resolution (`resolveRedirectChain`, excluding `201`
    and supporting `307`/`308`).
  - Fixed URL/domain parsing helpers (`isValidURL`, `isValidDomain`, `ensureHttps`,
    `normalizeUrl`, `removeQueryParams`, `addQueryParam`, `extractHostUrl`, `isHostOnly`,
    `isValidEmail`, `getFaviconUrl`, `getBaseDomain` with multi-part `URLDomains` suffixes,
    `removeWwwFromUrl`, `normalizeEncodedUrl` preserving ports, fragments, multi-value
    params, and `=` inside values).
  - Standardized 2-space indentation (0 tabs, 0 `/**` blocks), `androidx.annotation.*`, and
    `LogSanitizer.redactUrl(...)` in error logs.
- **Updated facts & verified**:
  - Updated `docs/memory/facts/conventions.md` and `docs/memory/facts/traps.md` for
    `LogSanitizer.redactUrl` adoption, and updated indentation counts after user commit
    `d8a688c` reformatted `AppDirsValidator.java` to tabs (`35 tab-led / 19 space-led`;
    `10/10` in `process/`).
  - `./gradlew :app:compileDebugJavaWithJavac --offline` → `BUILD SUCCESSFUL in 1s`.

## Decisions

- **Immutable `List<String>` for `URLDomains.TOP_LEVEL_DOMAINS`:** Prevents external array
  mutation while keeping enhanced-`for` compatibility with `URLUtility`.
- **Delegate `NetworkUtils` URL checks/normalization to `URLUtility`:** Removes duplicate
  `HttpURLConnection` and `normalizeUrl` implementations while preserving both classes'
  public APIs.
- **Route `URLUtility` / `NetworkUtils` URL error logs through `LogSanitizer.redactUrl`:**
  Prevents query tokens or credentials in URLs from leaking into logs.

## Verified facts

- `URLDomains.TOP_LEVEL_DOMAINS` contains `299` unique entries (`0` duplicates).
- `LogSanitizer.redactUrl` now has callers (`NetworkUtils` and `URLUtility`);
  `redactHeaders`, `redactMessage`, and `isSensitiveHeaderName` remain unused.
- Indentation across the 54 Java files as of 2026-12-02: **35 tab-led, 19 space-led**
  (`process/` is now **10 tab-led / 10 space-led** after `d8a688c`).

## Open items

Open items 1–9 carried forward in `docs/memory/INDEX.md` (with item 8 counts updated to
35 tab-led / 19 space-led).

## Commits

User commits observed during session: `d8a688c` (`AppDirsValidator` local `ThreadTask` +
tab reformat) and `7354924` (the `coreUtils/library/networks/` refactor + `LogSanitizer`
doc updates). This log entry and the `INDEX.md` / `conventions.md` updates are working-tree
changes.
