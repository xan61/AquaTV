package dev.aquatv.launcher;

import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import java.util.concurrent.*;
import org.json.*;

final class Remote {
    private final WakeService service;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private static volatile String status="Ожидание";
    private boolean polling,closed;
    Remote(WakeService s){service=s;}
    static boolean paired(Context c){return !Config.get(c).getString("remoteKey","").isEmpty();}
    static String label(Context c){
        return paired(c)?"Панель · "+Config.get(c).getString("remoteHost","")+" · "+status:"Центральная панель · подключить по IP";
    }
    static long revision(Context c){return Config.get(c).getLong("revision",0);}
    static JSONObject snapshot(Context c)throws JSONException{
        SharedPreferences p=Config.get(c);
        JSONObject cfg=new JSONObject().put("mode",StartTarget.mode(c)).put("pageUrl",StartTarget.page(c)).put("url",Config.url(c)).put("name",p.getString("name","TV"))
            .put("enabled",Config.enabled(c)).put("boot",Config.boot(c)).put("wake",Config.wake(c))
            .put("retryNetwork",p.getBoolean("retryNetwork",false)).put("bootDelay",Config.delay(c,true)).put("wakeDelay",Config.delay(c,false));
        return new JSONObject().put("cfg",cfg).put("revision",revision(c));
    }
    static void dialog(Activity a){
        if(paired(a)){
            Ui.alert(a).setTitle(label(a)).setMessage("Отключить управление с сервера? Локальные настройки останутся. Для удаления записи и данных на сервере выберите «Отозвать» в браузере.")
                .setNegativeButton("Назад",null).setPositiveButton("Отключить",(d,w)->{
                    Config.get(a).edit().remove("remoteKey").remove("remotePin").remove("remoteHost").remove("ack").commit();
                    RecoveryJob.sync(a);Journal.add(a,"WEB_UNPAIRED");
                    if(!Config.needed(a))a.stopService(new Intent(a,WakeService.class));
                    else try{Config.start(a,"attach");}catch(RuntimeException e){Journal.add(a,"REARM_ERROR");}
                }).show();
            return;
        }
        LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);
        int pad=Ui.dp(a,20);l.setPadding(pad,0,pad,0);
        EditText host=new EditText(a),code=new EditText(a);
        host.setHint("IP сервера, например 10.77.0.10:8443");
        host.setSingleLine(true);l.addView(host);
        code.setHint("10 цифр из веб-панели");code.setInputType(2);l.addView(code);
        Ui.alert(a).setTitle("Подключить к AquaTV").setView(l)
            .setMessage("Сохраните местные настройки заранее. Сервер получит URL с паролем, параметры и последние события. Администратор сможет менять поток и запускать VLC.")
            .setNegativeButton("Назад",null).setPositiveButton("Сверить", (d,w)->{
                try{
                    String ip=PanelClient.address(host.getText().toString()),digits=code.getText().toString().trim();
                    if(!digits.matches("[0-9]{10}"))throw new IllegalArgumentException();
                    Ui.toast(a,"Проверяю сертификат…");
                    new Thread(()->{
                        try{
                            String pin=PanelClient.probe(ip);
                            a.runOnUiThread(()->{
                                if(a.isDestroyed()||a.isFinishing()||paired(a))return;
                                Ui.alert(a).setTitle("Сверьте отпечаток с веб-панелью")
                                    .setMessage(ip+"\n"+pin.substring(0,16)+"  ·  "+pin.substring(48)+"\nПодтвердите только при совпадении обеих частей.")
                                    .setNegativeButton("Отмена",null).setPositiveButton("Совпадает", (x,y)->pair(a,ip,digits,pin)).show();
                            });
                        }catch(Exception e){a.runOnUiThread(()->Ui.toast(a,"Сервер недоступен. Проверьте IP и порт"));}
                    }).start();
                }catch(Exception e){Ui.toast(a,"Проверьте IP и десятизначный код");}
            }).show();
    }
    private static boolean pairing;
    private static void pair(Activity a,String ip,String digits,String pin){
        if(pairing||paired(a))return;
        pairing=true;
        Context c=a.getApplicationContext();
        new Thread(()->{
            try{
                JSONObject data=snapshot(c).put("code",digits);
                String key=new JSONObject(new PanelClient(pin).post(ip,"/pair","",data.toString())).getString("token");
                if(!key.matches("[a-f0-9]{48}"))throw new JSONException("token");
                a.runOnUiThread(()->{
                    pairing=false;
                    boolean ok=Config.get(c).edit().putString("remoteKey",key).putString("remoteHost",ip)
                        .putString("remotePin",pin).remove("ack").commit();
                    if(!ok){Ui.toast(a,"Ошибка записи");return;}
                    status="Подключение";RecoveryJob.sync(c);Journal.add(c,"WEB_PAIRED");
                    try{Config.start(c,"attach");Ui.toast(a,"Панель подключена");}
                    catch(RuntimeException e){Ui.toast(a,"Откройте настройки AquaTV ещё раз");}
                });
            }catch(Exception e){a.runOnUiThread(()->{pairing=false;Ui.toast(a,"Проверьте код, IP и сертификат сервера");});}
        }).start();
    }
    void refresh(){
        if(!closed&&!polling&&paired(service)){polling=true;main.post(this::poll);}
    }
    void stop(){closed=true;main.removeCallbacksAndMessages(null);io.shutdownNow();}
    private void poll(){
        if(closed||!paired(service)){polling=false;return;}
        SharedPreferences p=Config.get(service);
        String key=p.getString("remoteKey",""),host=p.getString("remoteHost",""),pin=p.getString("remotePin","");
        try{
            String log=Journal.read(service);
            JSONObject info=new JSONObject().put("model",Build.MODEL).put("sdk",Build.VERSION.SDK_INT)
                .put("version","0.2.7").put("state",WakeService.state).put("awake",service.getSystemService(PowerManager.class).isInteractive())
                .put("home",HomeMode.selected(service)).put("vlc",VlcLauncher.installed(service)).put("bootId",Controller.bootId(service))
                .put("log",log.substring(Math.max(0,log.length()-2200)));
            String data=snapshot(service).put("info",info).put("ack",p.getString("ack","")).put("result",p.getString("result","")).toString();
            io.execute(()->{
                try{
                    JSONObject res=new JSONObject(new PanelClient(pin).post(host,"/sync",key,data));
                    main.post(()->complete(key,res,"На связи"));
                }catch(Exception e){main.post(()->complete(key,null,e instanceof SecurityException?"Доступ отозван":"Нет связи"));}
            });
        }catch(Exception e){complete(key,null,"Ошибка статуса");}
    }
    private void complete(String key,JSONObject res,String message){
        if(closed)return;
        boolean fast=false;
        if(key.equals(Config.get(service).getString("remoteKey",""))){
            status=message;
            JSONObject cmd=res==null?null:res.optJSONObject("command");
            if(cmd!=null){apply(cmd);fast=true;}
        }
        main.postDelayed(this::poll,fast?800:res==null?20000:10000);
    }
    private void apply(JSONObject cmd){
        SharedPreferences p=Config.get(service);
        String id=cmd.optString("id","");
        if(id.isEmpty()||id.equals(p.getString("ack","")))return;
        String result="Команда отклонена";
        try{
            String act=cmd.getString("action");
            boolean save=act.equals("save")||act.equals("apply");
            boolean play=act.equals("play")||act.equals("apply");
            if(cmd.getLong("base")!=revision(service))result="Конфликт с настройками ТВ";
            else{
                SharedPreferences.Editor edit=p.edit().putString("ack",id);
                if(save){
                    JSONObject cfg=cmd.getJSONObject("cfg");
                    int b=cfg.getInt("bootDelay"),w=cfg.getInt("wakeDelay");
                    String u=cfg.getString("url"),n=cfg.getString("name").trim();
                    String mode=cfg.optString("mode",StartTarget.mode(service)),page=cfg.optString("pageUrl",StartTarget.page(service)).trim();
                    if(!StartTarget.valid(mode,u,page)||b<0||b>120||w<0||w>120||n.isEmpty()||n.length()>80)throw new JSONException("invalid");
                    edit.putString("mode",mode).putString("pageUrl",page).putString("name",n).putString("url",u).putInt("bootDelay",b).putInt("wakeDelay",w)
                        .putLong("revision",revision(service)+1);
                    for(String k:new String[]{"enabled","boot","wake","retryNetwork"})edit.putBoolean(k,cfg.getBoolean(k));
                }
                if(!edit.putString("result","Команда принята, итог неизвестен").commit())throw new IllegalStateException();
                if(save){
                    RecoveryJob.sync(service);
                    if(Config.enabled(service))Controller.get(service).reconfigure();
                    else Controller.disable();
                    result="Настройки сохранены";
                }
                if(act.equals("cancel")){Controller.cancel();result="Отсчёт отменён";}
                if(act.equals("testVlc")||act.equals("testBrowser")){
                    Controller.cancel();
                    result=StartTarget.open(service,act.equals("testVlc")?"vlc":"browser",cmd.getString("testUrl"),"panel_test");
                }
                if(play){
                    boolean awake=service.getSystemService(PowerManager.class).isInteractive();
                    String msg;
                    if(!awake)msg="ТВ спит, запуск пропущен";
                    else{
                        Controller.cancel();
                        msg=StartTarget.open(service,StartTarget.mode(service),StartTarget.url(service),"web");
                    }
                    result=(save?"Сохранено. ":"")+msg;
                }
            }
        }catch(Exception e){result="Ошибка применения. Проверьте параметры на ТВ";}
        p.edit().putString("ack",id).putString("result",result).commit();
        Journal.add(service,"WEB "+result);
    }
}
