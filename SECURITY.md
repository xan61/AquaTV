# Security policy · Безопасность

**Never include PINs, session tokens, device identifiers, private addresses or full stream URLs in public issues.** Use Security → Report a vulnerability on GitHub if available. If there is no private reporting option, request a private contact without disclosing details.

- Leave direct web access off unless needed. HTTP exposes the PIN, session and configuration to anyone who can read traffic. Restrict connectivity to authorized hosts on an isolated LAN. Do not forward the port to the internet.
- A Zabbix operator with screen access can change playback and see configured URLs. The connection from the frontend to the device still uses HTTP. Keep the PIN file outside the web root.
- The separate HTTPS panel stores sensitive data. Compare the certificate fingerprint before pairing and secure the database and backups. Treat the management server as trusted.
- Keep signing keys outside the repository. A debug APK is for a test device. Build and sign releases with an owner-controlled key.

Для конфиденциального сообщения используйте Security → Report a vulnerability. Если такой кнопки нет, запросите закрытый канал связи без публикации деталей. Не прикладывайте к задачам настоящие URL, PIN, токены, фото с адресами устройств, журналы без очистки и резервные копии.
