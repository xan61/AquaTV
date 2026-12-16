# Как устроен AquaTV Community

AquaTV открывает поток в установленном VLC или страницу в браузере по умолчанию после загрузки Android или пробуждения. Настройки доступны с пульта. Устройство может работать автономно. [Настройка и возврат HOME](docs/SETUP.md) · [Текущее состояние](docs/STATUS.md)

## Android

Исходники на Java находятся в [dev.aquatv.launcher](app/src/main/java/dev/aquatv/launcher). Версии пакета и SDK берём из [app/build.gradle](app/build.gradle).

| Задача | Где искать |
| --- | --- |
| Загрузка, разблокировка и перезапуск службы | BootReceiver, RecoveryJob, WakeService |
| HOME и видимость экрана | HomeActivity, HomeMode, Controller |
| Очередь событий, задержки и восстановление сети | Controller, LaunchPolicy, RecoveryTracker, NetworkState |
| Адрес потока, вызов внешнего приложения | StreamUrl, StartTarget, VlcLauncher, LaunchActivity |
| Пульт, настройки и диагностика | MainActivity, Config, DiagnosticsActivity, Journal |

Служба и HOME используют общую очередь запуска. При исправлениях проверяй дубли событий, ручную отмену и возврат штатного HOME. Прошивка может ограничивать фоновый запуск и доставку событий. Картинку и звук проверяют на устройстве.

## Два независимых способа удалённого управления

| Режим | Путь команды | Где искать реализацию |
| --- | --- | --- |
| Прямой веб-доступ | Браузер или PHP фронтенда Zabbix обращается к HTTP-серверу устройства | LocalWeb, LanServer, HttpCheck, [страница](app/src/main/assets/local.html), [виджет](integrations/zabbix/README.ru.md) |
| Центральная панель | Устройство связывается с отдельным HTTPS-сервером и сверяет отпечаток сертификата | Remote, PanelClient, [PHP и SQLite](integrations/panel/README.md) |

Прямой доступ выключен по умолчанию. HTTP передаёт PIN и адреса открытым текстом. Используй только изолированную сеть управления. Виджет работает самостоятельно, установка отдельной панели для него не требуется. Правила публикации примеров описаны в [SECURITY.md](SECURITY.md).

## Сборка

Gradle Wrapper и JDK 17 собирают приложение. [Проверки](.github/workflows/check.yml) используют временный debug-ключ. [Скрипт упаковки](scripts/package-debug.py) получает версию APK из метаданных Gradle, версию виджета из manifest.json. При добавлении файлов интеграций проверь список упаковки. Правила смены устройства описаны в [памятке](docs/WORKFLOW.md).
