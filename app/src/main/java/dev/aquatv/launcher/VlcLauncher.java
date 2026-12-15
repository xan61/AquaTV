package dev.aquatv.launcher;

import android.content.*;
import android.net.Uri;
import android.os.SystemClock;

final class VlcLauncher {
    static final String PKG="org.videolan.vlc";
    private static long last=-1;
    static boolean settingsVisible=false, homeVisible=false;
    static boolean hasRequested(){return last>=0;}
    static boolean installed(Context c) {
        try { return c.getPackageManager().getApplicationInfo(PKG,0).enabled; }
        catch(android.content.pm.PackageManager.NameNotFoundException e){return false;}
    }
    // Called only on the main thread. A successful startActivity is NOT playback confirmation.
    static boolean launch(Context c,String url,String reason,boolean manual) {
        if(!StreamUrl.valid(url)) { Journal.add(c,"INVALID_URL"); return false; }
        long now=SystemClock.elapsedRealtime();
        if(!installed(c)) { Journal.add(c,"VLC_NOT_INSTALLED_OR_DISABLED"); return false; }
        try {
            Intent i=new Intent(Intent.ACTION_VIEW,Uri.parse(url));
            i.setPackage(PKG); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            last=now;
            Journal.add(c,"VLC_LAUNCH_REQUEST "+reason+" ["+StreamUrl.scheme(url)+"]");
            return true;
        } catch(RuntimeException e) {
            Journal.add(c,"VLC_LAUNCH_ERROR "+e.getClass().getSimpleName()); return false;
        }
    }
}
