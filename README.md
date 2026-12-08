# Padam (Android app)

Padam (പദം, Malayalam for "word"): an offline app for 14 languages with words, letters and numbers, spoken with your phone's own voice.

## Option A: build on your computer with Android Studio
1. Install Android Studio (free): https://developer.android.com/studio
2. Unzip this folder. In Android Studio choose **Open** and select the `SayItWorld` folder.
3. Wait for "Gradle sync" to finish (the first time downloads a lot, 5–15 min).
   If Android Studio offers to upgrade Gradle or the Android plugin, you can accept.
4. Menu **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.
5. Click **locate** in the popup. The file is `app/build/outputs/apk/debug/app-debug.apk`.
6. Copy it to your phone (USB, Google Drive or email) and tap it to install.
   Android will ask you to allow installing from that app: allow it once.

Faster: connect your phone by USB with USB debugging on, and press the green Run button.

## Option B: let GitHub build it (no Android Studio)
1. Create a free account at github.com and make a new repository.
2. Upload all files from this folder (including the hidden `.github` folder).
3. Open the **Actions** tab. The "Build APK" job runs by itself (about 5 min).
4. Open the finished run and download **SayItWorld-apk** under Artifacts.
   It is a zip: unzip it on your phone and tap the .apk to install.

## No sound?
Phone Settings > System > Languages > Text-to-speech output: choose Google's engine
and make sure Spanish is installed (Install voice data > Spanish). Check that media volume is up.

## Credits
Word data: wordfreq; FrequencyWords (Hermit Dave, CC-BY-SA); Wiktionary bilingual lexicons (mikeizbicki/wiktionary_bli); CC-CEDICT (Chinese); JMdict/EDRDG (Japanese); OpenRussian (CC-BY-SA); Olam (Malayalam); OSDB and the Univ. of Moratuwa Sinhala–English dictionary; MinhasKamal Bengali dictionary; MoizRauf Urdu–Roman Urdu–English dictionary; mcfnlp English–Myanmar wordlist; CMU Pronouncing Dictionary; CAMeL Tools (Arabic). Icon glyphs: DejaVu Sans, Noto Sans Devanagari and Amiri (SIL Open Font License).
