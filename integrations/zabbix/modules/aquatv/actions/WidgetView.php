<?php
namespace Modules\AquaTV\Actions;

use CControllerDashboardWidgetView;
use CControllerResponseData;
use CCsrfTokenHelper;
use Modules\AquaTV\Fleet;

require_once __DIR__.'/../lib/Fleet.php';

class WidgetView extends CControllerDashboardWidgetView {
    protected function doAction(): void {
        $screens = [];
        $message = '';
        try {
            foreach (Fleet::permitted() as $item) {
                $screens[] = ['id'=>$item['id'], 'label'=>$item['label'], 'addr'=>$item['ip'].':'.$item['port']];
            }
            if (!$screens) {
                $message = 'Нет доступных экранов. Проверьте список устройств и права оператора.';
            }
        }
        catch (\RuntimeException $e) {
            $message = $e->getMessage();
        }
        $this->setResponse(new CControllerResponseData([
            'name'=>$this->getInput('name', $this->widget->getDefaultName()),
            'aquatv'=>['screens'=>$screens, 'message'=>$message,
                'csrf'=>$screens ? [CSRF_TOKEN_NAME=>CCsrfTokenHelper::get(Fleet::ACTION)] : []],
            'user'=>['debug_mode'=>$this->getDebugMode()]
        ]));
    }
}
