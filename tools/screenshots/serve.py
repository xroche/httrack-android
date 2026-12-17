#!/usr/bin/env python3
"""Tiny multi-page site so the mirror 'progress' screen is real and controllable.
Serves N interlinked pages with a small per-request delay; a full crawl takes a
few seconds. walk.py resolves www.example.com to the device's own loopback and
carries port 80 back here with adb reverse, so no capture shows a reader an
address or a port they cannot use.
"""
import sys
import time
from http.server import BaseHTTPRequestHandler, HTTPServer

N = 14
DELAY = 0.35
PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8099


def page(i):
    links = "".join(
        f'<li><a href="/page{j}.html">Page {j}</a></li>' for j in range(N) if j != i
    )
    return (
        f"<!doctype html><html><head><title>Demo page {i}</title></head>"
        f"<body><h1>Demo page {i}</h1><p>Sample content for the mirror demo.</p>"
        f"<ul>{links}</ul></body></html>"
    ).encode()


class H(BaseHTTPRequestHandler):
    def do_GET(self):
        time.sleep(DELAY)
        path = self.path.split("?")[0]
        if path in ("/", "/index.html"):
            i = 0
        elif path.startswith("/page") and path.endswith(".html"):
            try:
                i = int(path[5:-5])
            except ValueError:
                i = 0
        else:
            self.send_error(404)
            return
        body = page(i)
        self.send_response(200)
        self.send_header("Content-Type", "text/html; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *a):
        pass


if __name__ == "__main__":
    print(f"serving {N} pages on :{PORT}")
    HTTPServer(("0.0.0.0", PORT), H).serve_forever()
