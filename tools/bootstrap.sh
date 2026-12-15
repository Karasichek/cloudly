#!/bin/sh
# Minimal bootstrap for cloudly's Ubuntu (also works on any Ubuntu 22.04+ / 24.04).
# Installs: dash, git, curl, lua5.4, busybox (static), Node.js LTS and npm from the
# distro repo, plus the archive tools (tar, zip, gzip) the agent reaches for first.
#
# Node.js: there is no "nodejs-lts" package in Ubuntu — the repo ships the LTS line
# (18.x on 24.04), which is much lighter than NodeSource's current build and needs no
# extra repo or PPA.
#
# The guest timezone is set from TZ (the app passes the phone's zone; otherwise
# /etc/timezone is kept, else UTC), so `date` shows local time.
#
# Afterwards the APT indexes and package archives are removed (they are the biggest
# part of a fresh Ubuntu), and apt is told not to fetch translations or recommends.
# Pass KEEP_APT_LISTS=1 to keep the indexes; `cleanup-env` does the same later.
#
#   sh tools/bootstrap.sh
#   curl -fsSL https://raw.githubusercontent.com/Karasichek/cloudly/main/tools/bootstrap.sh | sh
#   TZ=Asia/Yekaterinburg sh tools/bootstrap.sh
#   PKGS="git lua5.4" sh tools/bootstrap.sh      # override the whole list
set -eu

SUDO=""
if [ "$(id -u)" -ne 0 ]; then
  if command -v sudo >/dev/null 2>&1; then
    SUDO="sudo"
  else
    echo "Run as root (or install sudo first)." >&2
    exit 1
  fi
fi

export DEBIAN_FRONTEND=noninteractive
# The app passes the phone's zone as TZ; keep what is already configured otherwise.
if [ -z "${TZ:-}" ] && [ -r /etc/timezone ]; then
  TZ=$(cat /etc/timezone)
fi
TZ="${TZ:-Etc/UTC}"
export TZ

# Termux/Alpine-style names -> Debian/Ubuntu package names.
resolve() {
  case "$1" in
    nodejs-lts|nodejs|node) echo nodejs ;;
    lua54|lua5.4|lua) echo lua5.4 ;;
    busybox) echo busybox-static ;;
    *) echo "$1" ;;
  esac
}

WANT="${PKGS:-dash git nodejs-lts npm lua54 curl busybox tar zip gzip}"

PKGS=""
for w in $WANT; do
  PKGS="$PKGS $(resolve "$w")"
done
# TLS roots, otherwise git/curl over https fail inside a fresh rootfs.
PKGS="$PKGS ca-certificates"
# Some minimal images ship no zoneinfo; `date` needs it for local time.
if [ ! -d /usr/share/zoneinfo ]; then
  PKGS="$PKGS tzdata"
fi

# Inside proot apt cannot drop privileges to the _apt user.
APT="apt-get -o APT::Sandbox::User=root"

# Small indexes and small installs: no translated descriptions, no recommends/suggests,
# and no .deb files kept after installation.
printf '%s\n' \
  'Acquire::Languages "none";' \
  'APT::Install-Recommends "false";' \
  'APT::Install-Suggests "false";' \
  'APT::Keep-Downloaded-Packages "false";' \
  | $SUDO tee /etc/apt/apt.conf.d/99cloudly-lean >/dev/null

echo "==> apt-get update"
$SUDO $APT update -qq

echo "==> installing:$PKGS"
# busybox-static is one self-contained binary; fall back to the normal package if it is unavailable.
if ! $SUDO $APT install -y --no-install-recommends $PKGS; then
  echo "!! retrying with the non-static busybox"
  FALLBACK=""
  for p in $PKGS; do
    if [ "$p" = busybox-static ]; then p=busybox; fi
    FALLBACK="$FALLBACK $p"
  done
  $SUDO $APT install -y --no-install-recommends $FALLBACK
fi

# The package only ships lua5.4; people type `lua`.
if [ -x /usr/bin/lua5.4 ] && ! command -v lua >/dev/null 2>&1; then
  $SUDO mkdir -p /usr/local/bin
  $SUDO ln -sf /usr/bin/lua5.4 /usr/local/bin/lua
fi

# Make `date` (and everything else reading /etc/localtime) use the chosen zone.
if [ -r "/usr/share/zoneinfo/$TZ" ]; then
  echo "==> timezone $TZ"
  $SUDO cp "/usr/share/zoneinfo/$TZ" /etc/localtime
  printf '%s\n' "$TZ" | $SUDO tee /etc/timezone >/dev/null
else
  echo "!! no zoneinfo for $TZ, leaving the clock as is"
fi

echo "==> installed"
ver() { dpkg-query -W -f='${Version}' "$1" 2>/dev/null || true; }
for p in dash git curl lua5.4 nodejs npm tar zip gzip busybox-static busybox; do
  v=$(ver "$p")
  if [ -n "$v" ]; then printf '  %-14s %s\n' "$p" "$v"; fi
done

echo "==> check"
{ node --version && npm --version && tar --version | head -n 1 && date && lua5.4 -v && busybox | head -n 1; } 2>&1 | sed 's/^/  /' || true

# Reclaim the space APT just used: indexes and archives are the biggest part of a fresh rootfs.
if [ "${KEEP_APT_LISTS:-0}" != 1 ]; then
  echo "==> cleaning apt caches"
  $SUDO apt-get clean
  $SUDO rm -rf /var/lib/apt/lists/*
fi
$SUDO rm -rf /root/.npm/_cacache /root/.bun/install/cache

$SUDO tee /usr/local/bin/cleanup-env >/dev/null <<'EOF'
#!/bin/sh
apt-get clean
rm -rf /var/lib/apt/lists/* /root/.npm/_cacache /root/.bun/install/cache
EOF
$SUDO chmod +x /usr/local/bin/cleanup-env

echo "==> done"
