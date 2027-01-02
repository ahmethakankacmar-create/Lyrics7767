package com.soz.app;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.*;
import java.net.*;
import java.util.Scanner;
import org.json.*;

public class Main extends Activity {
  SharedPreferences p;
  LinearLayout root, card;

  protected void onCreate(Bundle b) {
    setTheme(android.R.style.Theme_Material_NoActionBar);
    super.onCreate(b);
    p = getSharedPreferences("s", 0);
    root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setPadding(40, 60, 40, 60);
    text(root, "♪ Söz", 34, 0xFF1ED760);

    card("Şarkı ara");
    EditText input = new EditText(this);
    input.setHint("Şarkı veya sanatçı adı");
    input.setSingleLine(true);
    card.addView(input);
    LinearLayout results = new LinearLayout(this);
    results.setOrientation(LinearLayout.VERTICAL);
    button("Ara", () -> search(input.getText().toString().trim(), results));
    card.addView(results);

    card("Söz kaynağı");
    text(card, "Musixmatch API anahtarı (isteğe bağlı, senkron söz için ücretli plan gerekir). Boşsa LRCLIB kullanılır.", 14, Color.LTGRAY);
    EditText apiKey = new EditText(this);
    apiKey.setSingleLine(true);
    apiKey.setHint("API anahtarı");
    apiKey.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
    apiKey.setText(p.getString("mxm", ""));
    card.addView(apiKey);
    button("Anahtarı kaydet", () -> {
      p.edit().putString("mxm", apiKey.getText().toString().trim()).apply();
      getSharedPreferences("c2", 0).edit().clear().apply();
      Svc.reload = true;
      say("Kaydedildi");
    });

    card("İzinler");
    button("Üstte gösterme izni", () -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
    button("Bildirim erişimi izni", () -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));

    card("Görünüm");
    button("Sözü gizle / göster", () -> { Svc.hidden = !Svc.hidden; say(Svc.hidden ? "Söz gizlendi" : "Söz gösteriliyor"); });
    button("3 satırlı animasyonu aç / kapat", () -> p.edit().putBoolean("anim", !p.getBoolean("anim", true)).apply());
    button("Arka planı değiştir", () -> p.edit().putInt("b", (p.getInt("b", 0) + 1) % 4).apply());
    button("Yukarı al", () -> move(-15));
    button("Aşağı al", () -> move(15));

    card("Zamanlama");
    button("Söz geç kalıyor: 1 sn öne al", () -> shift(1000));
    button("Söz erken geliyor: 1 sn geciktir", () -> shift(-1000));

    card("Yazı rengi ve saydamlık");
    TextView sample = text(card, "Örnek yazı: tablodan renk seç", 18, p.getInt("renk", Color.WHITE));
    View table = new View(this) {
      protected void onDraw(Canvas c) {
        Paint q = new Paint();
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
    card.addView(table, -1, 500);
    TextView label = text(card, "Saydamlık: " + p.getInt("alfa", 100), 14, Color.LTGRAY);
    SeekBar bar = new SeekBar(this);
    bar.setMin(1);
    bar.setMax(100);
    bar.setProgress(p.getInt("alfa", 100));
    bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
      public void onProgressChanged(SeekBar s, int v, boolean u) {
        p.edit().putInt("alfa", v).apply();
        label.setText("Saydamlık: " + v);
      }
      public void onStartTrackingTouch(SeekBar s) {}
      public void onStopTrackingTouch(SeekBar s) {}
    });
    card.addView(bar);

    ScrollView sc = new ScrollView(this);
    sc.setBackgroundColor(0xFF121212);
    sc.addView(root);
    setContentView(sc);
  }

  void card(String title) {
    card = new LinearLayout(this);
    card.setOrientation(LinearLayout.VERTICAL);
    card.setPadding(32, 24, 32, 32);
    card.setBackground(round(0xFF1E1E1E));
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = 32;
    root.addView(card, lp);
    text(card, title, 18, Color.WHITE);
  }
  GradientDrawable round(int color) {
    GradientDrawable g = new GradientDrawable();
    g.setColor(color);
    g.setCornerRadius(40);
    return g;
  }
  TextView text(LinearLayout l, String s, int size, int color) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setPadding(8, 16, 8, 16);
    l.addView(t);
    return t;
  }
  void button(String s, Runnable r) {
    Button x = new Button(this);
    x.setText(s);
    x.setAllCaps(false);
    x.setTextColor(Color.WHITE);
    x.setBackground(round(0xFF2C2C2C));
    x.setOnClickListener(v -> r.run());
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = 16;
    card.addView(x, lp);
  }
  void search(String q, LinearLayout out) {
    if (q.isEmpty()) return;
    out.removeAllViews();
    text(out, "Aranıyor…", 14, Color.LTGRAY);
    new Thread(() -> {
      try {
        HttpURLConnection c = (HttpURLConnection) new URL("https://lrclib.net/api/search?q=" + Uri.encode(q)).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        c.setRequestProperty("User-Agent", "SozApp/1.0");
        String body;
        try (Scanner s = new Scanner(c.getInputStream(), "UTF-8")) { body = s.useDelimiter("\\A").next(); }
        JSONArray a = new JSONArray(body);
        runOnUiThread(() -> {
          out.removeAllViews();
          if (a.length() == 0) text(out, "Sonuç yok", 14, Color.LTGRAY);
          for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o.isNull("plainLyrics") && o.isNull("syncedLyrics")) continue;
            String name = o.optString("trackName") + " — " + o.optString("artistName");
            TextView t = text(out, name + (o.isNull("syncedLyrics") ? "\nDüz söz" : "\n● Zamanlı"), 15, Color.WHITE);
            t.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(name)
                .setMessage(o.optString("plainLyrics")).setPositiveButton("Kapat", null)
                .setNeutralButton("Çalan şarkıda kullan", (d, w) -> {
                  if (o.isNull("syncedLyrics")) { say("Bu sonuç zamanlı değil"); return; }
                  if (Svc.song.isEmpty()) { say("Önce bir şarkı çal"); return; }
                  getSharedPreferences("c2", 0).edit().putString(Svc.song, o.optString("syncedLyrics")).apply();
                  Svc.reload = true;
                  say("Kaydedildi");
                }).show());
          }
        });
      } catch (Exception e) {
        runOnUiThread(() -> { out.removeAllViews(); text(out, "Bağlantı hatası", 14, Color.LTGRAY); });
      }
    }).start();
  }
  static int color(int x, int y) {
    if (y == 0) return Color.HSVToColor(new float[]{0, 0, x / 11f});
    float sat = y < 5 ? y / 4f : 1f, val = y < 5 ? 1f : 1f - (y - 4) * 0.2f;
    return Color.HSVToColor(new float[]{x * 30, sat, val});
  }
  void shift(long d) {
    if (Svc.song.isEmpty()) { say("Önce bir şarkı çal"); return; }
    long v = p.getLong("o_" + Svc.song, 0) + d;
    p.edit().putLong("o_" + Svc.song, v).apply();
    say("Bu şarkı için ayar: " + (v / 1000) + " sn");
  }
  void say(String t) { Toast.makeText(this, t, Toast.LENGTH_SHORT).show(); }
  void move(int d) { p.edit().putInt("y", Math.max(0, p.getInt("y", 232) + d)).apply(); }
}
