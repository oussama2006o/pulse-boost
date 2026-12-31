package audio.pulse.boost;

import android.app.*;
import android.content.*;
import android.media.*;
import android.media.audiofx.*;
import android.os.*;
import java.util.*;

public class Engine extends Service {
    static { System.loadLibrary("pulse"); }
    static native int gain(int percent);
    static Engine live;
    static Runnable changed;
    static final String OPEN=AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION;
    static final String CLOSE=AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION;
    final Map<Integer,AudioEffect> effects=new HashMap<>();
    final Set<Integer> sessions=new HashSet<>();
    int level=100;
    boolean dynamics;
    AudioManager audio;
    final Handler handler=new Handler(Looper.getMainLooper());
    final Runnable update=this::report;
    final BroadcastReceiver receiver=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){
            String action=i.getAction();
            if(AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(action)){stopSelf();return;}
            int id=i.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION,-1);
            if(id<=0)return;
            if(OPEN.equals(action)){
                int kind=i.getIntExtra(AudioEffect.EXTRA_CONTENT_TYPE,AudioEffect.CONTENT_TYPE_MUSIC);
                if(kind==AudioEffect.CONTENT_TYPE_VOICE || sessions.size()>=12 || !sessions.add(id))return;
            }else if(!CLOSE.equals(action) || !sessions.remove(id))return;
            reconnect();
        }
    };
    final AudioManager.AudioPlaybackCallback callback=new AudioManager.AudioPlaybackCallback(){
        public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> configs){
            if(level>100 && effects.isEmpty() && audio.isMusicActive())reconnect();
            else refreshSoon();
        }
    };
    static void refresh(){if(changed!=null)changed.run();}
    public IBinder onBind(Intent i){return null;}
    public void onCreate(){
        super.onCreate();
        live=this;
        audio=getSystemService(AudioManager.class);
        dynamics=getSharedPreferences("settings",0).getBoolean("dynamics",Build.VERSION.SDK_INT>=28);
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel("controls","Boost controls",NotificationManager.IMPORTANCE_LOW));
        IntentFilter filter=new IntentFilter(OPEN);
        filter.addAction(CLOSE);
        filter.addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(receiver,filter,RECEIVER_EXPORTED);
        else registerReceiver(receiver,filter);
        audio.registerAudioPlaybackCallback(callback,handler);
    }
    String state(){
        if(level==100)return "Ready · No extra gain";
        if(effects.isEmpty())return "Effect unavailable · Switch mode";
        if(!audio.isMusicActive())return "Waiting for media";
        return effects.containsKey(0)?"Playing · System mix requested":"Playing · Player session attached";
    }
    Notification.Action control(String name,String cmd){
        Intent i=new Intent(this,Engine.class).setAction(cmd);
        return new Notification.Action.Builder(null,name,PendingIntent.getService(this,0,i,PendingIntent.FLAG_IMMUTABLE)).build();
    }
    void report(){
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        startForeground(1,new Notification.Builder(this,"controls").setSmallIcon(R.drawable.wave)
            .setContentTitle("Pulse Boost  ·  "+level+"%").setContentText(state())
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(control("−10%","down")).addAction(control("+10%","up"))
            .addAction(control("Stop","stop")).build());
    }
    void refreshSoon(){
        refresh();
        handler.removeCallbacks(update);
        handler.postDelayed(update,220);
    }
    void release(AudioEffect fx){
        try{if(fx.hasControl())fx.setEnabled(false);}catch(RuntimeException ignored){}
        fx.release();
    }
    void clear(){
        for(AudioEffect fx:effects.values())release(fx);
        effects.clear();
    }
    void configure(AudioEffect fx){
        if(!fx.hasControl())throw new IllegalStateException();
        int mb=gain(level);
        if(fx instanceof LoudnessEnhancer){
            LoudnessEnhancer le=(LoudnessEnhancer)fx;
            le.setTargetGain(mb);
            if(Math.abs(le.getTargetGain()-mb)>1)throw new IllegalStateException();
        }else if(Build.VERSION.SDK_INT>=28){
            DynamicsProcessing dp=(DynamicsProcessing)fx;
            dp.setInputGainAllChannelsTo(mb/100f);
            if(Math.abs(dp.getInputGainByChannelIndex(0)-mb/100f)>.05f)throw new IllegalStateException();
        }
        if(!fx.getEnabled() && fx.setEnabled(true)!=AudioEffect.SUCCESS)throw new IllegalStateException();
        if(!fx.getEnabled())throw new IllegalStateException();
    }
    void attach(int id){
        AudioEffect fx=null;
        try{
            fx=dynamics && Build.VERSION.SDK_INT>=28?new DynamicsProcessing(id):new LoudnessEnhancer(id);
            configure(fx);
            effects.put(id,fx);
            fx.setControlStatusListener((effect,control)->{
                if(!control && effects.remove(id,effect)){effect.release();refreshSoon();}
            });
        }catch(RuntimeException e){if(fx!=null)release(fx);}
    }
    void reconnect(){
        clear();
        if(level>100){
            // Never apply gain twice to both the player and the output mix.
            for(int id:sessions)attach(id);
            if(effects.isEmpty())attach(0);
        }
        refreshSoon();
    }
    void apply(int percent){
        level=Math.max(100,Math.min(200,percent));
        if(level==100 || effects.isEmpty()){reconnect();return;}
        try{for(AudioEffect fx:effects.values())configure(fx);}
        catch(RuntimeException e){reconnect();return;}
        refreshSoon();
    }
    public int onStartCommand(Intent i,int flags,int id){
        if(i==null || "stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        report();
        String cmd=i.getAction();
        apply("up".equals(cmd)?level+10:"down".equals(cmd)?level-10:i.getIntExtra("level",level));
        return START_NOT_STICKY;
    }
    public void onDestroy(){
        handler.removeCallbacksAndMessages(null);
        audio.unregisterAudioPlaybackCallback(callback);
        unregisterReceiver(receiver);
        clear();live=null;refresh();super.onDestroy();
    }
}
