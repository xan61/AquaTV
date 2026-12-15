package dev.aquatv.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.ViewGroup;
import android.widget.*;

final class Ui {
    static int dp(Activity a,int v){return (int)(v*a.getResources().getDisplayMetrics().density+0.5f);}
    static LinearLayout screen(Activity a){
        ScrollView scroll=new ScrollView(a); scroll.setFillViewport(true);
        LinearLayout l=new LinearLayout(a);l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(dp(a,28),dp(a,22),dp(a,28),dp(a,24));
        scroll.addView(l,new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));a.setContentView(scroll);return l;
    }
    static TextView text(Activity a,LinearLayout l,String s,int sp){TextView t=new TextView(a);t.setText(s);t.setTextSize(sp);t.setPadding(0,dp(a,4),0,dp(a,4));l.addView(t);return t;}
    private static final int[][] STATES={
        {-android.R.attr.state_enabled},{android.R.attr.state_pressed},
        {android.R.attr.state_focused},{android.R.attr.state_hovered},{}
    };
    private static final int[] FILL={0xFF34414B,0xFF35E2C2,0xFFFFD54A,0xFF295774,0xFF112C40};
    private static final int[] INK={0xFFCCD4DA,0xFF071926,0xFF071926,0xFFFFFFFF,0xFFFFFFFF};
    private static final int[] EDGE={0xFF617784,0xFFFFFFFF,0xFFFFFFFF,0xFF90E4FF,0xFF7396AB};

    private static void contrast(Activity a,Button b,boolean compact){
        StateListDrawable background=new StateListDrawable();
        for(int i=0;i<STATES.length;i++){
            GradientDrawable shape=new GradientDrawable();
            shape.setCornerRadius(dp(a,7));
            shape.setColor(FILL[i]);
            shape.setStroke(dp(a,i==1||i==2?3:1),EDGE[i]);
            background.addState(STATES[i],shape);
        }
        b.setStateListAnimator(null);
        b.setBackgroundTintList(null);
        b.setBackground(background);
        b.setTextColor(new ColorStateList(STATES,INK));
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextSize(compact?15:16);
        b.setAllCaps(false);
        b.setFocusable(true);
        b.setMinHeight(dp(a,compact?42:46));
        int side=dp(a,compact?10:16);
        b.setPadding(side,dp(a,8),side,dp(a,8));
    }
    static Button button(Activity a,LinearLayout l,String s,Runnable r){
        Button b=new Button(a);b.setText(s);contrast(a,b,false);
        b.setOnClickListener(v->r.run());
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin=dp(a,6);
        l.addView(b,p);
        return b;
    }
    static AlertDialog.Builder alert(Activity a){
        return new AlertDialog.Builder(a){
            @Override public AlertDialog create(){
                AlertDialog dialog=super.create();
                dialog.setOnShowListener(ignored->{
                    for(int id:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){
                        Button b=dialog.getButton(id);
                        if(b!=null)contrast(a,b,true);
                    }
                });
                return dialog;
            }
        };
    }
    static void toast(Activity a,String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
}
