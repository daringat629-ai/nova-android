#!/bin/sh
# Выполняется ВНУТРИ Ubuntu (из termux-setup.sh).
set -e
export DEBIAN_FRONTEND=noninteractive

apt-get update
apt-get install -y --no-install-recommends \
  xfce4 xfce4-terminal thunar mousepad dbus-x11 \
  tigervnc-standalone-server tigervnc-common tigervnc-tools \
  novnc websockify fonts-noto fonts-dejavu-core \
  ca-certificates curl nano

# Экран блокировки в proot не нужен и мешает.
apt-get purge -y xfce4-screensaver light-locker 2>/dev/null || true

mkdir -p /root/.vnc
cat > /root/.vnc/xstartup <<'XEOF'
#!/bin/sh
unset SESSION_MANAGER
unset DBUS_SESSION_BUS_ADDRESS
export XDG_RUNTIME_DIR=/tmp/runtime-root
export XDG_SESSION_TYPE=x11
exec dbus-launch --exit-with-session startxfce4
XEOF
chmod +x /root/.vnc/xstartup

echo "Ubuntu-часть установлена."
