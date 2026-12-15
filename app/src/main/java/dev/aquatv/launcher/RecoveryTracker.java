package dev.aquatv.launcher;

/** Recognize a sustained link/address outage followed by recovery, not stream health. */
final class RecoveryTracker {
    private long lossSince=-1;
    private boolean seenReady=false;
    void reset(){lossSince=-1;seenReady=false;}
    boolean update(boolean armed,boolean ready,long now){
        if(!armed){reset();return false;}
        if(ready){
            boolean recovered=seenReady&&lossSince>=0&&now-lossSince>=8000;
            seenReady=true;lossSince=-1;return recovered;
        }
        if(seenReady&&lossSince<0)lossSince=now;
        return false;
    }
}
