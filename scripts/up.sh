#!/data/data/com.termux/files/usr/bin/sh
# Поднимает всё: SSH для Termius (порт 2222) и рабочий стол Ubuntu.
# Можно запускать сколько угодно раз: что уже работает, не трогает.
# Параметры: --watch (цикл-сторож, запускается сам), --once (один проход).
D="$HOME/ubuntu-mobile"

ensure() {
  termux-wake-lock
  tmux has-session -t ubuntu-ssh 2>/dev/null || tmux new-session -d -s ubuntu-ssh \
    "proot-distro login ubuntu -- sh -c 'mkdir -p /run/sshd; exec /usr/sbin/sshd -D -p 2222 -o PermitRootLogin=yes -o PasswordAuthentication=yes'"
  tmux has-session -t ubuntu-desktop 2>/dev/null || sh "$D/start.sh" >/dev/null 2>&1
}

case "$1" in
  --watch)
    while true; do
      ensure
      sleep 30
    done
    ;;
  --once)
    ensure
    ;;
  *)
    ensure
    tmux has-session -t um-watch 2>/dev/null || tmux new-session -d -s um-watch "sh $D/up.sh --watch"
    echo "Всё поднято: SSH (127.0.0.1:2222) и рабочий стол. Сторож следит каждые 30 с."
    ;;
esac
