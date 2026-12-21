#!/bin/bash
# Выполняется ВНУТРИ Ubuntu при установке из приложения.
set -e
export DEBIAN_FRONTEND=noninteractive LANG=C.UTF-8 HOME=/root

printf '#!/bin/sh\nexit 101\n' > /usr/sbin/policy-rc.d
chmod +x /usr/sbin/policy-rc.d
mkdir -p /etc/apt/apt.conf.d /etc/dpkg/dpkg.cfg.d
echo 'APT::Sandbox::User "root";' > /etc/apt/apt.conf.d/99proot
echo 'force-unsafe-io' > /etc/dpkg/dpkg.cfg.d/unsafe-io

echo "==> apt update"
apt-get update

echo "==> Базовые пакеты"
apt-get install -y --no-install-recommends ca-certificates curl nano sudo git python3 python3-pip python3-venv nodejs npm

echo "==> SSH"
apt-get install -y --no-install-recommends openssh-server

echo "Установка внутри Ubuntu завершена."
