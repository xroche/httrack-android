# Documentation screenshots

`walk.py` drives the debug APK on an emulator through `adb` and `uiautomator`. It
saves one PNG per screen in walk order: `00a_first_run_permission`,
`00_legacy_import_dialog`, the wizard panes, the options menu, every option tab,
then `NN_mirror_progress` and `NN_mirror_finished`. The engine's
`tools/doc-images.py` turns these names into `html/img/guide-droid-*.png`.

## Run it on CI

Run the **screenshots** workflow and download the `screenshots` artifact. Pass
`engine` to build against an engine commit other than the pinned one:

```sh
gh workflow run screenshots.yml -R xroche/httrack-android -f engine=<sha>
gh run download <run-id> -R xroche/httrack-android -n screenshots -D shots
```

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
  `walk.py` deletes it. Uninstalling the app does not, because it is public storage.
- The legacy-import dialog opens only over a non-empty
  `/sdcard/Download/HTTrack/Websites`, so `walk.py` creates one. Without that
  dialog, every later shot would get a lower number.
- The tabs are read from the options menu, so a new tab appears without an edit.
  It renumbers the shots after it, so update `SCREENS` in `doc-images.py` too.
