#!/data/data/com.termux/files/usr/bin/bash
set -euo pipefail

VERSION=""
LATEST=""
FROM="${XDG_CONFIG_HOME:-$HOME/.config}/opencode/opencode.jsonc"
TOKEN=""
while [ "$#" -gt 0 ]; do
  case "$1" in
    --version) VERSION="${2:?}"; shift 2 ;;
    --latest) LATEST=1; shift ;;
    --from) FROM="${2:?}"; shift 2 ;;
    --phone-token) TOKEN="${2:?}"; shift 2 ;;
    *) echo "usage: $0 [--version <ver> | --latest] [--from <config.jsonc>] [--phone-token <token>]" >&2; exit 2 ;;
  esac
done
[ -n "${PREFIX:-}" ] || { echo "Run inside Termux" >&2; exit 1; }
[ -f "$FROM" ] || { echo "config not found: $FROM" >&2; exit 1; }

# prebuilt Termux (bionic) build: https://github.com/bd-loser/opencode-bionic
BIONIC="https://raw.githubusercontent.com/bd-loser/opencode-bionic/main/install.sh"
install_opencode() {
  if [ -n "${1:-}" ]; then
    echo "==> installing opencode $1 (opencode-bionic)"
    curl -fsSL "$BIONIC" | OPENCODE_VERSION="${1#v}" bash
  else
    echo "==> installing latest opencode (opencode-bionic)"
    curl -fsSL "$BIONIC" | bash
  fi
}

pkg install -y nodejs-lts >/dev/null
CUR="$(opencode --version 2>/dev/null | head -1 || true)"
if [ -n "$LATEST" ]; then
  install_opencode
elif [ -n "$VERSION" ]; then
  [ "${CUR#v}" = "${VERSION#v}" ] || install_opencode "$VERSION"
else
  [ -n "$CUR" ] || install_opencode
fi
CUR="$(opencode --version 2>/dev/null | head -1 || true)"
[ -n "$CUR" ] || { echo "opencode is not installed" >&2; exit 1; }
if [ -n "$VERSION" ] && [ "${CUR#v}" != "${VERSION#v}" ]; then
  echo "expected opencode ${VERSION}, got ${CUR}" >&2; exit 1
fi
echo "opencode $CUR"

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
