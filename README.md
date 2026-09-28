# GovLearning Analytics

**GovLearning Analytics** is a native Android application built with Kotlin and Jetpack Compose for civil services training intelligence (Karmayogi and Police Department training analytics).

## Ported Features
- **Data Ingestion & Streaming CSV Parser**:
  - Ingests both **Course Progress CSV** and **Master Users Directory CSV**.
  - Intelligent schema classification, delimiter sniffing, and UTF-8 decoding.
  - PNO extraction and normalization for 8/9 digit police personnel numbers.
  - Deduplication engine merging multiple attempts per user per course.
  - Duplicate detection identifying duplicate PNO or phone entries in master records.
- **6 Interactive KPI Metric Filter Tiles**:
  - Total Enrolled (Unique enrollments)
  - Completed (100% or Completed status)
  - In-Progress (1% to 99% progress)
  - Not Started (0% progress)
  - Not Enrolled (Calculates exact master officers who have not enrolled in selected courses)
  - Duplicate Users (Duplicate PNO/Phone entries in master directory)
  - Multi-selection support: tapping tiles dynamically filters the dashboard.
- **Power Slicers (Multi-Filters)**:
  - Course multi-select slicer with real-time enrollment counts and instant search.
  - Posting Place multi-select slicer with officer counts and search.
  - Select All / Clear shortcuts.
- **Two Analytical Views**:
  - **Standard Table View**: Searchable list of officers with PNO, designation, posting, course, progress bar %, status badge, sorting, and detail view.
  - **Compliance Matrix View (x/y Linear Tracker)**: Horizontal scrollable compliance sheet mapping each officer against selected courses with completion indicators (✓ Done, ⏳ %, ✗ Pending) and total ratio (e.g. 4/5, 80%).
- **Summary Ranking Widgets**:
  - Courses by Enrollment: Stacked progress bars showing completed, in-progress, and not started breakdown.
  - Top Active Officers: Ranked by total number of completed training courses.
- **Officer Profile & Service Record Dialog**:
  - Profile & Monthly Training Timeline: Horizontally scrollable timeline of training activity by month.
  - Active course progress card with batch and certificate information.
  - Full list of all enrolled courses.
  - Master identity grid.
  - UP Police Personal Detail Portal integration with browser link and in-app WebView.
- **Cloud & Google Drive / Sheet Sync**:
  - Direct CSV fetching from Google Drive and Google Sheets public links.
- **Export & Sharing**:
  - Generates standard table CSV or Matrix compliance CSV and shares directly via the Android Sharesheet.
- **Realistic Demo Dataset**:
  - Preloaded with realistic UP Police / Karmayogi training data across 10 postings and 8 core courses.
