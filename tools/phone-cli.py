#!/usr/bin/env python3
"""Call the sprout phone MCP from the shell: phone-cli <tool> ['{json args}'] [--out FILE] | --list"""
import base64
import json
import os
import re
import sys
import tempfile
import time
import urllib.error
import urllib.request


def config():
    s = open(os.path.expanduser("~/.config/opencode/opencode.jsonc"), encoding="utf-8").read()
    s = re.sub(r"/\*.*?\*/", "", s, flags=re.S)
    s = re.sub(r"(?m)^\s*//.*$", "", s)
    # shortcut: regex JSONC cleanup, breaks on ",}" inside strings
    s = re.sub(r",\s*([}\]])", r"\1", s)
    mcp = json.loads(s)["mcp"]["phone"]
    return mcp["url"], mcp["headers"]["Authorization"]


def rpc(url, auth, method, params):
    body = json.dumps({"jsonrpc": "2.0", "id": 1, "method": method, "params": params}).encode()
    req = urllib.request.Request(url, body, {"Authorization": auth, "Content-Type": "application/json"})
    with urllib.request.urlopen(req, timeout=200) as r:
        return json.load(r)


def main():
    a = sys.argv[1:]
    if not a or a[0] in ("-h", "--help"):
        print(__doc__)
        return 0
    out = None
    if "--out" in a:
        i = a.index("--out")
        out = a[i + 1]
        del a[i:i + 2]
    try:
        url, auth = config()
        if a[0] == "--list":
            for t in rpc(url, auth, "tools/list", {})["result"]["tools"]:
                print(t["name"], "-", t["description"][:90])
            return 0
        args = json.loads(a[1]) if len(a) > 1 else {}
        res = rpc(url, auth, "tools/call", {"name": a[0], "arguments": args})["result"]
    except urllib.error.HTTPError as e:
        print("phone-cli:", e, e.read().decode(errors="replace"), file=sys.stderr)
        return 1
    except Exception as e:
        print("phone-cli:", e, file=sys.stderr)
        return 1
    code = 1 if res.get("isError") else 0
    for c in res.get("content", []):
        if c["type"] == "image":
            f = out or os.path.join(tempfile.gettempdir(), f"phone-{a[0]}-{int(time.time())}.png")
            open(f, "wb").write(base64.b64decode(c["data"]))
            print(f)
        else:
            print(c.get("text", ""))
    return code


if __name__ == "__main__":
    sys.exit(main())
