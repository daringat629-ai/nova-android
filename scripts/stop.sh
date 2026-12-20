#!/data/data/com.termux/files/usr/bin/sh
# Останавливает рабочий стол и сторожа. SSH (ubuntu-ssh) не трогает.
tmux kill-session -t um-watch 2>/dev/null
tmux kill-session -t ubuntu-desktop 2>/dev/null
pkill -f Xtigervnc 2>/dev/null
pkill -f 'websockify --web' 2>/dev/null
exit 0
