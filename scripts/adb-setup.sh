#!/data/data/com.termux/files/usr/bin/sh
# Одноразовая настройка через беспроводную отладку прямо с этого телефона:
#  1) выдаёт приложению Ubuntu Mobile право запускать команды в Termux (кнопка «Запуск»);
#  2) отключает лимит фоновых процессов Android, из-за которого Termux убивают.
# Запускай как файл:  sh ~/ubuntu-mobile/adb-setup.sh
pkg install -y android-tools

echo
echo "Нужен Wi-Fi. Открой Termux в оконном режиме (или разделённом экране), иначе окно кода пропадёт."
echo "1) Настройки > Параметры разработчика > Беспроводная отладка: включи."
echo "2) Нажми «Подключить устройство с помощью кода сопряжения»."
printf "Порт сопряжения (число после двоеточия): "
read PP
printf "Код сопряжения (6 цифр): "
read CODE
adb pair "localhost:$PP" "$CODE" || { echo "Не удалось. Проверь код и порт."; exit 1; }

echo
echo "3) Закрой окно с кодом. На экране «Беспроводная отладка» найди «IP-адрес и порт»."
printf "Порт подключения (число после двоеточия): "
read CP
adb connect "localhost:$CP" || { echo "Не удалось подключиться."; exit 1; }

adb shell pm grant dev.nova.ubuntumobile com.termux.permission.RUN_COMMAND \
  && echo "OK: приложению разрешено запускать команды Termux" \
  || echo "Не вышло выдать разрешение (приложение Ubuntu Mobile установлено?)"

adb shell settings put global settings_enable_monitor_phantom_procs false 2>/dev/null
adb shell device_config set_sync_disabled_for_tests persistent 2>/dev/null
adb shell device_config put activity_manager max_phantom_processes 2147483647 2>/dev/null
echo "OK: лимит фоновых процессов отключён"

adb disconnect >/dev/null 2>&1
echo "Готово. Беспроводную отладку можно выключить."
