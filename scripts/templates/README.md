# Pocket Bench

A static website. No server, database or build step is needed.

1. Upload everything in this folder to any static web host, keeping the `lib` folder.
2. `index.html` must be at the top level.
3. Serve it over https, so offline use and installing as an app can work.
4. Open the site, then go to "Check this device" at the bottom of the page.

`_headers` (Netlify, Cloudflare Pages) and `.htaccess` (Apache, LiteSpeed) set caching, compression and a rule that stops the page sending data to any other site. Other hosts ignore them. Keep them even though some file managers hide names that start with a dot.

The Android app is offered on the home page once `android/version.json` describes one. The release pipeline fills it in. By hand: replace that file with the `version.json` that comes with the app.

Text and picture tools that need large parts fetch them the first time they are used. If you edit a file by hand, also change `V` at the top of `sw.js`, and for a file in `lib`, its entry in `H` there and in `tools.js`. It is easier to change the source and run `scripts/build.py`. Otherwise visitors may keep the old copy.
