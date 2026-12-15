package dev.aquatv.launcher;

import android.content.*;

final class Config {
    // Preferences are scoped to this application ID.
    static SharedPreferences get(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }
    static boolean needed(Context c){return enabled(c)||Remote.paired(c)||LocalWeb.enabled(c);}
    static boolean enabled(Context c) { return get(c).getBoolean("enabled",false); }
    static boolean boot(Context c) { return get(c).getBoolean("boot",true); }
    static boolean wake(Context c) { return get(c).getBoolean("wake",true); }
    static String url(Context c) { return get(c).getString("url",""); }
    static int delay(Context c, boolean boot) { return Math.max(0,Math.min(120,get(c).getInt(boot?"bootDelay":"wakeDelay",boot?15:3))); }
    static void start(Context c,String reason) {
        c.startForegroundService(new Intent(c,WakeService.class).putExtra("reason",reason));
    }
}
