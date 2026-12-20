#!/data/data/com.termux/files/usr/bin/sh
tmux kill-session -t ubuntu-desktop 2>/dev/null
pkill -f Xtigervnc 2>/dev/null
pkill -f websockify 2>/dev/null
exit 0
