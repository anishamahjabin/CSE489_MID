SMART GEO-TAGGED LANDMARKS - CSE489 Lab Exam (v5)
=================================================

Before building: add your personal API key to local.properties (project root):
    landmark.apiKey=YOUR_KEY
Gradle copies it into BuildConfig.API_KEY, and ApiConfig.API_KEY
(app/src/main/java/com/cse489/landmarks/data/remote/ApiConfig.kt) reads it from
there. local.properties is git-ignored, so the key is never committed. If it is
missing, the app shows an "API key missing" dialog and every request fails
with HTTP 403.

Build: open the project in Android Studio (or run ./gradlew assembleDebug).
minSdk 26, targetSdk/compileSdk 37, AGP 9.4.1, Gradle 9.6.0.


1. Project Overview
-------------------
An Android app (Kotlin, XML Views, Fragments, ViewBinding) that talks to the
faculty REST API (https://labs.anontech.info/cse489/exm3/api.php) to view,
visit, add, delete and restore geo-tagged landmarks. Scores are computed by
the server; the app only displays them. Everything works from a local Room
cache, so the app stays usable offline, and visits made offline are queued
and synced later by WorkManager.

Bottom navigation has 4 tabs in this order: Map, Landmarks, Activity, Add/View.


2. Features Implemented
-----------------------
- Map tab: OpenStreetMap (osmdroid) centred on Bangladesh (23.685, 90.356,
  zoom 7). One marker per landmark. Marker colour goes red -> yellow -> green,
  normalised between the lowest and highest score in the current data (grey if
  a landmark has no score; yellow if all scores are equal). A legend shows the
  range. Tapping a marker opens a details dialog (image, score, visits, average
  distance, coordinates) with a Visit button.
- Landmarks tab: list with image, title and score (plus visit count and
  average distance). Sort by score (high->low / low->high), filter by minimum
  score, pull-to-refresh, and a Visit button on each item. Empty state text.
- Visit: asks for location permission at runtime, gets the current GPS position
  (FusedLocationProviderClient.getCurrentLocation, with last known location as a
  fallback), saves the visit in Room as QUEUED and enqueues the background
  worker. The UI thread is never blocked. The distance comes only from
  get_job_status. When the job finishes, a Snackbar shows the distance; on
  failure an error dialog is shown. Each result is shown only once
  (resultShown flag in Room).
- Activity tab: visit history from Room, newest first, with landmark name, visit
  time and distance (or Queued / Pending / Failed + reason). Updates live.
- Add/View tab: form with title, latitude and longitude (auto-filled from GPS,
  editable, validated) and an image from the Android Photo Picker. The image
  is resized (max 1280 px) and compressed to JPEG, then uploaded as
  multipart/form-data. Below the form: the current landmarks with a Delete
  button (with confirmation), and a "Deleted" section with Restore.
  Add/delete/restore need internet; when offline an error dialog explains this.
- Soft delete: deleted landmarks are hidden from the list and the map using a
  local isDeleted flag. Refreshing keeps locally deleted rows.
- Offline: cached landmarks and visit history are shown offline, a red
  "Offline" banner appears, and queued visits sync automatically on reconnect.
- Error handling: Toast/Snackbar for success, dialogs for errors. Readable
  messages for HTTP 403 (invalid/expired key), 404, 5xx, timeouts, no
  internet and unexpected responses.


3. API Usage
------------
Base URL: https://labs.anontech.info/cse489/exm3/api.php
The key is added to every request as ?key=... by an OkHttp interceptor.
All responses are read as raw text and parsed leniently with Gson (all DTO
fields are nullable, unknown fields are ignored, one bad item does not break
the list). A non-2xx status or an {"error": ...} body becomes an ApiException.

- GET  ?action=get_landmarks
    Read into LandmarkDto: id, title, lat, lon, image, score, visit_count,
    avg_distance. Accepts a plain JSON array or an object wrapping an array.
    A relative image path is turned into a full URL (relative to the exm3/
    folder, or to the host if it starts with "/").
- POST ?action=visit_landmark   JSON body {landmark_id, user_lat, user_lon}
    Response {job_id, status:"pending"}; job_id is stored on the visit.
- GET  ?action=get_job_status&job_id=N
    Polled until status is "done"; then "distance" is saved.
    404 job_not_found marks the visit as failed.
- POST ?action=create_landmark  multipart/form-data: title, lat, lon, image (JPEG file)
- POST ?action=delete_landmark  /  ?action=restore_landmark
    Sent as form fields id and landmark_id. If the server answers 400/422 the
    same request is retried once as a JSON body.

Assumptions (the server was unreachable during development, so these could
NOT be checked against real responses; see Ai_usage.txt):
- field names for create/delete/restore (title/lat/lon/image, id/landmark_id)
- the format of image paths
- distances are in metres (shown as "123.45 m")
- how deleted items appear: the app accepts deleted / is_deleted / deleted_at /
  status="deleted" markers, and also handles them simply being left out.


4. Offline Strategy
-------------------
- Room is the single source of truth. Screens observe Room Flows through
  ViewModels; network results are written to Room, never shown directly.
- Refresh replaces the landmarks table in one transaction (no empty flash) and
  keeps rows the user deleted locally so they can still be restored.
- Images are cached on disk by Coil, and map tiles by osmdroid, after the first
  online view.
- Visits are always written to Room first (status QUEUED), so they are never
  lost, even if the app is killed.
- One unique WorkManager CoroutineWorker (VisitSyncWorker) with a CONNECTED
  network constraint and exponential backoff (starting at 10 s):
    1. sends every QUEUED visit, stores job_id, marks it PENDING;
    2. polls get_job_status for PENDING visits every 2.5 s for up to ~60 s;
       done -> save distance, mark DONE, refresh landmarks;
    3. still pending, no internet, timeout or HTTP 5xx -> Result.retry();
       HTTP 403/404/other 4xx or a deleted landmark -> mark FAILED (no retry).
  The worker is enqueued on every visit, on app start if QUEUED/PENDING visits
  exist, and when connectivity returns. WorkManager persists it, so polling
  continues after the app is killed or the phone restarts.


5. Architecture Used
--------------------
MVVM + Repository, with a small manual service locator (no Hilt).

  UI (Fragments + ViewBinding)
     -> ViewModels (StateFlow, one-time events via Channel)
        -> LandmarkRepository
           -> Room (AppDatabase: landmarks, visits)   <- single source of truth
           -> ApiClient (Retrofit + OkHttp + Gson)
  VisitSyncWorker (WorkManager) writes results to Room; the UI updates by itself.

Packages:
  data/remote  ApiConfig, ApiService (Retrofit), ApiClient, DTOs, ApiException
  data/local   Room entities, DAOs, AppDatabase
  data         LandmarkRepository
  work         VisitSyncWorker, SyncScheduler
  ui           MainActivity (+ bottom nav, offline banner, visit results),
               map/, landmarks/, activity/, add/, common/VisitHelper
  util         NetworkMonitor, LocationHelper, ImageCompressor, ScoreColors,
               Formatters, error messages and dialog helpers

Libraries: Retrofit, OkHttp, Gson, Room (KSP), WorkManager, Coil, osmdroid,
Play Services Location, Navigation Component, Material Components, Kotlin
coroutines/Flow.


6. Challenges Faced
-------------------
- The visit API is asynchronous: visit_landmark only returns a job_id. Polling
  had to happen in the background and survive app restarts, so it runs inside
  the same WorkManager worker that drains the offline queue.
- Choosing which errors to retry: network errors and 5xx are temporary
  (retry with backoff), while 403/404/4xx are permanent (mark the visit failed)
  so the worker does not retry forever.
- Showing each visit result exactly once, even after rotation or app restart
  (resultShown column plus an in-memory guard).
- Keeping locally deleted landmarks while still replacing the cache atomically
  on refresh.
- File upload must be multipart/form-data (raw JSON leaves $_FILES empty).
  Large photos are resized and compressed before upload.
- The API server refused all connections during development, so the
  undocumented request/response details could not be checked. The parsing was
  made tolerant (nullable fields, several accepted formats) and the remaining
  assumptions are listed above.
- Edge-to-edge layout is enforced on new Android versions, so window insets
  are handled manually in MainActivity.
