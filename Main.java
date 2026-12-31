package audio.pulse.boost;
import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.Locale;

public class Main extends Activity {
    static final int BG=0xff0d121a, FG=0xfff6f8ff, DIM=0xffafbed0, MINT=0xff71f5c4, PANEL=0xff202c39;
    LinearLayout body;
    TextView digits,status,db;
    TextView[] chips=new TextView[4];
    TextView action,play;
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
        else show();
    }
    void show(){
        Engine e=Engine.live;
        boolean file=e!=null && e.player!=null;
        level=e==null?level:e.level;
        digits.setText(level+"%");
        db.setText(String.format(Locale.US,"+%.2f dB",Engine.gain(level)/100f));
        bar.setProgress(level-100);meter.invalidate();
        for(int j=0;j<4;j++)style(chips[j],level==125+j*25?MINT:PANEL,level==125+j*25?BG:FG);
        status.setText(e==null?(Engine.error.isEmpty()?"Boost off":Engine.error):file?"Local audio":level==100?"Device media  ·  No gain":"Device media  ·  Boost on");
        action.setText(e==null?"Enable device boost":"Stop & reset");
        style(action,e==null?MINT:0xff364554,e==null?BG:FG);
        play.setVisibility(file?View.VISIBLE:View.GONE);
        if(file)play.setText(!e.ready?"Loading…":e.player.isPlaying()?"Pause":"Play");
    }
    void permissions(){
        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},2);
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);
        setVolumeControlStream(3);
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
        body.addView(meter,-1,d(78));
        digits=label("",66,FG,87);digits.setTypeface(Typeface.create("sans-serif-medium",0));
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
        label("Start with low volume. High levels can damage hearing or distort sound.",13,DIM,66);
        action=button("");action.setOnClickListener(v->{
            if(Engine.live!=null){level=100;stopService(new Intent(this,Engine.class));}
            else{startForegroundService(new Intent(this,Engine.class).putExtra("level",level));permissions();}
        });
        label("",1,FG,10);
        play=button("Play");((LinearLayout.LayoutParams)play.getLayoutParams()).bottomMargin=d(10);play.setOnClickListener(v->{if(Engine.live!=null)Engine.live.toggle();});
        TextView file=button("Open audio file");file.setOnClickListener(v->startActivityForResult(
            new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/*"),1));
        label("Some apps bypass device boost. Open a file to boost it directly.",13,DIM,62);
        show();
    }
    protected void onActivityResult(int r,int code,Intent data){
        super.onActivityResult(r,code,data);
        if(r==1 && code==RESULT_OK && data!=null && data.getData()!=null){
            level=100;startForegroundService(new Intent(this,Engine.class).setData(data.getData()).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));permissions();
        }
    }
    protected void onStart(){super.onStart();Engine.changed=()->{if(Engine.live==null)level=100;show();};if(Engine.live==null)level=100;show();}
    protected void onStop(){Engine.changed=null;super.onStop();}
}
