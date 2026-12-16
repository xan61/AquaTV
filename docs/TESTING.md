# Verification · Проверка

Run `sh tests/run.sh` (Linux and macOS) or `.\tests\run.ps1` (PowerShell) from the root with JDK 17. The URL, launch policy, recovery and local HTTP tests use a temporary directory, loopback and a stub command handler. The PINs in HttpTest are test fixtures. The tests do not start Android, VLC, PHP or Zabbix.

| On a spare device | Expected result |
| --- | --- |
| Try a known stream in VLC, then use AquaTV manual launch | Same moving image and sound where applicable |
| Test a full reboot and three sleep/wake cycles | Selected player or page opens once per event |
| Switch Wi-Fi off and on with network retry enabled | Check the journal and the screen after connectivity returns |
| Enable web control, sign in, save a new name, then reload | New name persists after signing back in |
| Change port, verify the new URL, disable web control | Old address stops responding, automation still works |
| Restore the stock launcher with the controller disabled | HOME returns to the previous launcher |

For the widget, verify operator permissions with a test account, read a single screen, then try an offline device. For the HTTPS panel, verify the certificate fingerprint on both ends before pairing. Do not send live credentials with a test report.

## Диагностика

| Журнал | Что проверить |
| --- | --- |
| WAIT_NETWORK | Получен ли локальный адрес на Ethernet или Wi-Fi |
| WAIT_SCREEN | Действительно ли проснулась приставка |
| WAIT_OVERLAY_OR_HOME | Выбор HOME и разрешения прошивки |
| VLC_NOT_INSTALLED_OR_DISABLED | Установлен ли и включён VLC for Android |
| VLC_LAUNCH_REQUEST | Видна ли картинка и открывается ли адрес в самом VLC |

При отчёте об ошибке укажите модель, версию Android, событие и режим HOME. Скрывайте адреса, PIN, токены и идентификаторы устройств.

## Проверка с пульта

1. [Скачай тестовый комплект](WORKFLOW.md) для нужной ветки и запиши номер запуска и Git из BUILD.txt. Используй запасное устройство. Убедись, что штатный лаунчер доступен.
2. Проверь поток в VLC, затем запусти его из AquaTV вручную. Убедись, что картинка движется. Для браузера проверь загрузку нужной страницы.
3. Включи автозапуск, сохрани настройки и полностью перезагрузи устройство. Отдельно повтори сон и пробуждение три раза. Для каждого события ожидается один запуск после заданной задержки.
4. Проверь возврат сети при включённых повторах. Сопоставь экран и журнал. Отключи контроллер и [верни штатный HOME](SETUP.md).
5. Для виджета проверь права оператора, чтение состояния и недоступный экран. Для отдельной панели сверь отпечаток HTTPS перед сопряжением. Отмечай пропущенные сценарии.

### Короткий отчёт для PR

- Номер запуска Actions, Git из BUILD.txt
- Модель, версия Android, режим HOME, подключение по кабелю или Wi-Fi
- Ручной запуск, загрузка, пробуждения из трёх, восстановление сети
- Что видно на экране, событие в журнале без адресов и идентификаторов
- Виджет и панель, оставшиеся вопросы

### Проверка упаковки на компьютере

Из корня чистой рабочей копии после сборки debug запусти `python3 scripts/package-debug.py` с Python 3.10+ и Git. Каталог `build/mobile` должен быть пустым или отсутствовать. Сохрани предыдущий комплект отдельно. В каталоге результата выполни `sha256sum -c SHA256SUMS.txt` в Git Bash. Распакуй оба ZIP, проверь наличие примера настроек виджета и отсутствие рабочих конфигураций, баз и ключей.
