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
    add(l, "Sözü gizle / göster", this::toggle);
    add(l, "Söz geç kalıyor: 1 sn öne al", () -> shift(1000));
    add(l, "Söz erken geliyor: 1 sn geciktir", () -> shift(-1000));
    add(l, "Arka plan saydamlığını değiştir", () -> next("b", 4));
    android.content.SharedPreferences p = getSharedPreferences("s", 0);
    TextView sample = new TextView(this);
    sample.setText("Yazı rengi: aşağıdan dokunarak seç");
    sample.setTextSize(18);
    sample.setPadding(16, 24, 16, 24);
    sample.setBackgroundColor(0xFF000000);
    sample.setTextColor(p.getInt("renk", -1));
    l.addView(sample);
    android.view.View table = new android.view.View(this) {
      protected void onDraw(android.graphics.Canvas c) {
        android.graphics.Paint q = new android.graphics.Paint();
        float w = getWidth() / 12f, h = getHeight() / 8f;
        for (int x = 0; x < 12; x++)
          for (int y = 0; y < 8; y++) {
            q.setColor(color(x, y));
            c.drawRect(x * w, y * h, (x + 1) * w, (y + 1) * h, q);
          }
      }
    };
    table.setOnTouchListener((v, e) -> {
      v.getParent().requestDisallowInterceptTouchEvent(true);
      int x = Math.max(0, Math.min(11, (int) (e.getX() * 12 / v.getWidth())));
      int y = Math.max(0, Math.min(7, (int) (e.getY() * 8 / v.getHeight())));
      p.edit().putInt("renk", color(x, y)).apply();
      sample.setTextColor(color(x, y));
      return true;
    });
    l.addView(table, -1, 600);
    TextView label = new TextView(this);
    label.setText("Saydamlık: " + p.getInt("alfa", 100));
    l.addView(label);
    SeekBar bar = new SeekBar(this);
    bar.setMin(1);
    bar.setMax(100);
    bar.setProgress(p.getInt("alfa", 100));
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar b, int v, boolean u) {
        p.edit().putInt("alfa", v).apply();
        label.setText("Saydamlık: " + v);
      }
      public void onStartTrackingTouch(SeekBar b) {}
      public void onStopTrackingTouch(SeekBar b) {}
    });
    l.addView(bar);
    add(l, "3 satırlı animasyonu aç / kapat", () -> p.edit().putBoolean("anim", !p.getBoolean("anim", true)).apply());
    ScrollView sc = new ScrollView(this);
    sc.addView(l);
    setContentView(sc);
  }
  void add(LinearLayout l, String t, Runnable r) {
    Button x = new Button(this);
    x.setText(t);
    x.setOnClickListener(v -> r.run());
    l.addView(x);
  }
  void toggle() {
    Svc.hidden = !Svc.hidden;
    say(Svc.hidden ? "Söz gizlendi" : "Söz gösteriliyor");
  }
  void shift(long d) {
    if (Svc.song.isEmpty()) { say("Önce bir şarkı çal"); return; }
    android.content.SharedPreferences p = getSharedPreferences("s", 0);
    long v = p.getLong("o_" + Svc.song, 0) + d;
    p.edit().putLong("o_" + Svc.song, v).apply();
    say("Bu şarkı için ayar: " + (v / 1000) + " sn");
  }
  void say(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }
  static int color(int x, int y) {
    if (y == 0) return android.graphics.Color.HSVToColor(new float[]{0, 0, (x) / 11f});
    float sat = y < 5 ? y / 4f : 1f, val = y < 5 ? 1f : 1f - (y - 4) * 0.2f;
    return android.graphics.Color.HSVToColor(new float[]{x * 30, sat, val});
  }
  void next(String k, int n) {
    android.content.SharedPreferences p = getSharedPreferences("s", 0);
    p.edit().putInt(k, (p.getInt(k, 0) + 1) % n).apply();
  }
  void move(int d) {
    android.content.SharedPreferences p = getSharedPreferences("s", 0);
    p.edit().putInt("y", Math.max(0, p.getInt("y", 232) + d)).apply();
  }
}
