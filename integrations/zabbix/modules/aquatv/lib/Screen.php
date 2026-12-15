<?php
namespace Modules\AquaTV;

use RuntimeException;

final class Screen {
    private string $origin;
    private string $pin;

    public function __construct(array $server) {
        $this->origin = 'http://'.$server['ip'].':'.$server['port'];
        $this->pin = $server['pin'];
    }

    private function request(string $op, $payload, string $token = ''): array {
        if (!extension_loaded('curl')) {
            throw new RuntimeException('Для PHP фронтенда нужен модуль curl.');
        }
        $headers = ['Content-Type: application/json', 'Origin: '.$this->origin, 'Expect:'];
        if ($token !== '') {
            $headers[] = 'Authorization: '.$token;
        }
        $data = '';
        $ch = curl_init($this->origin.'/'.$op);
        curl_setopt_array($ch, [
            CURLOPT_HTTP_VERSION => CURL_HTTP_VERSION_1_1,
            CURLOPT_FOLLOWLOCATION => false, CURLOPT_PROXY => '',
            CURLOPT_CONNECTTIMEOUT_MS => 1400, CURLOPT_TIMEOUT_MS => $op==='logout' ? 1500 : 6500,
            CURLOPT_HTTPHEADER => $headers,
            CURLOPT_WRITEFUNCTION => static function ($ch, $part) use (&$data) {
                if (strlen($data)+strlen($part)>131072) return 0;
                $data .= $part;
                return strlen($part);
            }
        ]);
        if ($op !== '') {
            $body = json_encode($payload, JSON_THROW_ON_ERROR | JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES);
            if (strlen($body)>32768) throw new RuntimeException('Уменьшите длину параметров.');
            curl_setopt($ch, CURLOPT_POSTFIELDS, $body);
        }
        if (curl_exec($ch) === false) {
            throw new RuntimeException('Нет ответа от ТВ. Проверьте адрес и порт. Перед повтором перечитайте состояние.');
        }
        $status = curl_getinfo($ch, CURLINFO_RESPONSE_CODE);
        if ($status===429) throw new RuntimeException('Вход временно заблокирован. Проверьте PIN и подождите 2 минуты.');
        if ($status===401) throw new RuntimeException('Вход отклонён. Проверьте PIN на сервере.');
        if ($status!==200) throw new RuntimeException('AquaTV вернула HTTP '.$status.'. Перечитайте состояние.');
        if ($op==='') {
            if (!str_contains($data,'AquaTV') || !str_contains($data,'id="login"')) {
                throw new RuntimeException('Порт отвечает, но страница AquaTV не распознана.');
            }
            return ['reachable'=>true];
        }
        $reply = json_decode($data,true,16);
        if (!is_array($reply)) throw new RuntimeException('Некорректный ответ устройства.');
        if (isset($reply['error'])) throw new RuntimeException(is_string($reply['error']) ? $reply['error'] : 'Ошибка AquaTV');
        return $reply;
    }

    private static function url($value, bool $browser): string {
        $scheme = $browser ? 'https?' : 'udp|rtp|rtsps?|https?';
        if (!is_string($value) || mb_strlen($value)>4096 || !preg_match('~^(?:'.$scheme.')://[^\s]+$~iD',$value)) {
            throw new RuntimeException($browser?'Введите полный адрес страницы HTTP или HTTPS.':'Проверьте адрес потока.');
        }
        return $value;
    }

    public static function payload(string $op, array $in): array {
        if (!in_array($op,['probe','state','play','cancel','save','apply','testVlc','testBrowser'],true)) {
            throw new RuntimeException('Команда не поддерживается.');
        }
        if ($op==='state' || $op==='probe') return [];
        if (!is_int($in['base'] ?? null) || $in['base']<0) throw new RuntimeException('Перечитайте настройки.');
        $data = ['base'=>$in['base']];
        if ($op==='testVlc' || $op==='testBrowser') {
            $data['testUrl']=self::url($in['testUrl'] ?? null,$op==='testBrowser');
        }
        if ($op==='save' || $op==='apply') {
            $c=$in['cfg'] ?? [];
            if (!is_array($c) || !is_string($c['name'] ?? null) || trim($c['name'])==='' || mb_strlen($c['name'])>80
                    || !in_array($c['mode'] ?? null,['browser','vlc'],true)) {
                throw new RuntimeException('Проверьте имя и режим.');
            }
            $cfg=['name'=>trim($c['name']),'mode'=>$c['mode']];
            foreach (['url'=>'vlc','pageUrl'=>'browser'] as $field=>$mode) {
                $v=$c[$field] ?? null;
                $cfg[$field]=$v==='' && $mode!==$c['mode'] ? '' : self::url($v,$mode==='browser');
            }
            foreach (['enabled','boot','wake','retryNetwork'] as $field) {
                if (!is_bool($c[$field] ?? null)) throw new RuntimeException('Проверьте параметры автозапуска.');
                $cfg[$field]=$c[$field];
            }
            foreach (['bootDelay','wakeDelay'] as $field) {
                if (!is_int($c[$field] ?? null) || $c[$field]<0 || $c[$field]>120) {
                    throw new RuntimeException('Задержка должна быть от 0 до 120 секунд.');
                }
                $cfg[$field]=$c[$field];
            }
            $data['cfg']=$cfg;
        }
        return $data;
    }

    public function run(string $op, array $input): array {
        $data=self::payload($op,$input);
        if ($op==='probe') return $this->request('',null);
        $token=$this->request('login',$this->pin)['token'] ?? null;
        if (!is_string($token) || !preg_match('/^Bearer [A-F0-9]{64}$/D',$token)) {
            throw new RuntimeException('AquaTV не подтвердила вход.');
        }
        try {
            $result=$this->request($op,(object)$data,$token);
            if (!is_array($result['cfg'] ?? null) || !is_int($result['revision'] ?? null)) {
                throw new RuntimeException('Не удалось получить состояние ТВ.');
            }
            return array_intersect_key($result,array_flip(['revision','cfg','home','vlc','state','model','log','result']));
        }
        finally {
            try { $this->request('logout',(object)[],$token); }
            catch (\Throwable $e) { /* Session expires on the TV. Never retry a command. */ }
        }
    }
}
