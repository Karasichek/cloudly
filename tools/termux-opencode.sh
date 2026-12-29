#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

VERSION=""
FROM="${XDG_CONFIG_HOME:-$HOME/.config}/opencode/opencode.jsonc"
TOKEN=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    --version) VERSION="${2:?}"; shift 2 ;;
    --from) FROM="${2:?}"; shift 2 ;;
    --phone-token) TOKEN="${2:?}"; shift 2 ;;
    *) echo "usage: $0 [--version <ver>] [--from <config.jsonc>] [--phone-token <token>]" >&2; exit 2 ;;
  esac
done
[ -n "${PREFIX:-}" ] || { echo "Run inside Termux" >&2; exit 1; }
[ -f "$FROM" ] || { echo "config not found: $FROM" >&2; exit 1; }

echo "==> installing opencode"
pkg install -y opencode nodejs-lts >/dev/null
if [ -n "$VERSION" ] && [ "$(opencode --version)" != "$VERSION" ]; then
  opencode upgrade "$VERSION"
fi
echo "opencode $(opencode --version)"

PORT=""
for p in 4097 4197; do
  code=$(curl -s -o /dev/null -w '%{http_code}' -m 1 -X POST "http://127.0.0.1:$p/mcp" || true)
  if [ "$code" = "401" ]; then PORT=$p; break; fi
done

CFG="${XDG_CONFIG_HOME:-$HOME/.config}/opencode/opencode.jsonc"
TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT

node - "$FROM" "$CFG" "$PORT" "$TOKEN" > "$TMP/apply.sh" <<'JS'
const fs = require("fs");
const [from, cfg, port, token] = process.argv.slice(2);
const read = (p) => {
  try { return JSON.parse(fs.readFileSync(p, "utf8").replace(/^\s*\/\/.*$/gm, "")); }
  catch { return {}; }
};
const q = (s) => "'" + String(s).replace(/'/g, "'\\''") + "'";
const src = read(from), dst = read(cfg);
const cmd = [];

for (const p of src.plugin || []) {
  if (!(dst.plugin || []).includes(p)) cmd.push("opencode plugin -g " + q(p));
}
for (const [name, s] of Object.entries(src.mcp || {})) {
  if ((dst.mcp || {})[name]) continue;
  if (s.type === "remote" && s.url) {
    let url = s.url;
    const headers = Object.assign({}, s.headers || {});
    if (name === "phone") {
      if (port) url = url.replace(/:(\d+)(\/mcp)/, ":" + port + "$2");
      if (token) headers.Authorization = "Bearer " + token;
    }
    const args = ["opencode mcp add", q(name), "--url", q(url)];
    for (const [k, v] of Object.entries(headers)) args.push("--header", q(k + "=" + v));
    cmd.push(args.join(" "));
  } else {
    console.error("skip local MCP " + name + ": opencode mcp add supports --url only");
  }
}
console.log(cmd.length ? cmd.join("\n") + "\n" : ": # already up to date\n");
JS

echo "==> mirroring plugins and MCP servers from $FROM"
sh "$TMP/apply.sh"

echo "==> checking"
opencode --version
opencode mcp list 2>&1 | grep -E '^│' || true
