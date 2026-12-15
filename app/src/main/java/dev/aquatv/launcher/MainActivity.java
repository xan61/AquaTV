package dev.aquatv.launcher;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.net.Uri;
import android.provider.Settings;
import android.widget.*;

public class MainActivity extends Activity {
    private EditText page; private CheckBox browser;
    private Button web,local; private long revision;
    private final String[] groups={"239.255.42.1:5000","239.255.42.2:5000"};
    private LinearLayout l; private EditText url,name,bd,wd; private CheckBox boot,wake,enabled,retryNetwork; private TextView status;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable refresh=new Runnable(){public void run(){showStatus();handler.postDelayed(this,2000);}};
    private void label(String s){Ui.text(this,l,s,17);}
    private EditText edit(String s,boolean num){EditText e=new EditText(this);e.setSingleLine(true);e.setInputType(num?android.text.InputType.TYPE_CLASS_NUMBER:android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);e.setText(s);l.addView(e);return e;}
    private CheckBox check(String s,boolean b){CheckBox c=new CheckBox(this);c.setText(s);c.setChecked(b);c.setFocusable(true);l.addView(c);return c;}
    private Button button(String s,Runnable r){return Ui.button(this,l,s,r);}
    @Override public void onCreate(Bundle b){super.onCreate(b);SharedPreferences p=Config.get(this);l=Ui.screen(this);
        Ui.text(this,l,"AquaTV 0.2.7 · Контроллер трансляций",25);
        status=Ui.text(this,l,"",16);
        local=button(LocalWeb.label(this),()->LocalWeb.dialog(this));
        revision=Remote.revision(this);web=button(Remote.label(this),()->Remote.dialog(this));
        label("Имя устройства");name=edit(p.getString("name","TV"),false);
        label("Полный URL потока (UDP / RTSP / RTP / HTTP / HLS)");url=edit(p.getString("url",""),false);
        url.setHint("udp://@239.255.42.1:5000");
        button("Подставить пример UDP",()->Ui.alert(this).setTitle("Примеры UDP").setItems(groups,(d,i)->url.setText("udp://@"+groups[i])).show());
        label("URL страницы в браузере");page=edit(StartTarget.page(this),false);
        page.setHint("https://…");page.setContentDescription("URL страницы браузера");
        browser=check("При включении и после сна открывать страницу браузера",StartTarget.browser(this));
        enabled=check("Включить контроллер автозапуска",p.getBoolean("enabled",false));
        boot=check("Автозапуск после загрузки",p.getBoolean("boot",true));
        wake=check("Автозапуск после сна",p.getBoolean("wake",true));
        retryNetwork=check("Повторный запуск после потери и возврата сети (опционально)",p.getBoolean("retryNetwork",false));
        label("Задержка загрузки (0–120 сек.)");bd=edit(""+Config.delay(this,true),true);
        label("Задержка пробуждения (0–120 сек.)");wd=edit(""+Config.delay(this,false),true);
        button("Автозапуск через HOME · выбрать AquaTV",()->{if(!save(false))return;if(!Config.enabled(this)){Ui.toast(this,"Включите контроллер");return;}Ui.alert(this).setTitle("Режим HOME").setMessage("Выберите AquaTV и «Всегда», затем нажмите кнопку Домой. Запуск изменит домашний экран. Штатный лаунчер не удаляется. Вернуть его можно кнопкой на домашнем экране AquaTV.").setNegativeButton("Отмена",null).setPositiveButton("Продолжить",(d,w)->HomeMode.enable(this)).show();});
        button("Сохранить",()->save(true));
        button("Проверить VLC (ручной запуск)",()->{if(save(false)&&!VlcLauncher.launch(this,Config.url(this),"manual",true))Ui.toast(this,"Не удалось открыть VLC. См. диагностику.");});
        button("Тест фонового запуска через 10 секунд",()->{if(!save(false))return;if(!Config.enabled(this)){Ui.toast(this,"Включите контроллер");return;}
            if(!LaunchPolicy.background(Build.VERSION.SDK_INT,Settings.canDrawOverlays(this),HomeMode.selected(this))){
                Journal.add(this,"WAIT_OVERLAY_OR_HOME");
                Ui.toast(this,"Сначала разрешите Overlay или назначьте AquaTV домашним экраном");return;
            }
            try{Config.start(this,"test");Ui.toast(this,"Проверка через 10 секунд. Не выключайте экран.");moveTaskToBack(true);}catch(RuntimeException e){Journal.add(this,"TEST_START_ERROR "+e.getClass().getSimpleName());Ui.toast(this,"Ошибка теста");}});
        button("Отменить отложенный запуск",()->{Controller.cancel();Ui.toast(this,"Запуск отменён");});
        button("Показ поверх других приложений (Overlay)",this::overlay);
        if(Build.VERSION.SDK_INT>=33)button("Разрешить уведомления контроллера",()->{if(checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},102);else Ui.toast(this,"Уведомления разрешены");});
        button("Ограничения батареи / сведения о приложении",()->{try{startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}catch(RuntimeException e){Ui.toast(this,"Раздел прошивки недоступен");}});
        button("Диагностика и журнал",()->startActivity(new Intent(this,DiagnosticsActivity.class)));

        button("Отключить режим HOME / вернуть штатный",()->Ui.alert(this).setTitle("Вернуть штатный домашний экран?").setNegativeButton("Отмена",null).setPositiveButton("Вернуть",(d,w)->HomeMode.disable(this)).show());
        local.requestFocus();Journal.add(this,"SETTINGS_OPEN sdk="+Build.VERSION.SDK_INT);
    }
    @Override public void onUserInteraction(){super.onUserInteraction();Controller.editing();}
    @Override protected void onResume(){super.onResume();VlcLauncher.settingsVisible=true;
        RecoveryJob.sync(this);
        if(Config.needed(this)&&!WakeService.running){
            Journal.add(this,"STOPPED_AT_OPEN / REARM");
            try{Config.start(this,"attach");}
            catch(RuntimeException e){Journal.add(this,"REARM_ERROR "+e.getClass().getSimpleName());}
        }
        showStatus();handler.removeCallbacks(refresh);handler.postDelayed(refresh,2000);}
    @Override protected void onPause(){VlcLauncher.settingsVisible=false;handler.removeCallbacks(refresh);super.onPause();}
    private void showStatus(){
        web.setText(Remote.label(this));local.setText(LocalWeb.label(this));
        if(revision!=Remote.revision(this)){
            browser.setChecked(StartTarget.browser(this));page.setText(StartTarget.page(this));
            revision=Remote.revision(this);name.setText(Config.get(this).getString("name","TV"));url.setText(Config.url(this));
            boot.setChecked(Config.boot(this));wake.setChecked(Config.wake(this));enabled.setChecked(Config.enabled(this));
            retryNetwork.setChecked(Config.get(this).getBoolean("retryNetwork",false));
            bd.setText(""+Config.delay(this,true));wd.setText(""+Config.delay(this,false));
            Ui.toast(this,"Настройки изменены через веб");
        }
        if(status!=null)status.setText("Overlay: "+(Settings.canDrawOverlays(this)?"разрешён":"нет / используйте HOME")+"  |  Служба: "+(WakeService.running?"работает":"остановлена")+"\nVLC: "+(VlcLauncher.installed(this)?"установлен":"не найден")+"  |  HOME: "+(HomeMode.selected(this)?"AquaTV":"штатный / другой"));}
    private void overlay(){if(Settings.canDrawOverlays(this)){Ui.toast(this,"Разрешение уже выдано");return;}try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(RuntimeException e){Journal.add(this,"OVERLAY_SETTINGS_UNAVAILABLE");Ui.toast(this,"Прошивка не открывает разрешение. Попробуйте режим HOME.");}}
    private boolean save(boolean warn){if(revision!=Remote.revision(this)){showStatus();return false;}String u=url.getText().toString().trim();String pg=page.getText().toString().trim(),mode=browser.isChecked()?"browser":"vlc";if(!StartTarget.valid(mode,u,pg)){Ui.toast(this,"Проверьте URL для выбранного режима");return false;}
        int a,b;try{a=Integer.parseInt(bd.getText().toString().trim());b=Integer.parseInt(wd.getText().toString().trim());if(a<0||a>120||b<0||b>120)throw new IllegalArgumentException();}catch(Exception e){Ui.toast(this,"Задержка: 0–120 секунд");return false;}
        boolean ok=Config.get(this).edit().putLong("revision",revision+1).putString("mode",mode).putString("pageUrl",pg).putString("name",name.getText().toString()).putString("url",u).putBoolean("enabled",enabled.isChecked()).putBoolean("boot",boot.isChecked()).putBoolean("wake",wake.isChecked()).putBoolean("retryNetwork",retryNetwork.isChecked()).putInt("bootDelay",a).putInt("wakeDelay",b).commit();
        if(!ok){Ui.toast(this,"Не удалось сохранить настройки");return false;}
        revision=Remote.revision(this);
        Journal.add(this,"SETTINGS_SAVED enabled="+enabled.isChecked()+" boot="+boot.isChecked()+" wake="+wake.isChecked()+" scheme="+StreamUrl.scheme(u));
        RecoveryJob.sync(this);
        try{if(Config.needed(this))Config.start(this,"settings");else stopService(new Intent(this,WakeService.class));}catch(RuntimeException e){Journal.add(this,"SERVICE_START_ERROR "+e.getClass().getSimpleName());Ui.toast(this,"Настройки сохранены, служба не запустилась. См. журнал.");return true;}
        if(warn&&enabled.isChecked()&&!LaunchPolicy.background(Build.VERSION.SDK_INT,Settings.canDrawOverlays(this),HomeMode.selected(this))){
            Ui.alert(this).setTitle("Для запуска из фона нужен доступ")
                .setMessage("Настройки сохранены. Разрешите показ поверх других приложений или назначьте AquaTV домашним экраном. Затем выполните фоновый тест.")
                .setPositiveButton("Открыть разрешения",(d,w)->overlay()).setNegativeButton("Позже",null).show();
        }else Ui.toast(this,"Настройки сохранены");
        showStatus();return true;
    }
}
