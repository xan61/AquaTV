package dev.aquatv.launcher;

import android.app.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;

public class DiagnosticsActivity extends Activity {
    private TextView summary,log;
    @Override public void onCreate(Bundle b){super.onCreate(b);LinearLayout l=Ui.screen(this);Ui.text(this,l,"AquaTV 0.2.7 · Диагностика",25);
        summary=Ui.text(this,l,"",17);Button refresh=Ui.button(this,l,"Обновить журнал",this::refresh);
        Ui.button(this,l,"Очистить журнал",()->Ui.alert(this).setTitle("Удалить события?").setNegativeButton("Отмена",null).setPositiveButton("Очистить",(d,w)->{Journal.clear(this);refresh();}).show());
        Ui.button(this,l,"Назад",this::finish);
        Ui.text(this,l,"Последние события (новые сверху)",19);log=Ui.text(this,l,"",15);log.setTypeface(android.graphics.Typeface.MONOSPACE);refresh.requestFocus();
    }
    @Override public void onUserInteraction(){super.onUserInteraction();Controller.editing();}
    @Override protected void onResume(){super.onResume();VlcLauncher.settingsVisible=true;refresh();}
    @Override protected void onPause(){VlcLauncher.settingsVisible=false;super.onPause();}
    private String hint(){
        String state=WakeService.state;
        if(!Config.enabled(this))return "Включите контроллер и сохраните настройки.";
        if(!WakeService.running)return "Служба остановлена. Проверьте журнал и ограничения питания.";
        if(state.equals("UI_NOT_CONFIRMED"))return "Android не подтвердил открытие AquaTV за 8 с. Проверьте HOME и доступ поверх окон.";
        if(state.equals("WAIT_NETWORK"))return "Ожидается IP-адрес Wi-Fi или Ethernet.";
        if(state.equals("WAIT_SETTINGS"))return "Запуск ожидает выхода из настроек.";
        if(!LaunchPolicy.background(Build.VERSION.SDK_INT,Settings.canDrawOverlays(this),HomeMode.selected(this)))
            return "Для запуска из фона нужен Overlay или выбор AquaTV как HOME.";
        return "Проверьте журнал после сна и перезагрузки.";
    }
    private void refresh(){PowerManager pm=getSystemService(PowerManager.class);
        summary.setText("Загрузка B"+Controller.bootId(this)+" / работает "+SystemClock.elapsedRealtime()/1000+" с\n"+hint()+"\nЗагрузка / сон: "+Config.boot(this)+" / "+Config.wake(this)+"\nМодель: "+Build.MANUFACTURER+" / "+Build.MODEL+"\nAndroid: "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT+"\nСборка: "+Build.DISPLAY+"\nABI: "+String.join(", ",Build.SUPPORTED_ABIS)+"\nЭкран interactive: "+pm.isInteractive()+"\nКонтроллер включён: "+Config.enabled(this)+"\nСлужба в процессе: "+WakeService.running+" / "+WakeService.state+"\nOverlay: "+Settings.canDrawOverlays(this)+"\nБез оптимизации батареи: "+pm.isIgnoringBatteryOptimizations(getPackageName())+"\nHOME AquaTV: "+HomeMode.selected(this)+"\nVLC установлен: "+VlcLauncher.installed(this)+"\nПротокол: "+StreamUrl.scheme(Config.url(this))+"\nСеть:\n"+NetworkState.describe(this)+"\nЗапрос запуска ≠ подтверждение воспроизведения.");
        String[] lines=Journal.read(this).split("\n");StringBuilder out=new StringBuilder();for(int i=lines.length-1;i>=0;i--)out.append(lines[i]).append('\n');log.setText(out.toString());
    }
}
