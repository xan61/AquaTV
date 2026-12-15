package dev.aquatv.launcher;

import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.security.*;
import java.net.*;
import java.io.*;
import org.json.*;

final class LocalWeb {
    private static int port(Context c){
        return Config.get(c).getInt("lanPort",LanServer.DEFAULT_PORT);
    }
    private static volatile String status="Запуск…";
    private final WakeService service;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ScheduledExecutorService io=Executors.newSingleThreadScheduledExecutor();
    private ScheduledFuture<?> timer;
    private final Map<InetAddress,LanServer> listeners=new LinkedHashMap<>();
    private static volatile String peer="";
    private String html;
    private volatile boolean stopped;
    private String current="";
    private int currentPort;
    LocalWeb(WakeService s){service=s;}
    private static String hash(Context c){return Config.get(c).getString("lanPinHash","");}
    static boolean enabled(Context c){return !hash(c).isEmpty();}
    private static boolean needsPin(Context c){return !Config.get(c).getString("lanHash","").isEmpty();}
    static String label(Context c){
        if(enabled(c))return "Прямой веб-доступ · "+status+" · порт и PIN";
        return "Прямой веб-доступ · "+(needsPin(c)?"задать PIN после обновления":"включить");
    }
    static String summary(Context c){
        if(!enabled(c))return needsPin(c)?"Веб-интерфейс · задайте PIN в настройках AquaTV":"Веб-интерфейс выключен";
        if(!WakeService.running)return "Веб-интерфейс включён в настройках · служба остановлена";
        return "Веб-интерфейс · "+status+(peer.isEmpty()?"":"\n"+peer);
    }
    private static EditText number(Activity a,LinearLayout form,String label,int length,String value){
        TextView title=Ui.text(a,form,label,16);
        EditText field=new EditText(a);
        field.setId(android.view.View.generateViewId());
        title.setLabelFor(field.getId());
        field.setSingleLine(true);
        field.setSaveEnabled(false);
        field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        if(length>0)field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(length)});
        field.setTextSize(21);
        field.setText(value);
        field.setSelectAllOnFocus(true);
        form.addView(field);
        return field;
    }
    static void dialog(Activity a){
        boolean on=enabled(a);
        LinearLayout form=new LinearLayout(a);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(Ui.dp(a,24),Ui.dp(a,6),Ui.dp(a,24),Ui.dp(a,4));
        EditText tcp=number(a,form,"Порт HTTP · от 1024 до 65535",0,String.valueOf(port(a)));
        EditText code=number(a,form,on?"Новый PIN · оставьте пустым для сохранения прежнего":"PIN · запомните код или задайте свои 6 цифр",6,
            on?"":String.format(Locale.US,"%06d",new SecureRandom().nextInt(1000000)));
        code.setHint(on?"Без изменений":"6 цифр");
        TextView info=Ui.text(a,form,"По умолчанию порт "+LanServer.DEFAULT_PORT,15);
        ScrollView scroll=new ScrollView(a);
        scroll.addView(form);
        AlertDialog.Builder b=Ui.alert(a).setTitle("Прямой веб-доступ").setView(scroll)
            .setNegativeButton("Назад",null).setPositiveButton(on?"Сохранить":"Включить",null);
        if(on||needsPin(a))b.setNeutralButton("Выключить",(d,w)->change(a,false,"",port(a)));
        AlertDialog dlg=b.create();
        dlg.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        dlg.show();
        Button save=dlg.getButton(AlertDialog.BUTTON_POSITIVE);
        if(on)tcp.requestFocus();else save.requestFocus();
        save.setOnClickListener(v->{
            int selected=LanServer.parsePort(tcp.getText().toString());
            if(selected<0){tcp.setError("Порт от 1024 до 65535");tcp.requestFocus();return;}
            String pin=code.getText().toString();
            if(!(on&&pin.isEmpty())&&!pin.matches("[0-9]{6}")){
                code.setError("Нужно ровно 6 цифр");code.requestFocus();return;
            }
            if(on&&selected==port(a)){
                if(change(a,true,pin,selected))dlg.dismiss();
                return;
            }
            save.setEnabled(false);tcp.setEnabled(false);code.setEnabled(false);
            info.setText("Проверяем порт "+selected+"…");
            new Thread(()->{
                String error=checkPort(a.getApplicationContext(),selected);
                a.runOnUiThread(()->{
                    if(!dlg.isShowing()||a.isFinishing()||a.isDestroyed())return;
                    save.setEnabled(true);tcp.setEnabled(true);code.setEnabled(true);
                    if(error!=null){
                        info.setTextColor(0xFFFFDC66);info.setText(error);
                        tcp.requestFocus();tcp.selectAll();return;
                    }
                    if(change(a,true,pin,selected))dlg.dismiss();
                    else info.setText("Проверьте состояние службы");
                });
            },"AquaTV port check").start();
        });
    }
    private static String checkPort(Context c,int selected){
        try{
            for(InetAddress ip:LanInfo.read(c).addresses.keySet()){
                if(ip.isSiteLocalAddress())LanServer.checkPort(ip,selected);
            }
            // Offline configuration is allowed. The service retries when a LAN appears.
            return null;
        }catch(Exception e){return LanServer.bindError(e,selected);}
    }
    private static boolean change(Activity a,boolean on,String pin,int selected){
        try{
            String digest=on?(pin.isEmpty()?hash(a):LanServer.hash(pin)):"";
            if(on&&digest.isEmpty())return false;
            if(!Config.get(a).edit().remove("lanHash").putString("lanPinHash",digest)
                .putInt("lanPort",selected).commit())throw new IOException();
            status="Проверка порта "+selected+"…";peer="";
            Journal.add(a,on?"LOCAL_WEB_ON port="+selected:"LOCAL_WEB_OFF");
            RecoveryJob.sync(a);
            if(Config.needed(a))Config.start(a,"attach");else a.stopService(new Intent(a,WakeService.class));
            Ui.toast(a,on?"Порт "+selected+" сохранён. Проверьте адрес на экране AquaTV":"Веб-доступ выключен");
            return true;
        }catch(Exception e){Ui.toast(a,"Проверьте состояние службы в диагностике");return false;}
    }
    void refresh(){
        if(stopped)return;
        if(timer!=null)timer.cancel(false);
        if(enabled(service))timer=io.scheduleWithFixedDelay(this::bind,0,10,TimeUnit.SECONDS);
        else io.execute(this::disconnect);
    }
    private void disconnect(){
        for(LanServer server:listeners.values())server.close();
        listeners.clear();current="";currentPort=0;peer="";
    }
    void stop(){
        stopped=true;
        if(timer!=null)timer.cancel(false);
        io.execute(this::disconnect);io.shutdown();
    }
    private String serve(String pinHash,int selected,String path,String body)throws Exception{
        FutureTask<String> job=new FutureTask<>(()->{
            if(stopped||port(service)!=selected||!pinHash.equals(hash(service)))throw new IOException();
            return request(path,new JSONObject(body));
        });
        main.post(job);
        try{return job.get(5,TimeUnit.SECONDS);}finally{job.cancel(false);}
    }
    private void bind(){
        try{
            String pinHash=hash(service);
            int selected=port(service);
            if(selected!=currentPort||!pinHash.equals(current))disconnect();
            if(stopped||pinHash.isEmpty())return;
            current=pinHash;currentPort=selected;
            Map<InetAddress,String> addrs=LanInfo.read(service).addresses;
            addrs.keySet().removeIf(ip->!ip.isSiteLocalAddress());
            for(InetAddress ip:new ArrayList<>(listeners.keySet()))
                if(!addrs.containsKey(ip)||!listeners.get(ip).alive()){listeners.remove(ip).close();}
            if(addrs.isEmpty()){status="ожидание частного IPv4";peer="";return;}
            if(html==null){
                ByteArrayOutputStream buf=new ByteArrayOutputStream();
                try(InputStream in=service.getAssets().open("local.html")){
                    byte[] data=new byte[4096];for(int n;(n=in.read(data))!=-1;)buf.write(data,0,n);
                }
                html=buf.toString("UTF-8");
            }
            StringBuilder states=new StringBuilder(),clients=new StringBuilder();
            for(InetAddress ip:addrs.keySet()){
                if(stopped||port(service)!=selected||!pinHash.equals(hash(service)))return;
                if(states.length()>0)states.append("\n");
                try{
                    if(!listeners.containsKey(ip)){
                        LanServer server=new LanServer(ip,selected,html,pinHash,(path,body)->serve(pinHash,selected,path,body));
                        listeners.put(ip,server);
                    }
                }catch(Exception e){
                    states.append(ip.getHostAddress()).append(" · ").append(LanServer.bindError(e,selected));
                    continue;
                }
                try{
                    HttpCheck.checkPage(ip,selected);
                    states.append("http://").append(ip.getHostAddress()).append(":").append(selected).append("/ · страница отвечает на ТВ");
                }catch(Exception e){
                    states.append(ip.getHostAddress()).append(":").append(selected).append(" · ошибка проверки HTTP · ").append(e.getClass().getSimpleName());
                }
                if(listeners.containsKey(ip)){
                    if(clients.length()>0)clients.append("\n");
                    clients.append(addrs.get(ip)).append(" · ").append(listeners.get(ip).lastClient());
                }
            }
            if(stopped||port(service)!=selected||!pinHash.equals(hash(service)))return;
            String next=states.toString();
            if(!next.equals(status))Journal.add(service,"WEB_CHECK "+next);
            status=next;peer=clients.toString();
        }catch(Exception e){disconnect();status="ошибка HTTP · "+e.getClass().getSimpleName();}
    }
    private String request(String path,JSONObject d)throws Exception{
        String result="";
        boolean change=path.equals("/apply")||path.equals("/save");
        boolean play=path.equals("/apply")||path.equals("/play");
        if(!path.equals("/state")&&d.getLong("base")!=Remote.revision(service))
            return new JSONObject().put("error","Настройки уже изменены. Нажмите «Перечитать» и повторите.").toString();
        if(path.equals("/testVlc")||path.equals("/testBrowser")){
            String target=path.equals("/testVlc")?"vlc":"browser";
            Controller.cancel();
            result=StartTarget.open(service,target,d.getString("testUrl"),"direct_test");
        }
        if(change){
            JSONObject cfg=d.getJSONObject("cfg");
            String url=cfg.getString("url").trim(),name=cfg.getString("name").trim();
            int b=cfg.getInt("bootDelay"),w=cfg.getInt("wakeDelay");
            String mode=cfg.optString("mode",StartTarget.mode(service)),page=cfg.optString("pageUrl",StartTarget.page(service)).trim();
            if(name.isEmpty()||name.length()>80||!StartTarget.valid(mode,url,page)||b<0||b>120||w<0||w>120)
                return new JSONObject().put("error","Проверьте имя, URL и задержки от 0 до 120 с.").toString();
            SharedPreferences.Editor edit=Config.get(service).edit().putLong("revision",Remote.revision(service)+1)
                .putString("mode",mode).putString("pageUrl",page).putString("url",url).putString("name",name).putInt("bootDelay",b).putInt("wakeDelay",w);
            for(String k:new String[]{"enabled","boot","wake","retryNetwork"})edit.putBoolean(k,cfg.getBoolean(k));
            if(!edit.commit())throw new IOException();
            RecoveryJob.sync(service);
            if(Config.enabled(service))Controller.get(service).reconfigure();else Controller.disable();
            result="Сохранено. ";
        }
        if(path.equals("/cancel")){Controller.cancel();result="Автозапуск отменён";}
        if(play){
            if(!service.getSystemService(PowerManager.class).isInteractive())result+="Устройство спит";
            else{
                Controller.cancel();
                result+=StartTarget.open(service,StartTarget.mode(service),StartTarget.url(service),"direct");
            }
        }
        if(!result.isEmpty())Journal.add(service,"LOCAL_WEB "+result);
        String log=Journal.read(service);
        return Remote.snapshot(service).put("result",result).put("state",WakeService.state)
            .put("model",Build.MODEL).put("home",HomeMode.selected(service)).put("vlc",VlcLauncher.installed(service))
            .put("panel",Remote.paired(service)).put("log",log.substring(Math.max(0,log.length()-4000))).toString();
    }
}
