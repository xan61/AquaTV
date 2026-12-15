package dev.aquatv.launcher;

import android.content.*;
import android.hardware.display.DisplayManager;
import android.os.*;
import android.provider.Settings;
import android.view.Display;

// A single main-thread queue shared by the foreground service and the visible HOME.
final class Controller implements DisplayManager.DisplayListener {
    private static Controller instance;
    static Controller get(Context c){
        if(instance==null)instance=new Controller(c.getApplicationContext());
        return instance;
    }
    static void releaseIfUnused(){
        if(instance!=null&&!WakeService.running&&!VlcLauncher.homeVisible){
            instance.close();
            instance=null;
        }
    }
    static void cancel(){
        if(instance!=null)instance.clear("AUTO_CANCELLED_BY_USER");
    }
    static void editing(){
        if(instance!=null && instance.allowSettings && instance.q.reason!=null)instance.clear("USER_INTERACTION");
    }
    static boolean accept(long token,Context activity){
        return instance!=null && instance.confirm(token,activity);
    }
    private final Context c;
    private final Handler h=new Handler(Looper.getMainLooper());
    private final LaunchPolicy.Queue q=new LaunchPolicy.Queue();
    private final RecoveryTracker recovery=new RecoveryTracker();
    private final DisplayManager displays;
    private boolean registered,listening,allowSettings,initialized;
    private long token,timeout;
    private String previous="";
    private static long now(){return SystemClock.elapsedRealtime();}
    private Controller(Context app){
        c=app;
        displays=c.getSystemService(DisplayManager.class);
    }
    private boolean active(){
        Display d=displays==null?null:displays.getDisplay(Display.DEFAULT_DISPLAY);
        return c.getSystemService(PowerManager.class).isInteractive() && (d==null||d.getState()!=Display.STATE_OFF);
    }
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context ignored,Intent i){
            boolean off=Intent.ACTION_SCREEN_OFF.equals(i.getAction());
            Journal.add(c,off?"SCREEN_OFF":"SCREEN_ON");
            if(off)sleep();else check();
        }
    };
    private void sleep(){
        if(q.asleep)return;
        token=0;
        q.sleep();
        Config.get(c).edit().putBoolean("sleepPending",true).apply();
        status("SLEEP");
    }
    private void check(){
        if(!active()){sleep();return;}
        if(!q.asleep)return;
        Config.get(c).edit().putBoolean("sleepPending",false).apply();
        boolean wake=q.wake(now(),Config.wake(c),Config.delay(c,false));
        if(wake)allowSettings=true;
        status("AWAKE "+(q.reason==null?"idle":q.reason));
    }
    public void onDisplayAdded(int id){}
    public void onDisplayRemoved(int id){}
    public void onDisplayChanged(int id){if(id==Display.DEFAULT_DISPLAY)check();}
    private void watch(){
        initialized=true;
        try{
            IntentFilter f=new IntentFilter(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            if(Build.VERSION.SDK_INT>=33)c.registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);
            else c.registerReceiver(receiver,f);
            registered=true;
        }catch(RuntimeException e){Journal.add(c,"RECEIVER_ERROR "+e.getClass().getSimpleName());}
        try{displays.registerDisplayListener(this,h);listening=true;}
        catch(RuntimeException e){Journal.add(c,"DISPLAY_LISTENER_ERROR");}
        h.post(tick);
    }
    static int bootId(Context c){
        try{return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);}
        catch(RuntimeException e){return -1;}
    }
    private static boolean bootSeen;
    void start(String source){
        if(!Config.enabled(c))return;
        if(!initialized)watch();
        SharedPreferences p=Config.get(c);
        int id=bootId(c);
        boolean already=LaunchPolicy.handled(id,p.getInt("handledBoot",-2),bootSeen);
        boolean restore=already && !bootSeen && p.getBoolean("pendingBoot",false);
        boolean changed="settings".equals(source)||"update".equals(source);
        boolean homeFirst="home_setup".equals(source);
        boolean boot=homeFirst||"boot".equals(source)||"home".equals(source)||"restart".equals(source);
        if(changed || homeFirst || (boot&&!already)){
            if(id>=0)p.edit().putInt("handledBoot",id).apply();
            bootSeen=true;
            p.edit().putBoolean("sleepPending",false).putBoolean("pendingBoot",!changed&&Config.boot(c)).apply();
        }
        if("settings".equals(source)){clear("CONTROLLER_ARMED");recovery.reset();}
        else if("test".equals(source))schedule("background_test",10);
        else if("cancel".equals(source))cancel();
        else if(boot&&LaunchPolicy.startBoot(homeFirst,already,restore,Config.boot(c),q.reason!=null)){
            bootSeen=true;
            schedule("boot",Config.delay(c,true));
        }
        else if("boot".equals(source))Journal.add(c,"BOOT_ALREADY_HANDLED_OR_DISABLED");
        else if(p.getBoolean("sleepPending",false))q.asleep=true;
        check();
    }
    void reconfigure(){
        if(!initialized)watch();
        if(("boot".equals(q.reason)&&!Config.boot(c))||("wake".equals(q.reason)&&!Config.wake(c))
            ||("network_return".equals(q.reason)&&!Config.get(c).getBoolean("retryNetwork",false)))clear("WEB_CANCELLED");
        recovery.reset();
        check();
    }
    static void disable(){
        if(instance!=null){
            instance.clear("DISABLED");
            instance.close();
            instance=null;
        }
    }
    private void schedule(String reason,int seconds){
        token=0;
        allowSettings=false;
        q.schedule(reason,now(),seconds);
        status("SCHEDULE "+reason+" delay="+seconds+"s");
    }
    private void clear(String s){
        if("boot".equals(q.reason))Config.get(c).edit().putBoolean("pendingBoot",false).apply();
        token=0;allowSettings=false;q.cancel();status(s);
    }
    private void status(String s){
        WakeService.state=s;
        if(!s.equals(previous)){previous=s;Journal.add(c,s);}
    }
    private final Runnable tick=new Runnable(){
        public void run(){
            try{
                if(!Config.enabled(c)){clear("DISABLED");close();return;}
                check();
                if(Config.get(c).getBoolean("retryNetwork",false)&&!StartTarget.browser(c)&&VlcLauncher.hasRequested()){
                    if(recovery.update(true,NetworkState.ready(c,StartTarget.url(c)),now())&&q.reason==null&&!q.asleep&&!VlcLauncher.settingsVisible)
                        schedule("network_return",5);
                }else recovery.reset();
                if(token!=0){
                    if(VlcLauncher.homeVisible){token=0;attempt();}
                    else if(now()>=timeout)clear("UI_NOT_CONFIRMED");
                }else if(q.ready(now()))attempt();
                if(VlcLauncher.homeVisible)HomeActivity.show(q.reason,q.due-now(),WakeService.state);
            }catch(RuntimeException e){status("CONTROLLER_ERROR "+e.getClass().getSimpleName());}
            if(initialized)h.postDelayed(this,q.reason==null?2000:500);
        }
    };
    private LaunchPolicy.Decision decide(boolean visible){
        String url=StartTarget.url(c);
        return LaunchPolicy.decide(Config.enabled(c),StartTarget.browser(c)?StartTarget.pageValid(url):StreamUrl.valid(url),active(),
            VlcLauncher.settingsVisible&&!allowSettings,NetworkState.ready(c,url),visible,
            LaunchPolicy.background(Build.VERSION.SDK_INT,Settings.canDrawOverlays(c),HomeMode.selected(c)));
    }
    private void attempt(){
        boolean visible=VlcLauncher.homeVisible || (allowSettings&&VlcLauncher.settingsVisible);
        LaunchPolicy.Decision d=decide(visible);
        switch(d){
            case WAIT_SETTINGS: case WAIT_NETWORK: case WAIT_SCREEN: status(d.name());return;
            case NEED_OVERLAY:
                if("background_test".equals(q.reason))clear("WAIT_OVERLAY_OR_HOME");
                else status("WAIT_OVERLAY_OR_HOME");
                return;
            case LAUNCH: break;
            default: clear(d.name());return;
        }
        if(visible){send(c);return;}
        token=SystemClock.elapsedRealtimeNanos();
        timeout=now()+8000;
        try{
            c.startActivity(new Intent(c,LaunchActivity.class).putExtra("token",token)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_NO_ANIMATION));
            status("UI_REQUEST "+q.reason);
        }catch(RuntimeException e){clear("UI_ERROR "+e.getClass().getSimpleName());}
    }
    private boolean confirm(long id,Context activity){
        if(id==0||id!=token||now()>=timeout)return false;
        token=0;
        if(!q.ready(now())||decide(true)!=LaunchPolicy.Decision.LAUNCH)return false;
        Journal.add(c,"UI_RESUMED");
        send(activity);
        return true;
    }
    private void send(Context from){
        boolean ok=StartTarget.launch(from,q.reason);
        clear(ok?"REQUEST_SENT":"REQUEST_ERROR");
    }
    private void close(){
        h.removeCallbacksAndMessages(null);
        if(registered)c.unregisterReceiver(receiver);
        if(listening)displays.unregisterDisplayListener(this);
        initialized=registered=listening=false;
        token=0;q.cancel();
    }
}
