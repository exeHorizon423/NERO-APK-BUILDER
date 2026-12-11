# NERO APK BUILDER

**Your mobile. Your code. Your APK.**

A premium, mobile-only Android developer tool: create or pick a GitHub repository,
upload or write a full Android project directly on your phone, push it to GitHub,
and build a real APK with GitHub Actions — with live logs, a real build timer, and
one-tap download/install when it's done. No desktop, no SAF file pickers, no fake
progress bars.

---

## 1. Project structure

```
NeroApkBuilder/
├── app/
│   └── src/main/java/com/nero/apkbuilder/
│       ├── MainActivity.kt            # single-activity host, wires theme + NavGraph
│       ├── NeroApplication.kt         # ServiceLocator init, notification channel
│       ├── nav/                       # Routes.kt + NeroNavGraph.kt (Compose Navigation)
│       ├── di/ServiceLocator.kt       # manual DI container (Retrofit/Room/DataStore/UseCases)
│       ├── data/
│       │   ├── github/                # GitHubApi (Retrofit), GitHubRepository, DTOs,
│       │   │                          # AuthInterceptor (host-scoped token attach),
│       │   │                          # RedactingLoggingInterceptor (never logs the PAT)
│       │   ├── files/                 # FileManagerRepository — custom java.io.File based
│       │   │                          # browser (NO Storage Access Framework pickers)
│       │   └── local/                 # TokenStore (EncryptedSharedPreferences), Room DB
│       │                              # (BuildRecord/Dao), SettingsDataStore (DataStore prefs)
│       ├── domain/                    # PushProjectUseCase (git-data-API tree push),
│       │                              # RunAllUseCase, PollBuildUseCase,
│       │                              # DownloadArtifactUseCase, LogParser
│       ├── service/BuildMonitorService.kt   # foreground service, keeps polling a running
│       │                                     # build if the app is backgrounded
│       └── ui/
│           ├── theme/                 # Color.kt / Theme.kt / Type.kt (deep black + neon)
│           ├── components/            # NeonCard, GlowButton, ParticleCanvas, BuildTimer,
│           │                          # LogConsoleView, CodeEditorField
│           ├── editor/                # SyntaxHighlighter interface + Kotlin/XML/generic impls
│           └── screens/               # intro, storage, auth, home, workspace, editor,
│                                       # console, output, settings (each: Screen.kt + ViewModel.kt)
├── .github-workflow-template/android-build.yml   # reference copy of the default CI workflow
├── app/src/main/res/raw/android_build_workflow.yml  # the SAME file, bundled into the APK —
│                                                     # this is the one the app actually pushes
│                                                     # to a repo's .github/workflows/ if missing
├── build.gradle.kts, settings.gradle.kts, gradle.properties, gradle/libs.versions.toml
└── gradlew / gradlew.bat / gradle/wrapper/           # Gradle 8.7 wrapper (jar included)
```

## 2. Opening and building

1. Open the `NeroApkBuilder/` folder in Android Studio (Koala/2024.1+ recommended; needs
   AGP 8.5.x, which the project already pins).
2. Let Gradle sync — it will pull Compose BOM 2024.09, Kotlin 2.0.20, Retrofit, OkHttp,
   Room, Moshi, DataStore and `androidx.security-crypto` from Google/Maven Central.
3. Run on a device/emulator with **API 28+**. On first launch:
   - the custom storage screen asks for `MANAGE_EXTERNAL_STORAGE` on Android 11+, or the
     legacy `READ/WRITE_EXTERNAL_STORAGE` runtime permissions on Android 9–10;
   - the GitHub screen asks for a **Personal Access Token** with `repo` and `workflow` scopes.
4. From the command line you can also just run `./gradlew assembleDebug` — the APK lands in
   `app/build/outputs/apk/debug/`.

### Universal APK (ARM32 + ARM64)

The app module has **no per-ABI splits** (`splits { abi { isEnable = false } }` in
`app/build.gradle.kts`) and an explicit `ndk { abiFilters += ["armeabi-v7a", "arm64-v8a"] }`
guard for if native code is ever added. `assembleDebug` / `assembleRelease` therefore each
produce exactly **one** universal `.apk` that runs on both 32-bit and 64-bit ARM devices —
this is enforced both for this app's own build and in the GitHub Actions template it pushes
to every project repo (see below), which fails the job if it ever finds more than one APK.

## 3. What a GitHub PAT needs

Classic token scopes: **`repo`** (read/write repo contents, create repos) and **`workflow`**
(dispatch/read GitHub Actions runs). Fine-grained tokens need "Contents: read & write",
"Metadata: read", "Actions: read & write", and "Administration: read & write" (for repo
creation) on the target account.

## 4. How the core flows actually work

- **Custom file manager** (`data/files/FileManagerRepository.kt`): walks `java.io.File`
  directly — list/search/create/rename/delete/copy/move, hidden files and `.github/` are
  always visible. No `ACTION_GET_CONTENT` / `ACTION_OPEN_DOCUMENT(_TREE)` anywhere.
- **Push Entire Project** (`domain/PushProjectUseCase.kt`): since there's no local git
  binary on-device, pushing is done through GitHub's **Git Data API**: every file becomes a
  blob (`POST .../git/blobs`), a tree is built on top of the current branch's base tree
  (`POST .../git/trees`), a commit is created against it (`POST .../git/commits`), and the
  branch ref is fast-forwarded (`PATCH .../git/refs/heads/{branch}`). Handles the "brand new,
  empty repo" case (no parent commit) as well as the normal case.
- **RUN ALL** (`domain/RunAllUseCase.kt`): save tabs → push project → ensure
  `.github/workflows/android-build.yml` exists (pushes the bundled template if not) →
  `POST .../actions/workflows/{id}/dispatches` → match the new run by `head_sha`/timing →
  poll `.../actions/runs/{id}` and `.../jobs` → on completion, download the APK artifact.
- **Artifact download** (`domain/DownloadArtifactUseCase.kt`): GitHub's
  `archive_download_url` redirects to short-lived Azure blob storage. `AuthInterceptor` only
  attaches the `Authorization` header when the request host is `api.github.com`, so the PAT
  is never sent to the redirected storage host.
- **Build timer** (`ui/components/BuildTimer.kt`): computed from the run's real
  `run_started_at` / `updated_at` timestamps returned by the Actions API, ticking once a
  second while `status` is `queued`/`in_progress`, frozen at the real delta on completion.
  Never a fake/simulated progress value.
- **Console logs** (`domain/LogParser.kt`): downloads the real per-job log archive from
  `.../actions/jobs/{id}/logs`, splits it into step-tagged lines, and buckets them into the
  General/Errors/Build-Errors views using Gradle/Kotlin/Java compiler and HTTP/auth error
  pattern matching.
- **Token security** (`data/local/TokenStore.kt`): `EncryptedSharedPreferences` backed by an
  AES256-GCM `MasterKey` from the Android Keystore. `RedactingLoggingInterceptor` strips the
  `Authorization` header from OkHttp logs even in debug builds; the token is never written to
  a file under any project folder that gets pushed.

## 5. Implementation notes / simplifications

This is a complete, from-scratch source tree, not a UI mockup — every flow above has real
logic behind it. A few things are intentionally kept lighter than a shipping product:

- **Syntax highlighting**: Kotlin and XML have full token-based highlighters
  (`ui/editor/KotlinHighlighter.kt`, `XmlHighlighter.kt`); Java/Gradle/JSON/YAML share a
  lighter shared regex-based highlighter (`GenericHighlighters.kt`) rather than five fully
  independent lexers.
- **Intro animation**: built entirely with Compose `Canvas` + `graphicsLayer` (a particle
  field, neon glow, rotating wordmark) — not a fetched/licensed asset, since this project
  can't download third-party licensed animation files. It's real animated code, not a static
  splash.
- **Play Store note**: `MANAGE_EXTERNAL_STORAGE` is implemented for genuine, unrestricted
  on-device project access (explicitly required for this tool), but Google Play gates that
  permission to a narrow set of approved app categories. This is fine for sideloading /
  internal distribution as-is; Play submission would need either a policy declaration or a
  SAF-based storage path for that distribution channel specifically.
- **No automated test suite** beyond what Android Studio scaffolds by default — this was
  prioritized as a from-scratch, feature-complete app over test coverage given scope.
- This environment has no Android SDK/emulator, so the project has **not been compiled or
  run** here. The Gradle wrapper (including the real `gradle-wrapper.jar`, fetched from
  Gradle's official 8.7 distribution) is included so `./gradlew assembleDebug` or opening in
  Android Studio works immediately — if Android Studio flags anything on first sync (e.g. a
  dependency version nudge), it should be a one-line `libs.versions.toml` fix, not a
  structural change.

## 6. NERO's own CI

`.github-workflow-template/android-build.yml` (and its bundled twin,
`app/src/main/res/raw/android_build_workflow.yml`) is the workflow NERO pushes into *other*
repositories it builds. If you also want this NERO app itself built by GitHub Actions, copy
that same file into `NeroApkBuilder/.github/workflows/android-build.yml` — it's generic and
works for any standard Gradle Android project, including this one.
