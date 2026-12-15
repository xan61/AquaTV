package dev.aquatv.launcher;

import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import android.widget.*;

/** Optional HOME screen: visible activity starts VLC without overlay permission. */
public class HomeActivity extends Activity {
    private static HomeActivity visible;
    private TextView status,network;
    private final Handler refresh=new Handler(Looper.getMainLooper());
    private final Runnable update=new Runnable(){
        public void run(){
            network.setText(LanInfo.read(HomeActivity.this).describe()+"\n"+LocalWeb.summary(HomeActivity.this));
            refresh.postDelayed(this,3000);
        }
    };
    static void show(String reason,long remaining,String state){
        if(visible==null)return;
        String text=reason!=null&&remaining>0?"Автозапуск через "+((remaining+999)/1000)+" сек.":
            "WAIT_NETWORK".equals(state)?"Ожидание адреса Wi-Fi / Ethernet":
            "REQUEST_ERROR".equals(state)?"Ошибка запуска. Проверьте журнал.":"AquaTV · "+state;
        visible.status.setText(text);
    }
    @Override public void onCreate(Bundle b){super.onCreate(b);
        LinearLayout l=Ui.screen(this);Ui.text(this,l,"AquaTV 0.2.7 · Домашний экран",28);
        network=Ui.text(this,l,"",18);
        status=Ui.text(this,l,"",20);
        Button settings=Ui.button(this,l,"Настройки AquaTV / отменить автозапуск",()->{cancel();startActivity(new Intent(this,MainActivity.class));});
        Ui.button(this,l,"Запустить VLC сейчас",()->{cancel();if(!VlcLauncher.launch(this,Config.url(this),"home_manual",true))Ui.toast(this,"Не удалось открыть VLC. Проверьте настройки.");});
        Ui.button(this,l,"Отменить автозапуск",this::cancel);
        Ui.button(this,l,"Диагностика",()->{cancel();startActivity(new Intent(this,DiagnosticsActivity.class));});
        Ui.button(this,l,"Настройки Android",()->{cancel();try{startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(RuntimeException e){Ui.toast(this,"Настройки недоступны");}});
        Ui.button(this,l,"Вернуть штатный лаунчер",()->Ui.alert(this).setTitle("Отключить AquaTV как HOME?").setMessage("Фоновый контроллер останется включён, если он активирован в настройках.").setNegativeButton("Отмена",null).setPositiveButton("Вернуть",(d,w)->{cancel();HomeMode.disable(this);finish();}).show());
        settings.requestFocus();
    }
    @Override protected void onResume(){
        super.onResume();
        refresh.post(update);
        visible=this;
        VlcLauncher.homeVisible=true;
        boolean selected=HomeMode.selected(this);
        Journal.add(this,"HOME_VISIBLE default="+selected);
        if(Config.enabled(this)&&selected){
            boolean setup=Config.get(this).getBoolean("homeSetup",false);
            if(setup)Config.get(this).edit().remove("homeSetup").apply();
            Controller.get(this).start(setup?"home_setup":"home");
        }else status.setText("Проверьте выбор HOME и включение контроллера");
        if(selected&&Config.needed(this)&&!WakeService.running)try{Config.start(this,"attach");}
        catch(RuntimeException e){Journal.add(this,"SERVICE_START_ERROR "+e.getClass().getSimpleName());}
    }
    @Override protected void onPause(){
        refresh.removeCallbacks(update);
        visible=null;VlcLauncher.homeVisible=false;
        super.onPause();
    }
    @Override protected void onDestroy(){
        Controller.releaseIfUnused();
        super.onDestroy();
    }
    private void cancel(){Controller.cancel();status.setText("Автозапуск отменён");}
    @Override public void onBackPressed(){cancel();}
}
