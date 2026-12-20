#!/data/data/com.termux/files/usr/bin/sh
# Установка Ubuntu Mobile: запускать в Termux (промпт "~ $"), не внутри Ubuntu.
set -e

if [ "$(id -u)" = "0" ]; then
  echo "Ты внутри Ubuntu (root). Набери: exit  — и запусти это в Termux."
  exit 1
fi

PW="$1"
GEOM="${2:-1280x720}"
if [ -z "$PW" ]; then
  echo "Нет пароля. Скопируй команду кнопкой «Установка» в приложении Ubuntu Mobile."
  exit 1
fi

BASE="${UM_BASE:-https://raw.githubusercontent.com/daringat629-ai/nova-android/ubuntu-mobile/scripts}"
D="$HOME/ubuntu-mobile"

echo "==> Пакеты Termux"
pkg install -y curl tmux proot-distro

mkdir -p "$D" "$HOME/.termux"
for f in up.sh start.sh stop.sh um-start.sh ubuntu-setup.sh adb-setup.sh; do
  curl -fsSL "$BASE/$f" -o "$D/$f"
done
chmod +x "$D"/*.sh
printf '%s' "$PW" > "$D/pw"
printf '%s' "$GEOM" > "$D/geom"
chmod 600 "$D/pw"

# Ярлык для Termux:Widget (одно нажатие на домашнем экране)
mkdir -p "$HOME/.shortcuts"
rm -f "$HOME/.shortcuts/ubuntu-desktop.sh"
cp "$D/up.sh" "$HOME/.shortcuts/ubuntu-up.sh"
chmod +x "$HOME/.shortcuts/ubuntu-up.sh"

# Автозапуск после перезагрузки телефона (Termux:Boot)
mkdir -p "$HOME/.termux/boot"
rm -f "$HOME/.termux/boot/start-ssh.sh"
cp "$D/up.sh" "$HOME/.termux/boot/ubuntu-up.sh"
chmod +x "$HOME/.termux/boot/ubuntu-up.sh"

echo "==> Разрешаю приложению Ubuntu Mobile управлять Termux"
P="$HOME/.termux/termux.properties"
touch "$P"
if grep -q '^#\? *allow-external-apps' "$P"; then
  sed -i 's/^#\? *allow-external-apps.*/allow-external-apps = true/' "$P"
else
  echo 'allow-external-apps = true' >> "$P"
fi
termux-reload-settings 2>/dev/null || true

echo "==> Контейнер Ubuntu"
proot-distro login ubuntu -- true >/dev/null 2>&1 || proot-distro install ubuntu

echo "==> Рабочий стол внутри Ubuntu (это долго, ~500 МБ)"
proot-distro login ubuntu --bind "$D:/opt/um" -- sh /opt/um/ubuntu-setup.sh

echo
echo "Готово. Поднять всё (SSH + рабочий стол): ~/ubuntu-mobile/up.sh"
echo "Потом открой приложение Ubuntu Mobile, оно подключится само."
