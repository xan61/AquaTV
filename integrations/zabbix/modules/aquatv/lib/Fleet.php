<?php
namespace Modules\AquaTV;

use CWebUser;
use RuntimeException;

final class Fleet {
    public const ACTION = 'widget.aquatv.command';

    public static function permitted(): array {
        if (!CWebUser::isLoggedIn() || CWebUser::isGuest()) {
            return [];
        }
        $file = getenv('AQUATV_CONFIG') ?: '/etc/zabbix/aquatv.json';
        $raw = @file_get_contents($file, false, null, 0, 262145);
        if ($raw === false || strlen($raw) > 262144) {
            throw new RuntimeException('Нет доступа к конфигурации AquaTV. Проверьте путь и права PHP.');
        }
        $cfg = json_decode($raw, true, 12);
        if (!is_array($cfg['screens'] ?? null)) {
            throw new RuntimeException('Проверьте JSON и список screens в конфигурации AquaTV.');
        }

        $admin = CWebUser::getType() == USER_TYPE_SUPER_ADMIN;
        $uid = (string) CWebUser::$data['userid'];
        $devices = $seen = [];
        foreach ($cfg['screens'] as $i => $device) {
            $id = $device['id'] ?? null;
            $ip = $device['ip'] ?? null;
            $port = $device['port'] ?? 8088;
            $operators = $device['operators'] ?? [];
            if (!is_string($id) || !preg_match('/^[a-z][a-z0-9_-]{0,39}$/D', $id)
                    || isset($seen[$id]) || !is_string($device['label'] ?? null)
                    || trim($device['label']) === '' || strlen($device['label']) > 256
                    || !is_string($ip) || !filter_var($ip, FILTER_VALIDATE_IP, FILTER_FLAG_IPV4)
                    || !preg_match('/^(10[.]|192[.]168[.]|172[.](1[6-9]|2[0-9]|3[01])[.]|127[.]0[.]0[.]1$)/D', $ip)
                    || !is_int($port) || $port < 1024 || $port > 65535
                    || !is_string($device['pin'] ?? null) || !preg_match('/^[0-9]{6}$/D', $device['pin'])
                    || !is_array($operators)) {
                throw new RuntimeException('Проверьте запись экрана №'.(count($seen)+1).' в aquatv.json, включая PIN и порт.');
            }
            $seen[$id] = true;
            foreach ($operators as $user) {
                if (!is_string($user) || !preg_match('/^[1-9][0-9]*$/D', $user)) {
                    throw new RuntimeException('Укажите идентификаторы операторов строками в aquatv.json.');
                }
            }
            if ($admin || in_array($uid, $operators, true)) {
                $devices[$id] = ['id'=>$id, 'label'=>$device['label'], 'ip'=>$ip, 'port'=>$port, 'pin'=>$device['pin']];
            }
        }
        return $devices;
    }
}
