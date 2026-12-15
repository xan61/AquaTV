package dev.aquatv.launcher;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i) {
        String action=i.getAction();
        if(Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)){
            SharedPreferences flags=RecoveryJob.early(c);
            if(!flags.getBoolean("enabled",false))return;
            flags.edit().putBoolean("seen",true).commit();
            try{Config.start(c,"boot");}
            catch(RuntimeException e){flags.edit().putString("error",e.getClass().getSimpleName()).commit();}
            return;
        }
        boolean boot=Intent.ACTION_BOOT_COMPLETED.equals(action);
        if(!boot&&!Intent.ACTION_MY_PACKAGE_REPLACED.equals(action))return;
        Journal.add(c,boot?"BOOT_COMPLETED":"PACKAGE_REPLACED");
        RecoveryJob.sync(c);
        if(!Config.needed(c))return;
        try { Config.start(c,boot?"boot":"update"); }
        catch(RuntimeException e){Journal.add(c,"SERVICE_START_ERROR "+e.getClass().getSimpleName());}
    }
}
