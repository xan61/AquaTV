<?php
declare(strict_types=1);
// AquaTV 0.2.5 PHP | php aquatv.php init IPv4:port /path/to/leaf.crt https://zabbix.example.org
ini_set('display_errors','0');
umask(0077);
$dir=getenv('AQUATV_DATA') ?: '/var/lib/aquatv';
$path=$dir.'/tv.db';
function check($ok,string $error='Проверьте параметры запроса'):void {
    if (!$ok) throw new InvalidArgumentException($error);
}
function enc($v):string {return json_encode($v,JSON_UNESCAPED_UNICODE|JSON_INVALID_UTF8_SUBSTITUTE|JSON_THROW_ON_ERROR);}
function decode(string $s):array {
    $d=json_decode($s,true,32);
    check(is_array($d));
    return $d;
}
function token():string {return bin2hex(random_bytes(24));}
function digest(string $s):string {return hash('sha256',$s);}
function sql(string $q,array $args=[]):PDOStatement {
    global $db;
    $st=$db->prepare($q);
    $st->execute($args);
    return $st;
}
function dbOpen(string $path):PDO {
    $db=new PDO('sqlite:'.$path,null,null,[PDO::ATTR_ERRMODE=>PDO::ERRMODE_EXCEPTION]);
    $db->exec('PRAGMA busy_timeout=5000');
    return $db;
}
function setting(string $key):string {
    $v=sql('SELECT val FROM aqua_settings WHERE k=?',[$key])->fetchColumn();
    if($v===false) throw new RuntimeException('Init required');
    return $v;
}
if(PHP_SAPI==='cli'){
    if(in_array($argv[1]??'help',['help','--help'],true)){
        echo <<<'GUIDE'
AquaTV • PHP-панель для Zabbix • для AquaTV 0.2.7

Один файл приложения. При работе создаётся отдельная SQLite-база. Нужны 64-битный PHP 8.1+
с PDO SQLite и OpenSSL, HTTPS, веб-сервер с маршрутизацией. База Zabbix не используется.
Подключение через виджет URL. У AquaTV свой пароль, роли Zabbix сюда не переносятся.

1. Пример Debian 13 + Nginx
Используйте выделенный HTTPS-порт или отдельный виртуальный хост, доступный браузеру и ТВ.
В примерах замените 10.77.0.10 на IP сервера, https://zabbix.example.org на полный
origin интерфейса Zabbix, включая нестандартный порт, без /zabbix и без завершающего пути.
Сертификат API должен содержать IP в subjectAltName и соответствовать тому, что реально
отдаёт сервер по этому IP. При переносе желательно оставить прежний сертификат, IP и порт.
Ограничьте доступ по сети администраторами и устройствами AquaTV. Не публикуйте в интернет.

Проверьте, что php-cli и PHP-FPM используют совместимые версии и оба видят pdo_sqlite.
Выполните из каталога с распакованным файлом, заменив пути под свою установку.

  sudo install -d -m 755 /srv/aquatv
  sudo install -m 644 aquatv.php /srv/aquatv/aquatv.php
  sudo install -d -o www-data -g www-data -m 700 /var/lib/aquatv

Если нет сертификата, для отдельного тестового хоста можно создать его так.
Не перезаписывайте имеющиеся ключи. Для iframe браузер должен доверять сертификату.
Предпочтительно использовать действующий сертификат внутреннего УЦ, доверенного клиентам.

  sudo install -d -m 755 /etc/aquatv
  sudo openssl req -x509 -newkey rsa:3072 -nodes -days 365 -subj '/CN=AquaTV' \
    -addext 'subjectAltName=IP:10.77.0.10' -keyout /etc/aquatv/server.key -out /etc/aquatv/server.crt
  sudo chmod 600 /etc/aquatv/server.key

Инициализация. Передаётся только публичный PEM-сертификат. Сохраните выданный пароль.

  sudo -u www-data php /srv/aquatv/aquatv.php init 10.77.0.10:8443 /etc/aquatv/server.crt https://zabbix.example.org

Повторный init меняет адрес, разрешённый origin и отпечаток, сбрасывает сессии и коды.
Для выдачи нового пароля и завершения всех сессий используйте
  sudo -u www-data php /srv/aquatv/aquatv.php password

2. Выберите один вариант веб-сервера. Не меняйте глобальную конфигурацию Zabbix.
Пример отдельного server для Nginx. Уточните сокет командой ls /run/php/.
Клиент использует /pair и /sync в корне. Нужна внутренняя маршрутизация,
не HTTP-перенаправление. Правила ниже обрабатывают ровно три пути.

server {
    listen 10.77.0.10:8443 ssl;
    server_name 10.77.0.10;
    root /srv/aquatv;
    ssl_certificate /etc/aquatv/server.crt;
    ssl_certificate_key /etc/aquatv/server.key;
    client_max_body_size 64k;
    location ~ ^/(aquatv[.]php|pair|sync)$ {
        include fastcgi_params;
        fastcgi_param SCRIPT_FILENAME /srv/aquatv/aquatv.php;
        fastcgi_param HTTPS on;
        fastcgi_param HTTP_AUTHORIZATION $http_authorization;
        fastcgi_pass unix:/run/php/php8.4-fpm.sock;
    }
    location / { return 404; }
}

Убедитесь, что fastcgi_params передаёт REQUEST_URI как $request_uri. Проверьте конфигурацию
командой sudo nginx -t и только после успеха перезагрузите конфигурацию Nginx.
На Apache 2.4 с уже настроенным PHP, SSL и mod_rewrite альтернативный пример ниже.
Listen добавляется один раз, если этот адрес и порт ещё не объявлены.

Listen 10.77.0.10:8443
<VirtualHost 10.77.0.10:8443>
    ServerName 10.77.0.10
    DocumentRoot /srv/aquatv
    SSLEngine on
    SSLCertificateFile /etc/aquatv/server.crt
    SSLCertificateKeyFile /etc/aquatv/server.key
    <Directory /srv/aquatv>
        Options -Indexes
        Require all granted
        CGIPassAuth On
        RewriteEngine On
        RewriteRule ^(pair|sync)$ aquatv.php?api=$1 [END]
    </Directory>
</VirtualHost>

Проверьте sudo apachectl configtest перед reload. При reverse proxy HTTPS должен быть
подтверждён сервером, а Authorization и исходные URI сохранены. Не доверяйте произвольному
X-Forwarded-Proto от клиентов. Убедитесь, что PHP исполняется и исходный текст не отдаётся.

3. Подключение дашборда
Откройте https://10.77.0.10:8443/aquatv.php напрямую. Проверьте сертификат и вход.
В Zabbix откройте нужный дашборд → Редактировать → Добавить виджет → URL.
Укажите этот же полный HTTPS-адрес. Отключите периодическую перезагрузку виджета,
если доступно. Внутреннее обновление данных каждые 5 с. Сохраните дашборд.
Используйте достаточно высокий виджет. Сеанс хранится в памяти вкладки до 8 ч,
полная перезагрузка требует повторного входа. Для iframe нужны разрешения на выполнение
JavaScript и сохранение origin (allow-scripts и allow-same-origin), а также разрешение
на загрузку этого origin в CSP Zabbix. При строгих ограничениях используйте отдельную
вкладку. Не отключайте защиту iframe глобально. Для панели не должен добавляться
конфликтующий X-Frame-Options или CSP. Разрешённый родитель задаётся через init.

4. Телевизоры
В панели нажмите «Подключить ТВ». В настройках AquaTV откройте «Центральная панель»,
введите IP:порт и код из 10 цифр в течение 5 минут. Сверьте обе части отпечатка на ТВ.
Смена сертификата требует новой привязки. Адрес приставки и адрес видеопотока менять
не нужно. Сохранение без запуска ждёт связи до суток, остальные команды — до 60 секунд.
Связь с экраном означает недавний опрос. VLC не подтверждает наличие видеокадров.
Проверьте сначала одно устройство и сохраните старую конфигурацию до проверки.
Локальная работа приложения при недоступности сервера сохраняется.

5. Перенос с Python 0.2.3 (только если панель уже запускалась)
Остановите прежний сервер. Сохраните резервную копию всего data. До первого init
перенесите согласованную копию tv.db в пустой /var/lib/aquatv, задайте владельца
www-data и права 600. Не заменяйте существующую базу. Сохраните прежний сертификат,
ключ, IP и порт для HTTPS. Два сервера одновременно с одной базой не запускайте.
init сохраняет таблицу tv, создаёт свои служебные таблицы и новый пароль.
В базе хранятся полные URL, включая возможные пароли потоков, и журнал. Защищайте
каталог и резервные копии. Закрытый ключ TLS не должен находиться в веб-каталоге.

GUIDE;
        exit(0);
    }
    try{
        $cmd=$argv[1]??'';
        check(in_array($cmd,['init','password'],true),'php aquatv.php init IPv4:port /path/server.crt https://zabbix.example.org | password');
        check(is_dir($dir)&&is_writable($dir),'Создайте каталог данных с правами записи: '.$dir);
        if($cmd==='init'){
            $host=$argv[2]??'';
            $parent=rtrim($argv[4]??'','/');
            $ip=explode(':',$host);
            check(count($ip)===2&&filter_var($ip[0],FILTER_VALIDATE_IP,FILTER_FLAG_IPV4)&&preg_match('/^[1-9][0-9]{0,4}$/D',$ip[1])&&(int)$ip[1]<=65535,'Нужен IPv4:порт');
            check(preg_match('~^https://[a-zA-Z0-9.-]+(:[0-9]{1,5})?$~D',$parent),'Укажите HTTPS origin Zabbix без пути');
            $pem=@file_get_contents($argv[3]??'');
            check($pem&&strpos($pem,'PRIVATE KEY')===false,'Нужен публичный сертификат PEM');
            $fp=openssl_x509_fingerprint($pem,'sha256');
            check($fp&&preg_match('/(?:^|,\s*)IP Address:'.preg_quote($ip[0],'/').'(?:,|$)/',openssl_x509_parse($pem)['extensions']['subjectAltName']??''),'В SAN сертификата отсутствует IP приставочного API');
        }else check(is_file($path),'Сначала выполните init');
        $db=dbOpen($path);
        $db->beginTransaction();
        $db->exec('CREATE TABLE IF NOT EXISTS tv(id TEXT PRIMARY KEY,keyhash TEXT UNIQUE,body TEXT);
          CREATE TABLE IF NOT EXISTS aqua_settings(k TEXT PRIMARY KEY,val TEXT);
          CREATE TABLE IF NOT EXISTS aqua_keys(kind TEXT,hash TEXT PRIMARY KEY,expires INTEGER);
          CREATE TABLE IF NOT EXISTS aqua_limits(k TEXT PRIMARY KEY,n INTEGER,expires INTEGER)');
        if($cmd==='init'){
            foreach(['host'=>$host,'fp'=>strtoupper($fp),'parent'=>$parent] as $k=>$v)
                sql('INSERT OR REPLACE INTO aqua_settings VALUES (?,?)',[$k,$v]);
            echo "API $host   SHA256 ".strtoupper($fp)."\nZabbix $parent\n";
        }
        if($cmd==='password'||!sql("SELECT 1 FROM aqua_settings WHERE k='admin'")->fetchColumn()){
            $pw=bin2hex(random_bytes(16));
            sql("INSERT OR REPLACE INTO aqua_settings VALUES ('admin',?)",[password_hash($pw,PASSWORD_DEFAULT)]);
        }
        $db->exec('DELETE FROM aqua_keys');
        $db->commit();
        if(isset($pw))echo "AquaTV admin password: $pw\n";
        exit(0);
    }catch(Throwable $e){fwrite(STDERR,$e->getMessage()."\n");exit(1);}
}
function cfg($d,bool $strict):array {
    check(is_array($d));
    $r=[];
    foreach(['enabled','boot','wake','retryNetwork'] as $k){
        check(is_bool($d[$k]??null));$r[$k]=$d[$k];
    }
    foreach(['bootDelay','wakeDelay'] as $k){
        check(is_int($d[$k]??null)&&$d[$k]>=0&&$d[$k]<=120,'Задержка от 0 до 120 с');$r[$k]=$d[$k];
    }
    $name=$d['name']??null;$url=$d['url']??null;
    check(is_string($name)&&is_string($url)&&strlen($url)<=16384&&strlen($name)<=16384);
    if($strict){
        check(trim($name)!==''&&preg_match('/^[^\x00-\x1f]{1,80}$/uD',$name),'Проверьте название');
        $mode=$d['mode']??'vlc';
        $page=$d['pageUrl']??'';
        check(in_array($mode,['browser','vlc'],true));
        check(is_string($page));
        if($page!==''||$mode==='browser')pageUrl($page);
        if($url!==''||$mode==='vlc')streamUrl($url);
    }
    if(array_key_exists('mode',$d)){
        check(in_array($d['mode'],['browser','vlc'],true)&&is_string($d['pageUrl']??null)&&strlen($d['pageUrl'])<=16384);
        $r+=['mode'=>$d['mode'],'pageUrl'=>$d['pageUrl']];
    }
    return $r+['url'=>$url,'name'=>$name];
}
function pageUrl(string $url):void {
    $parts=parse_url($url);
    check(strlen($url)<=4096&&!empty($parts['host'])&&in_array(strtolower($parts['scheme']??''),['http','https'],true)
         &&($parts['port']??1)>0&&!preg_match('/[[:space:][:cntrl:]]/',$url),'Нужен HTTP(S) URL страницы');
}
function streamUrl(string $url):void {
    $a=parse_url($url);
        $scheme=strtolower($a['scheme']??'');
        check(!empty($a['host'])&&in_array($scheme,['udp','rtp','rtsp','rtsps','https','http'],true)
            &&!isset($a['fragment'])&&!preg_match('/[\x00-\x20]/',$url)&&($a['port']??1)>0&&preg_match('/^.{1,4096}$/uD',$url),'Проверьте URL потока');
        if(in_array($scheme,['udp','rtp'],true))
            check(isset($a['port'])&&empty($a['path'])&&($a['user']??'')===''&&!isset($a['pass']),'Для UDP/RTP укажите адрес и порт');
}
function storeTV(array $r):void {sql('UPDATE tv SET body=? WHERE id=?',[enc($r),$r['id']]);}
function grantKey(string $kind,string $key,int $ttl):void {
    sql('INSERT INTO aqua_keys VALUES (?,?,?)',[$kind,digest($kind.':'.$key),time()+$ttl]);
}
function allowed(string $kind,string $key):bool {
    return (bool)sql('SELECT 1 FROM aqua_keys WHERE kind=? AND hash=? AND expires>?',[$kind,digest($kind.':'.$key),time()])->fetchColumn();
}
function route(string $op,array $d,string $key,string $ip):?array {
    $now=time();
    if($op==='login'||$op==='pair'){
        sql('DELETE FROM aqua_limits WHERE expires<=?',[$now]);
        sql('DELETE FROM aqua_keys WHERE expires<=?',[$now]);
        $bucket=$op.':'.$ip;
        $n=(int)sql('SELECT n FROM aqua_limits WHERE k=?',[$bucket])->fetchColumn();
        if($n>=8)return ['error'=>'Лимит попыток. Подождите 5 минут'];
        $ok=$op==='login'
            ? is_string($d['password']??null)&&strlen($d['password'])<=128&&password_verify($d['password'],setting('admin'))
            : is_string($d['code']??null)&&allowed('code',$d['code']);
        if(!$ok){
            sql('INSERT INTO aqua_limits VALUES (?,1,?) ON CONFLICT(k) DO UPDATE SET n=n+1',[$bucket,$now+300]);
            return ['error'=>$op==='login'?'Неверный пароль':'Код неверен или истёк'];
        }
        sql('DELETE FROM aqua_limits WHERE k=?',[$bucket]);
        $secret=token();
        if($op==='login'){
            grantKey('admin',$secret,28800);
            return ['session'=>$secret];
        }
        check(is_int($d['revision']??null));
        $r=['id'=>bin2hex(random_bytes(8)),'cfg'=>cfg($d['cfg']??null,false),'revision'=>$d['revision'],
            'pending'=>null,'result'=>'Подключено','ip'=>$ip,'seen'=>$now,'info'=>[]];
        sql('DELETE FROM aqua_keys WHERE hash=?',[digest('code:'.$d['code'])]);
        sql('INSERT INTO tv(id,keyhash,body) VALUES (?,?,?)',[$r['id'],digest($secret),enc($r)]);
        return ['token'=>$secret];
    }
    if($op==='sync'){
        $body=sql('SELECT body FROM tv WHERE keyhash=?',[digest($key)])->fetchColumn();
        if(!$body)return null;
        $r=decode($body);
        check(is_int($d['revision']??null)&&is_array($d['info']??null));
        $r['cfg']=cfg($d['cfg']??null,false);
        $r['revision']=$d['revision'];$r['ip']=$ip;$r['seen']=$now;
        $r['info']=[];
        foreach(['model','sdk','version','home','state','vlc','awake','bootId','log'] as $k){
            $v=$d['info'][$k]??'';
            check(is_scalar($v));
            $r['info'][$k]=is_bool($v)?($v?'True':'False'):substr((string)$v,$k==='log'?-12000:0,$k==='log'?12000:240);
        }
        $p=$r['pending'];
        if($p){
            if(($d['ack']??'')===$p['id']){
                $r['pending']=null;
                $r['result']=is_string($d['result']??null)?substr($d['result'],0,480):'Получено';
            }elseif($now>=$p['expires']||$p['base']!==$r['revision']){
                $r['pending']=null;
                $r['result']=$now>=$p['expires']?'Срок команды истёк':'Изменено на ТВ. Проверьте настройки';
            }
        }
        storeTV($r);
        return ['command'=>$r['pending']];
    }
    if(!allowed('admin',$key))return null;
    if($op==='logout'){
        sql('DELETE FROM aqua_keys WHERE hash=?',[digest('admin:'.$key)]);
        return [];
    }
    if($op==='code'){
        $code=str_pad((string)random_int(0,9999999999),10,'0',STR_PAD_LEFT);
        grantKey('code',$code,300);
        return ['code'=>$code,'host'=>setting('host'),'fp'=>setting('fp')];
    }
    if($op==='list'){
        $rows=[];
        foreach(sql('SELECT body FROM tv ORDER BY rowid')->fetchAll(PDO::FETCH_COLUMN) as $body){
            $r=decode($body);
            if($r['pending']&&$now>=$r['pending']['expires']){
                $r['pending']=null;$r['result']='Нет подтверждения за отведённое время';storeTV($r);
            }
            $rows[]=$r;
        }
        return ['devices'=>$rows,'now'=>$now];
    }
    check(is_string($d['id']??null));
    $body=sql('SELECT body FROM tv WHERE id=?',[$d['id']])->fetchColumn();
    check($body!==false,'Устройство не найдено');
    if($op==='revoke'){sql('DELETE FROM tv WHERE id=?',[$d['id']]);return [];}
    $r=decode($body);$action=$d['action']??'';
    check($op==='send'&&in_array($action,['save','play','apply','cancel','testBrowser','testVlc'],true));
    check(!$r['pending'],'Дождитесь ответа на предыдущую команду');
    check(($d['base']??null)===$r['revision'],'Изменено на ТВ. Обновите настройки');
    check($action==='save'||$now-$r['seen']<45,'Устройство не на связи');
    $r['pending']=['id'=>token(),'base'=>$d['base'],'action'=>$action,
        'cfg'=>in_array($action,['save','apply'],true)?cfg($d['cfg']??null,true):null,
        'expires'=>$now+($action==='save'?86400:60)];
    if($action==='testBrowser'||$action==='testVlc'){
        check(isset($r['cfg']['mode']),'Для теста нужна AquaTV 0.2.5');
        $url=$d['testUrl']??null;
        check(is_string($url));
        if($action==='testBrowser')pageUrl($url);else streamUrl($url);
        $r['pending']['testUrl']=$url;
    }
    if(!isset($r['cfg']['mode'])&&($d['cfg']['mode']??'vlc')==='browser')check(false,'Требуется AquaTV 0.2.5');
    $r['result']='Ожидание подтверждения';storeTV($r);
    return [];
}
function answer(int $status,array $payload):void {
    http_response_code($status);
    header('Content-Type: application/json; charset=utf-8');
    echo enc($payload);exit;
}
header('Cache-Control: no-store');
header('X-Content-Type-Options: nosniff');
header('Referrer-Policy: no-referrer');
if(!in_array(strtolower($_SERVER['HTTPS']??''),['on','1'],true))answer(403,['error'=>'Требуется HTTPS']);
try{
    if(!is_file($path))throw new RuntimeException('init');
    $db=dbOpen($path);
    $method=$_SERVER['REQUEST_METHOD'];
    if($method==='POST'){
        check(strtolower(trim(explode(';',$_SERVER['CONTENT_TYPE']??'')[0]))==='application/json');
        $raw=file_get_contents('php://input',false,null,0,65537);
        check(strlen($raw)<=65536);
        $data=decode($raw);
        $pathOnly=parse_url($_SERVER['REQUEST_URI'],PHP_URL_PATH);
        $op=in_array($pathOnly,['/pair','/sync'],true)?substr($pathOnly,1):($_GET['api']??'');
        check(is_string($op));
        $auth=$_SERVER['HTTP_AUTHORIZATION']??$_SERVER['REDIRECT_HTTP_AUTHORIZATION']??'';
        $key=preg_match('/^Bearer ([a-f0-9]{48})$/D',$auth,$m)?$m[1]:'';
        $db->exec('BEGIN IMMEDIATE');
        $out=route($op,$data,$key,$_SERVER['REMOTE_ADDR']??'');
        $db->exec('COMMIT');
        if($out===null)answer(401,['error'=>'Требуется вход']);
        answer(isset($out['error'])?400:200,$out);
    }
    if($method!=='GET')answer(405,[]);
    $nonce=base64_encode(random_bytes(18));
    $parent=setting('parent');
    header("Content-Security-Policy: default-src 'none'; script-src 'nonce-$nonce'; style-src 'nonce-$nonce'; connect-src 'self'; frame-ancestors 'self' $parent; base-uri 'none'; form-action 'none'");
    header('Content-Type: text/html; charset=utf-8');
}catch(InvalidArgumentException $e){answer(400,['error'=>$e->getMessage()]);}
catch(Throwable $e){answer(503,['error'=>'Проверьте инициализацию AquaTV, PHP и доступ к SQLite']);}
?>
<!doctype html><html lang="ru"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>AquaTV · Управление экранами</title><style nonce="<?= $nonce ?>">*{box-sizing:border-box}body{margin:0;background:#f0f5f7;color:#102e41;font:16px/1.5 system-ui,sans-serif}header,.row,#facts{display:flex;align-items:center;gap:12px;flex-wrap:wrap}header{background:#102e41;color:white;padding:15px max(5%,(100% - 1120px)/2)}header b{font-size:23px;letter-spacing:-.7px}i{color:#4be4c5;font-style:normal}header span{opacity:.68}header button,#add{margin-left:auto}main{width:min(1120px,92%);margin:24px auto}h1,h2,h3{letter-spacing:-.035em;line-height:1.2;margin:14px 0}h3{margin-top:24px}h2{overflow-wrap:anywhere}p,small,#counts{color:#526a79;font-size:14px}small{font-weight:650;letter-spacing:.05em}.grid{display:grid;grid-template-columns:30% minmax(0,1fr);gap:22px;margin-top:18px;align-items:start}.card,dialog{background:white;border:1px solid #d6e0e5;border-radius:18px;padding:24px;margin-bottom:16px;box-shadow:0 6px 20px #102e4106}#login,dialog{width:min(420px,94%);margin:10vh auto}dialog::backdrop{background:#092537aa}strong{display:block;font:600 24px/1.7 monospace;margin-bottom:12px}button,input,select{font:inherit;border:1px solid #c9d8df;color:inherit;background:white;border-radius:10px;padding:10px 14px;max-width:100%}button,select,summary{cursor:pointer}button{font-weight:600;font-size:14px;color:#16405b}button:hover{border-color:#008476}button:disabled{opacity:.52;cursor:default}.primary{background:#006c61;color:white;border-color:#006c61}.primary:hover{background:#00574c}label{display:block;margin:14px 0;font-weight:550;font-size:14px}input:not([type=checkbox]){width:100%;margin-top:5px;font-size:16px;font-weight:400}input[type=checkbox]{width:19px;height:19px;margin:0 9px 0 0;vertical-align:middle;accent-color:#007666}.two{display:grid;grid-template-columns:1fr 1fr;gap:16px}
#list button{width:100%;display:block;text-align:left;margin-top:10px;padding:15px;overflow-wrap:anywhere}#list small{display:block;margin-top:6px;letter-spacing:0;font-weight:400}#list .selected{background:#dcf6ef;border-color:#008574}#facts span,#online{background:#eef4f7;border-radius:8px;padding:5px 9px;font-size:13px;font-weight:600}#online.live{background:#dcf6ef;color:#006359}#result{color:#006359;border-bottom:1px solid #dee8ed;padding-bottom:14px}#notice{background:#fff0d6;padding:14px;border-radius:10px;position:sticky;top:8px;z-index:2}pre{white-space:pre-wrap;overflow-wrap:anywhere;background:#102e41;color:#def5f4;padding:12px;border-radius:10px;font-size:13px}.danger{color:#ae3243;margin-top:24px}#diff{color:#935100}article{min-width:0}@media(max-width:740px){.grid{grid-template-columns:minmax(0,1fr)}.card{padding:16px}#list{max-height:210px;overflow:auto}#add{margin-left:0}h1{font-size:26px}header{gap:7px}.row{gap:8px}#counts{font-size:13px}}

#confirm{margin:auto}dialog{max-height:90vh;overflow:auto}#login{margin:5vh auto}header{padding:9px 4%}main{margin:12px auto}h1{font-size:26px}#list{overflow:auto;max-height:68vh}@media(max-width:740px){#list{max-height:165px}.card{padding:12px}}</style></head>
<body><header><b><i>▶</i> AquaTV</b><span>Центральная панель</span><button hidden id="exit">Выйти</button></header>
<main><div id="notice" role="status" hidden></div>
<form id="login" class="card"><small>ПАНЕЛЬ УПРАВЛЕНИЯ</small><h1>Вход в AquaTV</h1><label>Пароль администратора<input type="password" id="password" autocomplete="current-password" required></label><button class="primary">Войти</button></form>
<section id="console" hidden>
<div class="row"><h1>Экраны</h1><span id="counts"></span><button class="primary" id="add">＋ Подключить ТВ</button></div>
<div class="grid"><aside><input type="search" id="search" placeholder="Найти по имени или IP" aria-label="Поиск"><div id="list"></div></aside>
<div id="empty" class="card"><h2>Подключите первый экран</h2>Получите код кнопкой «Подключить ТВ», затем откройте «Веб-панель» в настройках AquaTV на приставке.</div>
<article id="detail" hidden><div class="card">
<div class="row"><h2 id="title"></h2><span id="online"></span></div><p id="model"></p><div id="facts"></div><p id="result" aria-live="polite"></p>
<form id="settings"><label>Название экрана<input id="name" maxlength="80" required></label>
<label>Адрес потока<input type="password" autocomplete="off" id="url" maxlength="4096" placeholder="rtsp://… или udp://@…"></label>
<div class="row"><button id="reveal" type="button">Показать URL</button><select id="channel" aria-label="Примеры UDP"><option value="">Примеры UDP</option></select></div>
<label>Страница для браузера<input id="pageUrl" type="url" maxlength="4096" placeholder="https://…"></label>
<div class="row"><button id="testVlc" type="button">Тест VLC с указанным потоком</button><button id="testBrowser" type="button">Тест браузера с указанной страницей</button></div>
<h3>Автозапуск</h3><label>При включении и после сна <select id="mode"><option value="vlc">VLC · поток</option><option value="browser">Браузер · страница</option></select></label>
<label><input id="enabled" type="checkbox">Контроллер автозапуска</label>
<label><input id="boot" type="checkbox">После включения</label>
<label><input id="wake" type="checkbox">После сна</label>
<label><input id="retryNetwork" type="checkbox">Повторить запуск при возврате сети</label>
<div class="two"><label>Загрузка, с<input type="number" id="bootDelay" min="0" max="120" required></label><label>Пробуждение, с<input type="number" id="wakeDelay" min="0" max="120" required></label></div>
<p id="diff"></p>
<div class="row"><button value="save" class="primary">Сохранить</button><button value="apply" id="apply">Сохранить и запустить</button><button id="reset" type="button">Сбросить правки</button></div>
</form></div>
<div class="card"><h3>Управление</h3><div class="row"><button id="play">Запустить выбранный режим</button><button id="cancel">Отменить отсчёт</button></div>
<p>Команда VLC не подтверждает наличие изображения. HOME и системные разрешения меняются на телевизоре.</p>
<details><summary>Последние события</summary><pre id="log"></pre></details>
<button id="revoke" class="danger">Отозвать доступ и удалить запись</button></div></article></div></section>
</main><dialog id="pair"><h2>Подключение ТВ</h2><p>Откройте «Веб-панель» на ТВ. Введите адрес сервера и код в течение 5 минут.</p>
<small>Адрес сервера</small><strong id="host"></strong><small>Одноразовый код</small><strong id="code"></strong><small>Начало и конец отпечатка SHA-256</small><pre id="fp"></pre><p>Подтвердите совпадение на ТВ. Его настройки и журнал будут переданы серверу.</p><button id="done" class="primary">Закрыть</button></dialog>
<dialog id="confirm"><p id="question"></p><button id="no">Назад</button> <button class="primary" id="yes">Подтвердить</button></dialog>
<script nonce="<?= $nonce ?>">'use strict';
const $=id=>document.getElementById(id);
const actions={testBrowser:'Тест браузера',testVlc:'Тест VLC',play:'Запуск VLC',apply:'Сохранение и запуск',save:'Сохранение',cancel:'Отмена отсчёта'};
let session='',rows=[],current='',base=-1,dirty=false,stamp=0,loading=false,busy=false;
const keys=['name','url','mode','pageUrl','enabled','boot','wake','retryNetwork','bootDelay','wakeDelay'];
for(const a of ['1:5000','2:5000']){
 const u='239.255.42.'+a;$('channel').add(new Option(u,'udp://@'+u));
}
function notice(s=''){$('notice').textContent=s;$('notice').hidden=!s;}
function ask(message){
 return new Promise(resolve=>{
  const dlg=$('confirm');$('question').textContent=message;
  dlg.returnValue='';dlg.onclose=()=>resolve(dlg.returnValue==='yes');
  $('yes').onclick=()=>dlg.close('yes');$('no').onclick=()=>dlg.close('no');dlg.showModal();
 });
}
async function api(url,data={}){
 const res=await fetch('?api='+url,{method:'POST',headers:{'Content-Type':'application/json','Authorization':'Bearer '+session},body:JSON.stringify(data)});
 if(res.status===401){location.reload();throw Error('Войдите снова');}
 const r=await res.json();if(!res.ok)throw Error(r.error||'Ошибка сервера');return r;
}
$('login').onsubmit=async e=>{
 e.preventDefault();
 try{session=(await api('login',{password:$('password').value})).session;$('password').value='';$('login').hidden=true;$('exit').hidden=false;$('console').hidden=false;notice();await load();}
 catch(e){notice(e.message);}
};
$('exit').onclick=async()=>{try{await api('logout');}finally{location.reload();}};
$('add').onclick=async()=>{
 try{let d=await api('code');$('code').textContent=d.code;$('host').textContent=d.host;$('fp').textContent=d.fp.slice(0,16)+' · '+d.fp.slice(-16);$('pair').showModal();}
 catch(e){notice(e.message);}
};
$('done').onclick=()=>$('pair').close();
const live=r=>stamp-r.seen<45;
function list(){
 $('counts').textContent=rows.filter(live).length+' из '+rows.length+' на связи';
 const q=$('search').value.toLowerCase();$('list').replaceChildren();
 for(const r of rows.filter(r=>(r.cfg.name+' '+r.ip).toLowerCase().includes(q))){
  let b=document.createElement('button'),s=document.createElement('small');
  b.textContent=r.cfg.name||'Без имени';s.textContent=(live(r)?'● На связи':'○ Нет связи')+' · '+r.ip;b.append(s);
  b.classList.toggle('selected',r.id===current);
  b.onclick=async()=>{if(dirty&&!await ask('Отменить несохранённые правки?'))return;current=r.id;dirty=false;base=-1;list();render();};
  $('list').append(b);
 }
}
function render(){
 let r=rows.find(x=>x.id===current);$('empty').hidden=!!r;$('detail').hidden=!r;if(!r)return;
 let i=r.info;
 $('title').textContent=r.cfg.name;$('online').textContent=live(r)?'На связи':'Нет связи';$('online').classList.toggle('live',live(r));
 $('model').textContent=[i.model,i.sdk&&'API '+i.sdk,i.version&&'AquaTV '+i.version,r.ip,'Связь '+new Date(r.seen*1000).toLocaleString('ru')].filter(Boolean).join(' · ');
 $('facts').replaceChildren();
 if(i.model)for(const text of [i.awake==='True'?'Активен':'Сон',i.home==='True'?'HOME AquaTV':'Другой HOME',i.vlc==='True'?'VLC установлен':'VLC не найден','Служба · '+i.state]){
  let s=document.createElement('span');s.textContent=text;$('facts').append(s);
 }
 const supportsBrowser=Object.prototype.hasOwnProperty.call(r.cfg,'mode');
 for(const k of ['mode','pageUrl'])$(k).disabled=!supportsBrowser;
 $('result').textContent=r.result+(r.pending?' · '+actions[r.pending.action]:'');
 $('log').textContent=(i.log||'').trim().split('\n').reverse().join('\n');
 if(!dirty&&base!==r.revision){
  for(const k of keys){let f=$(k);if(f.type==='checkbox')f.checked=r.cfg[k];else f.value=r.cfg[k]??(k==='mode'?'vlc':'');}
  base=r.revision;$('url').type='password';$('reveal').textContent='Показать URL';
 }
 $('diff').textContent=base!==r.revision?'На ТВ изменили настройки. Сбросьте правки, чтобы получить текущие значения.':dirty?'Есть несохранённые изменения':'';
 for(const b of document.querySelectorAll('button[value],#play,#cancel,#testVlc,#testBrowser'))b.disabled=busy||!!r.pending||base!==r.revision||(!live(r)&&b.value!=='save');
 if(!supportsBrowser){$('testVlc').disabled=true;$('testBrowser').disabled=true;}
}
async function load(){
 if(!session||loading)return;loading=true;
 try{const d=await api('list');rows=d.devices;stamp=d.now;
 if(!rows.some(r=>r.id===current)){current=rows[0]?.id||'';base=-1;dirty=false;}
 list();render();if($('notice').textContent==='Сервер недоступен')notice();}
 catch(e){notice('Сервер недоступен');}finally{loading=false;}
}
$('search').oninput=list;
$('settings').oninput=()=>{dirty=true;render();};
$('channel').onchange=()=>{if($('channel').value){$('url').value=$('channel').value;$('channel').value='';dirty=true;render();}};
$('reveal').onclick=()=>{let f=$('url');f.type=f.type==='password'?'text':'password';$('reveal').textContent=f.type==='password'?'Показать URL':'Скрыть URL';};
$('reset').onclick=()=>{dirty=false;base=-1;render();notice();};
async function send(action){
 if(busy)return;
 const cfg={};for(const k of keys){let f=$(k);cfg[k]=f.type==='checkbox'?f.checked:f.type==='number'?Number(f.value):f.value.trim();}
 busy=true;render();notice();
 try{
  await api('send',{id:current,base,action,cfg,testUrl:action==='testBrowser'?cfg.pageUrl:cfg.url});
  if(['save','apply'].includes(action))dirty=false;
  await load();
 }catch(e){notice(e.message);}finally{busy=false;render();}
}
$('settings').onsubmit=e=>{e.preventDefault();send(e.submitter?.value||'save');};
$('play').onclick=()=>send('play');$('cancel').onclick=()=>send('cancel');
$('revoke').onclick=async()=>{if(!await ask('Удалить запись и закрыть доступ этого ТВ? На телевизоре останется последняя конфигурация.'))return;try{await api('revoke',{id:current});await load();}catch(e){notice(e.message);}};
setInterval(load,5000);

for(const k of ['testVlc','testBrowser'])$(k).onclick=()=>send(k);
</script></body></html>
