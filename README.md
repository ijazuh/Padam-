<p align="center"><img src="docs/banner.png" alt="Padam: learn words in 20 languages" width="100%"></p>

# Padam (Android app) · version 2.0

Padam (പദം, Malayalam for "word"): an offline language app for 20 languages.

- **Practice** flashcards, **Words** list with search, **Letters**, **Numbers** and **Safe words** (travel & safety phrases)
- Material 3 design, colours from each language's flag, light and dark mode
- Speaks with your phone's own text-to-speech voices
- Export and restore your progress as an XML file (⋮ menu)
- No permissions, no internet, no ads, no tracking

## Screenshots

<p align="center"><img src="docs/preview-10-languages.png" alt="Padam in 10 screens: English, Arabic, Spanish, Malayalam, German, Korean, Hindi, Burmese, Korean (dark) and Japanese" width="100%"></p>

| Splash | Languages | Practice | Burmese | Words | Letters |
|:-:|:-:|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/01-splash.png" width="140"> | <img src="docs/screenshots/02-languages.png" width="140"> | <img src="docs/screenshots/03-practice.png" width="140"> | <img src="docs/screenshots/11-burmese.png" width="140"> | <img src="docs/screenshots/04-words.png" width="140"> | <img src="docs/screenshots/05-letters.png" width="140"> |

| Numbers | Safe words | Show to a local | Backup menu | Dark mode |
|:-:|:-:|:-:|:-:|:-:|
| <img src="docs/screenshots/06-numbers.png" width="140"> | <img src="docs/screenshots/07-safe-words.png" width="140"> | <img src="docs/screenshots/08-show-to-a-local.png" width="140"> | <img src="docs/screenshots/09-backup-menu.png" width="140"> | <img src="docs/screenshots/10-dark-mode.png" width="140"> |

## Build with GitHub (the build robot)
1. Put every file from this folder in a GitHub repository (keep the folders as they are).
2. In the repository: **Settings → Secrets and variables → Actions** → add
   `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD` (from your private signing-key note).
3. Open **Actions → Build Padam APK → Run workflow** (it also runs on every commit).
4. When the run shows a green tick, download **Padam-apk** under *Artifacts*, unzip it and install the `.apk`.

The same signing key and app ID (`com.sayit.world`) mean each new build installs over the old app and keeps your progress.

Never put the signing key or its password in this repository as a file.
