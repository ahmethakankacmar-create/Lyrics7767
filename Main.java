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
    setContentView(l);
  }
  void add(LinearLayout l, String t, Runnable r) {
    Button x = new Button(this);
    x.setText(t);
    x.setOnClickListener(v -> r.run());
    l.addView(x);
  }
  void move(int d) {
    android.content.SharedPreferences p = getSharedPreferences("s", 0);
    p.edit().putInt("y", Math.max(0, p.getInt("y", 232) + d)).apply();
  }
}
