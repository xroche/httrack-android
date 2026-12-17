#!/usr/bin/env python3
"""Drive HTTrack Android end to end and screenshot each documentation step.

Screens covered: the first-run storage prompt, the legacy-import dialog, the 5
wizard panes (startup, project name, project setup, mirror progress, mirror
finished) and every Options tab. capture.sh prepares the device and runs this.
"""
import os
import re
import sys
from shoot import (
    SHOTS,
    adb,
    back,
    dump_nodes,
    id_is,
    present,
    scroll_down,
    scroll_up,
    settle,
    shell,
    shot,
    tap_pred,
    text_is,
    type_into,
    ACT,
    PKG,
)

# The emulator reaches the host at 10.0.2.2, an address a reader cannot use, so
# the shots crawl a documentation name mapped onto it instead. The name resolves
# to the device's own loopback and adb reverse carries :80 back to the host's
# serve.py, so no capture shows a port either.
SITE_HOST = "www.example.com"
HOST_ALIAS = "127.0.0.1"
SERVE_PORT = 8099
SITE_URL = f"http://{SITE_HOST}/"


def map_site_host():
    """Resolve SITE_HOST to the host alias inside the emulator (needs -writable-system)."""
    adb("root", check=False)
    adb("wait-for-device")
    settle(2)
    adb("remount", check=False)
    entry = f"{HOST_ALIAS} {SITE_HOST}"
    # An earlier run's alias survives in the writable system image, so drop it first.
    shell(f"sed -i '/ {SITE_HOST}$/d' /etc/hosts")
    shell(f"echo '{entry}' >> /etc/hosts")
    if entry not in shell("cat /etc/hosts"):
        sys.exit(f"{SITE_HOST} unmapped: boot the emulator with -writable-system")
    adb("reverse", "--remove", "tcp:80", check=False)
    adb("reverse", "tcp:80", f"tcp:{SERVE_PORT}")
    if "80" not in adb("reverse", "--list").decode(errors="replace"):
        sys.exit("adb reverse tcp:80 refused: serve.py unreachable without a port")


def wipe_previous_mirror():
    """A leftover mirror makes the crawl finish from cache in 0s, so the progress shot
    quietly repeats the finished screen, and any leftover under Websites/ un-greys the
    startup pane's Browse button. Public storage keeps it across uninstalls."""
    adb("shell", "rm -rf /sdcard/HTTrack")


def plant_legacy_mirror():
    """Since #164 the import prompt only opens over a non-empty Download/HTTrack/Websites,
    so the shot needs one; the new root is elsewhere and stays untouched."""
    old = "/sdcard/Download/HTTrack/Websites/OldProject"
    adb("shell", "mkdir", "-p", old)
    shell(f"echo '<html><body>old mirror</body></html>' > {old}/index.html")


def first_run_permission():
    """Shoot the app's own all-files prompt, which only opens while access is denied,
    then grant both permissions the rest of the walk must not stop on."""
    adb("shell", "appops", "set", PKG, "MANAGE_EXTERNAL_STORAGE", "default")
    relaunch()
    if not wait_for(
        lambda n: n["text"].startswith("Allow HTTrack all-files access"),
        "first-run storage prompt",
        timeout=30,
    ):
        sys.exit("no first-run storage prompt: was all-files access already granted?")
    settle(4)  # the first launch toasts about rebuilding its resources
    shot("first_run_permission", stem="00a_first_run_permission")
    adb("shell", "appops", "set", PKG, "MANAGE_EXTERNAL_STORAGE", "allow")
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")


def relaunch():
    adb("shell", "am", "force-stop", PKG)
    settle(0.5)
    adb("shell", "am", "start", "-n", ACT)
    settle(2.5)


def dismiss_import_dialog():
    """First launch offers to import legacy mirrors — capture it, then decline."""
    if not present(text_is("Not now")):
        sys.exit(
            "no legacy-import dialog: every later shot would be numbered one lower"
        )
    settle(4)  # a slow emulator draws the dialog before the screen behind it
    shot("legacy_import_dialog")
    tap_pred(text_is("Not now"), "Not now")


def tab_nodes():
    return [
        n for n in dump_nodes() if n["cls"] == "android.widget.Button" and n["text"]
    ]


def menu_x():
    """A tablet keeps the tab list in a left pane, so a centre swipe scrolls the
    wrong half. Scroll under a tab button instead."""
    ns = tab_nodes()
    return ns[0]["center"][0] if ns else None


def tab_buttons():
    """Ordered, de-duplicated tab titles on the Options menu, scrolling to reveal
    any below the fold. Tabs are the only Buttons with visible text here."""
    seen, order = set(), []
    for _ in range(6):
        new = False
        x = menu_x()
        for n in tab_nodes():
            if n["text"] not in seen:
                seen.add(n["text"])
                order.append(n["text"])
                new = True
        scroll_down(x)
        settle(0.6)
        if not new:
            break
    # back to top
    for _ in range(6):
        scroll_up(x)
        settle(0.4)
    return order


def tab_button_present(title):
    """True while the tab list is still on screen, which is the tablet's split view."""
    return any(n["text"] == title for n in tab_nodes())


def scroll_to_text(t):
    for _ in range(8):
        if present(text_is(t)):
            return True
        scroll_down(menu_x())
        settle(0.6)
    return False


def shot_bytes(label):
    """Bytes of the one shot whose name ends in _label."""
    names = [f for f in os.listdir(SHOTS) if f.endswith(f"_{label}.png")]
    with open(os.path.join(SHOTS, names[0]), "rb") as f:
        return f.read()


def slug(s):
    return re.sub(r"[^a-z0-9]+", "_", s.lower()).strip("_")


def wait_for(pred, label, timeout=90):
    import time

    t0 = time.time()
    while time.time() - t0 < timeout:
        if present(pred):
            return True
        settle(1.5)
    print(f"  timed out waiting for {label}")
    return False


def main():
    map_site_host()
    wipe_previous_mirror()
    plant_legacy_mirror()
    first_run_permission()
    relaunch()
    dismiss_import_dialog()

    # Pane 1 — startup
    shot("startup")
    tap_pred(id_is("buttonNext"), "startup Next")

    # Pane 2 — project name
    type_into("fieldProjectName", "Demo Project")
    shot("project_name")
    tap_pred(id_is("buttonNext"), "projname Next")

    # Pane 3 — project setup (URLs + action + Options entry)
    type_into("fieldWebsiteURLs", SITE_URL)
    shot("project_setup")

    # Options menu + every tab
    tap_pred(id_is("buttonOptions"), "Set options")
    shot("options_menu")
    for title in tab_buttons():
        scroll_to_text(title)
        tap_pred(text_is(title), f"tab {title}")
        shot(f"options_{slug(title)}")
        if not tab_button_present(title):
            back()  # phone: tab -> menu. A tablet never left the menu.
            settle(0.5)
    back()  # menu -> project setup
    settle(1)

    # Pane 4/5 — start the crawl, capture progress then finished
    if not present(id_is("buttonNext")):
        type_into("fieldWebsiteURLs", SITE_URL)  # in case field lost focus
    tap_pred(id_is("buttonNext"), "Start mirror")
    settle(2)
    shot("mirror_progress")
    if not wait_for(
        lambda n: n["id"].endswith(":id/buttonNewProject")
        or n["id"].endswith(":id/buttonBrowse"),
        "mirror finished",
    ):
        sys.exit("the mirror never finished")
    shot("mirror_finished")
    if shot_bytes("mirror_progress") == shot_bytes("mirror_finished"):
        sys.exit(
            "progress and finished shots are identical: the crawl came from a cache"
        )

    print("done.")


if __name__ == "__main__":
    main()
