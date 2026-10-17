# Fix: Populate & Link Data for Verified and Not-Verified Tiles

Resolve the issue where the Verified and Not-Verified tiles show 0 / no data by populating the demo dataset, enhancing file parser header matching, and guaranteeing data persistence across all upload scenarios.

---

## Root Causes Identified
1. **Demo Dataset (`SampleData.kt`)**: Sample records and master officers were initialized with default empty `profileStatus = ""`, causing the live app startup to show count `0` (0%) on both tiles.
2. **Parser Header Detection (`CsvParser.kt`)**: Exact matching could fail on variations like `Profile Status`, `profile_status`, `User Status`, or headers with BOM/whitespace/quotes.
3. **Master Synthesis (`CsvParser.kt`)**: In `synthesizeMasterFromProgress`, `profileStatus` was omitted when creating synthesized master officers from progress files.
4. **Data Cross-Linking (`GovLearningViewModel.kt`)**: Fallback linkage needed reinforcement so that whenever `profileStatus` exists on either progress or master, both views (and live KPI counters) reflect the verified/not-verified counts accurately.

---

## User Decision & Configuration
- **Demo Distribution**: ~80% Verified, ~20% Not-Verified.
- **Header Matching**: Flexible case-insensitive matching across `Profile_Status`, `Profile Status`, `User Status`, `Verification Status`, etc.

---

## Proposed Changes

### 1. `app/src/main/java/com/example/data/SampleData.kt`
- In `getSampleMasterOfficers()`: Assign `profileStatus = if (i % 5 == 0) "NOT-VERIFIED" else "VERIFIED"`.
- In `getSampleTrainingRecords()`: Pass `profileStatus = master.profileStatus` to all corresponding sample training records.

### 2. `app/src/main/java/com/example/data/CsvParser.kt`
- In `findColIndex`: Implement normalized matching that strips `_`, spaces, quotes, and BOM to match any form of `profile_status`, `profile status`, `user status`, etc.
- In `synthesizeMasterFromProgress`: Assign `profileStatus = r.profileStatus` to newly synthesized master officers and copy forward when merging.
- In `normalizeProfileStatus`: Support `VERIFIED`, `NOT-VERIFIED`, `NOT VERIFIED`, `UNVERIFIED`, and boolean flags (`Yes`/`No`).

### 3. `app/src/main/java/com/example/viewmodel/GovLearningViewModel.kt`
- In `recomputeFilteredData`: Ensure `verCount` and `notVerCount` scan all available records/masters with cross-linked fallback so tiles immediately show the correct counts and percentages.

---

## Verification Plan

### Automated Verification
- Run `compile_applet` to ensure successful compilation.

### Functional Verification
- Verify Verified tile displays live count and ~80% in demo data.
- Verify Not-Verified tile displays live count and ~20% in demo data.
- Verify clicking Verified tile filters table and matrix to show only Verified officers.
- Verify clicking Not-Verified tile filters table and matrix to show only Not-Verified officers.
- Verify uploaded CSV/XLSX files with any variant of `Profile_Status` populate the tiles correctly.
