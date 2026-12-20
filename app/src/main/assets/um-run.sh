#!/bin/bash
# Выполняется ВНУТРИ Ubuntu при запуске: SSH, VNC, рабочий стол XFCE, мост noVNC.
PW="$1"
GEOM="${2:-1280x720}"
export HOME=/root USER=root LANG=C.UTF-8
C=/root/.config/tigervnc

# gpg-agent в proot зацикливается и блокирует старт XFCE
pkill -f gpg-agent 2>/dev/null
for f in /usr/bin/gpg-agent /usr/lib/gnupg/gpg-agent; do
  [ -x "$f" ] && mv "$f" "$f.disabled"
done

# Остатки прошлых запусков
pkill -f 'websockify --web' 2>/dev/null
pkill -f Xtigervnc 2>/dev/null
pkill -f '/usr/sbin/sshd' 2>/dev/null
sleep 1

if ! command -v vncpasswd >/dev/null 2>&1; then
  DEBIAN_FRONTEND=noninteractive apt-get install -y --no-install-recommends tigervnc-tools || true
fi

mkdir -p "$C" /tmp/runtime-root /tmp/.X11-unix /run/sshd
chmod 700 /tmp/runtime-root
chmod 1777 /tmp/.X11-unix

# SSH: только с этого телефона (127.0.0.1), пароль тот же
[ -f /etc/ssh/ssh_host_ed25519_key ] || ssh-keygen -A
echo "root:$PW" | chpasswd
/usr/sbin/sshd -D -p 2222 -o ListenAddress=127.0.0.1 \
  -o PermitRootLogin=yes -o PasswordAuthentication=yes -o UsePAM=no &

# VNC
printf '%s\n' "$PW" | vncpasswd -f > "$C/passwd"
chmod 600 "$C/passwd"

cat > "$C/xstartup" <<'XEOF'
#!/bin/sh
unset SESSION_MANAGER
unset DBUS_SESSION_BUS_ADDRESS
export XDG_RUNTIME_DIR=/tmp/runtime-root
export XDG_SESSION_TYPE=x11
exec dbus-launch --exit-with-session startxfce4
XEOF
chmod +x "$C/xstartup"

rm -f /tmp/.X1-lock /tmp/.X11-unix/X1
Xtigervnc :1 -localhost -geometry "$GEOM" -depth 24 \
  -rfbauth "$C/passwd" -SecurityTypes VncAuth -AlwaysShared \
  >/tmp/xvnc.log 2>&1 &

i=0
while [ ! -S /tmp/.X11-unix/X1 ] && [ "$i" -lt 30 ]; do
  sleep 0.5
  i=$((i + 1))
done

DISPLAY=:1 sh "$C/xstartup" >/tmp/xfce.log 2>&1 &

# На переднем плане: пока жив этот процесс, жив весь Ubuntu
exec websockify --web /usr/share/novnc 6080 127.0.0.1:5901
