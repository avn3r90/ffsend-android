# FFSend dla Androida

Natywny klient protokołu **Send / ffsend** (`timvisee/ffsend`) na system Android, napisany w **Kotlin + Jetpack Compose + Material 3 + Room + OkHttp**.

---

## Pobieranie i aktualizacje (Obtainium)

Najnowszą wersję APK możesz pobrać z [Wydania / Releases](https://github.com/avn3r90/ffsend-android/releases) albo dodać aplikację **jednym kliknięciem do Obtainium**:

[![Add to Obtainium](https://raw.githubusercontent.com/ImranR98/Obtainium/main/assets/graphics/badge_obtainium.png)](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.antigravity.ffsend%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Favn3r90%2Fffsend-android%22%2C%22author%22%3A%22avn3r90%22%2C%22name%22%3A%22FFSend%22%7D)

> Link bezpośredni: `obtainium://add/https://github.com/avn3r90/ffsend-android` (lub przycisk **Aktualizacje / Obtainium** w górnym pasku samej aplikacji).

---

## Zrzuty ekranu

| Wysyłanie i szyfrowanie | Historia i skarbiec haseł | Wszystkie instancje Send |
| :---: | :---: | :---: |
| ![Wysyłanie plików](screenshots/01_upload.png) | ![Historia z hasłami](screenshots/02_history.png) | ![Lista instancji](screenshots/03_instances.png) |

---

## Główne funkcje

1. **Pełne szyfrowanie end-to-end po stronie klienta (Send v3 ECE & Send v2 AES-GCM):**
   - Strumieniowe szyfrowanie **AES-128-GCM (RFC 8188 ECE)** przez WebSocket (`/api/ws`) oraz obsługa starszej wersji Send v2 (`/api/upload`).
   - Szyfrowanie metadanych pliku (nazwa, MIME, rozmiar, manifest archiwum) kluczem pochodnym HKDF-SHA256.
   - Zabezpieczanie hasłem zgodne z przeglądarką i CLI `ffsend` (PBKDF2-HMAC-SHA256, 100 iteracji).
2. **Obsługa wszystkich publicznych i własnych instancji:**
   - Wbudowany katalog wszystkich 20 publicznych instancji z `timvisee/send-instances` (`send.vis.ee`, `send.mni.li`, `send.monks.tools`, `send.artemislena.eu`, `fileupload.ggc-project.de`, `drop.chapril.org`, `send.jeugdhulp.be`, `send.cyberjake.xyz`, `send.adminforge.de`, `send.turingpoint.de`, `send.aslaets.be`, `send.codespace.cz`, `upload.nolog.cz`, `dropnito.online`, `securasend.com`, itd.).
   - Sprawdzanie dostępności (ping, wersja serwera `/__version__`) oraz automatyczne pobieranie aktualnych limitów (`LIMITS`, `DEFAULTS`) bezpośrednio z instancji.
   - Synchronizacja listy z `timvisee/send-instances` oraz dodawanie własnych instancji self-hosted (z opcjonalnym HTTP Basic Auth).
3. **Wszystkie opcje udostępniania:**
   - Wybór pojedynczego lub wielu plików (wysyłanie osobno lub opcjonalne spakowanie do archiwum `.zip` z pełnym manifestem), integracja z menu **Udostępnij (Share Sheet)**.
   - Konfigurowalna **ważność pliku** (czas wygaśnięcia zgodny z limitami danej instancji + własny czas w minutach).
   - Konfigurowalny **limit pobrań** (zgodny z limitami instancji + własna liczba).
   - **Hasło** do pliku (własne lub generator losowego hasła) oraz tryb **Incognito**.
4. **Historia i skarbiec linków z hasłami:**
   - Zapisywanie wysłanych linków wraz z nadanymi hasłami i `ownerToken`.
   - Jednym kliknięciem: **Kopiuj link + hasło**, **Kopiuj sam link**, **Kopiuj samo hasło**, **Kod QR**, **Udostępnij**, **Kopiuj komendę `ffsend`**.
   - Masowe zaznaczanie i kopiowanie wielu linków z hasłami naraz.
   - Zdalne zarządzanie plikami na serwerze: odświeżanie licznika pobrań i TTL (`/api/info`), zmiana hasła (`/api/password`), zmiana limitu pobrań (`/api/params`), usuwanie z serwera (`/api/delete`) oraz ponowne wysyłanie.
5. **Pobieranie i deszyfrowanie:**
   - Wklejanie linków lub otwieranie ich bezpośrednio z przeglądarki (`ACTION_VIEW`).
   - Podgląd metadanych pliku przed pobraniem (`/api/exists` + `/api/metadata`).
   - Strumieniowe deszyfrowanie bezpośrednio do `Download/FFSend`.

---

## Kompilacja lokalna i testy

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

Plik APK: `app/build/outputs/apk/debug/app-debug.apk`.
