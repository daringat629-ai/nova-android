#!/data/data/com.termux/files/usr/bin/sh
# Запуск рабочего стола. Пароль и размер берутся из файлов, записанных при установке.
D="$HOME/ubuntu-mobile"
PW="${1:-$(cat "$D/pw" 2>/dev/null)}"
GEOM="${2:-$(cat "$D/geom" 2>/dev/null || echo 1280x720)}"
if [ -z "$PW" ]; then
  echo "Нет пароля: запусти установку кнопкой «Установка» в приложении."
  exit 1
fi

termux-wake-lock
tmux kill-session -t ubuntu-desktop 2>/dev/null
pkill -f Xtigervnc 2>/dev/null
pkill -f websockify 2>/dev/null
sleep 1
tmux new-session -d -s ubuntu-desktop \
  "proot-distro login ubuntu --bind $D:/opt/um -- sh /opt/um/um-start.sh '$PW' '$GEOM'"
echo "Рабочий стол запускается. Открой приложение Ubuntu Mobile."
