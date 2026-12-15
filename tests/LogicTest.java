package dev.aquatv.launcher;

public final class LogicTest {
    static int checks;
    static void expect(boolean v,String name){checks++;if(!v)throw new AssertionError(name);}
    public static void main(String[] args){
        String[] valid={"udp://@239.255.42.1:5000","udp://@239.255.42.2:5000","udp://@239.255.42.3:5000","udp://@239.255.42.4:5000","udp://@239.255.42.5:5000","udp://@239.255.42.6:5000","udp://@239.255.42.7:5000","udp://@239.255.42.8:5001","udp://@239.255.42.9:5001","udp://@239.255.42.1:5000?username=a&password=b","rtp://@239.255.42.1:5000","rtsp://192.0.2.10:8554/tv01","rtsp://user:p%40ss@host.local/live","rtsp://host/live","rtsps://host:322/live","http://host/live.m3u8","https://host/live.m3u8?token=abc","rtsp://[2001:db8::1]:8554/live","udp://@[ff15::1]:5000"};
        for(String s:valid)expect(StreamUrl.valid(s),s);
        String[] invalid={null,"","udp://@239.255.42.1","udp://@239.255.42.256:5000","udp://@239.255.42.1:0","udp://@239.255.42.1:65536","udp://@239.255.42.1:5000/path","udp://user:pass@239.255.42.1:5000","rtsp://","rtsp://host:","rtsp://host:65536/live","rtsp://host:abc/live","rtsp://host/a b","http://host/live#fragment","file:///etc/passwd","intent://host","javascript:alert(1)"};
        for(String s:invalid)expect(!StreamUrl.valid(s),"reject "+s);
        expect(LaunchPolicy.decide(false,true,true,false,true,true,true)==LaunchPolicy.Decision.DISABLED,"disabled");
        expect(LaunchPolicy.decide(true,false,true,false,true,true,true)==LaunchPolicy.Decision.INVALID_URL,"invalid");
        expect(LaunchPolicy.decide(true,true,false,false,true,false,true)==LaunchPolicy.Decision.WAIT_SCREEN,"boot asleep");
        expect(LaunchPolicy.decide(true,true,true,true,true,true,true)==LaunchPolicy.Decision.WAIT_SETTINGS,"settings visible");
        expect(LaunchPolicy.decide(true,true,true,false,false,false,true)==LaunchPolicy.Decision.WAIT_NETWORK,"wait lan");
        expect(LaunchPolicy.decide(true,true,true,false,true,false,false)==LaunchPolicy.Decision.NEED_OVERLAY,"background no permission");
        expect(LaunchPolicy.decide(true,true,true,false,true,true,false)==LaunchPolicy.Decision.LAUNCH,"visible home");
        expect(LaunchPolicy.decide(true,true,true,false,true,false,true)==LaunchPolicy.Decision.LAUNCH,"overlay");
        RecoveryTracker r=new RecoveryTracker();
        expect(!r.update(true,false,0),"no initial link");expect(!r.update(true,true,10000),"initial link not recovery");
        expect(!r.update(true,false,12000),"link loss");expect(!r.update(true,true,14000),"short outage ignored");
        expect(!r.update(true,false,20000),"sustained loss starts");expect(!r.update(true,false,28000),"still down");
        expect(r.update(true,true,30000),"recovered");expect(!r.update(true,true,31000),"single recovery");
        expect(!r.update(false,false,32000),"disabled");expect(!r.update(true,true,40000),"no stale recovery");
        expect(LaunchPolicy.background(28,false,false),"Android 9");
        expect(!LaunchPolicy.background(29,false,false),"Android 10 restrictions");
        expect(LaunchPolicy.background(35,false,true),"try default HOME");
        expect(LaunchPolicy.background(34,true,false),"overlay path");
        expect(!LaunchPolicy.handled(101,100,true),"new boot");
        expect(LaunchPolicy.handled(101,101,false),"same boot after process death");
        expect(LaunchPolicy.handled(-1,-2,true),"no boot count fallback");
        LaunchPolicy.Queue q=new LaunchPolicy.Queue();
        q.schedule("boot",0,20);
        q.sleep();
        expect(!q.ready(25000),"sleep pauses boot");
        expect(q.wake(25000,true,3),"wake during boot");
        expect(!q.ready(27999)&&q.ready(28000),"wake delay respected");
        expect("boot".equals(q.reason),"one pending boot");
        q.cancel();
        expect(!q.ready(40000),"manual cancellation");
        expect(!q.wake(41000,true,0),"duplicate ON");
        q.sleep();
        expect(q.wake(42000,true,0)&&q.ready(42000),"zero delay wake");
        q.sleep();
        expect(q.reason==null,"cancel stale wake");
        expect(!q.wake(43000,false,5)&&!q.ready(55000),"wake disabled");
        q.schedule("boot",60000,20);
        q.sleep(); q.wake(61000,false,5);
        expect(!q.ready(79999)&&q.ready(80000),"boot survives disabled wake");
        q.sleep(); q.wake(62000,true,3);
        expect(!q.ready(65000)&&q.ready(80000),"wake cannot shorten boot delay");
        expect(LaunchPolicy.startBoot(true,true,false,true,false),"initial HOME setup");
        expect(!LaunchPolicy.startBoot(false,true,false,true,false),"repeat HOME returns menu");
        expect(LaunchPolicy.startBoot(false,false,false,true,false),"HOME without broadcast");
        expect(!LaunchPolicy.startBoot(false,true,false,true,true),"late BOOT after HOME");
        expect(!LaunchPolicy.startBoot(true,true,false,false,false),"disabled on first HOME");
        expect(LaunchPolicy.startBoot(false,true,true,true,false),"interrupted countdown");
        System.out.println("PASS: "+checks+" checks (URL, launch policy, network recovery, boot/wake queue)");
    }
}
