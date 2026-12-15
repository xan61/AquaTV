# Standalone HTTPS panel · Отдельная панель

Use a dedicated HTTPS endpoint, 64-bit PHP 8.1+ with PDO SQLite and OpenSSL, and a private writable data directory outside the web root. The panel has its own authentication. It can be embedded in a Zabbix URL widget and does not use the [native widget](../zabbix/README.md).

From this directory, print the deployment guide in Russian with the following command. It does not initialize the service.

```sh
php aquatv.php help
```

Set up the HTTPS host, make the certificate match its IP, route the pairing and synchronization requests, then initialize the service. Compare the fingerprint on the device and server before confirming. The panel can receive full stream URLs, credentials and event data. Protect the database and backups. Direct web access on the TV can stay off.

Для управления через отдельный сервер откройте на ТВ «Центральная панель». Введите IP, порт и одноразовый код с сервера. Сверьте обе части отпечатка сертификата. При несовпадении отмените подключение. Повторный запуск init меняет параметры доступа и сбрасывает сеансы. Перед переносом сохраните базу и сертификаты в защищённом месте.
