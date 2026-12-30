# Tests on real devices

The Check workflow runs the first five Android rows by itself on two emulated phones. A person must still do every row on real ones.

| Test | Android, under 4 GB | Android, 4 GB or more | iPhone Safari | Desktop Chrome with a graphics chip |
| --- | --- | --- | --- | --- |
| “Check this device” passes every line | App and Chrome | App and Chrome | Yes | Yes |
| Opens in flight mode after a restart | App | App | After one visit | After one visit |
| Text reader opens from a link or widget | App | App | | |
| Switch to dark while a photo is open | App | App | Yes | Yes |
| Full app installs over the light one, pins stay | App | App | | |
| Four samples on the AI tab finish | One core, no reload | Several cores in Chrome | One core | Speed test names the winner |
| 12-megapixel photo, background removed | No crash, lighter way | Under 15 s | No reload | Under 5 s |
| Stop during a cut-out | Stops within 1 s | Stops within 1 s | Stops within 1 s | Stops within 1 s |
| Take a photo with the Choose button | App | App | Yes | |
| Share a PDF and a photo into the app | App | App | | |
| Saved file is in Downloads, Pocket Bench | App | App | In Files | In Downloads |
| Widget: add, resize to 2 and 4 columns, each button, Refresh | App | App | | |
| Downloaded APK has the SHA-256 shown on the site | Yes | Yes | | |

For each failure note the phone, its Android version, the version of Android System WebView, and the copied report.
