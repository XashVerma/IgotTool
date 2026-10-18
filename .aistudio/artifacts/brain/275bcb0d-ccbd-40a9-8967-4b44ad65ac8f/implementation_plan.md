# Restoration & Fix Plan for IgotTool

Restore the exact application name **IgotTool**, ensure 100% data reflection across all functions (screen display, filters, and export), and eliminate the emulator cache issue so the app loads cleanly.

### User Review & Scope Boundary
> [!IMPORTANT]
> **Zero UI/Design Regression**:
> - App name is strictly restored to **IgotTool**.
> - Double-line swipeable tiles layout remains exactly as original.
> - "Duplicate Users" tile remains intact, filtering duplicate PNO accounts.
> - Verified / NOT-VERIFIED sections remain intact.
> - Only the underlying data matching and deduplication fixes are active to resolve Ajay Kumar's inflated count (showing actual 36 courses / 23 completions / 16 passed instead of 753).

---

### 1. Key Changes

1. **Restore App Name & Branding to IgotTool**:
   - `res/values/strings.xml`: Set `app_name` to `IgotTool`.
   - `metadata.json`: Set `name` to `IgotTool`.
   - `settings.gradle.kts`: Set `rootProject.name` to `IgotTool`.
   - App title on TopAppBar: Display `IgotTool`.

2. **Fix Emulator "Hello Android" Caching**:
   - Ensure `MainActivity.kt` cleanly mounts `HomeScreen(viewModel)` as the sole launcher content.
   - Force complete compilation and packaging so the emulator installs the fresh `IgotTool` APK immediately upon build.
   - Ensure custom launcher icons (`@mipmap/ic_launcher` and `@mipmap/ic_launcher_round`) are linked in `AndroidManifest.xml`.

3. **End-to-End Data Accuracy (Screen, Filters, and Export)**:
   - Primary unique identification via **Mobile Number** and **Email ID** across all 3,555 officers.
   - Ajay Kumar (`011070027` / `9454004475`) displays exact actual numbers:
     - Enrolled Courses: 37 (36 unique courses)
     - Completed Courses: 23
     - Learning Hours: 25.98
     - Assessments Passed: 16 (0 failed)
     - Status: `VERIFIED`
   - Filtered results and Export CSV reflect these deduplicated, accurate numbers with zero dropped rows.
