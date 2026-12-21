#!/bin/bash
# Внутри Ubuntu: только SSH (127.0.0.1:2223) для управления. Боты запускаются приложением.
PW="$1"
export HOME=/root USER=root LANG=C.UTF-8
pkill -f '/usr/sbin/sshd' 2>/dev/null
mkdir -p /run/sshd /tmp
[ -f /etc/ssh/ssh_host_ed25519_key ] || ssh-keygen -A
echo "root:$PW" | chpasswd
exec /usr/sbin/sshd -D -p 2223 -o ListenAddress=127.0.0.1 \
  -o PermitRootLogin=yes -o PasswordAuthentication=yes -o UsePAM=no
