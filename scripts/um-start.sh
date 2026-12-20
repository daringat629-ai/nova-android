#!/bin/sh
# Выполняется ВНУТРИ Ubuntu: поднимает VNC и мост для браузера (noVNC).
PW="$1"
GEOM="${2:-1280x720}"
export HOME=/root USER=root

mkdir -p /root/.vnc /tmp/runtime-root
chmod 700 /tmp/runtime-root
printf '%s\n' "$PW" | vncpasswd -f > /root/.vnc/passwd
chmod 600 /root/.vnc/passwd

vncserver -kill :1 >/dev/null 2>&1
rm -f /tmp/.X1-lock /tmp/.X11-unix/X1

vncserver :1 -localhost yes -geometry "$GEOM" -depth 24 \
  -rfbauth /root/.vnc/passwd -SecurityTypes VncAuth \
  -xstartup /root/.vnc/xstartup

# Остаётся на переднем плане, чтобы tmux-сессия жила.
exec websockify --web /usr/share/novnc 6080 127.0.0.1:5901
