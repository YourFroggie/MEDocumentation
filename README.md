# MEDocumentation — Aplikacja mobilna Android

Bezpieczna aplikacja mobilna napisana w języku **Kotlin** (**Jetpack Compose + Material Design 3**) do szyfrowanego przechowywania dokumentacji medycznej, wystawiania e-Recept oraz zarządzania wizytami z 4-poziomową kontrolą dostępu (RBAC) zgodną z zasadą minimalizacji danych RODO.

---

## 1. Cel i zakres aplikacji

Celem projektu jest zapewnienie pacjentom oraz personelowi medycznemu mobilnego systemu do gromadzenia i bezpiecznego udostępniania dokumentacji medycznej w modelu **Zero-Knowledge** (aplikacja nie przechowuje haseł szyfrujących pliki ani kodów e-Recept).

Aplikacja realizuje podział na **4 odrębne role użytkowników**:
- **Pacjent** — dodaje i szyfruje notatki, pliki z pamięci telefonu (`.txt`, `.pdf`, `.docx`, `.png`, `.jpg`) oraz skany wykonane aparatem, edytuje i usuwa własne dokumenty, nadaje i cofa lekarzom dostęp czasowy, umawia wizyty, akceptuje propozycje terminów z recepcji oraz odszyfrowuje otrzymane e-Recepty.
- **Lekarz** — przegląda i filtruje udostępnioną dokumentację pacjentów (po pacjencie, rodzaju i wyszukiwarce tekstowej), odszyfrowuje pliki podczas wizyty, wystawia zaszyfrowane e-Recepty (lustrzany obieg Zero-Knowledge) oraz kończy lub odwołuje wyłącznie potwierdzone wizyty.
- **Recepcjonista** — zarządza harmonogramem wizyt, wykrywa kolizje godzinowe u lekarzy, zatwierdza zgłoszenia lub proponuje inne terminy. Zgodnie z RODO nie ma dostępu do dokumentów, e-Recept ani medycznego celu wizyty.
- **Administrator** — zarządza kontami użytkowników (dodawanie lekarzy z walidacją 7-cyfrowego numeru PWZ oraz recepcjonistów, blokowanie i usuwanie kont) oraz ma wgląd wyłącznie w 4 zanonimizowane liczniki systemowe.

---

## 2. Specyfikacja wymagań funkcjonalnych i niefunkcjonalnych

### Wymagania funkcjonalne (FR)
1. **Pełny CRUD danych** — dodawanie, odczyt/deszyfrowanie, edycja metadanych (tytuł, rodzaj) oraz usuwanie własnych dokumentów medycznych z bazy i dysku; tworzenie, edycja statusów i usuwanie kont użytkowników; obsługa cyklu życia wizyt.
2. **Walidacja formularzy** — sprawdzanie poprawności adresu e-mail, 7-cyfrowego numeru PWZ lekarza oraz siły hasła (min. 6 znaków i cyfra) za pomocą wyrażeń regularnych (`InputValidator`).
3. **Wieloekranowy interfejs (10 widoków)** — Logowanie/Rejestracja, Sejf Pacjenta, Szczegóły i Deszyfrowanie Dokumentu, Udostępnianie Lekarzowi, Panel Badań Lekarza, Wystawianie e-Recepty, Wizyty, Panel Recepcji, Panel Administratora, Ustawienia.
4. **Nawigacja z zachowaniem stanu** — `Navigation Compose` z przekazywaniem parametrów (`detail/{docId}`) oraz zarządzanie stanem przez `MainViewModel` (`StateFlow`) i `rememberSaveable`.
5. **Trwałość danych** — relacyjna baza danych **SQLite3** (4 tabele z kluczami obcymi), zaszyfrowane pliki `.enc` w pamięci wewnętrznej aplikacji (`filesDir/vault`) oraz preferencje użytkownika w **Jetpack DataStore**.
6. **Integracja z funkcjami urządzenia** — aparat fotograficzny (skanowanie dokumentów z natychmiastowym szyfrowaniem i kasowaniem pliku tymczasowego), systemowy wybór i zapis plików (Storage Access Framework), otwieranie odszyfrowanych plików przez `FileProvider`, logowanie biometryczne (`BiometricPrompt`) oraz lokalne powiadomienia o wizytach (`NotificationManager`).
7. **Obsługa błędów** — przechwytywanie wyjątków kryptograficznych, walidacyjnych i blokad RBAC/RODO z czytelnymi komunikatami dla użytkownika (`Snackbar` i komunikaty inline).

### Wymagania niefunkcjonalne (NFR)
1. **Material Design 3 i responsywność** — obsługa trybu jasnego i ciemnego (zapisywanego w DataStore), przewijane układy dopasowane do różnych rozmiarów ekranów.
2. **Dostępność (Accessibility)** — opisy elementów graficznych (`contentDescription`) oraz wysoki kontrast kolorów.
3. **Wydajność i brak blokowania wątku głównego** — szyfrowanie Argon2id/AES-256-GCM oraz zapytania SQLite3 wykonywane asynchronicznie w `Kotlin Coroutines` (`Dispatchers.Default` i `Dispatchers.IO`).
4. **Odporność na zmianę konfiguracji** — utrzymywanie stanu ekranu w `AndroidViewModel` oraz `rememberSaveable` przy obrocie ekranu.
5. **Bezpieczeństwo danych** — haszowanie haseł użytkowników algorytmem **Argon2id**, szyfrowanie dokumentów algorytmem **AES-256-GCM** z losowym `salt` i `nonce`, kontrola integralności tagiem GCM, 256-bitowy odcisk `SHA-256` (`BigInteger`), macierz uprawnień **RBAC (4x5)** oraz czyszczenie pamięci podręcznej przy wylogowaniu.
6. **Modularność** — podział projektu na warstwy zgodnie z wzorcem **MVVM** (`data`, `ui`, `util`).

---

## 3. Diagram architektury aplikacji (MVVM)

```mermaid
flowchart TB
    UI["Warstwa UI (Jetpack Compose + Material Design 3)\nAuthScreen, PatientScreens, DoctorScreens,\nVisitsScreen, ReceptionistScreen, AdminScreen, SettingsScreen"]
    NAV["Nawigacja\nMedAppRoot (Navigation Compose)"]
    VM["ViewModel\nMainViewModel (StateFlow + Coroutines)"]
    REPO["Repozytorium\nMedRepository (Logika biznesowa, Sejf .enc, Reguły RODO)"]
    SEC["Bezpieczeństwo\nCryptoService (Argon2id + AES-256-GCM)\nInputValidator (Regex) • RbacMatrix (4x5)"]
    DB["Baza danych SQLite3\nMedDbHelper (4 tabele + FOREIGN KEY)"]
    DS["Ustawienia\nSettingsDataStore (Preferences)"]
    DEV["Funkcje urządzenia\nAparat, SAF, FileProvider, BiometricPrompt, Powiadomienia"]

    UI <--> NAV
    NAV <--> VM
    UI --> DEV
    VM --> REPO
    VM --> DS
    VM --> DEV
    REPO --> SEC
    REPO --> DB
```

---

## 4. Diagram przypadków użycia oraz diagram bazy danych

### Diagram przypadków użycia (Use Case)

```mermaid
flowchart LR
    P((Pacjent))
    L((Lekarz))
    R((Recepcjonista))
    A((Administrator))

    P --> UC1[Szyfrowanie notatek, plików SAF i skanów z aparatu]
    P --> UC2[Edycja, usuwanie i deszyfrowanie własnych dokumentów]
    P --> UC3[Nadawanie i cofanie czasowego dostępu lekarzowi]
    P --> UC4[Zgłaszanie wizyt i akceptacja propozycji recepcji]
    P --> UC5[Odszyfrowanie e-Recepty kodem od lekarza]

    L --> UC6[Filtrowanie i podgląd udostępnionych badań]
    L --> UC7[Wystawianie zaszyfrowanych e-Recept]
    L --> UC8[Zakończenie lub odwołanie potwierdzonej wizyty]

    R --> UC9[Wykrywanie kolizji i zatwierdzanie wizyt]
    R --> UC10[Proponowanie nowego terminu wizyty]

    A --> UC11[Dodawanie kont lekarzy z PWZ i recepcjonistów]
    A --> UC12[Blokowanie / usuwanie kont i podgląd statystyk RODO]
```

### Diagram bazy danych (SQLite3 — ERD)

```mermaid
erDiagram
    users {
        TEXT id PK
        TEXT email UK
        TEXT full_name
        TEXT password_hash
        INTEGER role
        TEXT pwz_number
        INTEGER is_active
        INTEGER created_at
    }
    medical_documents {
        TEXT id PK
        TEXT owner_user_id FK
        TEXT issued_by_doctor_id FK
        TEXT title
        TEXT document_type
        TEXT original_file_name
        TEXT file_extension
        TEXT encrypted_file_name
        INTEGER upload_date
    }
    access_permissions {
        TEXT id PK
        TEXT owner_user_id FK
        TEXT viewer_user_id FK
        INTEGER valid_until
        INTEGER is_active
    }
    appointments {
        TEXT id PK
        TEXT patient_id FK
        TEXT doctor_id FK
        INTEGER appointment_date
        INTEGER proposed_date
        TEXT receptionist_comment
        TEXT notes
        INTEGER status
        INTEGER created_at
    }

    users ||--o{ medical_documents : "właściciel (ON DELETE CASCADE)"
    users ||--o{ medical_documents : "wystawia e-Receptę (ON DELETE SET NULL)"
    users ||--o{ access_permissions : "udostępnia"
    users ||--o{ access_permissions : "otrzymuje dostęp"
    users ||--o{ appointments : "pacjent"
    users ||--o{ appointments : "lekarz"
```

---

## 5. Zrzuty ekranu najważniejszych widoków

| Ekran logowania | Sejf pacjenta (CRUD) | Deszyfrowanie dokumentu |
| :---: | :---: | :---: |
| ![Logowanie](docs/screenshots/01_logowanie.png) | ![Sejf pacjenta](docs/screenshots/02_sejf_pacjenta.png) | ![Deszyfrowanie](docs/screenshots/03_deszyfrowanie.png) |

| Panel lekarza i e-Recepty | Panel recepcji (kolizje) | Panel administratora (RODO) |
| :---: | :---: | :---: |
| ![Panel lekarza](docs/screenshots/04_panel_lekarza.png) | ![Panel recepcji](docs/screenshots/05_panel_recepcji.png) | ![Panel admina](docs/screenshots/06_panel_admina.png) |

---

## 6. Opis wykorzystanych bibliotek i technologii

| Technologia / Biblioteka | Zastosowanie w projekcie |
| :--- | :--- |
| **Kotlin 2.2.10 / Android SDK (minSdk 26)** | Język implementacji i platforma docelowa |
| **Jetpack Compose + Material 3 (`compose-bom`)** | Deklaratywny interfejs użytkownika, motyw jasny/ciemny, ikony `material-icons-extended` |
| **Navigation Compose (`2.8.5`)** | Nawigacja między ekranami i przekazywanie argumentów (`docId`) |
| **Lifecycle ViewModel Compose (`2.8.7`)** | Architektura MVVM i odporność stanu na obrót urządzenia |
| **Kotlin Coroutines + StateFlow (`1.9.0`)** | Asynchroniczne szyfrowanie, operacje plikowe i zapytania bazodanowe |
| **SQLite3 (`SQLiteOpenHelper`)** | Lokalna relacyjna baza danych z obsługą `PRAGMA foreign_keys = ON` |
| **Jetpack DataStore Preferences (`1.1.1`)** | Trwałe przechowywanie ustawień (motyw ciemny, biometria, domyślne dni udostępniania) |
| **BouncyCastle (`bcprov-jdk18on:1.78.1`)** | Implementacja funkcji skrótu i wyprowadzania klucza **Argon2id** |
| **`javax.crypto.Cipher` (AES/GCM/NoPadding)** | Szyfrowanie uwierzytelnione plików i notatek **AES-256-GCM** |
| **AndroidX Biometric (`1.1.0`) + Fragment KTX** | Uwierzytelnianie biometryczne (`BiometricPrompt`) |
| **FileProvider + Activity Result API + NotificationManager** | Skanowanie aparatem, wybór/zapis plików (SAF), bezpieczny eksport i powiadomienia lokalne |
| **JUnit 4 + AndroidX Test + Compose UI Test** | Testy jednostkowe, testy integracyjne SQLite3 oraz testy interfejsu użytkownika |

---

## 7. Instrukcja instalacji i uruchomienia

### Uruchomienie ze źródeł (Android Studio)
1. Sklonuj repozytorium:
   ```bash
   git clone https://github.com/YourFroggie/MEDocumentation.git
   ```
2. Otwórz katalog projektu w **Android Studio** i poczekaj na zakończenie synchronizacji Gradle.
3. Uruchom emulator Android (API 26 lub nowszy) lub podłącz fizyczne urządzenie z włączonym *Debugowaniem USB*.
4. Kliknij **Run (`▶`)**, aby zbudować i uruchomić aplikację.

### Instalacja z pliku APK
1. Wygeneruj plik APK w Android Studio: **Build → Build App Bundle(s) / APK(s) → Build APK(s)** (plik zapisze się w `app/build/outputs/apk/debug/app-debug.apk`).
2. Skopiuj plik `.apk` na urządzenie z Androidem (lub przeciągnij go na okno emulatora) i potwierdź instalację.

### Konta testowe (utworzone automatycznie przy pierwszym starcie)
Na ekranie logowania dostępne są przyciski szybkiego wypełniania danych dla wszystkich 4 ról:

| Rola | E-mail | Hasło | Dodatkowe dane |
| :--- | :--- | :--- | :--- |
| Pacjent | `pacjent@med.pl` | `Pacjent123!` | Pełny dostęp do własnego sejfu |
| Lekarz | `lekarz@med.pl` | `Lekarz123!` | Numer PWZ: `7654321` |
| Recepcjonista | `recepcja@med.pl` | `Recepcja123!` | Zarządzanie grafikiem wizyt |
| Administrator | `admin@med.pl` | `Admin123!` | Zarządzanie kontami i statystyki RODO |

---

## 8. Opis przeprowadzonych testów i ich wyników

Projekt zawiera **12 automatycznych testów** podzielonych na 3 zestawy:

| Zestaw testów | Liczba testów | Zakres weryfikacji | Wynik |
| :--- | :---: | :--- | :---: |
| **`SecurityAndLogicTest`** (JUnit / JVM) | 6 | Haszowanie i weryfikacja Argon2id; szyfrowanie i deszyfrowanie AES-256-GCM (tekst i bajty binarne); odrzucenie błędnego hasła i wykrycie modyfikacji szyfrogramu (tag GCM); odcisk SHA-256 (`BigInteger`); walidacja Regex (e-mail, 7-cyfrowy PWZ, hasło); macierz uprawnień RBAC (4x5). | **6 / 6 PASSED** |
| **`RepositoryAndDatabaseTest`** (AndroidX Test / SQLite in-memory) | 3 | Pełny CRUD dokumentów + czasowy dostęp lekarza i cofanie uprawnień; lustrzany obieg e-Recept z blokadą usuwania przez pacjenta i izolacją RODO; wykrywanie kolizji wizyt przez recepcję, blokada odwołania wizyty `PENDING` przez lekarza oraz zanonimizowane statystyki Administratora. | **3 / 3 PASSED** |
| **`MedUiTest`** (Jetpack Compose UI Test) | 3 | Wyświetlanie ekranu logowania i 4 przycisków ról demo; przełączanie na zakładkę rejestracji pacjenta; logowanie na konto Administratora i weryfikacja noty RODO oraz listy kont. | **3 / 3 PASSED** |

### Uruchomienie testów z terminala
```bash
./gradlew test
./gradlew connectedAndroidTest
```

---

## 9. Link do repozytorium Git

- **GitHub:** [https://github.com/YourFroggie/MEDocumentation](https://github.com/YourFroggie/MEDocumentation)

---

## 10. Plik APK

Gotowy plik instalacyjny **`MEDocumentation.apk`** (wygenerowany w Android Studio z `app/build/outputs/apk/debug/app-debug.apk`) został dołączony do oddawanego pakietu projektu.