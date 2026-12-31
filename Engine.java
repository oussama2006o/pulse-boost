package audio.pulse.boost;
import android.app.*;
import android.content.*;
import android.media.*;
import android.media.audiofx.*;
import android.os.*;
import android.net.Uri;

public class Engine extends Service {
    static {System.loadLibrary("pulse");}
    static native int gain(int percent);
    static Engine live;
    static Runnable changed;
    static String error="";
    int level=100;
    LoudnessEnhancer effect;
    MediaPlayer player;
    boolean ready;
    AudioManager audio;
    AudioFocusRequest focus;
    final BroadcastReceiver route=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){stopSelf();}
    };
    static void refresh(){if(changed!=null)changed.run();}
    public IBinder onBind(Intent i){return null;}
    public void onCreate(){
        super.onCreate();
        live=this;
        audio=getSystemService(AudioManager.class);
        focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setOnAudioFocusChangeListener(v->{if(v<0 && ready && player.isPlaying()){player.pause();refresh();}}).build();
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel("boost","Playback and boost",NotificationManager.IMPORTANCE_LOW));
        IntentFilter filter=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(route,filter,RECEIVER_NOT_EXPORTED);
        else registerReceiver(route,filter);
    }
    void report(){
        PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,Engine.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE);
        startForeground(1,new Notification.Builder(this,"boost").setSmallIcon(R.drawable.pulse)
            .setContentTitle("Pulse Boost  ·  "+level+"%").setContentText(player==null?"Device media":"Local audio")
            .setContentIntent(open).setOngoing(true).setOnlyAlertOnce(true)
            .addAction(new Notification.Action.Builder(null,"Stop",stop).build()).build());
        refresh();
    }
    void clear(){
        ready=false;
        if(effect!=null){effect.release();effect=null;}
        if(player!=null){player.release();player=null;audio.abandonAudioFocusRequest(focus);}
    }
    void fail(String msg){error=msg;clear();stopSelf();}
    void apply(int p){
        try{
            level=Math.max(100,Math.min(200,p));
            if(effect==null || !effect.hasControl())throw new IllegalStateException();
            effect.setTargetGain(gain(level));
            if(effect.setEnabled(level>100)!=AudioEffect.SUCCESS || effect.getEnabled()!=(level>100))
                throw new IllegalStateException();
            report();
        }catch(RuntimeException e){fail("Boost unavailable here. Try an audio file.");}
    }
    void toggle(){
        if(!ready)return;
        if(player.isPlaying()){player.pause();audio.abandonAudioFocusRequest(focus);}
        else if(audio.requestAudioFocus(focus)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED)player.start();
        refresh();
    }
    public int onStartCommand(Intent i,int flags,int id){
        if(i==null || "stop".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        clear();error="";level=100;report();
        Uri uri=i.getData();
        try{
            if(uri==null){
                effect=new LoudnessEnhancer(0);
                apply(i.getIntExtra("level",100));
            }else{
                player=new MediaPlayer();
                player.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build());
                player.setDataSource(this,uri);
                effect=new LoudnessEnhancer(player.getAudioSessionId());
                player.setOnPreparedListener(p->{ready=true;refresh();});
                player.setOnCompletionListener(p->{audio.abandonAudioFocusRequest(focus);refresh();});
                player.setOnErrorListener((p,w,e)->{fail("Cannot play this file.");return true;});
                player.prepareAsync();
                apply(100);
            }
        }catch(Exception e){fail(uri==null?"Device boost unavailable. Open a file.":"Cannot boost this file. Try another.");}
        return START_NOT_STICKY;
    }
    public void onDestroy(){
        unregisterReceiver(route);clear();live=null;refresh();super.onDestroy();
    }
}
