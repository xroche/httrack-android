#!/usr/bin/env python3
"""Drive the app end to end and shoot each documentation screen in walk order."""
import os
import re
import sys
import time

from shoot import (
    SHOTS,
    adb,
    back,
    dump_nodes,
    id_is,
    present,
    viewport,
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

# The name maps to the device loopback and adb reverse carries port 80 to serve.py,
# so no shot shows the emulator's host address or a port.
SITE_HOST = "www.example.com"
HOST_ALIAS = "127.0.0.1"
SERVE_PORT = 8099
SITE_URL = f"http://{SITE_HOST}/"
PROJECT = "Demo Project"
BUTTON = "android.widget.Button"
TABLET = False
MANIFEST = os.path.join(
    os.path.dirname(os.path.abspath(__file__)), "expected-shots.txt"
)


def wait_for(screen_ok, label, timeout=90):
    """Poll the view hierarchy until screen_ok(nodes) holds. Return False on timeout."""
    t0 = time.time()
    while time.time() - t0 < timeout:
        try:
            if screen_ok(dump_nodes()):
                return True
        except RuntimeError:
            pass  # uiautomator cannot dump a screen that keeps redrawing
        settle(1.5)
    print(f"  timed out waiting for {label}")
    return False


def wait_for_pane(view_id, timeout):
    """Poll dumpsys until our activity shows view_id. uiautomator fails on a redrawing pane."""
    t0 = time.time()
    while True:
        top = shell("dumpsys activity top").split(f"ACTIVITY {PKG}/", 1)
        ours = re.split(r"\n\s*(?:TASK|ACTIVITY) ", top[-1])[0] if len(top) == 2 else ""
        if f"app:id/{view_id}" in ours:
            return True
        if time.time() - t0 >= timeout:
            return False
        settle(0.5)


def has(nodes, pred):
    return any(pred(n) for n in nodes)


def relaunch():
    adb("shell", "am", "force-stop", PKG)
    settle(0.5)
    adb("shell", "am", "start", "-n", ACT)
    settle(2.5)


def map_site_host():
    """Resolve SITE_HOST to the device loopback. The emulator needs -writable-system."""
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
    if f"tcp:80 tcp:{SERVE_PORT}" not in adb("reverse", "--list").decode(
        errors="replace"
    ):
        sys.exit("adb reverse tcp:80 refused: serve.py unreachable without a port")


def wipe_previous_mirror():
    """Delete any old mirror, because the crawl would finish from its cache."""
    adb("shell", "rm -rf /sdcard/HTTrack")


def plant_legacy_mirror():
    """Create the non-empty old Websites folder that the import dialog needs."""
    old = "/sdcard/Download/HTTrack/Websites/OldProject"
    adb("shell", "mkdir", "-p", old)
    shell(f"echo '<html><body>old mirror</body></html>' > {old}/index.html")


def first_run_permission():
    """Shoot the app's all-files prompt, which opens only while access is denied."""
    adb("shell", "appops", "set", PKG, "MANAGE_EXTERNAL_STORAGE", "default")
    relaunch()

    def prompt(ns):
        return has(ns, lambda n: n["text"].startswith("Allow HTTrack all-files access"))

    if not wait_for(prompt, "first-run storage prompt", timeout=30):
        sys.exit("no first-run storage prompt: was all-files access already granted?")
    settle(4)  # the first launch toasts about rebuilding its resources
    shot(stem="00a_first_run_permission")
    adb("shell", "appops", "set", PKG, "MANAGE_EXTERNAL_STORAGE", "allow")
    adb("shell", "pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")


def dismiss_import_dialog():
    """Shoot the legacy-import dialog, then decline it."""
    if not wait_for(lambda ns: has(ns, text_is("Not now")), "legacy-import dialog", 30):
        sys.exit(
            "no legacy-import dialog: every later shot would be numbered one lower"
        )
    settle(4)  # a slow emulator draws the dialog before the screen behind it
    shot("legacy_import_dialog")
    tap_pred(text_is("Not now"), "Not now")


def tab_nodes(nodes=None):
    """Return the option tab buttons, the only Buttons with text on the menu."""
    if nodes is None:
        nodes = dump_nodes()
    return [n for n in nodes if n["cls"] == BUTTON and n["text"]]


def is_tablet():
    """Does the screen take the app's sw600dp layout, which splits the options menu?"""
    m = re.search(r"(\d+)\s*$", shell("wm density").strip())
    if not m:
        sys.exit("no density in wm density")
    return min(viewport()) * 160 / int(m.group(1)) >= 600


def menu_x():
    """Return an x inside the tab list, because a tablet shows it as a left pane."""
    ns = tab_nodes()
    return ns[0]["center"][0] if ns else None


def tab_buttons():
    """Return the tab titles in menu order, scrolling to reach the ones below the fold."""
    seen, order = set(), []
    x = menu_x()
    for _ in range(6):
        new = [n["text"] for n in tab_nodes() if n["text"] not in seen]
        seen.update(new)
        order += new
        if not new:
            break
        scroll_down(x)
        settle(0.6)
    for _ in range(6):
        scroll_up(x)
        settle(0.4)
    return order


def scroll_to_text(t):
    """Scroll the menu until text t shows, or stop the walk."""
    for _ in range(8):
        if present(text_is(t)):
            return
        scroll_down(menu_x())
        settle(0.6)
    sys.exit(f"tab {t!r} not found on the options menu")


def open_tab(title):
    """Open one option tab and wait for its page. Return True if it took the full screen."""
    scroll_to_text(title)
    tap_pred(text_is(title), f"tab {title}")
    if TABLET:
        settle(1.5)  # a tablet opens the page beside the list, under no new title
        return False

    def page(ns):
        return has(
            ns, lambda n: n["text"] == title and n["cls"] != BUTTON
        ) and not tab_nodes(ns)

    if not wait_for(page, f"tab {title}", 10):
        sys.exit(f"tab {title!r} did not open")
    return True


def slug(s):
    return re.sub(r"[^a-z0-9]+", "_", s.lower()).strip("_")


def check_mirror():
    """Fail unless the crawl saved the demo site's pages."""
    found = shell(
        f"find '/sdcard/HTTrack/Websites/{PROJECT}' -name 'page*.html'"
    ).splitlines()
    if len(found) < 10:
        sys.exit(f"the mirror holds {len(found)} demo pages: did serve.py answer?")


def check_manifest():
    """Fail unless the set has exactly the stems that doc-images.py in xroche/httrack maps."""
    with open(MANIFEST) as f:
        want = sorted(line.strip() for line in f if line.strip())
    got = sorted(f[:-4] for f in os.listdir(SHOTS) if f.endswith(".png"))
    if got != want:
        sys.exit(
            f"the shots differ from {MANIFEST}:\n"
            f"  missing {sorted(set(want) - set(got))}\n"
            f"  extra   {sorted(set(got) - set(want))}"
        )


def main():
    global TABLET
    TABLET = is_tablet()
    map_site_host()
    wipe_previous_mirror()
    plant_legacy_mirror()
    first_run_permission()
    relaunch()
    dismiss_import_dialog()

    def startup(ns):
        return has(ns, id_is("buttonNext")) and not has(ns, text_is("Not now"))

    if not wait_for(startup, "startup pane"):
        sys.exit("the startup pane never showed")
    shot("startup")
    tap_pred(id_is("buttonNext"), "startup Next")

    type_into("fieldProjectName", PROJECT)
    shot("project_name")
    tap_pred(id_is("buttonNext"), "project name Next")

    type_into("fieldWebsiteURLs", SITE_URL)
    shot("project_setup")

    tap_pred(id_is("buttonOptions"), "Set options")

    def menu(ns):
        return bool(tab_nodes(ns)) and not has(ns, id_is("buttonOptions"))

    if not wait_for(menu, "options menu"):
        sys.exit("the options menu never showed")
    shot("options_menu")
    for title in tab_buttons():
        full_screen = open_tab(title)
        shot(f"options_{slug(title)}")
        if full_screen:
            back()
            settle(0.5)
    back()
    settle(1)

    if not present(id_is("buttonNext")):
        type_into("fieldWebsiteURLs", SITE_URL)
    tap_pred(id_is("buttonNext"), "Start mirror")
    if not wait_for_pane("buttonStop", timeout=30):
        sys.exit("the progress pane never showed")
    settle(2.5)  # the first frame of the pane has no counters yet
    if not wait_for_pane("buttonStop", timeout=0):  # one check, no wait
        sys.exit("the crawl ended before the progress shot")
    shot("mirror_progress")
    finished = id_is("buttonNewProject")
    if not wait_for(lambda ns: has(ns, finished), "mirror finished"):
        sys.exit("the mirror never finished")
    shot("mirror_finished")
    check_mirror()
    check_manifest()
    print("done.")


if __name__ == "__main__":
    main()
