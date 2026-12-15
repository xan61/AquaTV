<?php
/** @var array $data */
(new CWidgetView($data))
    ->addItem((new CDiv())->addClass('aq-tv'))
    ->setVar('aquatv', $data['aquatv'])
    ->show();
