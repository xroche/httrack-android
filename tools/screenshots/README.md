# Documentation screenshots

`walk.py` drives the debug APK on an emulator through `adb` and `uiautomator`. It
saves one PNG per screen, numbered in walk order. `expected-shots.txt` lists every
name, and the walk fails unless its set matches that list exactly. The engine's
`tools/doc-images.py` in xroche/httrack turns these names into
`html/img/guide-droid-*.png`. It reads them from the httrack-works
`android-screenshots/shots/` folder, so copy the set there first.

## Run it on CI

Run the **screenshots** workflow and download the `screenshots` artifact. Pass
`engine` to build against an engine commit other than the pinned one:

```sh
gh workflow run screenshots.yml -R xroche/httrack-android -f engine=<sha>
gh run download <run-id> -R xroche/httrack-android -n screenshots -D shots
```

`BUILD.txt` in the artifact names the app version and the engine commit, so check
it before you publish a set. A failed run uploads `screenshots-partial` instead,
which is never a set to publish.

## Run it locally

Boot an API 36 `google_apis` x86_64 emulator with a 1440x3120 panel at 560 dpi,
started with `-writable-system`, then:

```sh
bash tools/screenshots/capture.sh app/build/outputs/apk/debug/app-debug.apk shots
```

## Rules the walk depends on

- The crawl addresses `www.example.com` on port 80. `walk.py` maps the name to
  the device loopback, and `adb reverse` carries port 80 to `serve.py` on 8099.
- A leftover mirror in `/sdcard/HTTrack` makes the crawl finish from cache, so
  `walk.py` deletes it. Uninstalling the app does not delete it, because it is
  public storage.
- The legacy-import dialog opens only over a non-empty
  `/sdcard/Download/HTTrack/Websites`, so `walk.py` creates one.
- The walk reads the tabs from the options menu. A new tab renumbers the shots
  after it, so update `expected-shots.txt` and `SCREENS` in `doc-images.py`.
