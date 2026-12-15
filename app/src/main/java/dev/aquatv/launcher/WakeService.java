package dev.aquatv.launcher;

import android.app.*;
import android.content.*;
import android.os.*;

public class WakeService extends Service {
    static boolean running=false;
    static String state="STOPPED";
    private final Handler h=new Handler(Looper.getMainLooper());
    private boolean ready,started;
    private final Remote remote=new Remote(this);
    private final LocalWeb local=new LocalWeb(this);
    private boolean unlocked(){return getSystemService(UserManager.class).isUserUnlocked();}
    private final Runnable waitUnlock=new Runnable(){
        public void run(){
            if(unlocked())dispatch("boot");
            else h.postDelayed(this,2000);
        }
    };
    @Override public void onCreate(){
        super.onCreate();
        try {
            NotificationManager nm=getSystemService(NotificationManager.class);
            nm.createNotificationChannel(new NotificationChannel("watch","AquaTV",NotificationManager.IMPORTANCE_LOW));
            PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
            startForeground(1,new Notification.Builder(this,"watch").setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle("AquaTV").setContentText("Контроллер автозапуска").setContentIntent(pi).setOngoing(true).build());
            ready=running=true;
            state="IDLE";
        }catch(RuntimeException e){
            if(unlocked())Journal.add(this,"SERVICE_INIT_ERROR "+e.getClass().getSimpleName());
            else RecoveryJob.early(this).edit().putString("error",e.getClass().getSimpleName()).commit();
            stopSelf();
        }
    }
    private void dispatch(String reason){
        h.removeCallbacks(waitUnlock);
        if(!Config.needed(this)){stopSelf();return;}
        if(!started){started=true;Journal.add(this,"SERVICE_STARTED "+reason);}
        if(Config.enabled(this))Controller.get(this).start(reason);else Controller.disable();
        remote.refresh();
        local.refresh();
    }
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(!ready){stopSelf();return START_NOT_STICKY;}
        if(!unlocked()){
            state="WAIT_UNLOCK";
            h.removeCallbacks(waitUnlock);
            h.postDelayed(waitUnlock,1500);
        }else dispatch(i==null?"restart":i.getStringExtra("reason"));
        return START_STICKY;
    }
    @Override public void onDestroy(){
        h.removeCallbacksAndMessages(null);
        remote.stop();
        local.stop();
        running=false;
        Controller.releaseIfUnused();
        state="STOPPED";
        if(unlocked())Journal.add(this,"SERVICE_DESTROYED");
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i){return null;}
}
