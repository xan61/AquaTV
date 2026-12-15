package dev.aquatv.launcher;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.provider.Settings;
import android.widget.Toast;

final class HomeMode {
    static Intent homeIntent(){return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);}
    static boolean selected(Context c){
        ResolveInfo r=c.getPackageManager().resolveActivity(homeIntent(),PackageManager.MATCH_DEFAULT_ONLY);
        return r!=null&&r.activityInfo!=null&&c.getPackageName().equals(r.activityInfo.packageName)&&HomeActivity.class.getName().equals(r.activityInfo.name);
    }
    static void enable(Activity a){
        a.getPackageManager().setComponentEnabledSetting(new ComponentName(a,HomeActivity.class),PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
        Config.get(a).edit().putBoolean("homeSetup",true).commit();
        Journal.add(a,"HOME_COMPONENT_ENABLED");
        if(selected(a)){a.startActivity(homeIntent());return;}
        if(Build.VERSION.SDK_INT>=29){
            try {
                RoleManager rm=a.getSystemService(RoleManager.class);
                if(rm!=null&&rm.isRoleAvailable(RoleManager.ROLE_HOME)&&!rm.isRoleHeld(RoleManager.ROLE_HOME)){
                    a.startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME),101); return;
                }
                if(selected(a)){a.startActivity(homeIntent());return;}
            }catch(RuntimeException ignored){}
        }
        try{a.startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}
        catch(RuntimeException e){Toast.makeText(a,"Нажмите HOME и выберите AquaTV, если прошивка позволяет",Toast.LENGTH_LONG).show();}
    }
    static void disable(Activity a){
        Config.get(a).edit().remove("homeSetup").apply();
        Journal.add(a,"HOME_COMPONENT_DISABLED");
        a.getPackageManager().setComponentEnabledSetting(new ComponentName(a,HomeActivity.class),PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP);
        try{a.startActivity(homeIntent());}catch(RuntimeException e){try{a.startActivity(new Intent(Settings.ACTION_SETTINGS));}catch(RuntimeException ignored){}}
    }
}
