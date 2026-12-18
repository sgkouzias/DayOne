<p align="center">
  <img src="assets/logo.png" alt="DayOne logo" width="128" />
</p>

# DayOne

Offline-first εφαρμογή Android (Kotlin / Jetpack Compose / Material 3) στα Ελληνικά για την καθημερινή παρακολούθηση νεογνού από την πρώτη ημέρα: θηλασμοί, συμπλήρωμα γάλακτος, πάνες, βάρος, διαδραστικά γραφήματα χρονοσειρών και κοινοποιήσιμες συνόψεις.

## Βασικές Λειτουργίες

- **Μηνιαίο Ημερολόγιο (`CalendarScreen`)**:
  - Κλασικό 7-στήλο μηνιαίο πλέγμα με επισήμανση της ημέρας γέννησης (`DayOne`) και της σημερινής ημέρας.
  - Προβολή ημερήσιων δεικτών ανά κελί (θηλασμοί, συμπλήρωμα `ml`, δείκτης `ml/θηλ.`, πραγματική ζύγιση).
  - Δυναμικό chip **«Σήμερα»** στην κεφαλίδα του μήνα, το οποίο εμφανίζεται μόνο όταν ο χρήστης περιηγείται εκτός τρέχοντος μήνα.
  - Πολλαπλή επιλογή ημερών (παρατεταμένο πάτημα + σύρσιμο) για υπολογισμό και κοινοποίηση σύνοψης επιλεγμένων ημερών.
  - Κάρτα μηνιαίας σύνοψης με στατιστικά, τελευταίο βάρος, μεταβολή βάρους (`Δ`) και εξαγωγή κειμένου.
- **Ημερήσια Καταγραφή (`DayEntryScreen`)**:
  - Διαχείριση χρονικών διαστημάτων ταΐσματος (`BREAST`, `SUPPLEMENT`, `MIXED`) με σημειώσεις και αυτόματο υπολογισμό ημερήσιου συμπληρώματος.
  - Καταγραφή πανών (ουρήσεις / κενώσεις) και βάρους με carry-forward από προηγούμενη μέτρηση και υπολογισμό μεταβολής από προηγούμενη ζύγιση / γέννηση.
  - Ειδοποιήσεις νέων ιστορικών ρεκόρ κατά την αποθήκευση.
  - Γρήγορη **Αποθήκευση** και **Σύνοψη ημέρας** από την επάνω μπάρα.
- **Γραφήματα Χρονοσειρών (`TimeSeriesScreen`)**:
  - Διαδραστικά γραφήματα για θηλασμούς, βάρος, συμπλήρωμα (`ml`), `ml/θηλ.`, κενώσεις και ουρήσεις.
  - Επιλογή χρονικού εύρους (`7 ημ.`, `14 ημ.`, `30 ημ.`, `Μήνας`) και λεπτομέρειες επιλεγμένου σημείου.
- **Προφίλ Νεογνού (`BabyProfileScreen`)**:
  - Onboarding και επεξεργασία στοιχείων νεογνού (όνομα, φύλο, ημερομηνία γέννησης, τοπική φωτογραφία προφίλ, ειδοποιήσεις ρεκόρ).
- **Εξαγωγή & Ενημέρωση Ιστορικού (`GoogleSheetsSyncScreen`)**:
  - Εξαγωγή και εισαγωγή ιστορικού σε μορφή CSV συμβατή με Google Sheets, με προεπισκόπηση αλλαγών και επιλογή στρατηγικής εισαγωγής.
- **Θέμα & UX**:
  - Ζεστή οργανική παλέτα (φωτεινό & νυχτερινό θέμα με συμμόρφωση WCAG AA).
  - Ελληνική τυπογραφία με σταθερά πλάτη αριθμών (`tnum`), `DayOneMotion` και `DayOneHaptics`.

## Αρχιτεκτονική

Η εφαρμογή ακολουθεί καθαρή διαστρωματωμένη αρχιτεκτονική (MVVM + Use Cases + Repository) κάτω από το `com.dayone.app`:

```text
app/src/main/kotlin/com/dayone/app/
├── domain/
│   ├── model/         # Μοντέλα domain (DayRecord, FeedingSlot, BabyProfile, TimeSeries κ.ά.)
│   ├── formatter/     # Ελληνικοί μορφοποιητές (τίτλος νεογνού, βάρος, KPI, κοινοποίηση)
│   ├── repository/    # Διεπαφή DayOneRepository
│   ├── sheets/        # Κωδικοποίηση/αποκωδικοποίηση CSV για Google Sheets
│   ├── storage/       # Διεπαφή αποθήκευσης φωτογραφίας προφίλ
│   ├── usecase/       # Επιχειρησιακή λογική (βάρος, δέλτα, χρονοσειρές, ρεκόρ, σύνοψη)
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
    ├── sheets/        # GoogleSheetsSyncScreen, προεπισκόπηση εισαγωγής, ViewModel
    ├── welcome/       # WelcomeScreen
    ├── components/    # Κοινά UI components (DayOneSectionCard, AutoSizeSingleLineText κ.ά.)
    ├── navigation/    # DayOneRoute & DayOneNavHost
    └── theme/         # Χρώματα, τυπογραφία, κίνηση (DayOneMotion) και απτική αντίδραση
```

## Τεχνολογίες & Εκδόσεις

- **Γλώσσα**: Kotlin `2.3.20` (JDK 17)
- **Android Gradle Plugin**: `9.0.1` • **Gradle Wrapper**: `9.1.0`
- **SDK**: `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`
- **UI**: Jetpack Compose (BOM `2026.03.01`), Material 3, Material Icons Extended
- **Βάση Δεδομένων**: Room `2.8.4` (KSP)
- **Ασύγχρονη εκτέλεση**: Kotlin Coroutines & Flow (`StateFlow`)
- **Δοκιμές**: JUnit 4 & `kotlinx-coroutines-test`

## Build & Δοκιμές

```bash
# Εκτέλεση όλων των unit tests
./gradlew testDebugUnitTest

# Δημιουργία debug APK (παράγεται στο app/build/outputs/apk/debug/app-debug.apk)
./gradlew assembleDebug
```

## License & Attribution

- **Πηγαίος Κώδικας**: Διατίθεται υπό την άδεια **Apache License 2.0** (`Copyright © 2026 Sotiris Gkouzias`). Δείτε το πλήρες κείμενο στο αρχείο [`LICENSE`](LICENSE).
- **Λογότυπο, Εικόνες & Συνοδευτικά Κείμενα**: Όλα τα συνοδευτικά δημιουργικά στοιχεία του αποθετηρίου — συμπεριλαμβανομένων του λογοτύπου (`assets/logo.png`, εικονιδίων launcher & badges), των εικόνων, των κειμένων διεπαφής και της τεκμηρίωσης — φέρουν πνευματικά δικαιώματα **`© 2026 Sotiris Gkouzias`**.
- **Υποχρέωση Απόδοσης (Attribution)**: Για οποιαδήποτε αντιγραφή, αναδιανομή ή επαναχρησιμοποίηση του κώδικα, του λογοτύπου, των εικόνων ή των συνοδευτικών κειμένων απαιτείται ρητή αναφορά στον δημιουργό (**Sotiris Gkouzias**) και διατήρηση των ειδοποιήσεων πνευματικών δικαιωμάτων και άδειας.
