package dev.aquatv.launcher;

final class LaunchPolicy {
    enum Decision { DISABLED, INVALID_URL, WAIT_SCREEN, WAIT_SETTINGS, WAIT_NETWORK, NEED_OVERLAY, LAUNCH }
    static Decision decide(boolean enabled,boolean valid,boolean interactive,boolean editing,boolean network,boolean foreground,boolean allowed) {
        if(!enabled)return Decision.DISABLED;
        if(!valid)return Decision.INVALID_URL;
        if(!interactive)return Decision.WAIT_SCREEN;
        if(editing)return Decision.WAIT_SETTINGS;
        if(!network)return Decision.WAIT_NETWORK;
        if(!foreground&&!allowed)return Decision.NEED_OVERLAY;
        return Decision.LAUNCH;
    }
    static boolean handled(int current,int saved,boolean seen){
        return current>=0?current==saved:seen;
    }
    static boolean startBoot(boolean firstHome, boolean already, boolean restore, boolean enabled, boolean pending){
        return enabled&&!pending&&(firstHome||!already||restore);
    }
    static boolean background(int sdk,boolean overlay,boolean home){
        return sdk<29 || overlay || home;
    }
    static final class Queue {
        String reason;
        long due;
        boolean asleep;
        void schedule(String why,long now,int seconds){
            reason=why;
            due=now+seconds*1000L;
        }
        void cancel(){reason=null;}
        void sleep(){
            asleep=true;
            if(!"boot".equals(reason))cancel();
        }
        boolean wake(long now,boolean enabled,int seconds){
            if(!asleep)return false;
            asleep=false;
            if(!enabled)return false;
            if("boot".equals(reason))due=Math.max(due,now+seconds*1000L);
            else schedule("wake",now,seconds);
            return true;
        }
        boolean ready(long now){return reason!=null&&!asleep&&now>=due;}
    }
}
