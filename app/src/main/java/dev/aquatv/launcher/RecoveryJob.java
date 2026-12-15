package dev.aquatv.launcher;

import android.app.job.*;
import android.content.*;
import android.os.Build;

// Recovery for old TV boxes only. Android chooses the actual execution time.
public final class RecoveryJob extends JobService {
    private static final int ID=2201;
    static SharedPreferences early(Context c){
        return c.createDeviceProtectedStorageContext().getSharedPreferences("boot_flags",0);
    }
    static void sync(Context c){
        boolean enabled=Config.needed(c);
        early(c).edit().putBoolean("enabled",enabled).commit();
        if(Build.VERSION.SDK_INT!=28)return;
        try{
            JobScheduler scheduler=c.getSystemService(JobScheduler.class);
            if(!enabled){scheduler.cancel(ID);return;}
            if(scheduler.getPendingJob(ID)!=null)return;
            JobInfo job=new JobInfo.Builder(ID,new ComponentName(c,RecoveryJob.class))
                .setPeriodic(15*60*1000L).setPersisted(true).build();
            Journal.add(c,scheduler.schedule(job)==JobScheduler.RESULT_SUCCESS?"RECOVERY_ARMED":"RECOVERY_REJECTED");
        }catch(RuntimeException e){Journal.add(c,"RECOVERY_ERROR "+e.getClass().getSimpleName());}
    }
    @Override public boolean onStartJob(JobParameters p){
        if(!WakeService.running&&Config.needed(this)){
            Journal.add(this,"JOB_RECOVERY");
            try{Config.start(this,"restart");}
            catch(RuntimeException e){Journal.add(this,"JOB_START_ERROR "+e.getClass().getSimpleName());}
        }
        return false;
    }
    @Override public boolean onStopJob(JobParameters p){return false;}
}
