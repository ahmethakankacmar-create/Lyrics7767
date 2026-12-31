package com.soz.app;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.*;

public class Main extends Activity {
  protected void onCreate(Bundle b) {
    super.onCreate(b);
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(LinearLayout.VERTICAL);
    l.setPadding(48, 200, 48, 48);
    add(l, "1) Üstte gösterme izni", () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
    add(l, "2) Bildirim erişimi izni", () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
    add(l, "Sözü yukarı al", () -> move(-15));
    add(l, "Sözü aşağı al", () -> move(15));
    add(l, "Duraklat / Devam et", this::toggle);
    add(l, "Söz geç kalıyor: 1 sn öne al", () -> shift(1000));
    add(l, "Söz erken geliyor: 1 sn geciktir", () -> shift(-1000));
    setContentView(l);
  }
  void add(LinearLayout l, String t, Runnable r) {
    Button x = new Button(this);
    x.setText(t);
    x.setOnClickListener(v -> r.run());
    l.addView(x);
  }
  void toggle() {
    android.media.session.MediaController c = Svc.ctl;
    if (c == null || c.getPlaybackState() == null) { say("Önce bir şarkı çal"); return; }
    if (c.getPlaybackState().getState() == android.media.session.PlaybackState.STATE_PLAYING) c.getTransportControls().pause();
    else c.getTransportControls().play();
  }
  void shift(long d) {
    if (Svc.song.isEmpty()) { say("Önce bir şarkı çal"); return; }
    android.content.SharedPreferences p = getSharedPreferences("s", 0);
    long v = p.getLong("o_" + Svc.song, 0) + d;
    p.edit().putLong("o_" + Svc.song, v).apply();
    say("Bu şarkı için ayar: " + (v / 1000) + " sn");
  }
  void say(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }
  void move(int d) {
    android.content.SharedPreferences p = getSharedPreferences("s", 0);
    p.edit().putInt("y", Math.max(0, p.getInt("y", 232) + d)).apply();
  }
}
