# Pocket Bench

219 free tools for PDFs, photos, money, study and everyday jobs. Everything runs on the person's own device. This one project builds the website and both Android apps.

| Folder | What it holds |
| --- | --- |
| `src/` | The page and the tools. `headers.json` is the only place for security headers |
| `lib/` | Open-source libraries, AI models and fonts, locked by `lib.lock.json` |
| `app/shared/` | Android code and pictures used by both apps |
| `app/light/` | The light app: plain Android, no libraries |
| `app/android/` | The full app: Capacitor 9 and a Jetpack Glance widget |
| `scripts/` | Build, checks and tests |
| `VERSION.json` | Every version number and the date |

Nothing that can be built is stored here: no copy of the website inside the app, no APK, no key.

## Build

You need Python 3.9 or newer and Node 24.

```
python3 scripts/build.py        # dist/site and dist/pocket-bench-site.zip
python3 scripts/check.py        # fails if anything has drifted
```

The two apps:

```
export PB_KS_PASS=...           # the password of your key
app/light/build.sh pocketbench.jks pocketbench dist/app
cd app && npm ci && npm run sync && cd android && ./gradlew assembleRelease
```

Compare any APK, AAB or folder with the website, file by file:

```
python3 scripts/check.py dist/app/pocket-bench-light.apk
```

## Put it online for free

1. Make a **public** GitHub repository called `pocket-bench` and put this folder in it.
2. In Settings, Pages, set Source to **GitHub Actions**.
3. Open Actions, Website, Run workflow. The site appears at `https://YOUR-NAME.github.io/pocket-bench/`.

GitHub Pages cannot send the security headers, so `sw.js` adds them from the second visit on. On Netlify, Cloudflare Pages or Apache they are sent from the first visit.

## Release the app

Once:

1. Make a key. On a phone, use Termux after `pkg install openjdk-21`:
   `keytool -genkeypair -keystore pocketbench.jks -storetype PKCS12 -alias pocketbench -keyalg RSA -keysize 4096 -validity 10000`
2. Keep the file and the password in two safe places. Without them the app can never be updated. Never put them in the repository or send them to anyone.
3. In Settings, Secrets and variables, Actions, add three secrets:
   - `PB_KEYSTORE_B64`: what `base64 -w0 pocketbench.jks` prints
   - `PB_KS_PASS`: the password
   - `PB_KEY_ALIAS`: `pocketbench`
4. Decide on the package name. `app.pocketbench` can never change after the first release.

Every time:

1. Raise `app` and `appCode` in `VERSION.json`.
2. Push a tag with the same number, such as `v2.0.0`.

The Release workflow then runs every check, builds and signs the app, puts the APK, its SHA-256 and `version.json` on the Releases page, and updates the download section of the website. It stops if the version did not go up or the key is a different one.

## Change something

- **A security header:** `src/headers.json`. The build writes it to `_headers`, `.htaccess`, `sw.js` and the app's `headers.txt`.
- **A library or model:** replace the file in `lib/`, add its licence to `assets/LICENSES.txt`, run `python3 scripts/check.py --lock`, and commit both.
- **A tool:** `src/tools*.js`. Names and search words are collected into `tools.js`; the tools themselves go into `more.js`.
