package audio.pulse.boost;
import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;
import android.media.AudioManager;

public class Main extends Activity {
    static final int BG=0xff0d121a, FG=0xfff6f8ff, DIM=0xffafbed0, MINT=0xff71f5c4, PANEL=0xff202c39;
    LinearLayout body;
    TextView digits,status,db;
    TextView[] chips=new TextView[4];
    TextView action,mode,volume;
    AudioManager audio;
    SeekBar media;
    boolean requested;
    final Runnable poll=new Runnable(){
        public void run(){
            int v=audio.getStreamVolume(3);
            media.setMax(audio.getStreamMaxVolume(3));
            if(!media.isPressed())media.setProgress(v);
            volume.setText("Media volume    "+v+" / "+media.getMax());
            if(Engine.live!=null)status.setText(Engine.live.state());
            body.postDelayed(this,700);
        }
    };
    SeekBar bar;
    View meter;
    int level=100;
    int d(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    TextView label(String s,int size,int color,int h){
        TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);
        t.setGravity(Gravity.CENTER);t.setIncludeFontPadding(false);
        body.addView(t,-1,d(h));return t;
    }
    void style(TextView t,int bg,int fg){
        GradientDrawable g=new GradientDrawable();g.setColor(bg);g.setCornerRadius(d(16));
        t.setBackground(g);t.setTextColor(fg);t.setTypeface(Typeface.DEFAULT_BOLD);
    }
    TextView button(String s){
        TextView t=label(s,16,FG,50);style(t,PANEL,FG);return t;
    }
    void select(int p){
        level=p;
        Engine e=Engine.live;
        if(e!=null)e.apply(p);
        else if(p>100){
            startForegroundService(new Intent(this,Engine.class).putExtra("level",p));
            permissions();
        }
        show();
    }
    boolean dynamics(){
        return getSharedPreferences("settings",0).getBoolean("dynamics",Build.VERSION.SDK_INT>=28);
    }
    void show(){
        Engine e=Engine.live;
        level=e==null?level:e.level;
        digits.setText(level+"%");
        db.setText(String.format(Locale.US,"Target  +%.2f dB",Engine.gain(level)/100f));
        bar.setProgress(level-100);meter.invalidate();
        for(int j=0;j<4;j++)style(chips[j],level==125+j*25?MINT:PANEL,level==125+j*25?BG:FG);
        status.setText(e==null?(audio.isMusicActive()?"Media playing · Boost off":"Boost off"):e.state());
        action.setText(e==null?"Show notification controls":"Stop & reset boost");
        mode.setText(dynamics()?"Mode: Dynamics   ⇄":"Mode: Loudness   ⇄");
        style(action,e==null?MINT:0xff364554,e==null?BG:FG);
    }
    void permissions(){
        if(!requested && Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
            requested=true;
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},2);
        }
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);
        setVolumeControlStream(3);
        audio=getSystemService(AudioManager.class);
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(BG);scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(0,i.getSystemWindowInsetTop(),0,i.getSystemWindowInsetBottom());return i;});
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setGravity(Gravity.CENTER);
        body.setPadding(d(20),d(12),d(20),d(12));scroll.addView(body);setContentView(scroll);
        TextView title=label("PULSE  /  BOOST",15,MINT,38);title.setLetterSpacing(.16f);title.setTypeface(Typeface.DEFAULT_BOLD);
        status=label("",14,DIM,42);
        meter=new View(this){
            Paint paint=new Paint(1);
            protected void onDraw(Canvas c){
                float step=getWidth()/41f,mid=getHeight()/2f;
                paint.setStrokeWidth(step*.54f);paint.setStrokeCap(Paint.Cap.ROUND);
                for(int j=0;j<41;j++){
                    double x=(j-20)/20.0;
                    float h=(float)(mid*(.09+.8*(1-x*x)*(.55+.45*Math.cos(j*1.29))));
                    paint.setColor(j<=20+(level-100)/5?MINT:0xff344455);
                    c.drawLine((j+.5f)*step,mid-h,(j+.5f)*step,mid+h,paint);
                }
            }
        };
        body.addView(meter,-1,d(48));
        digits=label("",54,FG,68);digits.setTypeface(Typeface.create("sans-serif-medium",0));
        db=label("",17,MINT,29);
        bar=new SeekBar(this);bar.setMax(100);bar.setContentDescription("Extra gain percent");
        bar.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        bar.setThumbTintList(android.content.res.ColorStateList.valueOf(MINT));
        body.addView(bar,-1,d(53));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int v,boolean user){if(user)select(100+v);}
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        LinearLayout row=new LinearLayout(this);body.addView(row,-1,d(44));
        for(int j=0;j<4;j++){
            final int p=125+25*j;
            TextView t=new TextView(this);chips[j]=t;t.setGravity(Gravity.CENTER);t.setText(p+"%");
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1);lp.setMargins(d(3),0,d(3),0);row.addView(t,lp);
            t.setOnClickListener(v->select(p));
        }
        label("Lower media volume first. High levels can damage hearing.",13,DIM,52);
        volume=label("",15,FG,26);
        media=new SeekBar(this);
        media.setContentDescription("Phone media volume");
        media.setEnabled(!audio.isVolumeFixed());
        media.setProgressTintList(android.content.res.ColorStateList.valueOf(MINT));
        media.setThumbTintList(android.content.res.ColorStateList.valueOf(MINT));
        body.addView(media,-1,d(46));
        media.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int v,boolean user){
                if(user){
                    try{audio.setStreamVolume(3,v,0);}catch(SecurityException ignored){}
                    volume.setText("Media volume    "+audio.getStreamVolume(3)+" / "+media.getMax());
                }
            }
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
        });
        action=button("");action.setOnClickListener(v->{
            if(Engine.live!=null){level=100;stopService(new Intent(this,Engine.class));}
            else{startForegroundService(new Intent(this,Engine.class).putExtra("level",100));permissions();}
        });
        label("",1,FG,10);
        mode=button("");
        if(Build.VERSION.SDK_INT<28)mode.setVisibility(View.GONE);
        mode.setOnClickListener(v->{
            boolean next=!dynamics();
            getSharedPreferences("settings",0).edit().putBoolean("dynamics",next).apply();
            if(Engine.live!=null){Engine.live.dynamics=next;Engine.live.reconnect();}
            show();
        });
        label("Drag the top slider to boost. If you hear no change, switch modes. Some outputs bypass both.",13,DIM,68);
        show();
    }
    protected void onStart(){
        super.onStart();
        Engine.changed=()->{if(Engine.live==null)level=100;show();};
        if(Engine.live==null)level=100;
        show();poll.run();
    }
    protected void onStop(){body.removeCallbacks(poll);Engine.changed=null;super.onStop();}
}
