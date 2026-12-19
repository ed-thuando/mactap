#!/usr/bin/env python3
"""Mac media remote. Stdlib only. Accepts requests only from Tailscale (100.64.0.0/10) with X-Token header."""
import hmac, ipaddress, json, os, secrets, subprocess, sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import urlparse, parse_qs

ROOT = Path(__file__).resolve().parent.parent
MEDIAKEY = ROOT / "build" / "mediakey"
TOKEN_FILE = Path.home() / ".config" / "mac-remote" / "token"
TAILNET = ipaddress.ip_network("100.64.0.0/10")
PORT = int(os.environ.get("MAC_REMOTE_PORT", "8799"))


def load_token():
    if not TOKEN_FILE.exists():
        TOKEN_FILE.parent.mkdir(parents=True, exist_ok=True)
        TOKEN_FILE.write_text(secrets.token_urlsafe(24))
        TOKEN_FILE.chmod(0o600)
    return TOKEN_FILE.read_text().strip()


def osa(script):
    return subprocess.run(["osascript", "-e", script], capture_output=True, text=True, check=True).stdout.strip()


def state():
    vol, muted = osa("set s to get volume settings\nreturn (output volume of s as text) & \",\" & (output muted of s as text)").split(",")
    return {"volume": int(vol), "muted": muted == "true", "playing": playing()}


def playing():
    if not MEDIAKEY.exists():
        return False
    return subprocess.run([str(MEDIAKEY), "state"], capture_output=True, text=True).stdout.strip() == "playing"


def set_volume(v):
    osa(f"set volume output volume {max(0, min(100, int(v)))} without output muted")


def media(key):
    if not MEDIAKEY.exists():
        subprocess.run(["swiftc", "-O", str(ROOT / "server" / "mediakey.swift"), "-o", str(MEDIAKEY)], check=True)
    r = subprocess.run([str(MEDIAKEY), key], capture_output=True, text=True)
    if r.returncode:
        raise RuntimeError(r.stderr.strip() or f"mediakey exit {r.returncode}")


STEP = 6
ACTIONS = {
    "/volume/up": lambda q: set_volume(state()["volume"] + STEP),
    "/volume/down": lambda q: set_volume(state()["volume"] - STEP),
    "/volume/set": lambda q: set_volume(q["v"][0]),
    "/mute": lambda q: osa(f"set volume output muted {str(not state()['muted']).lower()}"),
    "/playpause": lambda q: media("playpause"),
    "/next": lambda q: media("next"),
    "/prev": lambda q: media("prev"),
}


class Handler(BaseHTTPRequestHandler):
    def _reply(self, code, body):
        data = json.dumps(body).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    def _handle(self, write):
        if ipaddress.ip_address(self.client_address[0]) not in TAILNET:
            return self._reply(403, {"error": "tailscale only"})
        if not hmac.compare_digest(self.headers.get("X-Token", ""), TOKEN):
            return self._reply(401, {"error": "bad token"})
        url = urlparse(self.path)
        try:
            if write:
                action = ACTIONS.get(url.path)
                if not action:
                    return self._reply(404, {"error": "not found"})
                action(parse_qs(url.query))
            elif url.path != "/volume":
                return self._reply(404, {"error": "not found"})
            self._reply(200, state())
        except (KeyError, ValueError):
            self._reply(400, {"error": "bad request"})
        except subprocess.CalledProcessError as e:
            self._reply(500, {"error": f"command failed: {e.cmd[0]}"})
        except RuntimeError as e:
            self._reply(500, {"error": str(e)})

    def do_GET(self):
        self._handle(False)

    def do_POST(self):
        self._handle(True)

    def log_message(self, fmt, *args):  # no headers/tokens logged
        sys.stderr.write(f"{self.client_address[0]} {self.command} {urlparse(self.path).path}\n")


if __name__ == "__main__":
    TOKEN = load_token()
    print(f"mac-remote on 0.0.0.0:{PORT} (tailscale only), token file: {TOKEN_FILE}", flush=True)
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
