# AquaTV widget 0.1.0 for Zabbix 7.4.7

[Подробная инструкция на русском](README.ru.md)

The Zabbix frontend contacts AquaTV directly over HTTP. Only enable this in an isolated management network. The standalone PHP panel is independent.

1. Enable direct web access on the TV. Check the displayed IP and port from the frontend host. PHP needs curl and mbstring.
2. Copy the entire `modules/aquatv` directory under the active Zabbix frontend's `modules` directory. Keep code read-only for the web process.
3. Copy `aquatv.example.json` to `/etc/zabbix/aquatv.json` outside the document root. Restrict it to the owner and frontend process (for example root and PHP group, mode 0640). Replace the sample address and PIN placeholder. Store the six digits as a string.
4. Set `operators` to permitted Zabbix user IDs as strings. An empty list restricts operations to super admins with module access. Screen operators can read stream URLs and change playback even on a read-only dashboard.
5. Scan the module directory in Administration → General → Modules, enable AquaTV and add it to a dashboard. Read a single device before issuing a test command. Test commands switch the live display.

The original widget was tested on a Zabbix 7.4.7 frontend with simulated device responses. Check permissions, connectivity and playback on your installation.
