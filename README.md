<p align="center">
  <img src="assets/logo.png" alt="Λογότυπο Μέρα Πρώτη" width="128" />
</p>

# Μέρα Πρώτη

Offline-first εφαρμογή Android (Kotlin / Jetpack Compose / Material 3) αποκλειστικά στα Ελληνικά για την καθημερινή παρακολούθηση νεογνού από την πρώτη ημέρα (`applicationId = "gr.meraproti.app"`, πρώην `DayOne` / `com.dayone.app`): θηλασμοί, συμπλήρωμα γάλακτος, πάνες, βάρος, διαδραστικά γραφήματα χρονοσειρών και κοινοποιήσιμες συνόψεις.

## Βασικές Λειτουργίες

- **Μηνιαίο Ημερολόγιο (`CalendarScreen`)**:
  - Κλασικό 7-στήλο μηνιαίο πλέγμα με επισήμανση της ημέρας γέννησης (**«Μέρα 1η»**) και της σημερινής ημέρας.
  - Προβολή ημερήσιων δεικτών ανά κελί (θηλασμοί, συμπλήρωμα `ml`, δείκτης `ml/θηλ.`, πραγματική ζύγιση).
  - Δυναμικό chip **«Σήμερα»** στην κεφαλίδα του μήνα, το οποίο εμφανίζεται μόνο όταν ο χρήστης περιηγείται εκτός τρέχοντος μήνα.
  - Πολλαπλή επιλογή ημερών (παρατεταμένο πάτημα + σύρσιμο) για υπολογισμό και κοινοποίηση σύνοψης επιλεγμένων ημερών.
  - Κάρτα μηνιαίας σύνοψης με στατιστικά, τελευταίο βάρος, μεταβολή βάρους (`Δ`) και εξαγωγή κειμένου.
- **Ημερήσια Καταγραφή (`DayEntryScreen`)**:
  - Διαχείριση χρονικών διαστημάτων ταΐσματος (`BREAST`, `SUPPLEMENT`, `MIXED`) με σημειώσεις και αυτόματο υπολογισμό ημερήσιου συμπληρώματος.
  - Μονογραμμική παράγωγη ένδειξη μητρικού θηλασμού (`✓` / `✕`) και συμπαγές badge «Σύνολο συμπληρώματος» στο ίδιο `Row`.
  - Καταγραφή πανών (ουρήσεις / κενώσεις) και βάρους με carry-forward από προηγούμενη μέτρηση και υπολογισμό μεταβολής από προηγούμενη ζύγιση / γέννηση.
  - Ειδοποιήσεις νέων ιστορικών ρεκόρ κατά την αποθήκευση.
  - Γρήγορη **Αποθήκευση** (`Check`) και **Σύνοψη ημέρας** από την επάνω μπάρα.
- **Γραφήματα Χρονοσειρών (`TimeSeriesScreen`)**:
  - Διαδραστικά γραφήματα για θηλασμούς, βάρος, συμπλήρωμα (`ml`), `ml/θηλ.`, κενώσεις και ουρήσεις.
  - Επιλογή χρονικού εύρους (`7 ημ.`, `14 ημ.`, `30 ημ.`, `Μήνας`) και λεπτομέρειες επιλεγμένου σημείου.
- **Προφίλ Νεογνού (`BabyProfileScreen`)**:
  - Onboarding και επεξεργασία στοιχείων νεογνού (όνομα, φύλο, ημερομηνία γέννησης, τοπική φωτογραφία προφίλ, ειδοποιήσεις ρεκόρ).
- **Εξαγωγή, Ενημέρωση Ιστορικού & Πλήρης Διαγραφή (`GoogleSheetsSyncScreen`)**:
  - Χειροκίνητη, πλήρως τοπική (offline-first) εξαγωγή και εισαγωγή ιστορικού σε μορφή CSV (με προστασία CSV formula injection) καθώς και XLSX συμβατή με Google Sheets, με προεπισκόπηση αλλαγών και επιλογή στρατηγικής (`Merge/Upsert` ή `Replace All`) — χωρίς cloud backend, σύνδεση λογαριασμού ή αυτόματο background sync.
  - **Πλήρης διαγραφή / reset δεδομένων** από το UI με διπλή επιβεβαίωση (δεύτερος διάλογος με υποχρεωτικό πλαίσιο αποδοχής), η οποία διαγράφει όλες τις ημερήσιες καταγραφές, τα διαστήματα ταΐσματος, το προφίλ νεογνού, τις τοπικές φωτογραφίες (`baby_photos/`), τη cache avatar και τα τοπικά αρχεία εξαγωγής (`exports/`).
- **Θέμα & UX**:
  - Ζεστή οργανική παλέτα (φωτεινό & νυχτερινό θέμα με συμμόρφωση WCAG AA).
  - Ελληνική τυπογραφία με σταθερά πλάτη αριθμών (`tnum`), `DayOneMotion` και `DayOneHaptics`.

## Μετάβαση από το παλιό `com.dayone.app`

Η εφαρμογή **Μέρα Πρώτη** χρησιμοποιεί νέο `applicationId = "gr.meraproti.app"` (με `FileProvider` authority `gr.meraproti.app.fileprovider`), ώστε να εγκαθίσταται ως ανεξάρτητη εφαρμογή Android. Δεν υπάρχει cloud backend ή αυτόματος συγχρονισμός. Για μετάβαση από την παλαιότερη έκδοση `com.dayone.app`:
1. Ανοίξτε την παλιά εφαρμογή (`com.dayone.app`) → **Εξαγωγή & Ενημέρωση ιστορικού** → κάντε εξαγωγή σε **XLSX** ή **CSV** και αποθηκεύστε το αρχείο στη συσκευή σας.
2. Εγκαταστήστε τη **Μέρα Πρώτη** (`gr.meraproti.app`).
3. Συμπληρώστε ξανά το προφίλ νεογνού (όνομα, φύλο, ημερομηνία γέννησης και προαιρετικά φωτογραφία).
4. Μεταβείτε στην **Εξαγωγή & Ενημέρωση ιστορικού** → επιλέξτε το αρχείο CSV/XLSX → επιβεβαιώστε την εισαγωγή (`Merge/Upsert` ή `Replace All`).

## Εύρος Εξαγωγής / Backup & Απόρρητο

- **Τι περιλαμβάνει το export (CSV/XLSX)**:
  - Όλες τις ημερήσιες καταγραφές (`Ημερήσια_Σύνοψη`: ημερομηνία, μητρικός θηλασμός, πλήθος θηλασμών, σύνολο συμπληρώματος, πάνες, βάρος, ένδειξη πραγματικής ζύγισης, KPI `ml/θηλ.`).
  - Όλα τα χρονικά διαστήματα ταΐσματος (`Χρονικά_Διαστήματα_Ταΐσματος`: ημερομηνία, αύξων αριθμός, ώρα έναρξης, συμπλήρωμα `ml`, τύπος/σημείωση).
- **Τι ΔΕΝ περιλαμβάνει το export (CSV/XLSX)**:
  - Προφίλ νεογνού (όνομα, φύλο, ημερομηνία γέννησης).
  - Τοπική φωτογραφία προφίλ (`baby_photos/`).
  - Ρυθμίσεις εφαρμογής (π.χ. ειδοποιήσεις ιστορικών ρεκόρ, επιλογή φωτεινού/νυχτερινού θέματος).
- **Πολιτική Android Auto Backup**: Επειδή η εφαρμογή είναι αυστηρά offline-first και διαχειρίζεται ευαίσθητα δεδομένα φροντίδας νεογνού, έχει οριστεί `android:allowBackup="false"` στο `AndroidManifest.xml`, σε συνδυασμό με τα `backup_rules.xml` (API 26–30) και `data_extraction_rules.xml` (API 31+, τόσο για `<cloud-backup>` όσο και για `<device-transfer>`). Έτσι εξαιρούνται ρητά η βάση Room (`dayone.db`), οι τοπικές φωτογραφίες (`baby_photos/`), τα εξαγόμενα αρχεία (`exports/`) και τα `sharedpref` από αυτόματα cloud backups και μεταφορές συσκευής.

## Αρχιτεκτονική

Η εφαρμογή ακολουθεί καθαρή διαστρωματωμένη αρχιτεκτονική (MVVM + Use Cases + Repository). Το `applicationId` είναι `gr.meraproti.app`, ενώ το εσωτερικό Kotlin `namespace` διατηρείται ως `com.dayone.app` για συμβατότητα με τα εξαγόμενα Room schemas της Φάσης 1:

```text
app/src/main/kotlin/com/dayone/app/
├── domain/
│   ├── model/         # Μοντέλα domain (DayRecord, FeedingSlot, BabyProfile, TimeSeries κ.ά.)
│   ├── formatter/     # Ελληνικοί μορφοποιητές (τίτλος νεογνού, βάρος, KPI, κοινοποίηση)
│   ├── repository/    # Διεπαφή DayOneRepository
│   ├── sheets/        # Modular spreadsheet codec:
│   │   ├── GoogleSheetsCodec.kt             # Δημόσια πρόσοψη (exportToXlsx, exportToCsv, parse)
│   │   ├── GoogleSheetsCsvCodec.kt          # CSV encoder/decoder + formula neutralization
│   │   ├── GoogleSheetsXlsxCodec.kt         # XLSX ZIP/OOXML encoder/decoder (XXE-hardened)
│   │   ├── GoogleSheetsValidationHelpers.kt # Schema matching, parsing & domain bounds
│   │   └── GoogleSheetsModels.kt            # Μοντέλα & GoogleSheetsSchema
│   ├── storage/       # Διεπαφές BabyPhotoStore & ExportFileCleaner
│   ├── usecase/       # Επιχειρησιακή λογική (βάρος, δέλτα, χρονοσειρές, ρεκόρ, σύνοψη, reset)
│   └── validation/    # Κανόνες εγκυρότητας εισόδου
├── data/
│   ├── local/         # Room Database (v5, migrations 1→5), DAO, Entities, διαχείριση αρχείων
│   ├── mapper/        # Μετατροπές Room Entities <-> Domain Models
│   └── repository/    # Υλοποίηση DayOneRepositoryImpl
├── di/
│   └── AppContainer.kt # Χειροκίνητη έγχυση εξαρτήσεων (Application container)
└── ui/
    ├── calendar/      # CalendarScreen, πλέγμα μήνα, κελιά, μηνιαία σύνοψη, ViewModel
    ├── dayentry/      # DayEntryScreen, διάλογος ταΐσματος, ενότητες βάρους/πανών, ViewModel
    ├── timeseries/    # TimeSeriesScreen, καμβάς γραφήματος, ViewModel
    ├── profile/       # BabyProfileScreen, ViewModel
    ├── sheets/        # GoogleSheetsSyncScreen (export/import & reset), ViewModel
    ├── welcome/       # WelcomeScreen (με το νέο λογότυπο «Μέρα Πρώτη»)
    ├── components/    # Κοινά UI components (BabyAvatar, DayOneSectionCard, AutoSizeSingleLineText κ.ά.)
    ├── navigation/    # DayOneRoute
    └── theme/         # Χρώματα, τυπογραφία, κίνηση (DayOneMotion) και απτική αντίδραση
```

## Τεχνολογίες & Εκδόσεις

- **Γλώσσα**: Kotlin `2.3.20` (JDK 17)
- **Android Gradle Plugin**: `9.0.1` • **Gradle Wrapper**: `9.1.0`
- **SDK**: `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`
- **UI**: Jetpack Compose (BOM `2026.03.01`), Material 3, Material Icons Extended
- **Βάση Δεδομένων**: Room `2.8.4` (KSP, exported schemas `1.json`–`5.json`)
- **Ασύγχρονη εκτέλεση**: Kotlin Coroutines & Flow (`StateFlow`)
- **Δοκιμές**: JUnit 4, `kotlinx-coroutines-test`, Room `MigrationTestHelper`, Compose UI Testing (`androidTest`)

## Build, Release Readiness & Δοκιμές

```bash
# Εκτέλεση όλων των unit tests
./gradlew testDebugUnitTest

# Μεταγλώττιση και δημιουργία instrumented test APK (androidTest)
./gradlew assembleDebugAndroidTest

# Εκτέλεση instrumented tests (όταν υπάρχει συνδεδεμένη συσκευή ή emulator)
./gradlew connectedDebugAndroidTest

# Έλεγχος Android Lint
./gradlew lintDebug

# Δημιουργία debug APK (app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug

# Δημιουργία release APK με R8/minify & resource shrinking
./gradlew assembleRelease
```

### Release Signing (GitHub Secrets / Environment Variables)

Κανένα keystore ή κλειδί υπογραφής δεν αποθηκεύεται στο αποθετήριο. Το `app/build.gradle.kts` διαβάζει προαιρετικά τις παρακάτω μεταβλητές περιβάλλοντος (ή GitHub Actions Secrets σε release workflow) για υπογεγραμμένα `release` builds:

- `MERAPROTI_KEYSTORE_PATH`: απόλυτη διαδρομή προς το αρχείο `.jks` / `.keystore`
- `MERAPROTI_KEYSTORE_PASSWORD`: κωδικός του keystore
- `MERAPROTI_KEY_ALIAS`: alias του κλειδιού υπογραφής
- `MERAPROTI_KEY_PASSWORD`: κωδικός του κλειδιού

Αν λείπουν οι μεταβλητές, το `./gradlew assembleRelease` ολοκληρώνεται ως ανυπόγραφο minified APK για επαλήθευση R8/ProGuard.

### CI Build & Λήψη Debug APK (GitHub Actions)

Το workflow [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) εκτελεί αυτόματα:
1. `./gradlew testDebugUnitTest` (με artifact **`meraproti-unit-test-report`**)
2. `./gradlew compileDebugAndroidTestKotlin` (επιβεβαίωση μεταγλώττισης των `androidTest` suites)
3. `./gradlew lintDebug` (report-only, με artifact **`meraproti-lint-report`**)
4. `./gradlew assembleDebug` (με artifact **`meraproti-debug-apk`**)

Για να κατεβάσετε το έτοιμο debug APK:
1. Ανοίξτε την καρτέλα **Actions** του αποθετηρίου στο GitHub.
2. Επιλέξτε το πιο πρόσφατο επιτυχημένο run του **Build & Verify Μέρα Πρώτη**.
3. Κατεβάστε το artifact **`meraproti-debug-apk`** από την ενότητα **Artifacts** (διατηρείται για 30 ημέρες).

## License & Attribution

- **Πηγαίος Κώδικας, Ενσωματωμένα UI Strings & Τεκμηρίωση (`Apache License 2.0`)**: Ο πηγαίος κώδικας της εφαρμογής, τα ενσωματωμένα UI strings (ελληνικά κείμενα διεπαφής στα Kotlin αρχεία και στο `strings.xml`), τα build scripts, τα tests και το `README.md` διατίθενται υπό την άδεια **Apache License 2.0** (`Copyright © 2026 Sotiris Gkouzias`). Δείτε το πλήρες κείμενο στο αρχείο [`LICENSE`](LICENSE).
- **Λογότυπο & Brand Assets (`© 2026 Sotiris Gkouzias`)**: Το λογότυπο **Μέρα Πρώτη** (`assets/logo.png`, `app/src/main/res/drawable-nodpi/logo.webp`), τα εικονίδια launcher (`ic_launcher*`) και το badge (`dayone_sun_badge.png`) διατηρούν ξεχωριστή σημείωση πνευματικών δικαιωμάτων **`© 2026 Sotiris Gkouzias`**. Η άδεια Apache 2.0 δεν παραχωρεί δικαιώματα εμπορικής χρήσης ή παραπλανητικής επαναχρησιμοποίησης της εμπορικής ταυτότητας/λογοτύπου χωρίς ρητή άδεια.
- **Υποχρέωση Απόδοσης (Attribution)**: Για οποιαδήποτε αντιγραφή, αναδιανομή ή επαναχρησιμοποίηση του κώδικα, των brand assets ή της τεκμηρίωσης απαιτείται ρητή αναφορά στον δημιουργό (**Sotiris Gkouzias**) και διατήρηση των ειδοποιήσεων πνευματικών δικαιωμάτων και άδειας.
