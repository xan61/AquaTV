package dev.aquatv.launcher;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

// Never forward a stale task that Android placed behind the current activity.
public final class LaunchActivity extends Activity {
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        TextView t=new TextView(this);
        t.setText("AquaTV · Запуск VLC…");
        t.setGravity(android.view.Gravity.CENTER);
        t.setTextSize(24);
        setContentView(t);
    }
    @Override protected void onResume(){
        super.onResume();
        Controller.accept(getIntent().getLongExtra("token",0),this);
        finish();
    }
}
