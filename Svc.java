package com.soz.app;
import android.content.ComponentName;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.media.MediaMetadata;
import android.media.session.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.view.*;
import android.widget.TextView;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.regex.*;
import org.json.*;

public class Svc extends NotificationListenerService {
  final Handler h = new Handler(Looper.getMainLooper());
  android.widget.LinearLayout view;
  long shown;
  static String song = "";
  static boolean hidden, reload;
  TreeMap<Long, String> lines = new TreeMap<>();
  String status = "";

  public void onListenerConnected() { h.removeCallbacks(tick); h.post(tick); }
  public void onListenerDisconnected() { h.removeCallbacks(tick); hide(); }

  final Runnable tick = new Runnable() {
    public void run() {
      try { update(); } catch (Exception e) { hide(); }
      h.postDelayed(this, 250);
    }
  };

  void update() {
    if (hidden) { hide(); return; }
    if (!((android.media.AudioManager) getSystemService(AUDIO_SERVICE)).isMusicActive()) { hide(); return; }
    MediaSessionManager m = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
    for (MediaController c : m.getActiveSessions(new ComponentName(this, Svc.class))) {
      PlaybackState s = c.getPlaybackState();
      MediaMetadata d = c.getMetadata();
      if (s == null || d == null || s.getState() != PlaybackState.STATE_PLAYING) continue;
      String title = d.getString(MediaMetadata.METADATA_KEY_TITLE);
      String artist = d.getString(MediaMetadata.METADATA_KEY_ARTIST);
      if (title == null || artist == null) continue;
      long dur = d.getLong(MediaMetadata.METADATA_KEY_DURATION) / 1000;
      String key = title + "|" + artist;
      if (!key.equals(song) || reload) {
        reload = false;
        song = key;
        lines = new TreeMap<>();
        status = "Söz aranıyor…";
        new Thread(() -> load(key, title, artist, dur)).start();
      }
      long pos = getSharedPreferences("s", 0).getLong("o_" + key, 0) + s.getPosition() + (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
      Map.Entry<Long, String> e = lines.floorEntry(pos);
      Map.Entry<Long, String> nx = e == null ? lines.firstEntry() : lines.higherEntry(e.getKey());
      Map.Entry<Long, String> pv = e == null ? null : lines.lowerEntry(e.getKey());
      show(nx == null ? "" : nx.getValue(), lines.isEmpty() ? status : e == null ? "♪" : e.getValue(),
          pv == null ? "" : pv.getValue(), e == null ? -1 : e.getKey());
      return;
    }
    hide();
  }

  void load(String key, String title, String artist, long dur) {
    TreeMap<Long, String> out = new TreeMap<>();
    String msg = "Zamanlı söz bulunamadı: " + title + " / " + artist;
    try {
      String ar = artist.replace(" - Topic", "").split("(?i),| feat| ft\\.| & ")[0].trim();
      String t = title.replaceAll("(?i)\\.(mp3|m4a)$|\\(.*?\\)|\\[.*?\\]|\\|.*$|\\s(feat\\.?|ft\\.)\\s.*$|official.*$", "").trim();
      List<String> names = new ArrayList<>();
      for (String part : t.split(" [-–—:] "))
        if (!part.equalsIgnoreCase(ar) && !part.matches("(?i).*(five nights|fnaf|\\bsong\\b|animation|lyric|music video).*") && !norm(part).isEmpty())
          names.add(part.trim());
      if (names.isEmpty()) names.add(t);
      for (String n : new ArrayList<>(names))
        for (int i = n.indexOf('ş'); i >= 0; i = n.indexOf('ş', i + 1))
          names.add(n.substring(0, i) + "ş" + n.substring(i));
      List<String> queries = new ArrayList<>();
      for (String n : names) {
        queries.add("track_name=" + Uri.encode(n) + "&artist_name=" + Uri.encode(ar));
        queries.add("q=" + Uri.encode(n + " " + ar));
        queries.add("q=" + Uri.encode(n));
      }
      String best = getSharedPreferences("c2", 0).getString(key, null);
      String plain = null, loose = null;
      boolean licensed = false;
      if (best == null) { best = musixmatch(names.get(0), ar, dur); licensed = best != null; }
      if (best == null) for (String q : queries) {
        JSONArray a = new JSONArray(get("https://lrclib.net/api/search?" + q));
        double diff = 10;
        for (int i = 0; i < a.length(); i++) {
          JSONObject o = a.getJSONObject(i);
          String found = norm(o.optString("trackName"));
          if (names.stream().noneMatch(n -> found.contains(norm(n)))) continue;
          double x = dur > 0 ? Math.abs(o.optDouble("duration") - dur) : 0;
          if (loose == null && !o.isNull("syncedLyrics") && o.optString("artistName").contains(ar) && names.stream().anyMatch(o.optString("trackName")::equalsIgnoreCase)) loose = o.getString("syncedLyrics");
          if (!o.isNull("syncedLyrics") && x < diff) { diff = x; best = o.getString("syncedLyrics"); }
          if (plain == null && (x < 20 || names.stream().anyMatch(o.optString("trackName")::equalsIgnoreCase)) && !o.isNull("plainLyrics")) plain = o.getString("plainLyrics");
        }
        if (best != null) break;
      }
      if (best == null) best = loose;
      if (best == null && plain != null) {
        String[] rows = plain.split("\n");
        double step = dur > 0 ? dur * 0.85 / rows.length : 4;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rows.length; i++) {
          double at = (dur > 0 ? dur * 0.08 : 0) + i * step;
          sb.append(String.format(Locale.US, "[%d:%05.2f]%s\n", (int) at / 60, at % 60, rows[i]));
        }
        best = sb.toString();
      }
      if (best != null) {
        if (!licensed) getSharedPreferences("c2", 0).edit().putString(key, best).apply();
        Pattern p = Pattern.compile("\\[(\\d+):(\\d+(?:\\.\\d+)?)\\](.*)");
        for (String row : best.split("\n")) {
          Matcher r = p.matcher(row);
          if (!r.find()) continue;
          long ms = Long.parseLong(r.group(1)) * 60000 + (long) (Double.parseDouble(r.group(2)) * 1000);
          String text = r.group(3).trim();
          out.put(ms, text.isEmpty() ? "♪" : text);
        }
      }
    } catch (Exception e) { msg = "Bağlantı hatası"; }
    final String f = msg;
    h.post(() -> { if (key.equals(song)) { lines = out; status = f; } });
  }

  // Official Musixmatch API; used only when the user has entered their own key.
  // Results are not cached, and the required copyright line and tracking pixel are honoured.
  String musixmatch(String track, String artist, long dur) {
    String apiKey = getSharedPreferences("s", 0).getString("mxm", "");
    if (apiKey.isEmpty()) return null;
    try {
      String url = "https://api.musixmatch.com/ws/1.1/matcher.subtitle.get?subtitle_format=lrc&q_track=" + Uri.encode(track)
          + "&q_artist=" + Uri.encode(artist) + "&apikey=" + Uri.encode(apiKey);
      if (dur > 0) url += "&f_subtitle_length=" + dur + "&f_subtitle_length_max_deviation=5";
      JSONObject sub = new JSONObject(get(url)).getJSONObject("message").getJSONObject("body").getJSONObject("subtitle");
      String lrc = sub.getString("subtitle_body");
      if (lrc.isEmpty()) return null;
      String note = sub.optString("lyrics_copyright").replace("\n", " ").trim();
      if (!note.isEmpty() && !lrc.startsWith("[00:00.00]")) lrc = "[00:00.00]" + note + "\n" + lrc;
      else if (!note.isEmpty()) lrc += "\n[" + String.format(Locale.US, "%02d:%02d.00", Math.max(0, dur - 4) / 60, Math.max(0, dur - 4) % 60) + "]" + note;
      String pixel = sub.optString("pixel_tracking_url");
      if (!pixel.isEmpty()) try { get(pixel); } catch (Exception ignored) {}
      return lrc;
    } catch (Exception e) { return null; }
  }

  static String norm(String x) {
    return x.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
  }

  String get(String url) throws IOException {
    HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
    c.setConnectTimeout(10000);
    c.setReadTimeout(15000);
    c.setRequestProperty("User-Agent", "SozApp/1.0");
    try (Scanner s = new Scanner(c.getInputStream(), "UTF-8")) {
      return s.useDelimiter("\\A").next();
    }
  }

  void show(String next, String cur, String prev, long id) {
    if (!Settings.canDrawOverlays(this)) return;
    WindowManager w = (WindowManager) getSystemService(WINDOW_SERVICE);
    android.content.SharedPreferences sp = getSharedPreferences("s", 0);
    int y = sp.getInt("y", 232);
    if (view == null) {
      view = new android.widget.LinearLayout(this);
      view.setOrientation(android.widget.LinearLayout.VERTICAL);
      for (int i = 0; i < 3; i++) {
        TextView t = new TextView(this);
        t.setTextSize(i == 1 ? 16 : 13);
        t.setGravity(Gravity.CENTER);
        t.setPadding(24, 6, 24, 6);
        t.setAlpha(i == 1 ? 1f : 0.45f);
        t.setShadowLayer(4, 1, 1, Color.BLACK);
        view.addView(t, -1, -2);
      }
      WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -2,
          WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
              | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
      p.gravity = Gravity.TOP;
      p.y = y;
      p.alpha = 0.8f;
      w.addView(view, p);
      shown = id;
    }
    WindowManager.LayoutParams p = (WindowManager.LayoutParams) view.getLayoutParams();
    if (p.y != y) { p.y = y; w.updateViewLayout(view, p); }
    int[] backs = {0xFF000000, 0xB0000000, 0x60000000, 0x00000000};
    view.setBackgroundColor(backs[sp.getInt("b", 0)]);
    view.setAlpha(sp.getInt("alfa", 100) / 100f);
    boolean three = sp.getBoolean("anim", true);
    String[] texts = {next, cur, prev};
    boolean slide = three && id != shown;
    shown = id;
    for (int i = 0; i < 3; i++) {
      TextView t = (TextView) view.getChildAt(i);
      t.setTextColor(sp.getInt("renk", Color.WHITE));
      t.setText(texts[i]);
      t.setVisibility(i == 1 || three ? View.VISIBLE : View.GONE);
      if (slide) {
        t.setTranslationY(-view.getChildAt(1).getHeight());
        t.animate().translationY(0).setDuration(300);
      }
    }
  }

  void hide() {
    if (view == null) return;
    ((WindowManager) getSystemService(WINDOW_SERVICE)).removeView(view);
    view = null;
  }
}
