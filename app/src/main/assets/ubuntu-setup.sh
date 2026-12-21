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

echo "==> Рабочий стол XFCE, VNC, noVNC, SSH"
apt-get install -y --no-install-recommends \
  xfce4 xfce4-terminal mousepad dbus-x11 x11-xserver-utils \
  adwaita-icon-theme fonts-dejavu-core \
  tigervnc-standalone-server tigervnc-common \
  novnc websockify openssh-server

apt-get install -y --no-install-recommends tigervnc-tools || true
apt-get purge -y xfce4-screensaver light-locker 2>/dev/null || true

echo "Установка внутри Ubuntu завершена."
