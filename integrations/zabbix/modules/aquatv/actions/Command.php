<?php
namespace Modules\AquaTV\Actions;

use CController;
use CControllerResponseData;
use CWebUser;
use Modules\AquaTV\Fleet;
use Modules\AquaTV\Screen;

require_once __DIR__.'/../lib/Fleet.php';
require_once __DIR__.'/../lib/Screen.php';

class Command extends CController {
    protected function init(): void {
        $this->setPostContentType(self::POST_CONTENT_TYPE_JSON);
    }

    protected function checkInput(): bool {
        $ok=$this->validateInput(['screen'=>'required|string','op'=>'required|string','data'=>'array']);
        if (!$ok) $this->reply(['failure'=>'Проверьте формат запроса.']);
        return $ok;
    }

    protected function checkPermissions(): bool {
        return $this->getUserType() >= USER_TYPE_ZABBIX_USER && !CWebUser::isGuest();
    }

    private function reply(array $result): void {
        header('Cache-Control: no-store');
        $this->setResponse((new CControllerResponseData([
            'main_block'=>json_encode($result,JSON_THROW_ON_ERROR | JSON_INVALID_UTF8_SUBSTITUTE)
        ]))->disableView());
    }

    protected function doAction(): void {
        try {
            $id=$this->getInput('screen');
            $item=Fleet::permitted()[$id] ?? null;
            if (!$item) throw new \RuntimeException('Экран недоступен этому оператору.');
            $op=$this->getInput('op');
            $result=(new Screen($item))->run($op,$this->getInput('data',[]));
            if (!in_array($op,['probe','state'],true)) {
                error_log('AquaTV user='.CWebUser::$data['userid'].' screen='.$id.' command='.$op.' response=received');
            }
            $this->reply(['ok'=>true,'device'=>$result]);
        }
        catch (\RuntimeException $e) { $this->reply(['failure'=>$e->getMessage()]); }
        catch (\Throwable $e) { $this->reply(['failure'=>'Ошибка модуля AquaTV. Проверьте расширения PHP и ответ ТВ.']); }
    }
}
