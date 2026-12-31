# myITS Academics Companion (Android) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the v1 native Android (Kotlin + Jetpack Compose + Material 3 Expressive) companion app for ITS students (`mia.its.ac.id`), covering Phases 1–5 (offline-first read-only academic data across 10 verified `GET` endpoints, secure WebView SSO + foreground silent refresh, and WorkManager background grade-change notifications).

**Architecture:** Single-module Gradle (`app`) structured by feature (`auth`, `home`, `transcript`, `attendance`, `profile`) and shared `core` packages (`network`, `database`, `designsystem`, `preferences`), using MVVM / Unidirectional Data Flow with Room as the single source of truth. All network calls go directly from device to `https://mia.its.ac.id/api` via OkHttp with a Tink-encrypted `CookieJar`; foreground-only WebView handles SSO login and silent refresh, while `GradeCheckWorker` runs OkHttp-only in the background.

**Tech Stack:** Kotlin 2.x, Jetpack Compose + Material 3 Expressive (`material3`), Hilt + Hilt-Work, OkHttp 4, Retrofit 2, Kotlinx Serialization (lenient JSON), Room + KSP, WorkManager, DataStore Preferences, Google Tink (`tink-android`), Coil 3, JUnit 4, MockWebServer, Coroutines Test, Room Testing.

**Spec:** `docs/superpowers/specs/2026-12-31-myits-academics-android-design.md`

## Global Constraints

- **Platform & SDK:** Native Android (Kotlin + Jetpack Compose + Material 3 Expressive), `minSdk = 26`, latest stable `targetSdk` (35), `android:allowBackup="false"`, `dataExtractionRules` excluding Room DB.
- **Zero Backend:** All API calls go directly to `https://mia.its.ac.id/api` with headers `Accept: application/json`, `Referer: https://mia.its.ac.id/`, and cookie `myits_academics_session`. Passively store `CSRF-TOKEN` in `EncryptedCookieStore` as an extension point for Phase 6.
- **Role Scope:** Student role only (`active_role == "mhs"`). v1 uses exactly 10 verified `GET` endpoints (`daftar-nilai`, `cuti/alasan-cuti`, `cuti/semester` excluded; Phase 6 self-presensi is out of scope for v1).
- **Security:** Never store myITS username/password. Store `*.its.ac.id` cookies encrypted via Android Keystore + Tink; clear WebView `CookieManager` immediately after extracting cookies; Logout wipes `EncryptedCookieStore`, `CookieManager`, all Room tables, and cancels WorkManager jobs.
- **Offline & Session UX:** Cached Room data remains readable when offline or when session expires; show a non-destructive banner (*"Sesi berakhir — Masuk ulang untuk memperbarui data"*) instead of locking the user out of cached data.
- **Background Boundary:** `GradeCheckWorker` must NEVER instantiate a `WebView`; it uses OkHttp only and marks session `EXPIRED` silently without error notification spam.
- **Domain Labels:** Client-side per-semester IPS must be labeled *"Estimasi IPS (berdasarkan transkrip)"*. Attendance detail must show explicit status counts (`Hadir`, `Izin`/`Sakit`, `Alpa`/lainnya) alongside percentage. Biodata NIK is masked by default with a temporary reveal toggle.

## Review Focus

1. **Role-forbidden `403` vs session-expired `401`/`302`:** API returns JSON `403` (`{ code: 403, data: { error, request_id } }`) on restricted endpoints; interceptor must NOT expire the session on `403`, whereas `401` or `302` redirect to SSO must mark session `EXPIRED` → pinned in **Task 2**.
2. **Mixed numeric types & nullable API fields:** `nilai_angka` and `sxn` may arrive as JSON ints (`4`) or floats (`3.5`), and optional fields (`judul_ta`, `beasiswa`, `latitude`, `jenis_hadir_tm`, `catatan_biodata`) arrive as `null`; deserialization must never crash → pinned in **Task 3**.
3. **Retaken courses & ungraded transcript rows:** Same `id_mk` in different `id_smt` rows must not overwrite in Room, and pending/ungraded rows (`"T"`, `"BL"`, `"K"`, `""`, `null`, `sks <= 0`) must be excluded from client-side IPS so it never yields `NaN` → pinned in **Task 4** & **Task 7**.
4. **Background worker session expiry:** When `myits_academics_session` expires while the app is closed, `GradeCheckWorker` must mark session `EXPIRED`, emit zero notifications, and never touch `WebView` → pinned in **Task 8**.
5. **Clean logout & offline cached startup:** Logout must wipe encrypted cookies, Room DB, and WorkManager jobs; opening the app offline with cached data must enter the main shell with an offline indicator instead of forcing login → pinned in **Task 5** & **Task 11**.

---

## File Structure

```text
gradle/libs.versions.toml                       # Centralized dependency & plugin versions
settings.gradle.kts / build.gradle.kts          # Root Gradle config
app/build.gradle.kts                            # App module config (minSdk 26, Compose, Hilt, Room, KSP)
app/src/main/AndroidManifest.xml                # Permissions, allowBackup=false, dataExtractionRules
app/src/main/res/xml/data_extraction_rules.xml  # Exclude Room DB from cloud/device backup
app/src/main/java/id/its/mia/
  MiaApplication.kt                             # @HiltAndroidApp + HiltWorkerFactory
  MainActivity.kt                               # Edge-to-edge Compose host + ForegroundSilentRefreshHost
  core/designsystem/
    Color.kt                                    # ITS Blue fallback palette (Light/Dark)
    Type.kt                                     # Expressive typography scale + tabular figures
    Shape.kt                                    # Expressive organic corner shapes
    Theme.kt                                    # MiaTheme (Dynamic Color Android 12+ + M3 Expressive)
    Components.kt                               # OfflineBanner, SessionExpiredBanner, ShimmerCard
  core/network/
    EncryptedCookieStore.kt                     # Tink AEAD-encrypted cookie persistence (*.its.ac.id)
    MiaCookieJar.kt                             # OkHttp CookieJar backed by EncryptedCookieStore
    MiaHeaderInterceptor.kt                     # Injects Accept & Referer headers
    SessionCoordinator.kt                       # SessionState (UNKNOWN/ACTIVE/EXPIRED) + refresh trigger
    SessionStatusInterceptor.kt                 # Detects 401 & 302-to-SSO (ignores permission 403)
    ApiEnvelope.kt                              # Generic { code, message, data, links, meta }
    MiaApiService.kt                            # Retrofit interface for all 10 verified v1 GET endpoints
    dto/                                        # Null-safe Kotlinx Serialization DTOs (Auth, Academic, Transcript, Attendance, Profile)
    NetworkModule.kt                            # Hilt providers for Json, OkHttpClient, Retrofit
  core/database/
    MiaDatabase.kt                              # Room DB (version 1) with all 9 entities
    entity/                                     # StudentProfile, SemesterRef, TranscriptCourse, TahapKuliah, ActiveClass, ClassMeeting, Biodata, CutiHistory, SyncMetadata
    dao/                                        # DAOs for each aggregate
    LocalDataCleaner.kt                         # Transactionally clears all Room tables on logout
    DatabaseModule.kt                           # Hilt providers for Room DB & DAOs
  core/preferences/
    UserPreferencesRepository.kt                # DataStore for theme, dynamicColor, gradeCheckEnabled, intervalHours
  feature/auth/
    AuthRepository.kt                           # Verifies /auth/user (mhs), captures/clears WebView cookies, full logout
    SsoLoginScreen.kt                           # WebView login screen for https://mia.its.ac.id
    ForegroundSilentRefreshHost.kt              # Activity-scoped hidden WebView for 1x foreground silent refresh
    AuthViewModel.kt                            # Login/session verification UI state
  feature/home/
    HomeRepository.kt                           # Syncs keaktifan, info-terbaru, presensi/dashboard, semester
    ScheduleMapper.kt                           # Groups active class schedules by DayOfWeek ("Hari Ini" & weekly)
    HomeViewModel.kt                            # Combines Room Flows + sync state
    HomeScreen.kt                               # Expressive hero IPK/SKS/Minggu card + Jadwal Hari Ini
  feature/transcript/
    TranscriptCalculator.kt                     # Client-side Estimasi IPS per semester + semester ordering
    GradeDiffEngine.kt                          # Diffs transcript snapshots by (id_mk, id_smt, kode_mk)
    TranscriptRepository.kt                     # Syncs transkrip-matkul, persists diff flags
    GradeNotificationHelper.kt                  # NotificationChannel + local notification builder
    GradeCheckWorker.kt                         # HiltWorker (OkHttp-only) periodic grade check
    GradeSyncScheduler.kt                       # WorkManager enqueue/update/cancel
    TranscriptViewModel.kt                      # Filter/search + IPS chart state
    TranscriptScreen.kt                         # Expressive IPK, Tahap Kuliah, Estimasi IPS chart, course list
  feature/attendance/
    AttendanceCalculator.kt                     # Explicit counts (Hadir/Izin-Sakit/Alpa) + percentage
    AttendanceRepository.kt                     # Syncs presensi/dashboard, /{id_kelas}, /{id_kelas}/tm
    AttendanceViewModel.kt                      # List & detail state
    AttendanceListScreen.kt                     # Active semester classes list
    ClassDetailScreen.kt                        # Lecturers, attendance breakdown, meeting timeline
  feature/profile/
    ProfileRepository.kt                        # Syncs auth/user, keaktifan, biodata, paginated cuti/riwayat
    ProfileViewModel.kt                         # Profile, Biodata (NIK mask), Cuti, Settings state
    ProfileScreen.kt                            # Student identity + navigation to sub-screens
    BiodataScreen.kt                            # PDDIKTI biodata with default NIK masking + reveal toggle
    CutiHistoryScreen.kt                        # Paginated cuti history + empty state
    SettingsScreen.kt                           # Grade notification interval, theme, logout
  navigation/
    MiaDestinations.kt                          # Route definitions (4 bottom tabs + detail/auth routes)
    MiaNavHost.kt                               # Root NavHost + Material 3 Expressive NavigationBar
```

---

### Task 1: Project Scaffolding, Gradle Setup & Material 3 Expressive Theme Foundation

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/data_extraction_rules.xml`
- Create: `app/src/main/java/id/its/mia/MiaApplication.kt`, `app/src/main/java/id/its/mia/MainActivity.kt`
- Create: `app/src/main/java/id/its/mia/core/designsystem/Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt`, `Components.kt`
- Test: `app/src/test/java/id/its/mia/core/designsystem/ThemeContractTest.kt`

**Interfaces:**
- Produces:
  - `MiaTheme(darkTheme: Boolean, dynamicColor: Boolean, content: @Composable () -> Unit)` in `id.its.mia.core.designsystem.Theme.kt`
  - `MiaExpressiveShapes`, `MiaTypography`, `ItsBlueSeed` in `id.its.mia.core.designsystem`
  - `OfflineStatusChip(lastSyncedLabel: String, modifier: Modifier)` and `SessionExpiredBanner(onReloginClick: () -> Unit, modifier: Modifier)` in `Components.kt`

- [ ] **Step 1: Initialize git repo & Gradle Android project structure**

Initialize git in workspace root (`git init`), create Gradle wrapper files, `settings.gradle.kts`, root `build.gradle.kts`, `gradle/libs.versions.toml` (pinning Kotlin 2.x, AGP 8.x, Compose BOM, `androidx.compose.material3:material3` with Expressive support, Hilt, Room + KSP, OkHttp, Retrofit, Kotlinx Serialization, WorkManager + Hilt-Work, DataStore, Tink, Coil 3, JUnit4, MockWebServer, Coroutines Test), `app/build.gradle.kts` (`namespace = "id.its.mia"`, `minSdk = 26`, `targetSdk = 35`), `AndroidManifest.xml` (`allowBackup="false"`, `dataExtractionRules="@xml/data_extraction_rules"`, `INTERNET`, `POST_NOTIFICATIONS`), and `data_extraction_rules.xml` excluding `mia.db`.

- [ ] **Step 2: Write the failing theme/palette contract test**

```kotlin
// app/src/test/java/id/its/mia/core/designsystem/ThemeContractTest.kt
class ThemeContractTest {
    @Test
    fun fallbackSchemes_haveDistinctPrimaryAndSurfaceContrast() {
        assertNotEquals(ItsLightColorScheme.primary, ItsLightColorScheme.onPrimary)
        assertNotEquals(ItsDarkColorScheme.primary, ItsDarkColorScheme.onPrimary)
        assertNotEquals(ItsLightColorScheme.surface, ItsDarkColorScheme.surface)
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.core.designsystem.ThemeContractTest`
Expected: FAIL with unresolved references `ItsLightColorScheme` / `ItsDarkColorScheme`.

- [ ] **Step 4: Implement `Color.kt`, `Type.kt`, `Shape.kt`, `Theme.kt`, `Components.kt`, `MiaApplication.kt`, and `MainActivity.kt`**

- `Color.kt`: `ItsBlueSeed = Color(0xFF013880)` (ITS academic blue) with warm accent secondary/tertiary, `ItsLightColorScheme`, `ItsDarkColorScheme`.
- `Type.kt`: `MiaTypography` with expressive bold display/headline styles and `fontFeatureSettings = "tnum"` for numeric hero readouts.
- `Shape.kt`: `MiaExpressiveShapes` with organic rounded corners (`extraSmall`..`extraLarge`).
- `Theme.kt`: `MiaTheme(darkTheme, dynamicColor, content)` applying Material 3 Expressive (`MaterialExpressiveTheme` if available in the pinned artifact, otherwise `MaterialTheme` with expressive motion/shapes/typography) and Android 12+ `dynamicLightColorScheme`/`dynamicDarkColorScheme`.
- `Components.kt`: `OfflineStatusChip`, `SessionExpiredBanner` (exact text: `"Sesi berakhir — Masuk ulang untuk memperbarui data"`), `ExpressiveShimmerCard`.
- `MiaApplication.kt`: `@HiltAndroidApp` implementing `Configuration.Provider` with `HiltWorkerFactory`.
- `MainActivity.kt`: `@AndroidEntryPoint`, `enableEdgeToEdge()`, hosts `MiaTheme` placeholder.

- [ ] **Step 5: Run tests & debug build to verify**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.core.designsystem.ThemeContractTest :app:assembleDebug`
Expected: PASS and `BUILD SUCCESSFUL`.

- [ ] **Step 6: Commit**

```bash
git add .
git commit -m "chore: scaffold Android app with Material 3 Expressive theme"
```

---

### Task 2: Encrypted Cookie Store, OkHttp Auth Stack & Session Expiry Detector

**Files:**
- Create: `app/src/main/java/id/its/mia/core/network/EncryptedCookieStore.kt`
- Create: `app/src/main/java/id/its/mia/core/network/MiaCookieJar.kt`
- Create: `app/src/main/java/id/its/mia/core/network/MiaHeaderInterceptor.kt`
- Create: `app/src/main/java/id/its/mia/core/network/SessionCoordinator.kt`
- Create: `app/src/main/java/id/its/mia/core/network/SessionStatusInterceptor.kt`
- Test: `app/src/test/java/id/its/mia/core/network/SessionStatusInterceptorTest.kt`
- Test: `app/src/test/java/id/its/mia/core/network/MiaCookieJarTest.kt`

**Interfaces:**
- Produces:
  - `interface CookieStorage { fun save(host: String, cookies: List<StoredCookie>); fun loadForHost(host: String): List<StoredCookie>; fun getCookieValue(name: String): String?; fun clearAll() }`
  - `class EncryptedCookieStore(context: Context) : CookieStorage` (Tink AEAD backed by Android Keystore)
  - `enum class SessionState { UNKNOWN, ACTIVE, EXPIRED }`
  - `class SessionCoordinator { val sessionState: StateFlow<SessionState>; fun markActive(); fun markExpired(); fun reset() }`
  - `class MiaCookieJar(storage: CookieStorage) : CookieJar`
  - `class MiaHeaderInterceptor : Interceptor`
  - `class SessionStatusInterceptor(coordinator: SessionCoordinator) : Interceptor`

- [ ] **Step 1: Write failing unit tests for CookieJar & SessionStatusInterceptor (including Review Focus #1)**

```kotlin
// SessionStatusInterceptorTest.kt (using MockWebServer)
@Test fun http401_marksSessionExpired() { /* enqueue 401 -> assertEquals(SessionState.EXPIRED, coordinator.sessionState.value) */ }

@Test fun http302RedirectToSso_marksSessionExpired() { /* enqueue 302 Location: https://my.its.ac.id/signin -> assertEquals(SessionState.EXPIRED, coordinator.sessionState.value) */ }

@Test fun http403PermissionErrorJson_doesNotMarkSessionExpired() {
    // Review Focus #1: {"code":403,"message":"Forbidden","data":{"error":"forbidden","request_id":"abc"}}
    // coordinator starts ACTIVE -> remains ACTIVE
}

// MiaCookieJarTest.kt (with InMemoryCookieStorage fake)
@Test fun savesSessionAndPassiveCsrfToken_andClearAllWipesBoth() {
    // saves myits_academics_session + CSRF-TOKEN -> getCookieValue returns both -> clearAll() -> returns null
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "id.its.mia.core.network.*"`
Expected: FAIL with missing classes.

- [ ] **Step 3: Implement `EncryptedCookieStore`, `MiaCookieJar`, `MiaHeaderInterceptor`, `SessionCoordinator`, and `SessionStatusInterceptor`**

- `EncryptedCookieStore`: uses Tink `AndroidKeysetManager` (`AES256_GCM`) to encrypt/decrypt serialized JSON list of `StoredCookie` in app-private file; persists cookies for `its.ac.id` subdomains (including `myits_academics_session` and passively `CSRF-TOKEN`).
- `MiaHeaderInterceptor`: adds `Accept: application/json` and `Referer: https://mia.its.ac.id/` if absent.
- `SessionStatusInterceptor`: inspects response without following SSO redirects automatically on API calls (`followRedirects(false)` on API OkHttpClient, or checks `response.code == 401 || (response.isRedirect && location contains "my.its.ac.id" or "/login")`); explicitly leaves JSON `403` untouched.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "id.its.mia.core.network.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/core/network app/src/test/java/id/its/mia/core/network
git commit -m "feat(network): add encrypted cookie store and session expiry interceptor"
```

---

### Task 3: API DTOs, Lenient Deserialization & Retrofit Service (`MiaApiService`)

**Files:**
- Create: `app/src/main/java/id/its/mia/core/network/ApiEnvelope.kt`
- Create: `app/src/main/java/id/its/mia/core/network/dto/AuthDtos.kt`
- Create: `app/src/main/java/id/its/mia/core/network/dto/AcademicDtos.kt`
- Create: `app/src/main/java/id/its/mia/core/network/dto/TranscriptDtos.kt`
- Create: `app/src/main/java/id/its/mia/core/network/dto/AttendanceDtos.kt`
- Create: `app/src/main/java/id/its/mia/core/network/dto/ProfileDtos.kt`
- Create: `app/src/main/java/id/its/mia/core/network/MiaApiService.kt`
- Create: `app/src/main/java/id/its/mia/core/network/NetworkModule.kt`
- Test: `app/src/test/java/id/its/mia/core/network/DtoSerializationTest.kt`

**Interfaces:**
- Consumes: `MiaCookieJar`, `MiaHeaderInterceptor`, `SessionStatusInterceptor` (Task 2)
- Produces:
  - `ApiEnvelope<T>(code: Int, message: String, data: T?, links: PaginationLinks? = null, meta: PaginationMeta? = null)`
  - `interface MiaApiService` with all 10 verified `GET` suspend functions:
    1. `getAuthUser(): ApiEnvelope<AuthUserDto>` (`/api/auth/user`)
    2. `getSemesters(): ApiEnvelope<List<SemesterDto>>` (`/api/periode-akademik/semester`)
    3. `getLatestStudyInfo(): ApiEnvelope<StudyInfoDto>` (`/api/frs/mahasiswa/me/informasi-terbaru`)
    4. `getBiodataKementerian(): ApiEnvelope<BiodataDto>` (`/api/frs/mahasiswa/me/biodata-kementerian`)
    5. `getTranscriptMatkul(): ApiEnvelope<TranscriptResponseDto>` (`/api/penilaian/transkrip/transkrip-matkul`)
    6. `getPresensiDashboard(): ApiEnvelope<PresensiDashboardDto>` (`/api/presensi/dashboard`)
    7. `getClassDetail(@Path("idKelas") idKelas: String): ApiEnvelope<ClassDetailDto>` (`/api/presensi/{idKelas}`)
    8. `getClassMeetings(@Path("idKelas") idKelas: String): ApiEnvelope<List<ClassMeetingDto>>` (`/api/presensi/{idKelas}/tm`)
    9. `getKeaktifanMahasiswa(): ApiEnvelope<KeaktifanDto>` (`/api/cuti/keaktifan-mhs`)
    10. `getCutiHistory(@Url url: String = "https://mia.its.ac.id/api/cuti/riwayat"): ApiEnvelope<List<CutiHistoryItemDto>>`

- [ ] **Step 1: Write failing DTO deserialization tests (including Review Focus #2)**

```kotlin
// DtoSerializationTest.kt
@Test fun transcriptMatkul_parsesMixedIntAndFloatNilaiAngkaAndSxn_withNullOptionalFields() {
    // JSON with nilai_angka: 4 & sxn: 12 on row 1, nilai_angka: 3.5 & sxn: 10.5 on row 2,
    // judul_ta: null, pembimbing_1: null, tahap_kuliah: [{ id_tahap_kuliah: 1, nama: "Persiapan", total_sks: 36, ip: 3.85 }]
    // asserts parsed Doubles (4.0, 3.5, 10.5) and null-safe optional fields
}

@Test fun classMeeting_parsesNullCoordinatesAndIzinFields() {
    // JSON with latitude: null, longitude: null, jenis_hadir_tm: null, jenis_izin: null, bukti_dokumen: null
}

@Test fun cutiHistory_parsesEmptyArrayWithLinksAndMeta() {
    // JSON with data: [], links: { next: "" }, meta: { total: 0 }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.core.network.DtoSerializationTest`
Expected: FAIL with unresolved DTO symbols.

- [ ] **Step 3: Implement `ApiEnvelope.kt`, all 5 DTO files, `MiaApiService.kt`, and `NetworkModule.kt`**

- Configure `Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }`.
- Follow exact field names & nullable types from Spec Lampiran A (`nilai_angka: Double?`, `sxn: Double?`, `ipk: Double?`, `latitude: Double?`, `longitude: Double?`).
- `NetworkModule` wires `baseUrl("https://mia.its.ac.id/")` with `OkHttpClient` (`followRedirects(false)` so `302` SSO redirects are caught by `SessionStatusInterceptor`).

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.core.network.DtoSerializationTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/core/network app/src/test/java/id/its/mia/core/network
git commit -m "feat(network): add verified v1 DTOs and MiaApiService Retrofit client"
```

---

### Task 4: Room Database Schema, Entities, DAOs & Logout Wipe

**Files:**
- Create: `app/src/main/java/id/its/mia/core/database/entity/Entities.kt`
- Create: `app/src/main/java/id/its/mia/core/database/dao/Daos.kt`
- Create: `app/src/main/java/id/its/mia/core/database/MiaDatabase.kt`
- Create: `app/src/main/java/id/its/mia/core/database/LocalDataCleaner.kt`
- Create: `app/src/main/java/id/its/mia/core/database/DatabaseModule.kt`
- Test: `app/src/test/java/id/its/mia/core/database/MiaDatabaseTest.kt` (Robolectric / in-memory Room)

**Interfaces:**
- Produces:
  - Entities: `StudentProfileEntity`, `SemesterRefEntity`, `TranscriptCourseEntity` (`primaryKeys = ["idMk", "idSmt", "kodeMk"]`, fields include `isNew: Boolean`, `lastChangedAt: Long?`), `TahapKuliahEntity`, `ActiveClassEntity` (stores serialized `jadwalKuliahJson` & optional `dosenPengajarJson`), `ClassMeetingEntity` (`idTatapMuka` PK, indexed `idKelas`), `BiodataEntity`, `CutiHistoryEntity`, `SyncMetadataEntity` (`featureKey` PK, `lastSyncedAt: Long`, `sessionStatus: String`).
  - DAOs: `ProfileDao`, `SemesterDao`, `TranscriptDao`, `AttendanceDao`, `CutiDao`, `SyncMetadataDao` exposing `Flow<...>` queries and `@Upsert`/`@Transaction` replace methods.
  - `class LocalDataCleaner(db: MiaDatabase) { suspend fun clearAll() }`

- [ ] **Step 1: Write failing Room tests (including Review Focus #3 PK test)**

```kotlin
// MiaDatabaseTest.kt (in-memory Room DB via Robolectric)
@Test fun transcriptDao_keepsRetakenCourseInDifferentSemestersDistinct() = runTest {
    // Upsert (idMk="MK1", idSmt="20241", kodeMk="EF234101", nilaiHuruf="C")
    // Upsert (idMk="MK1", idSmt="20251", kodeMk="EF234101", nilaiHuruf="A")
    // Assert observeAll().first().size == 2
}

@Test fun localDataCleaner_wipesAllTables() = runTest {
    // Insert into StudentProfile, TranscriptCourse, ActiveClass, SyncMetadata
    // cleaner.clearAll() -> all queries return empty/null
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.core.database.MiaDatabaseTest`
Expected: FAIL with missing database classes.

- [ ] **Step 3: Implement `Entities.kt`, `Daos.kt`, `MiaDatabase.kt`, `LocalDataCleaner.kt`, and `DatabaseModule.kt`**

Ensure `TranscriptCourseEntity` uses composite PK `primaryKeys = ["idMk", "idSmt", "kodeMk"]` and `LocalDataCleaner.clearAll()` executes `db.clearAllTables()` on `Dispatchers.IO`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.core.database.MiaDatabaseTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/core/database app/src/test/java/id/its/mia/core/database
git commit -m "feat(database): add Room schema, DAOs, and LocalDataCleaner"
```

---

### Task 5: WebView SSO Login, Foreground Silent Refresh & Session Auth Flow

**Files:**
- Create: `app/src/main/java/id/its/mia/feature/auth/WebViewCookieBridge.kt`
- Create: `app/src/main/java/id/its/mia/feature/auth/AuthRepository.kt`
- Create: `app/src/main/java/id/its/mia/feature/auth/AuthViewModel.kt`
- Create: `app/src/main/java/id/its/mia/feature/auth/SsoLoginScreen.kt`
- Create: `app/src/main/java/id/its/mia/feature/auth/ForegroundSilentRefreshHost.kt`
- Test: `app/src/test/java/id/its/mia/feature/auth/AuthRepositoryTest.kt`

**Interfaces:**
- Consumes: `CookieStorage`, `SessionCoordinator`, `MiaApiService` (Tasks 2–3), `LocalDataCleaner`, `ProfileDao`, `SyncMetadataDao` (Task 4)
- Produces:
  - `sealed interface AuthResult { data object Success : AuthResult; data class NonStudentRole(val role: String) : AuthResult; data class Failed(val reason: String) : AuthResult }`
  - `class AuthRepository { suspend fun completeWebViewLogin(rawCookiesByDomain: Map<String, String>): AuthResult; suspend fun hasCachedSessionOrData(): Boolean; suspend fun logout() }`
  - `interface WorkCanceller { fun cancelAllBackgroundSync() }` (implemented in Task 8, default no-op binding until wired)
  - `@Composable fun SsoLoginScreen(onLoginSuccess: () -> Unit, viewModel: AuthViewModel)`
  - `@Composable fun ForegroundSilentRefreshHost(triggerRefresh: Boolean, onRefreshFinished: (Boolean) -> Unit)`

- [ ] **Step 1: Write failing unit tests for `AuthRepository` (including Review Focus #5 logout wipe & role check)**

```kotlin
// AuthRepositoryTest.kt
@Test fun completeWebViewLogin_withMhsRole_savesCookiesClearsWebViewAndMarksActive() = runTest {
    // Fake MiaApiService returns active_role = "mhs"
    // Assert AuthResult.Success, cookieStorage has myits_academics_session, webViewBridge.cleared == true, coordinator == ACTIVE
}

@Test fun completeWebViewLogin_withNonMhsRole_rejectsAndClearsCookies() = runTest {
    // Fake MiaApiService returns active_role = "dosen"
    // Assert AuthResult.NonStudentRole("dosen"), cookieStorage is empty
}

@Test fun logout_wipesCookiesWebViewRoomAndCancelsWorkManager() = runTest {
    // Assert cookieStorage.clearAll(), webViewBridge.clearAll(), localDataCleaner.clearAll(), workCanceller.cancelAllBackgroundSync(), coordinator == UNKNOWN
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.feature.auth.AuthRepositoryTest`
Expected: FAIL with missing `AuthRepository`.

- [ ] **Step 3: Implement `WebViewCookieBridge`, `AuthRepository`, `AuthViewModel`, `SsoLoginScreen`, and `ForegroundSilentRefreshHost`**

- `WebViewCookieBridge`: extracts cookies for `https://mia.its.ac.id` and `https://my.its.ac.id`, injects cookies back before silent refresh, and calls `CookieManager.getInstance().removeAllCookies(null)` + `flush()` immediately after extraction.
- `SsoLoginScreen`: hosts Android `WebView` pointing to `https://mia.its.ac.id`, intercepts `onPageFinished` on `mia.its.ac.id` once `myits_academics_session` appears, calls `viewModel.onSessionCookieDetected(...)`.
- `ForegroundSilentRefreshHost`: Activity-bound 0dp invisible `WebView` that re-injects encrypted `*.its.ac.id` cookies, loads `https://mia.its.ac.id` with a 10-second timeout, extracts refreshed cookies & clears `CookieManager`, or reports `false` to display `SessionExpiredBanner`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.feature.auth.AuthRepositoryTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/feature/auth app/src/test/java/id/its/mia/feature/auth
git commit -m "feat(auth): implement WebView SSO login, silent refresh host, and full logout"
```

---

### Task 6: Beranda (Home), Weekly Schedule & Offline-First Sync

**Files:**
- Create: `app/src/main/java/id/its/mia/feature/home/ScheduleMapper.kt`
- Create: `app/src/main/java/id/its/mia/feature/home/HomeRepository.kt`
- Create: `app/src/main/java/id/its/mia/feature/home/HomeViewModel.kt`
- Create: `app/src/main/java/id/its/mia/feature/home/HomeScreen.kt`
- Test: `app/src/test/java/id/its/mia/feature/home/ScheduleMapperTest.kt`
- Test: `app/src/test/java/id/its/mia/feature/home/HomeRepositoryTest.kt`

**Interfaces:**
- Consumes: `MiaApiService` (Task 3), `ProfileDao`, `SemesterDao`, `AttendanceDao`, `SyncMetadataDao` (Task 4), `SessionCoordinator` (Task 2)
- Produces:
  - `data class ScheduleSlot(val idKelas: String, val kodeMk: String, val namaMk: String, val namaKelas: String, val dayOfWeek: DayOfWeek, val jamMulai: String, val jamSelesai: String, val ruangan: String, val isPjj: Boolean)`
  - `object ScheduleMapper { fun mapAndSortByDay(classes: List<ActiveClassEntity>): Map<DayOfWeek, List<ScheduleSlot>>; fun forDay(classes: List<ActiveClassEntity>, day: DayOfWeek): List<ScheduleSlot> }`
  - `class HomeRepository { fun observeHomeData(): Flow<HomeCachedData>; suspend fun syncHome(): Result<Unit> }`
  - `@Composable fun HomeScreen(onClassClick: (String) -> Unit, onReloginClick: () -> Unit, viewModel: HomeViewModel)`

- [ ] **Step 1: Write failing unit tests for `ScheduleMapper` & `HomeRepository`**

```kotlin
// ScheduleMapperTest.kt
@Test fun forDay_mapsIndonesianAndEnglishDayNames_andSortsByJamMulai() {
    // Classes with "Senin" 10:00, "Senin" 07:30, "Selasa" 08:00 -> forDay(MONDAY) returns [07:30, 10:00]
}

// HomeRepositoryTest.kt
@Test fun syncHome_fetches4EndpointsInParallel_andPersistsToRoom() = runTest {
    // Mock keaktifan-mhs, informasi-terbaru, presensi/dashboard, periode-akademik/semester
    // Assert Room Profile, ActiveClasses, Semesters, and SyncMetadata("home") updated
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "id.its.mia.feature.home.*"`
Expected: FAIL.

- [ ] **Step 3: Implement `ScheduleMapper`, `HomeRepository`, `HomeViewModel`, and `HomeScreen`**

- `HomeRepository.syncHome()` runs `getKeaktifanMahasiswa()`, `getLatestStudyInfo()`, `getPresensiDashboard()`, and `getSemesters()` via `coroutineScope` + `async`, saving results to Room and updating `SyncMetadataEntity("home")`.
- `HomeScreen` uses Material 3 Expressive: hero card displaying IPK (large tabular display text), SKS Lulus/Tempuh, Status Aktif, and `"Minggu ke-N"`; `"Jadwal Hari Ini"` card list with toggle to weekly schedule; `OfflineStatusChip`; `SessionExpiredBanner`; `PullToRefreshBox`; shimmer state on first load.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "id.its.mia.feature.home.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/feature/home app/src/test/java/id/its/mia/feature/home
git commit -m "feat(home): add offline-first Beranda, schedule mapper, and expressive UI"
```

---

### Task 7: Transcript Domain Engine (Estimasi IPS & Grade Diffing) + Transcript Screen

**Files:**
- Create: `app/src/main/java/id/its/mia/feature/transcript/TranscriptCalculator.kt`
- Create: `app/src/main/java/id/its/mia/feature/transcript/GradeDiffEngine.kt`
- Create: `app/src/main/java/id/its/mia/feature/transcript/TranscriptRepository.kt`
- Create: `app/src/main/java/id/its/mia/feature/transcript/TranscriptViewModel.kt`
- Create: `app/src/main/java/id/its/mia/feature/transcript/TranscriptScreen.kt`
- Test: `app/src/test/java/id/its/mia/feature/transcript/TranscriptCalculatorTest.kt`
- Test: `app/src/test/java/id/its/mia/feature/transcript/GradeDiffEngineTest.kt`

**Interfaces:**
- Consumes: `MiaApiService` (Task 3), `TranscriptDao`, `SemesterDao`, `SyncMetadataDao` (Task 4)
- Produces:
  - `data class SemesterIpsEstimate(val idSmt: String, val semesterName: String, val totalSks: Int, val ips: Double)`
  - `object TranscriptCalculator { fun calculateSemesterIps(courses: List<TranscriptCourseEntity>, semesters: List<SemesterRefEntity>): List<SemesterIpsEstimate> }`
  - `data class GradeChange(val idMk: String, val idSmt: String, val namaMk: String, val oldGrade: String?, val newGrade: String)`
  - `object GradeDiffEngine { fun diff(previous: List<TranscriptCourseEntity>, incoming: List<TranscriptCourseEntity>): List<GradeChange> }`
  - `class TranscriptRepository { fun observeTranscript(): Flow<TranscriptCachedData>; suspend fun syncAndDiff(): Result<List<GradeChange>> }`
  - `@Composable fun TranscriptScreen(onReloginClick: () -> Unit, viewModel: TranscriptViewModel)`

- [ ] **Step 1: Write failing unit tests for `TranscriptCalculator` & `GradeDiffEngine` (including Review Focus #3)**

```kotlin
// TranscriptCalculatorTest.kt
@Test fun calculateSemesterIps_excludesPendingNullAndZeroSksRows_andNeverProducesNaN() {
    // Review Focus #3: rows with nilaiHuruf "A" (3 sks, sxn 12.0), "AB" (3 sks, sxn 10.5),
    // "T" (3 sks, sxn 0.0), null (2 sks, sxn null), "A" (0 sks, sxn 0.0)
    // Assert ips == 22.5 / 6.0 (3.75) and totalSks == 6
}

// GradeDiffEngineTest.kt
@Test fun diff_detectsNewCourseAndChangedGrade_ignoresUnchangedAndInitialSync() {
    // previous empty -> returns emptyList() (no notification storm on first login)
    // previous has MK1(B) -> incoming has MK1(A) & MK2(AB) -> returns 2 GradeChanges
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "id.its.mia.feature.transcript.*"`
Expected: FAIL.

- [ ] **Step 3: Implement `TranscriptCalculator`, `GradeDiffEngine`, `TranscriptRepository`, `TranscriptViewModel`, and `TranscriptScreen`**

- `TranscriptCalculator`: excludes rows where `sks <= 0`, `nilaiHuruf.isNullOrBlank()`, `nilaiHuruf.uppercase() in setOf("T", "BL", "K", "-")`, or `sxn == null`; computes `sum(sxn) / sum(sks)` rounded cleanly; orders chronologically by `idSmt`.
- `TranscriptRepository.syncAndDiff()`: loads existing Room rows, calls `getTranscriptMatkul()`, runs `GradeDiffEngine.diff()`, marks changed/new courses with `isNew = true` and `lastChangedAt = now`, upserts courses + `tahap_kuliah[]`, updates `SyncMetadataEntity("transcript")`.
- `TranscriptScreen`: IPK hero card, Tahap Kuliah breakdown chips, Compose Canvas line/bar chart for semester trend explicitly labeled `"Estimasi IPS (berdasarkan transkrip)"`, search bar, semester & grade filter chips, and `"Baru"` expressive badge on updated courses.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "id.its.mia.feature.transcript.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/feature/transcript app/src/test/java/id/its/mia/feature/transcript
git commit -m "feat(transcript): add client-side Estimasi IPS, grade diffing, and TranscriptScreen"
```

---

### Task 8: Background Grade Check Worker (WorkManager) & Local Notifications

**Files:**
- Create: `app/src/main/java/id/its/mia/feature/transcript/GradeNotificationHelper.kt`
- Create: `app/src/main/java/id/its/mia/feature/transcript/GradeCheckWorker.kt`
- Create: `app/src/main/java/id/its/mia/feature/transcript/GradeSyncScheduler.kt`
- Test: `app/src/test/java/id/its/mia/feature/transcript/GradeCheckWorkerTest.kt`

**Interfaces:**
- Consumes: `TranscriptRepository` (Task 7), `SessionCoordinator` (Task 2), `SyncMetadataDao` (Task 4), `WorkCanceller` (Task 5)
- Produces:
  - `class GradeNotificationHelper(context: Context) { fun ensureChannel(); fun showGradeChanges(changes: List<GradeChange>) }`
  - `@HiltWorker class GradeCheckWorker : CoroutineWorker`
  - `class GradeSyncScheduler(workManager: WorkManager) : WorkCanceller { fun schedule(intervalHours: Long); override fun cancelAllBackgroundSync() }`

- [ ] **Step 1: Write failing worker unit tests (including Review Focus #4)**

```kotlin
// GradeCheckWorkerTest.kt
@Test fun doWork_whenNewGradesFound_postsLocalNotificationAndReturnsSuccess() = runTest {
    // Fake TranscriptRepository returns 1 GradeChange -> notificationHelper.shownChanges.size == 1, Result.success()
}

@Test fun doWork_whenSessionExpired_marksMetadataExpiredAndSendsZeroNotifications() = runTest {
    // Review Focus #4: coordinator.sessionState == EXPIRED after sync
    // Assert notificationHelper.shownChanges.isEmpty(), syncMetadataDao marks EXPIRED, returns Result.success()
}

@Test fun doWork_whenNetworkTransientError_returnsRetry() = runTest {
    // IOException while session ACTIVE -> returns Result.retry()
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.feature.transcript.GradeCheckWorkerTest`
Expected: FAIL.

- [ ] **Step 3: Implement `GradeNotificationHelper`, `GradeCheckWorker`, and `GradeSyncScheduler`**

- `GradeCheckWorker`: calls `transcriptRepository.syncAndDiff()` (OkHttp-only, zero WebView references). If `sessionCoordinator.sessionState.value == SessionState.EXPIRED`, updates `SyncMetadataEntity` session status to `"EXPIRED"` and returns `Result.success()` (no notification spam). If `changes.isNotEmpty()`, calls `notificationHelper.showGradeChanges(changes)`.
- `GradeSyncScheduler`: schedules `PeriodicWorkRequestBuilder<GradeCheckWorker>(intervalHours.coerceAtLeast(1), TimeUnit.HOURS)` with `Constraints(requiredNetworkType = NetworkType.CONNECTED)` and `ExistingPeriodicWorkPolicy.UPDATE` under unique name `"mia_grade_check"`. Binds to `WorkCanceller` in Hilt.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.feature.transcript.GradeCheckWorkerTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/feature/transcript app/src/test/java/id/its/mia/feature/transcript
git commit -m "feat(transcript): add WorkManager GradeCheckWorker and local grade notifications"
```

---

### Task 9: Attendance (Presensi) Classes, Class Detail & Meeting History

**Files:**
- Create: `app/src/main/java/id/its/mia/feature/attendance/AttendanceCalculator.kt`
- Create: `app/src/main/java/id/its/mia/feature/attendance/AttendanceRepository.kt`
- Create: `app/src/main/java/id/its/mia/feature/attendance/AttendanceViewModel.kt`
- Create: `app/src/main/java/id/its/mia/feature/attendance/AttendanceListScreen.kt`
- Create: `app/src/main/java/id/its/mia/feature/attendance/ClassDetailScreen.kt`
- Test: `app/src/test/java/id/its/mia/feature/attendance/AttendanceCalculatorTest.kt`

**Interfaces:**
- Consumes: `MiaApiService` (Task 3), `AttendanceDao`, `SyncMetadataDao` (Task 4)
- Produces:
  - `data class AttendanceSummary(val hadirCount: Int, val izinSakitCount: Int, val alpaOtherCount: Int, val recordedTotal: Int, val hadirPercentage: Float?)`
  - `object AttendanceCalculator { fun summarize(meetings: List<ClassMeetingEntity>): AttendanceSummary }`
  - `class AttendanceRepository { fun observeClasses(): Flow<List<ActiveClassEntity>>; fun observeClassDetail(idKelas: String): Flow<ClassWithMeetings?>; suspend fun syncClasses(): Result<Unit>; suspend fun syncClassDetail(idKelas: String): Result<Unit> }`
  - `@Composable fun AttendanceListScreen(onClassClick: (String) -> Unit, onReloginClick: () -> Unit, viewModel: AttendanceViewModel)`
  - `@Composable fun ClassDetailScreen(idKelas: String, onBackClick: () -> Unit, viewModel: AttendanceDetailViewModel)`

- [ ] **Step 1: Write failing unit tests for `AttendanceCalculator`**

```kotlin
// AttendanceCalculatorTest.kt
@Test fun summarize_countsExplicitStatusesAndComputesPercentageOverRecordedMeetings() {
    // 3 "Hadir", 1 "Izin", 1 "Alpa", 1 blank/unrecorded -> hadir=3, izinSakit=1, alpaOther=1, recordedTotal=5, hadirPercentage=60f
}

@Test fun summarize_withZeroRecordedMeetings_returnsNullPercentage() {
    // empty list -> hadirPercentage == null
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.feature.attendance.AttendanceCalculatorTest`
Expected: FAIL.

- [ ] **Step 3: Implement `AttendanceCalculator`, `AttendanceRepository`, ViewModels, `AttendanceListScreen`, and `ClassDetailScreen`**

- `AttendanceRepository.syncClassDetail(idKelas)` fetches `/api/presensi/{idKelas}` and `/api/presensi/{idKelas}/tm` in parallel and upserts both into Room.
- `ClassDetailScreen` displays class metadata, `dosen_pengajar[]`, explicit breakdown chips (`Hadir`, `Izin/Sakit`, `Alpa/Lainnya`) + percentage, and meeting timeline (`pertemuan_ke`, tanggal, `topik_kuliah`, status, `via`, `jam_catat`, and izin info if present).

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.feature.attendance.AttendanceCalculatorTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/feature/attendance app/src/test/java/id/its/mia/feature/attendance
git commit -m "feat(attendance): add class list, detail, meeting history, and attendance summary"
```

---

### Task 10: Profile, Biodata PDDIKTI (Masked), Paginated Cuti History & Settings

**Files:**
- Create: `app/src/main/java/id/its/mia/core/preferences/UserPreferencesRepository.kt`
- Create: `app/src/main/java/id/its/mia/feature/profile/ProfileRepository.kt`
- Create: `app/src/main/java/id/its/mia/feature/profile/ProfileViewModel.kt`
- Create: `app/src/main/java/id/its/mia/feature/profile/ProfileScreen.kt`
- Create: `app/src/main/java/id/its/mia/feature/profile/BiodataScreen.kt`
- Create: `app/src/main/java/id/its/mia/feature/profile/CutiHistoryScreen.kt`
- Create: `app/src/main/java/id/its/mia/feature/profile/SettingsScreen.kt`
- Test: `app/src/test/java/id/its/mia/feature/profile/ProfileRepositoryTest.kt`
- Test: `app/src/test/java/id/its/mia/feature/profile/SensitiveMaskingTest.kt`

**Interfaces:**
- Consumes: `MiaApiService` (Task 3), `ProfileDao`, `CutiDao`, `SyncMetadataDao` (Task 4), `AuthRepository` (Task 5), `GradeSyncScheduler` (Task 8)
- Produces:
  - `data class UserPreferences(val themeMode: ThemeMode, val dynamicColor: Boolean, val gradeCheckEnabled: Boolean, val gradeCheckIntervalHours: Long)` (default: `SYSTEM`, `true`, `true`, `6L`)
  - `fun maskNik(nik: String?): String` (masks middle digits e.g. `3578••••••••0001`)
  - `class ProfileRepository { suspend fun syncProfileAndBiodata(): Result<Unit>; suspend fun syncCutiHistory(nextUrl: String? = null): Result<String?> }`
  - `@Composable fun ProfileScreen(...)`, `BiodataScreen(...)`, `CutiHistoryScreen(...)`, `SettingsScreen(...)`

- [ ] **Step 1: Write failing unit tests for NIK masking & paginated Cuti sync**

```kotlin
// SensitiveMaskingTest.kt
@Test fun maskNik_keepsFirst4AndLast4Digits() {
    assertEquals("3578••••••••0001", maskNik("3578012345670001"))
}

// ProfileRepositoryTest.kt
@Test fun syncCutiHistory_followsLinksNextPaginationAndAppendsItems() = runTest {
    // Page 1 returns 1 item + links.next = "https://mia.its.ac.id/api/cuti/riwayat?page=2"
    // Page 2 returns 1 item + links.next = ""
    // Assert Room contains 2 items and returned nextUrl is null on page 2
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew :app:testDebugUnitTest --tests "id.its.mia.feature.profile.*"`
Expected: FAIL.

- [ ] **Step 3: Implement `UserPreferencesRepository`, `ProfileRepository`, `ProfileViewModel`, and all 4 Profile/Settings screens**

- `ProfileScreen`: student avatar (Coil), nama, NRP, jurusan, fakultas, dosen wali, jalur masuk, sisa masa studi, status beasiswa; navigation cards to Biodata PDDIKTI, Riwayat Cuti, and Pengaturan.
- `BiodataScreen`: displays PDDIKTI fields with `maskNik(...)` by default and an explicit eye-icon reveal toggle.
- `CutiHistoryScreen`: paginated list with `"Muat lainnya"` when `nextUrl != null` and clean empty state when `data` is empty.
- `SettingsScreen`: toggles for grade-change notifications (calls `GradeSyncScheduler.schedule/cancelAllBackgroundSync`), interval picker (3/6/12/24h), dynamic color & dark mode selector, and Logout confirmation dialog calling `authRepository.logout()`.

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew :app:testDebugUnitTest --tests "id.its.mia.feature.profile.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/core/preferences app/src/main/java/id/its/mia/feature/profile app/src/test/java/id/its/mia/feature/profile
git commit -m "feat(profile): add profile, masked PDDIKTI biodata, paginated cuti, and settings"
```

---

### Task 11: Expressive Navigation Shell, Offline Launch Gate & End-to-End Verification

**Files:**
- Create: `app/src/main/java/id/its/mia/navigation/MiaDestinations.kt`
- Create: `app/src/main/java/id/its/mia/navigation/MiaNavHost.kt`
- Modify: `app/src/main/java/id/its/mia/MainActivity.kt`
- Test: `app/src/test/java/id/its/mia/navigation/StartupGateTest.kt`

**Interfaces:**
- Consumes: All feature screens (`SsoLoginScreen`, `ForegroundSilentRefreshHost`, `HomeScreen`, `TranscriptScreen`, `AttendanceListScreen`, `ClassDetailScreen`, `ProfileScreen`, `BiodataScreen`, `CutiHistoryScreen`, `SettingsScreen`), `AuthRepository`, `SessionCoordinator`, `UserPreferencesRepository`, `GradeSyncScheduler`
- Produces:
  - `enum class StartDestination { MAIN, LOGIN }`
  - `fun resolveStartDestination(hasSessionCookie: Boolean, hasCachedProfile: Boolean): StartDestination`
  - Complete wired `MainActivity` + `MiaNavHost` with 4-tab Material 3 Expressive `NavigationBar` (`Beranda`, `Nilai`, `Presensi`, `Profil`).

- [ ] **Step 1: Write failing startup gate test (Review Focus #5)**

```kotlin
// StartupGateTest.kt
@Test fun resolveStartDestination_opensMainWhenCachedProfileExistsEvenWithoutActiveSession() {
    assertEquals(StartDestination.MAIN, resolveStartDestination(hasSessionCookie = false, hasCachedProfile = true))
    assertEquals(StartDestination.LOGIN, resolveStartDestination(hasSessionCookie = false, hasCachedProfile = false))
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `./gradlew :app:testDebugUnitTest --tests id.its.mia.navigation.StartupGateTest`
Expected: FAIL.

- [ ] **Step 3: Implement `MiaDestinations.kt`, `MiaNavHost.kt`, and wire `MainActivity.kt`**

- `MiaNavHost`: renders 4-tab Material 3 Expressive `NavigationBar` on top-level tabs (`Beranda`, `Nilai`, `Presensi`, `Profil`), detail routes (`attendance/{idKelas}`, `profile/biodata`, `profile/cuti`, `profile/settings`), and `login` route.
- Wire `ForegroundSilentRefreshHost` inside `MainActivity` so when `sessionState == EXPIRED` in foreground, it triggers 1x silent refresh before keeping `SessionExpiredBanner` visible.
- On successful login, schedule `GradeSyncScheduler.schedule(prefs.gradeCheckIntervalHours)` if enabled.

- [ ] **Step 4: Run full unit test suite & assemble debug APK**

Run: `./gradlew :app:testDebugUnitTest :app:assembleDebug`
Expected: All unit tests PASS, `BUILD SUCCESSFUL`, debug APK produced at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/id/its/mia/navigation app/src/main/java/id/its/mia/MainActivity.kt app/src/test/java/id/its/mia/navigation
git commit -m "feat(nav): wire expressive 4-tab navigation shell and offline startup gate"
```
