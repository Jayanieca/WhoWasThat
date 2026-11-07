# WhoWasThat

WhoWasThat is an Android notebook for unfamiliar numbers. Save who someone is and why you have their number, find that context later, or open a WhatsApp chat without adding them to your address book. Everything in the notebook works offline.

<img src="docs/notebook.png" width="300" alt="WhoWasThat phone contacts list showing a fictional contact, the Verified from contacts label, and its Call button">

## What you can do

| Feature | Behavior |
| --- | --- |
| Normalize a number | Enter a number with a leading `+` or enter a local number and choose its two-letter region. libphonenumber checks the format and converts it to E.164. Different formats of the same number map to one saved entry. |
| Remember the context | Save a name or label, a note, and comma-separated tags. Search by those fields or by a full or partial number. Edit or delete a saved entry. |
| Confirm an identity | New manual entries begin **Unverified**. Turn on **Verified by me** after confirming a name yourself. Address-book entries have a separate **Verified from contacts** label. Editing the name, phone input, or region clears verification. |
| Import phone contacts | Tap **Import contacts** on the notebook, select the region for local numbers, and grant Contacts access. WhoWasThat copies names and valid phone numbers from Android's address book. Tap **Phone contacts** to see only the linked entries. Repeating the import merges by number and preserves your notes, tags and custom names. A different existing name keeps its current verification status. |
| Call a number | Tap **Call** on an entry or in the editor. Android opens its dialer with the number filled in, ready for you to place the call. |
| Open WhatsApp | Tap **Open WhatsApp chat** in the editor, even before saving. Android routes the public `wa.me` link to an available handler. The number must have an active WhatsApp account for a chat to open. |
| Look up a number | Tap **Look up on Truecaller** to pass the normalized number to the installed Truecaller app’s selected-text search, when available. If Android cannot start that search, use **Copy & open app**, **Copy number**, or **Open website**. The website may require sign-in. |
| Use Android contacts | **Pick a phone contact** fills a blank number and can fill a blank name. **Match a phone contact** compares the selected phone row with an entered number. A match keeps an existing label and leaves verification to you. |
| Share text to the app | Choose **WhoWasThat** in Android’s share sheet for plain text. Review detected numbers, pick one, then decide whether to save it. The app reads the first 8,192 characters and shows up to eight distinct candidates. Include a country code when sharing a number from another region. |

Number-format validation uses numbering-plan metadata. A valid format alone gives no evidence of the number’s owner or current availability. [libphonenumber FAQ](https://github.com/google/libphonenumber/blob/master/FAQ.md) · [WhatsApp click to chat](https://faq.whatsapp.com/5913398998672934) · [Truecaller public lookup](https://www.truecaller.com/reverse-phone-number-lookup)

## Build on Windows

The app supports **Android 6.0 and up** (API 23). The pinned build uses Android SDK 36, Build Tools 35.0.0, Gradle 8.13, Android Gradle Plugin 8.13.2, Kotlin 2.2.21, Compose Material 3 and Room 2.8.4.

1. Install Android Studio and Git for Windows. If opening the downloadable source ZIP, extract it first.
2. In Android Studio’s **SDK Manager**, install **Android 16 (API 36)** under **SDK Platforms**. Under **SDK Tools**, install **Android SDK Platform-Tools** and **Android SDK Build-Tools 35.0.0**. Enable **Show Package Details** to pick the Build Tools version. Install the emulator and a system image if you want a virtual device.
3. In Android Studio, choose **Open** and select the `WhoWasThat` folder containing `settings.gradle.kts`. Under **Settings → Build, Execution, Deployment → Build Tools → Gradle**, set **Gradle JDK** to **JDK 21**. Use **Download JDK** there if needed. JDK 17 also works. A bundled JDK 25 is too new for this Gradle version.
4. Let the Gradle sync finish. The first build needs internet access to download the wrapper and dependencies.

[Install Android Studio](https://developer.android.com/studio/install) · [Git for Windows](https://gitforwindows.org/) · [Android build JDKs](https://developer.android.com/build/jdks) · [Gradle Java compatibility](https://docs.gradle.org/8.13/userguide/compatibility.html)

From PowerShell in the project root, set `JAVA_HOME` to your installed JDK 21 if it is unset or points to another version. Set `ANDROID_HOME` to the SDK Manager’s path if you installed the SDK elsewhere. These commands change only the current PowerShell session.

```powershell
$env:JAVA_HOME = 'C:\path\to\your\jdk-21'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat --version
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

The debug APK lands at `app\build\outputs\apk\debug\app-debug.apk`. If Gradle reports **SDK location not found**, set `ANDROID_HOME` to the actual path or open the project in Android Studio to let it create `local.properties`. A failed first sync often comes from an incompatible Gradle JDK, a missing API 36 platform, or a blocked dependency download.

## Install and test on your phone

1. In Android **Settings → About phone**, tap **Build number** seven times. Enable **USB debugging** under **Developer options**. The path varies by device.
2. Connect the unlocked phone with a USB data cable and approve its debugging prompt. In Android Studio, select the device and press **Run**. For a Windows connection that never appears, try another cable or install the phone manufacturer’s USB driver.
3. To install from PowerShell, build the APK first, then run the following. If more than one device is listed, add `-s SERIAL` before `install`, using the intended serial number.

```powershell
$adb = Join-Path $env:ANDROID_HOME 'platform-tools\adb.exe'
& $adb devices -l
& $adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

To install a separately downloaded debug APK, replace the APK path in the last command. If Android reports a signing mismatch with an existing install, rebuild with the same signing key or install on a separate device or profile. Uninstalling an existing copy deletes its notebook. [Android’s hardware-device guide](https://developer.android.com/studio/run/device)

### First phone milestone

| Try it | Expected result |
| --- | --- |
| Enter a consenting friend’s full number that is registered with WhatsApp and absent from your address book. Tap **Open WhatsApp chat** in the editor. | The WhatsApp app or its public web handoff opens for that number. You decide whether to send anything. |
| Return, add a name, a note such as “Met at demo day,” and tags such as “Events, Work.” Save, then force-stop and reopen WhoWasThat. | The entry persists. Search for `demo day`, `events`, the name, or a distinctive part of the number. |
| Add the same number with different formatting. | Save offers to open the existing entry and leaves its contents intact. Try editing a second entry to that number as well. |
| Confirm the identity yourself using **Verified by me**. Save and reopen the entry, then change its label. | The saved list distinguishes **Verified by me** from **Unverified**, and the label edit clears verification. |
| Share a text selection with two international numbers from an app that supports Share. Try text with no number too. | You can review and choose a candidate. A share with no candidates shows a message and returns you to the notebook or draft. |
| Pick a contact while the field is blank. Try **Match a phone contact** with a different contact selected. | Android grants access to the selected phone row. A mismatched number leaves the draft as it was. |
| On the notebook screen, tap **Import contacts**, check the region, then tap **Import** and allow Contacts access. Try again with the same address book. | The first import adds valid numbers and matches existing entries where appropriate. The second skips numbers that are already linked. **View phone contacts** shows the imported list. |
| Tap **Call** on a saved contact. | Android opens the dialer with that number entered. You decide whether to start the call. |
| Open the Truecaller shortcut with a supported Truecaller version installed. Try on a device without Truecaller as well. | A supported version receives the number in its own lookup screen. Otherwise, WhoWasThat shows copy and website options. |
| Turn on airplane mode and edit or delete a disposable entry. | Notebook operations still work. Delete requires confirmation. External services need a connection. |

## Automated tests

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
# Start an emulator or connect an authorized Android device before this command.
.\gradlew.bat :app:connectedDebugAndroidTest
```

JVM tests cover normalization across regions, unsupported or malformed input, bounded share extraction, URL construction, tag cleanup and search. Android tests cover Room persistence, the database upgrade, repeat import and name conflicts, updates and deletes, collision handling, and the Compose share-review flow. GitHub Actions builds both APKs, runs the JVM tests and runs lint on pushes to `main` and pull requests. Use the phone checklist for live WhatsApp, Truecaller, contact import, and dialer behavior.

Version 0.2.0 passed eight JVM tests and six Android tests. An Android 17 emulator check also verified the Contacts permission prompt, import, repeat import, and dialer handoff using a fictional contact.

## How the pieces fit

| File | Purpose |
| --- | --- |
| `PhoneNumbers.kt` | Validates and canonicalizes phone input, finds numbers in shared text, and creates external destinations. |
| `NumberDatabase.kt` | Defines the Room entity, unique number index and DAO. A stable record ID lets you change a phone number without recreating the entry. |
| `WhoWasThatApplication.kt` | Keeps one Room database instance available across activity launches. |
| `NotebookViewModel.kt` | Owns draft state, duplicate handling, filtered results, the contact-import state and the selected-contact comparison. |
| `PhoneContactImport.kt` | Reads saved phone rows, normalizes numbers, and merges them into the notebook in one Room transaction. |
| `MainActivity.kt` | Receives Android shares, launches external links and the phone dialer, and handles Contacts permission and the picker. |
| `NotebookApp.kt`, `EntryEditor.kt` | Compose screens for search, editing, review, and confirmations. |
| `app/schemas/` | Versioned Room schema for future migrations. |

## Privacy and storage

WhoWasThat stores saved entries in a Room database in Android’s private app storage and excludes the database from cloud backup and device transfer. Storage protection comes from Android and the device’s security settings. The MVP has no separate database encryption or in-app lock. Drafts and share reviews stay in memory and can be lost if Android kills the process.

The app has no server, analytics, or internet permission. **Import contacts** requests Android Contacts permission and reads saved names and phone numbers only when you start an import. It includes contacts your dialer or Truecaller has saved to Android's address book. The individual contact picker still reads the selected row through a temporary grant. Shared text is processed in memory. The app has no access to WhatsApp chats, messages, notifications or call logs. Tapping WhatsApp gives the selected number to the external link handler. The Truecaller shortcut sends just the normalized number to the Truecaller app on your tap. The website opens without a number in its URL. The copy buttons use Android’s system clipboard. [Android Contacts Provider](https://developer.android.com/identity/providers/contacts-provider) · [Truecaller contact sync](https://support.truecaller.com/support/solutions/articles/81000412373-managing-contacts-in-truecaller)

The **Verified from contacts** label records where the name and number came from. **Verified by me** records your own confirmation. The app uses Android's dialer handoff to open a number and leaves the final Call tap to you. [Android dialer intent](https://developer.android.com/guide/components/intents-common#DialPhone)

Truecaller displays the lookup result in its own app. WhoWasThat launches the Android selected-text action (`ACTION_PROCESS_TEXT`) scoped to Truecaller and does not import lookup results. The Truecaller SDK serves a separate purpose, verifying users of your own app. [Android selected-text intent](https://developer.android.com/reference/android/content/Intent#ACTION_PROCESS_TEXT) · [Truecaller developer docs](https://docs.truecaller.com/truecaller-sdk/getting-started) · [Android contact picker](https://developer.android.com/guide/components/intents-common#PickContactDat) · [Android backup controls](https://developer.android.com/identity/data/autobackup)

## Public reference and original work

OpenInWA by Subham Tyagi is a reference for the small workflow of entering a number and opening WhatsApp. Its `MainActivity.kt` formats a number and opens a `whatsapp://send` URI. Compare it with `LookupLinks.whatsapp` and `MainActivity.openLink` here, which use WhatsApp’s documented HTTPS link. WhoWasThat adds a local, searchable notebook, canonical deduplication, explicit verification, share review, and opt-in contact selection. OpenInWA is GPL-3.0. WhoWasThat uses its own source and artwork under Apache-2.0. [Reference source](https://github.com/SubhamTyagi/openinwa/blob/2b18d6feacee0262d265308aab434256b5d33de3/app/src/main/java/io/github/subhamtyagi/openinwhatsapp/MainActivity.kt) · [Third-party notices](THIRD_PARTY_NOTICES.md)

## Publish to GitHub

1. Run the tests and the phone milestone. Use fictional records if you capture portfolio screenshots.
2. From the project root, create and review the local commit. If Git asks for your identity, configure your name and email with `git config --local user.name` and `git config --local user.email`, each followed by its value.

```powershell
git init -b main
git add .
git update-index --chmod=+x gradlew
git status --short
git diff --cached --stat
git commit -m "Build WhoWasThat Android MVP"
```

3. In GitHub, create an empty repository named **WhoWasThat**. Choose the visibility you want. Leave GitHub’s README, license and gitignore initialization boxes unchecked because this project already includes those files. Copy the HTTPS repository URL from GitHub.

```powershell
git remote add origin https://github.com/YOUR-USERNAME/WhoWasThat.git
git remote -v
git push -u origin main
```

4. Open **Actions** in the GitHub repo to verify the workflow. You can then create a **v0.2.0** release if desired. For public Android distribution, pick an application ID under your own namespace and generate a signed release build in Android Studio. Keep the signing key, local settings and real notebook data out of Git.

[GitHub’s guide to publishing existing code](https://docs.github.com/en/migrations/importing-source-code/using-the-command-line-to-import-source-code/adding-locally-hosted-code-to-github) · [Android app signing](https://developer.android.com/studio/publish/app-signing)

## Roadmap

1. Add a per-number interaction timeline, with Room migration tests that preserve existing notes.
2. Add optional follow-up reminders and a screen for due reminders.
3. Add explicit export and import with a portable encrypted format and optional biometric locking.
4. Add Android contact export using a system confirmation screen, then consider full-text search if the notebook grows.
