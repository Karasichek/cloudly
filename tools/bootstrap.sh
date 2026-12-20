#!/bin/sh
# Minimal bootstrap for cloudly's Ubuntu (also works on any Ubuntu 22.04+ / 24.04).
# Installs OpenCode's runtime tools: bash, git, TLS roots (ca-certificates), curl, BusyBox,
# tar, zip and gzip. Node.js, npm and Lua are optional and installed on demand.
#
# The guest timezone is set from TZ (the app passes the phone's zone; otherwise
# /etc/timezone is kept, else UTC), so `date` shows local time where zoneinfo exists.
#
# Afterwards the APT indexes and package archives are removed (they are the biggest
# part of a fresh Ubuntu), and apt is told not to fetch translations or recommends.
# Pass KEEP_APT_LISTS=1 to keep the indexes; `cleanup-env` does the same later.
#
#   sh tools/bootstrap.sh
#   curl -fsSL https://raw.githubusercontent.com/Karasichek/cloudly/main/tools/bootstrap.sh | sh
#   TZ=Asia/Yekaterinburg sh tools/bootstrap.sh
#   PKGS="git ripgrep" sh tools/bootstrap.sh      # override the whole list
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

WANT="${PKGS:-bash git curl busybox tar zip gzip}"

PKGS=""
for w in $WANT; do
  PKGS="$PKGS $(resolve "$w")"
done
# TLS roots, otherwise git and curl over https fail inside a fresh rootfs.
case " $PKGS " in
  *" ca-certificates "*) ;;
  *) PKGS="$PKGS ca-certificates" ;;
esac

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
$SUDO $APT install -y --no-install-recommends $PKGS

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
for p in $PKGS; do
  v=$(ver "$p")
  if [ -n "$v" ]; then printf '  %-16s %s\n' "$p" "$v"; fi
done

echo "==> check"
{ bash --version | head -n 1 && git --version && curl --version | head -n 1 && busybox | head -n 1 && tar --version | head -n 1 && zip -v | head -n 2 && gzip --version | head -n 1 && date; } 2>&1 | sed 's/^/  /' || true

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
