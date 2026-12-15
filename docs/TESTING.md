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
