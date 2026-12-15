package dev.aquatv.launcher;

import android.content.Context;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Private, bounded, persistent local journal. Never pass URLs or exception messages here. */
final class Journal {
    private static final int LIMIT = 240;
    static synchronized void add(Context c,String event) {
        android.content.SharedPreferences flags=RecoveryJob.early(c);
        if(flags.getBoolean("seen",false)||flags.contains("error")){
            event="LOCKED_BOOT_COMPLETED "+flags.getString("error","")+" / "+event;
            flags.edit().remove("seen").remove("error").commit();
        }
        String line = new SimpleDateFormat("MM-dd HH:mm:ss",Locale.ROOT).format(new Date()) + " B"+Controller.bootId(c)+" +"+android.os.SystemClock.elapsedRealtime()/1000+"s " + event;
        android.content.SharedPreferences p=c.getSharedPreferences("journal",0);
        String old=p.getString("lines","");
        String[] lines=(old.isEmpty()?line:old+"\n"+line).split("\n");
        StringBuilder b=new StringBuilder();
        for(int i=Math.max(0,lines.length-LIMIT);i<lines.length;i++) { if(b.length()>0)b.append('\n'); b.append(lines[i]); }
        if(!p.edit().putString("lines",b.toString()).commit()) Log.w("AquaTV","Journal write failed");
        Log.i("AquaTV",event);
    }
    static synchronized String read(Context c) { return c.getSharedPreferences("journal",0).getString("lines",""); }
    static synchronized void clear(Context c) { c.getSharedPreferences("journal",0).edit().clear().commit(); }
}
