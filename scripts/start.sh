#!/data/data/com.termux/files/usr/bin/sh
# Запуск рабочего стола. Аргументы: пароль VNC, размер (например 1560x720).
PW="$1"
GEOM="${2:-1280x720}"
D="$HOME/ubuntu-mobile"

termux-wake-lock
tmux kill-session -t ubuntu-desktop 2>/dev/null
pkill -f Xtigervnc 2>/dev/null
pkill -f websockify 2>/dev/null
sleep 1
tmux new-session -d -s ubuntu-desktop \
  "proot-distro login ubuntu --bind $D:/opt/um -- sh /opt/um/um-start.sh '$PW' '$GEOM'"
