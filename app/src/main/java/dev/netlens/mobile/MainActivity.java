package dev.netlens.mobile;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class MainActivity extends Activity {
  static final int BG = 0xff081015,
      CARD = 0xff101e27,
      SUB = 0xff1b323e,
      INK = 0xffeff7ff,
      BLUE = 0xff76cfff,
      DIM = 0xffa1b7c4,
      MINT = 0xff5bf2c7,
      AMBER = 0xffffc572,
      ROSE = 0xffff8589;
  final Handler main = new Handler(Looper.getMainLooper());

  Snapshot snap;
  LinearLayout root, body;
  ScrollView scroll;
  final Search search = new Search(this);
  boolean visible, air;

  public void onCreate(Bundle state) {
    super.onCreate(state);
    fonts();
    snap = new Snapshot(this);
    root = new LinearLayout(this);
    root.setOrientation(LinearLayout.VERTICAL);
    root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    root.setBackgroundColor(BG);
    root.setOnApplyWindowInsetsListener(
        (v, i) -> {
          v.setPadding(
              dp(16) + i.getSystemWindowInsetLeft(),
              dp(8) + i.getSystemWindowInsetTop(),
              dp(16) + i.getSystemWindowInsetRight(),
              i.getSystemWindowInsetBottom());
          return i;
        });
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    setContentView(root);
    draw();
  }

  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  String num(long n) {
    return String.format(new Locale("fa"), "%d", n);
  }

  String when(JSONObject r) {
    return new SimpleDateFormat("yyyy/MM/dd   HH:mm:ss", Locale.US)
        .format(new Date(r.optLong("time")));
  }

  GradientDrawable shape(int color, int radius) {
    GradientDrawable d = new GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  LinearLayout box(LinearLayout parent, boolean row, int color, int pad) {
    LinearLayout v = new LinearLayout(this);
    v.setOrientation(row ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
    v.setGravity(Gravity.CENTER_VERTICAL);
    v.setPadding(dp(pad), dp(pad), dp(pad), dp(pad));
    if (color != 0) {
      GradientDrawable frame = shape(color, 20);
      if (color == CARD) frame.setStroke(Math.max(1, dp(1)), 0xff1d303b);
      v.setBackground(frame);
    }
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = dp(color == CARD ? 11 : 4);
    parent.addView(v, lp);
    return v;
  }

  LinearLayout card() {
    return box(body, false, CARD, 15);
  }

  TextView txt(LinearLayout p, String s, int size, int color, boolean bold) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
    t.setTextDirection(View.TEXT_DIRECTION_FIRST_STRONG_RTL);
    t.setPadding(0, dp(4), 0, dp(4));
    t.setLineSpacing(dp(2), 1);
    t.setTypeface(bold ? strong : regular);
    p.addView(t, new LinearLayout.LayoutParams(-1, -2));
    return t;
  }

  void weighted(View v) {
    v.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
  }

  TextView btn(LinearLayout p, String title, int color, Runnable run) {
    TextView t = txt(p, title, 14, color == MINT ? BG : INK, true);
    t.setGravity(Gravity.CENTER);
    t.setMinHeight(dp(49));
    t.setBackground(shape(color, 13));
    t.setPadding(dp(5), dp(6), dp(5), dp(6));
    t.setFocusable(true);
    tap(t, run);
    if (color == MINT) {
      GradientDrawable bg =
          new GradientDrawable(
              GradientDrawable.Orientation.LEFT_RIGHT, new int[] {0xff42d8d3, MINT});
      bg.setCornerRadius(dp(15));
      t.setBackground(bg);
    }
    boolean row = p.getOrientation() == LinearLayout.HORIZONTAL;
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(row ? 0 : -1, -2, row ? 1 : 0);
    if (row && p.getChildCount() > 1) lp.setMarginStart(dp(5));
    if (!row) lp.topMargin = dp(9);
    t.setLayoutParams(lp);
    return t;
  }

  void hint(LinearLayout p, String s) {
    txt(p, s, 13, DIM, false);
  }

  void title(LinearLayout p, String s) {
    txt(p, s, 17, INK, true);
  }

  void toast(String s) {
    Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
  }

  Typeface regular, strong;

  void fonts() {
    regular = Typeface.DEFAULT;
    strong = Typeface.DEFAULT_BOLD;
    try {
      regular =
          new Typeface.Builder(getAssets(), "Vazirmatn.ttf")
              .setFontVariationSettings("'wght' 450")
              .build();
      strong =
          new Typeface.Builder(getAssets(), "Vazirmatn.ttf")
              .setFontVariationSettings("'wght' 750")
              .build();
    } catch (Exception ignored) {
    }
  }

  void tap(View v, Runnable action) {
    v.setFocusable(true);
    v.setOnClickListener(z -> action.run());
    v.setForeground(
        new android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(0x336df4cd), null, shape(Color.WHITE, 14)));
  }

  void rule(LinearLayout p) {
    View d = new View(this);
    d.setBackgroundColor(0x24678e9e);
    p.addView(d, -1, Math.max(1, dp(1)));
  }

  void fixed(TextView t) {
    t.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
  }

  final Runnable refresh = this::draw;
  final ConnectivityManager.NetworkCallback callback =
      new ConnectivityManager.NetworkCallback() {
        public void onAvailable(Network n) {
          draw();
        }

        public void onLost(Network n) {
          draw();
        }
      };

  protected void onStart() {
    super.onStart();
    visible = true;
    Monitor.onStored = this::reload;
    reload();
    Monitor.observer = refresh;
    rikka.shizuku.Shizuku.addRequestPermissionResultListener(search.permission);
    try {
      snap.cm.registerDefaultNetworkCallback(callback, main);
    } catch (Exception ignored) {
    }
    draw();
  }

  protected void onStop() {
    visible = false;
    if (Monitor.observer == refresh) {
      Monitor.observer = null;
      Monitor.onStored = null;
    }
    rikka.shizuku.Shizuku.removeRequestPermissionResultListener(search.permission);
    try {
      snap.cm.unregisterNetworkCallback(callback);
    } catch (Exception ignored) {
    }
    super.onStop();
  }

  void open(String url) {
    try {
      startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
    } catch (Exception e) {
      toast(url);
    }
  }

  int method = 1, target = -1;

  void choose(boolean flight) {
    air = flight;
    if (Build.VERSION.SDK_INT >= 33
        && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != 0) {
      requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 33);
      return;
    }
    if (!getSystemService(NotificationManager.class).areNotificationsEnabled()) {
      toast("اعلان‌های برنامه را فعال کن.");
      startActivity(
          new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
              .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName()));
      return;
    }
    search.setup(flight);
  }

  public void onRequestPermissionsResult(int code, String[] p, int[] result) {
    super.onRequestPermissionsResult(code, p, result);
    if (result.length == 0 || result[0] != 0) {
      toast("مجوز لازم داده نشد.");
      return;
    }
    if (code == 33) choose(air);
    if (code == 41) search.setup(true);
  }

  void launch(boolean flight) {
    runTest(flight, false);
  }

  void runTest(boolean flight, boolean once) {
    Network n = snap.cm.getActiveNetwork();
    NetworkCapabilities c = snap.cm.getNetworkCapabilities(n);
    if (!snap.issue(n).isEmpty() || flight && (c == null || !c.hasTransport(0))) {
      toast(flight ? "وای‌فای و VPN را خاموش و دیتا را روشن کن." : snap.issue(n));
      return;
    }
    try {
      startForegroundService(
          new Intent(this, Monitor.class)
              .setAction("start")
              .putExtra("ip", Monitor.family)
              .putExtra("once", once)
              .putExtra("target", target)
              .putExtra("method", method)
              .putExtra("air", flight));
    } catch (Exception e) {
      toast("شروع پایش ممکن نشد.");
    }
  }

  int page = 0, filter = 4, limit = 20;
  boolean successOnly;
  List<JSONObject> rows = new ArrayList<>();

  static int shade(int score) {
    return score < 0 ? DIM : score == 3 ? MINT : score == 0 ? ROSE : AMBER;
  }

  void reload() {
    Monitor.records.execute(
        () -> {
          try (Store store = new Store(getApplicationContext())) {
            List<JSONObject> loaded = store.load();
            main.post(
                () -> {
                  if (visible) {
                    rows = loaded;
                    draw();
                  }
                });
          } catch (Exception e) {
            Monitor.storageError = true;
          }
        });
  }

  void go(int i) {
    page = i;
    limit = 20;
    scroll = null;
    draw();
  }

  void nav() {
    rule(root);
    LinearLayout bar = box(root, true, 0, 0);
    String[] names = {"خانه", "تاریخچه", "تنظیمات", "درباره"};
    for (int i = 0; i < 4; i++) {
      int which = i, col = i == page ? MINT : DIM;
      LinearLayout v = box(bar, false, i == page ? 0xff10332f : 0, 5);
      weighted(v);
      v.setGravity(Gravity.CENTER);
      v.addView(new Art.Icon(this, new int[] {0, 1, 3, 13}[i], col), dp(22), dp(22));
      txt(v, names[i], 12, col, true).setGravity(Gravity.CENTER);
      tap(v, () -> go(which));
    }
  }

  String stamp(JSONObject r) {
    return new SimpleDateFormat("yyyy/MM/dd   HH:mm:ss", Locale.US)
        .format(new Date(r.optLong("time")));
  }

  String result(JSONObject r, int ip) {
    int n = Analysis.score(r, ip);
    return n < 0 ? "نامشخص" : num(n) + " از ۳";
  }

  List<JSONObject> data(int ip) {
    List<JSONObject> out = new ArrayList<>();
    for (JSONObject r : rows) if (r.optBoolean("dual") || r.optInt("family", ip) == ip) out.add(r);
    return out;
  }

  void plot() {
    int ip = Monitor.family;
    List<JSONObject> a = data(ip);
    LinearLayout c = card();
    title(c, "روند دسترسی   ·   IPv" + ip);
    if (a.isEmpty()) {
      hint(c, "بعد از اولین تست، نتیجه اینجا نمایش داده می‌شه.");
      return;
    }
    TextView note =
        txt(
            c,
            result(a.get(0), ip) + "    ·    " + stamp(a.get(0)),
            13,
            shade(Analysis.score(a.get(0), ip)),
            false);
    c.addView(
        new Art.Trace(
            this,
            a,
            ip,
            i -> {
              JSONObject r = a.get(i);
              note.setText(result(r, ip) + "    ·    " + stamp(r));
              note.setTextColor(shade(Analysis.score(r, ip)));
            }),
        -1,
        dp(87));
    hint(c, "جدیدترین تست سمت راسته. برای دیدن نتیجه روی نقطه بزن.");
  }

  void history() {
    LinearLayout head = box(body, true, 0, 0);
    weighted(txt(head, "تاریخچه", 19, INK, true));
    TextView exp = txt(head, "خروجی JSON  ‹", 14, MINT, true);
    fixed(exp);
    exp.setMinHeight(dp(44));
    tap(
        exp,
        () ->
            new AlertDialog.Builder(this)
                .setTitle("ذخیرهٔ همهٔ تست‌ها")
                .setMessage("فایل شامل آی‌پی و اطلاعات شبکه است. قبل از اشتراک‌گذاری بررسیش کن.")
                .setPositiveButton(
                    "ذخیره",
                    (d, i) -> {
                      try {
                        startActivityForResult(
                            new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType("application/json")
                                .putExtra(Intent.EXTRA_TITLE, "FilterTrack.json"),
                            73);
                      } catch (Exception e) {
                        toast("ذخیره در دسترس نیست");
                      }
                    })
                .setNegativeButton("لغو", null)
                .show());
    List<Analysis.Span> spans = Analysis.spans(rows, filter);
    hint(body, num(rows.size()) + " تست ثبت‌شده در " + num(spans.size()) + " اتصال");
    LinearLayout tabs = box(body, true, CARD, 4);
    for (boolean g : new boolean[] {false, true})
      btn(
              tabs,
              g ? "اتصال‌ها" : "تست‌ها",
              grouped == g ? SUB : 0,
              () -> {
                grouped = g;
                limit = 20;
                go(1);
              })
          .setTextColor(grouped == g ? MINT : DIM);

    LinearLayout f = box(body, true, CARD, 4);
    f.setLayoutDirection(0);
    for (int ip : new int[] {4, 6})
      btn(
              f,
              "IPv" + ip,
              ip == filter ? SUB : 0,
              () -> {
                filter = ip;
                go(1);
              })
          .setTextColor(ip == filter ? MINT : DIM);
    List<JSONObject> a = data(filter);
    int valid = 0, ok = 0;
    JSONObject last = null;
    for (JSONObject r : a) {
      int n = Analysis.score(r, filter);
      if (n >= 0) valid++;
      if (n == 3) {
        ok++;
        if (last == null) last = r;
      }
    }
    LinearLayout summary = card();
    title(summary, "خلاصهٔ تست‌ها");
    LinearLayout stats = box(summary, true, 0, 0);
    String[] labels = {"کل تست‌ها", "موفق", "نرخ موفقیت"};
    String[] vals = {
      num(a.size()), num(ok), valid == 0 ? "—" : num(Math.round(100f * ok / valid)) + "٪"
    };
    for (int i = 0; i < 3; i++) {
      LinearLayout v = box(stats, false, 0, 0);
      weighted(v);
      txt(v, vals[i], 23, i == 0 ? INK : MINT, true).setGravity(17);
      txt(v, labels[i], 12, DIM, false).setGravity(17);
    }
    rule(summary);
    txt(summary, "آخرین اتصال موفق", 14, INK, true);
    txt(
        summary,
        last == null ? "هنوز ثبت نشده" : last.optString("operator") + "   ·   " + stamp(last),
        13,
        last == null ? DIM : MINT,
        false);
    LinearLayout select = box(body, true, 0, 0);
    for (boolean v : new boolean[] {false, true})
      btn(
              select,
              v ? "فقط موفق‌ها" : "همهٔ تست‌ها",
              successOnly == v ? SUB : 0,
              () -> {
                successOnly = v;
                go(1);
              })
          .setTextColor(successOnly == v ? MINT : DIM);
    int count = 0, pos = 0;
    for (Analysis.Span span : spans) {
      LinearLayout group = null;
      for (int k = 0; k < span.count; k++) {
        int index = pos++;
        JSONObject r = rows.get(index);
        if (successOnly && Analysis.score(r, filter) != 3) continue;
        if (!grouped || group == null) {
          if (++count > limit) {
            btn(
                body,
                "نمایش بیشتر",
                SUB,
                () -> {
                  limit += 20;
                  draw();
                });
            return;
          }
          if (grouped) {
            LinearLayout shell = card();
            TextView h =
                txt(
                    shell,
                    network(span.newest) + "   ·   " + num(span.count) + " تست   ⌄",
                    15,
                    MINT,
                    true);
            hint(shell, stamp(span.newest) + "   ·   " + num(span.duration() / 1000) + " ثانیه");
            group = box(shell, false, 0, 0);
            LinearLayout target = group;
            group.setVisibility(View.GONE);
            int first = index - k;
            List<JSONObject> snapshot = rows;
            int family = filter;
            boolean wins = successOnly;
            tap(
                shell,
                () -> {
                  if (target.getChildCount() == 0)
                    for (int j = first; j < first + span.count; j++) {
                      JSONObject x = snapshot.get(j);
                      if (!wins || Analysis.score(x, family) == 3)
                        testCard(target, x, j + 1 < snapshot.size() ? snapshot.get(j + 1) : null);
                    }
                  target.setVisibility(
                      target.getVisibility() == View.GONE ? View.VISIBLE : View.GONE);
                });
          }
        }
        if (!grouped) testCard(body, r, index + 1 < rows.size() ? rows.get(index + 1) : null);
      }
    }
  }

  boolean grouped;

  protected void onActivityResult(int req, int result, Intent data) {
    super.onActivityResult(req, result, data);
    if (req != 73 || result != RESULT_OK || data == null || data.getData() == null) return;
    List<JSONObject> snapshot = rows;
    Monitor.records.execute(
        () -> {
          try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
            out.write(new JSONArray(snapshot).toString().getBytes("UTF-8"));
            main.post(() -> toast("فایل ذخیره شد"));
          } catch (Exception e) {
            main.post(() -> toast("ذخیره انجام نشد"));
          }
        });
  }

  String network(JSONObject r) {
    return r.optString("operator", "شبکه") + "  " + r.optString("radio");
  }

  String mode(JSONObject r) {
    return r.optString("mode", r.optBoolean("air") ? "حالت پرواز" : "روش ثبت نشده");
  }

  String range(JSONObject r) {
    String p = Analysis.prefix(r.optString("ip4"));
    return p.isEmpty() ? "رنج نامشخص" : p;
  }

  void testCard(LinearLayout parent, JSONObject r, JSONObject prev) {
    LinearLayout c = box(parent, false, CARD, 12);
    LinearLayout l = box(c, true, 0, 0);
    weighted(txt(l, network(r), 15, INK, true));
    fixed(txt(l, stamp(r), 11, DIM, false));
    LinearLayout badges = box(c, true, 0, 0);
    for (int f : new int[] {4, 6}) {
      int score = Analysis.score(r, f);
      int color = shade(score);
      TextView t = txt(badges, "IPv" + f + "    ·    " + result(r, f), 13, color, true);
      weighted(t);
      t.setGravity(17);
      t.setMinHeight(dp(33));
      t.setBackground(shape(0x18000000 | (color & 0xffffff), 10));
      ((LinearLayout.LayoutParams) t.getLayoutParams()).setMarginEnd(dp(4));
    }
    LinearLayout foot = box(c, true, 0, 0);
    weighted(txt(foot, range(r), 12, DIM, false));
    fixed(txt(foot, mode(r) + "   ·   " + r.optLong("durationMs") + " ms  ‹", 12, BLUE, true));
    tap(c, () -> details(r, prev));
  }

  String reason(JSONObject q) {
    if (q == null || "deadline".equals(q.optString("error"))) return "نتیجه ثبت نشد";
    if (Analysis.ok(q)) return "موفق";
    if (q.optInt("http") > 0) return "پاسخ HTTP " + q.optInt("http");
    String err = q.optString("error");
    if (err.equals("no_address")) return "بدون نشانی برای این نسخه";
    if (err.contains("Timeout")) return "پایان مهلت " + q.optString("stage");
    return "خطای " + q.optString("stage", "اتصال");
  }

  void copyText(String s) {
    getSystemService(android.content.ClipboardManager.class)
        .setPrimaryClip(ClipData.newPlainText("FilterTrack", s));
    toast("کپی شد");
  }

  void details(JSONObject r, JSONObject prev) {
    Dialog d = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
    LinearLayout root = new LinearLayout(this);
    root.setOrientation(1);
    root.setLayoutDirection(1);
    root.setBackgroundColor(BG);
    root.setPadding(dp(14), dp(35), dp(14), dp(32));
    LinearLayout bar = box(root, true, 0, 0);
    weighted(txt(bar, "جزئیات تست", 18, INK, true));
    TextView x = txt(bar, "بستن  ×", 14, MINT, true);
    fixed(x);
    x.setMinHeight(dp(45));
    tap(x, d::dismiss);
    ScrollView sv = new ScrollView(this);
    root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(1);
    sv.addView(page);
    LinearLayout c = box(page, false, CARD, 14);
    title(c, network(r));
    String info = stamp(r) + "   ·   " + mode(r) + "   ·   " + r.optLong("durationMs") + " ms";
    if (r.has("attempt"))
      info += "\nتلاش " + num(r.optLong("attempt")) + "   ·   IPv" + r.optInt("family");
    if (r.optLong("recovery") > 0)
      info += "\nاز تغییر شبکه تا تست بعدی   " + r.optLong("recovery") + " ms";
    if (r.has("dbm")) info += "\nقدرت سیگنال   " + r.optInt("dbm") + " dBm";
    hint(c, info);
    StringBuilder report = new StringBuilder(network(r) + "\n" + info + "\n");
    for (int f : new int[] {4, 6}) {
      String ip = r.optString("ip" + f), old = prev == null ? "" : prev.optString("ip" + f);
      String line = "IPv" + f + "    " + (ip.isEmpty() ? "ثبت نشده" : ip);
      TextView t = txt(c, line, 14, ip.isEmpty() ? DIM : MINT, true);
      report.append(line + "\n");
      if (!ip.isEmpty()) {
        tap(t, () -> copyText(ip));
        if (!old.isEmpty()) {
          String change = old.equals(ip) ? "بدون تغییر نسبت به تست قبلی" : "تغییر نسبت به تست قبلی";
          hint(c, change);
          report.append(change + "\n");
        }
        if (f == 4) {
          hint(c, "رنج تقریبی   " + range(r));
          report.append(range(r) + "\n");
        }
      }
    }
    if (!r.optString("ip4").isEmpty() || !r.optString("ip6").isEmpty()) {
      hint(c, "برای کپی روی آی‌پی بزن.");
      TextView isp = btn(c, "استعلام ISP و ASN", SUB, () -> {});
      String addr = r.optString("ip4").isEmpty() ? r.optString("ip6") : r.optString("ip4");
      tap(
          isp,
          () ->
              new AlertDialog.Builder(this)
                  .setTitle("استعلام اطلاعات شبکه")
                  .setMessage("این آی‌پی برای استعلام به ipapi.co فرستاده می‌شه.\n" + addr)
                  .setPositiveButton("ادامه", (z, i) -> lookup(addr, isp, report))
                  .setNegativeButton("لغو", null)
                  .show());
    }
    LinearLayout sites = box(page, false, CARD, 13);
    title(sites, "وضعیت سایت‌ها");
    StringBuilder tech =
        new StringBuilder(
            "DNS    "
                + r.optString("dnsText", "—")
                + "\nPrivate DNS    "
                + r.optString("private", "—")
                + "\n");
    for (int i : new int[] {2, 3, 4, 0, 1}) {
      rule(sites);
      String name = i < 2 ? Analysis.HOSTS[i] : Analysis.LABEL[i];
      txt(sites, name, 15, INK, true);
      report.append(name + "\n");
      for (int f : new int[] {4, 6}) {
        JSONObject q = r.optJSONObject("p" + f + i);
        String line =
            "IPv"
                + f
                + "   ·   "
                + reason(q)
                + (q != null && q.has("elapsed") ? "    " + q.optLong("elapsed") + " ms" : "");
        txt(
            sites,
            line,
            13,
            Analysis.ok(q)
                ? MINT
                : q == null || "deadline".equals(q.optString("error")) ? DIM : ROSE,
            false);
        report.append(line + "\n");
        if (q == null) continue;
        tech.append("\n" + name + "   IPv" + f + "\n");
        for (String k : new String[] {"dnsMs", "tcpMs", "tlsMs", "httpMs"})
          if (q.has(k))
            tech.append(k.replace("Ms", "").toUpperCase(Locale.US) + " " + q.optLong(k) + " ms   ");
        tech.append(
            "\n"
                + q.optString("tls")
                + "  "
                + q.optString("http")
                + "  "
                + q.optString("error")
                + "\n");
      }
    }
    TextView toggle = btn(page, "جزئیات فنی  ⌄", SUB, () -> {});
    TextView raw = txt(page, tech.toString(), 13, DIM, false);
    raw.setVisibility(View.GONE);
    raw.setTextDirection(3);
    raw.setGravity(Gravity.LEFT);
    tap(
        toggle,
        () -> raw.setVisibility(raw.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
    hint(page, "گزارش شامل آی‌پی و اطلاعات شبکه است.");
    LinearLayout actions = box(page, true, 0, 0);
    btn(actions, "کپی گزارش", SUB, () -> copyText(report.toString() + tech));
    btn(
        actions,
        "اشتراک‌گذاری",
        MINT,
        () ->
            startActivity(
                Intent.createChooser(
                    new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, report.toString() + tech),
                    "گزارش تست")));
    d.setContentView(root);
    d.show();
  }

  void lookup(String ip, TextView view, StringBuilder report) {
    if (!ip.matches("[a-fA-F0-9.:]{3,45}")) return;
    view.setEnabled(false);
    view.setText("در حال بررسی…");
    new Thread(
            () -> {
              java.net.HttpURLConnection conn = null;
              try {
                conn =
                    (java.net.HttpURLConnection)
                        new java.net.URL("https://ipapi.co/" + ip + "/json/").openConnection();
                conn.setConnectTimeout(4000);
                conn.setReadTimeout(4000);
                conn.setInstanceFollowRedirects(false);
                try (BufferedReader in =
                    new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                  StringBuilder b = new StringBuilder();
                  String line;
                  while ((line = in.readLine()) != null && b.length() < 16384) b.append(line);
                  JSONObject data = new JSONObject(b.toString());
                  String label = data.getString("org") + " · " + data.getString("asn");
                  main.post(
                      () -> {
                        view.setText(label);
                        report.append(label + "\n");
                      });
                }
              } catch (Exception e) {
                main.post(
                    () -> {
                      view.setText("استعلام ناموفق · تلاش دوباره");
                      view.setEnabled(true);
                    });
              } finally {
                if (conn != null) conn.disconnect();
              }
            })
        .start();
  }

  void choice(LinearLayout c, String key, String name, int def, int... opts) {
    SharedPreferences prefs = getSharedPreferences("timing", 0);
    int v = prefs.getInt(key, def);
    String[] labels = new String[opts.length];
    int selected = 0;
    for (int i = 0; i < opts.length; i++) {
      labels[i] = num(opts[i]) + " میلی‌ثانیه";
      if (opts[i] == v) selected = i;
    }
    int index = selected;
    LinearLayout line = box(c, true, 0, 4);
    line.setMinimumHeight(dp(50));
    weighted(txt(line, name, 14, INK, false));
    fixed(txt(line, labels[index], 13, MINT, true));
    tap(
        line,
        () ->
            new AlertDialog.Builder(this)
                .setTitle(name)
                .setSingleChoiceItems(
                    labels,
                    index,
                    (d, i) -> {
                      prefs.edit().putInt(key, opts[i]).apply();
                      d.dismiss();
                      draw();
                    })
                .show());
  }

  void settings() {
    LinearLayout c = card();
    title(c, "زمان‌بندی جست‌وجو");
    choice(c, "timeout", "مهلت هر تست", 4800, 3000, 4800, 6500, 9000);
    rule(c);
    choice(c, "pause", "فاصلهٔ تلاش‌ها", 1500, 1000, 1500, 2500, 5000, 10000);
    rule(c);
    choice(c, "flight", "مدت حالت پرواز", 1100, 800, 1100, 1500, 2000, 3000);
    hint(c, "زمان برگشت آنتن جداست. مهلت کوتاه ممکنه نتیجهٔ نامشخص بده.");
    btn(
        c,
        "بازگشت به زمان‌های پیش‌فرض",
        SUB,
        () -> {
          getSharedPreferences("timing", 0).edit().clear().apply();
          draw();
        });
    LinearLayout sound = card();
    title(sound, "هشدار موفقیت");
    hint(sound, "صدا و لرزش را از تنظیمات اعلان گوشی تنظیم کن.");
    btn(
        sound,
        "تنظیم صدا و لرزش",
        SUB,
        () -> {
          Intent i =
              new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                  .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName());
          if (getSystemService(NotificationManager.class).getNotificationChannel("found") != null)
            i.setAction(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, "found");
          startActivity(i);
        });
    LinearLayout db = card();
    title(db, "تاریخچه");
    hint(
        db,
        "۵۰۰ تست آخر روی گوشی می‌مونن. برای ثبت آی‌پی عمومی، هم‌زمان با هر تست از ipify استفاده"
            + " می‌شه.");
    SharedPreferences options = getSharedPreferences("timing", 0);
    boolean capture = options.getInt("publicIp", 1) == 1;
    btn(
        db,
        "ثبت آی‌پی عمومی   ·   " + (capture ? "روشن" : "خاموش"),
        SUB,
        () -> {
          options.edit().putInt("publicIp", capture ? 0 : 1).apply();
          draw();
        });
    btn(
            db,
            "پاک کردن تاریخچه",
            SUB,
            () ->
                new AlertDialog.Builder(this)
                    .setTitle("همهٔ تست‌های ذخیره‌شده حذف بشن؟")
                    .setNegativeButton("لغو", null)
                    .setPositiveButton(
                        "حذف",
                        (d, w) ->
                            Monitor.records.execute(
                                () -> {
                                  try (Store st = new Store(getApplicationContext())) {
                                    st.clear();
                                    main.post(this::reload);
                                  } catch (Exception ex) {
                                    main.post(() -> toast("حذف انجام نشد"));
                                  }
                                }))
                    .show())
        .setTextColor(ROSE);
  }

  void draw() {
    if (root == null) return;
    int offset = scroll == null ? 0 : scroll.getScrollY();
    root.removeAllViews();
    LinearLayout header = box(root, true, 0, 0);
    header.setLayoutDirection(0);
    header.addView(new Art.Icon(this, 4, INK), dp(34), dp(34));
    TextView name = txt(header, " FilterTrack", 23, INK, true);
    weighted(name);
    name.setGravity(Gravity.LEFT);
    TextView help = txt(header, "راهنما", 15, MINT, true);
    fixed(help);
    help.setMinHeight(dp(44));
    tap(help, this::helpPage);
    scroll = new ScrollView(this);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    body = new LinearLayout(this);
    body.setOrientation(1);
    scroll.addView(body);
    nav();
    ScrollView cur = scroll;
    cur.post(() -> cur.scrollTo(0, offset));
    if (Monitor.storageError) hint(body, "ذخیره یا خواندن تاریخچه انجام نشد.");
    if (page == 1) {
      history();
      return;
    }
    if (page == 2) {
      settings();
      return;
    }
    if (page == 3) {
      about();
      return;
    }
    Monitor m = Monitor.live;
    boolean live = m != null;
    Network n = snap.cm.getActiveNetwork();
    String issue = snap.issue(n);
    boolean same =
        Monitor.row != null && issue.isEmpty() && Monitor.link.equals(snap.fingerprint(n));
    int score = same ? Analysis.score(Monitor.row, Monitor.family) : -1;
    LinearLayout hero = box(body, true, 0, 9);
    hero.setBackground(new Art.Sky());
    LinearLayout words = box(hero, false, 0, 4);
    weighted(words);
    txt(words, "IPv" + Monitor.family + "   •   " + num(Monitor.tries) + " تلاش", 13, BLUE, true);
    txt(
        words,
        live
            ? "در حال تست"
            : same
                ? (score == 3
                    ? "اتصال موفق"
                    : score < 0 ? "نتیجه نامشخص" : num(score) + " از ۳ سایت")
                : "آمادهٔ تست",
        18,
        live || !same ? INK : shade(score),
        true);
    String network = "بدون شبکه";
    NetworkCapabilities cap = snap.cm.getNetworkCapabilities(n);
    if (cap != null) {
      network = cap.hasTransport(1) ? "Wi-Fi" : "سیم‌کارت";
      if (cap.hasTransport(0))
        try {
          android.telephony.TelephonyManager tm =
              getSystemService(android.telephony.TelephonyManager.class)
                  .createForSubscriptionId(
                      android.telephony.SubscriptionManager.getDefaultDataSubscriptionId());
          String op = tm.getNetworkOperatorName();
          if (!op.isEmpty()) network = op;
          int t = tm.getDataNetworkType();
          network += t == 13 ? "  •  LTE" : t == 20 ? "  •  5G" : "";
        } catch (RuntimeException ignored) {
        }
    }
    txt(words, network, 13, INK, true);
    if (live || !same) txt(words, Monitor.status, 12, DIM, false);
    else
      txt(
          words,
          new java.text.SimpleDateFormat("yyyy/MM/dd   HH:mm:ss", Locale.US)
              .format(new Date(Monitor.tested)),
          12,
          DIM,
          false);
    int size = dp(getResources().getConfiguration().screenWidthDp < 355 ? 108 : 143);
    hero.addView(new Art.Earth(this, live, score), size, size);
    if (!issue.isEmpty() && !live) txt(body, issue, 14, AMBER, false);
    if (live) {
      btn(
              body,
              "توقف جست‌وجو",
              0xff492732,
              () -> {
                if (Monitor.live == m && m.active) m.finish("جست‌وجو متوقف شد", false);
              })
          .setTextColor(ROSE);
    } else {
      LinearLayout actions = box(body, true, 0, 0);
      btn(actions, "تست اتصال", MINT, () -> runTest(false, true));
      btn(
          actions,
          "جست‌وجوی خودکار",
          SUB,
          () ->
              new AlertDialog.Builder(this)
                  .setTitle("جست‌وجو روی IPv" + Monitor.family)
                  .setItems(
                      new String[] {
                        "پایش پیوسته بدون تغییر شبکه",
                        "حالت پرواز خودکار با Shizuku",
                        "سوییچ خودکار اینترنت بین سیم‌کارت‌ها با Shizuku",
                        "آموزش تصویری فعال کردن Shizuku"
                      },
                      (d, i) -> {
                        if (i == 3) guide(0);
                        else {
                          method = i;
                          target =
                              i == 2
                                  ? android.telephony.SubscriptionManager
                                      .getDefaultDataSubscriptionId()
                                  : -1;
                          choose(i > 0);
                        }
                      })
                  .show());
    }
    LinearLayout head = box(body, true, 0, 0);
    weighted(txt(head, "وضعیت سایت‌ها", 16, INK, true));
    TextView detail = txt(head, "جزئیات تست  ‹", 13, MINT, true);
    fixed(detail);
    detail.setMinHeight(dp(42));
    tap(
        detail,
        () -> {
          if (!same) {
            toast("اول تست اتصال رو بزن.");
            return;
          }
          StringBuilder t = new StringBuilder();
          for (int f : new int[] {4, 6}) {
            t.append("IPv" + f + "\n");
            for (int i = 0; i < 5; i++) {
              JSONObject q = Monitor.row.optJSONObject("p" + f + i);
              t.append(
                  Analysis.LABEL[i]
                      + "   ·   "
                      + (q == null
                          ? "بی‌نتیجه"
                          : q.optInt("http") > 0 ? "HTTP " + q.optInt("http") : "بدون پاسخ")
                      + "\n");
            }
            t.append("\n");
          }
          new AlertDialog.Builder(this)
              .setTitle("جزئیات تست")
              .setMessage(t.toString())
              .setPositiveButton("بستن", null)
              .show();
        });
    LinearLayout list = box(body, false, CARD, 9);
    LinearLayout pick = box(list, true, 0, 0);
    weighted(txt(pick, "وب‌سایت", 12, DIM, false));
    for (int ip : new int[] {4, 6})
      btn(
              pick,
              "IPv" + ip,
              ip == Monitor.family ? 0xff153b40 : 0,
              () -> {
                if (Monitor.live != null) {
                  toast("تا پایان تست صبر کن.");
                  return;
                }
                Monitor.family = ip;
                draw();
              })
          .setTextColor(ip == Monitor.family ? MINT : DIM);
    for (int i = 2; i < 5; i++) {
      if (i > 2) rule(list);
      LinearLayout line = box(list, true, 0, 1);
      LinearLayout label = box(line, true, 0, 0);
      weighted(label);
      label.addView(new Art.Icon(this, i + 5, INK), dp(20), dp(20));
      weighted(txt(label, " " + Analysis.LABEL[i], 13, INK, true));
      for (int f : new int[] {4, 6}) {
        JSONObject q = same ? Monitor.row.optJSONObject("p" + f + i) : null;
        TextView cell =
            txt(
                line,
                q == null ? "—" : Analysis.ok(q) ? "پاسخ داد" : "وصل نشد",
                13,
                q == null ? DIM : Analysis.ok(q) ? MINT : ROSE,
                true);
        weighted(cell);
        cell.setGravity(Gravity.CENTER);
        cell.setMinHeight(dp(38));
      }
    }
    plot();
  }

  void about() {
    LinearLayout top = card();
    title(top, "FilterTrack   ·   1.5.2");
    hint(
        top,
        "ساخته شده توسط Firstham برای بررسی وضعیت فیلترینگ و پیدا کردن مسیر دسترسی بدون فیلتر به"
            + " اینترنت.");
    LinearLayout more = card();
    title(more, "ارتباط با ما");
    LinearLayout links = box(more, true, 0, 0);
    btn(links, "تلگرام Firstham", SUB, () -> open("https://t.me/Firstham"));
    btn(links, "GitHub", SUB, () -> open("https://github.com/hamvex/FilterTrack"));
  }

  void helpPage() {
    Dialog d = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
    LinearLayout pane = new LinearLayout(this);
    pane.setLayoutDirection(1);
    pane.setOrientation(1);
    pane.setPadding(dp(14), dp(38), dp(14), dp(36));
    pane.setBackgroundColor(BG);
    LinearLayout top = box(pane, true, 0, 0);
    weighted(txt(top, "فیلترترک چطور کار می‌کنه؟", 18, INK, true));
    TextView close = txt(top, "بستن  ×", 14, MINT, true);
    fixed(close);
    close.setMinHeight(dp(46));
    tap(close, d::dismiss);
    ScrollView sv = new ScrollView(this);
    pane.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
    LinearLayout content = new LinearLayout(this);
    content.setOrientation(1);
    sv.addView(content);
    hint(
        content,
        "فیلترترک یه ابزار برای بررسی وضعیت فیلترینگ و پیدا کردن مسیر اتصال به اینترنت بدون"
            + " فیلتره.");
    hint(
        content,
        "گاهی با قطع و وصل شدن اینترنت سیم‌کارت و تغییر آی‌پی، ممکنه وضعیت دسترسی به سایت‌ها و"
            + " سرویس‌های فیلترشده تغییر کنه.");
    hint(
        content,
        "فیلترترک با روشن و خاموش کردن مکرر حالت پرواز، دریافت و بررسی آی‌پی و تست دسترسی به"
            + " تلگرام، اینستاگرام و یوتیوب، به‌صورت خودکار دنبال یه مسیر اتصال موفق می‌گرده.");
    hint(
        content,
        "این فرایند تا زمانی که یه اتصال موفق پیدا بشه یا خودت جست‌وجو رو متوقف کنی، ادامه پیدا"
            + " می‌کنه.");
    hint(
        content,
        "به‌محض پیدا شدن اتصال موفق، برنامه تغییرات شبکه رو متوقف می‌کنه تا اتصال فعلی حفظ بشه و از"
            + " طریق اعلان، صدا و لرزش بهت اطلاع می‌ده.");
    txt(
        content,
        "فیلترترک فیلترشکن نیست و پیدا شدن اتصال بدون فیلتر به شرایط شبکه و اپراتورت بستگی داره.",
        14,
        INK,
        true);
    txt(content, "⚠️ قبل از شروع جست‌وجو، فیلترشکن و پروکسی رو خاموش کن.", 14, AMBER, true);
    String[][] items = {
      {
        "تست اتصال",
        "برای بررسی همین لحظه، «تست اتصال» رو بزن. نتیجهٔ هر سایت رو توی دو ستون IPv4 و IPv6"
            + " می‌بینی."
      },
      {
        "پایش پیوسته",
        "از «جست‌وجوی خودکار» گزینهٔ «پایش پیوسته» رو انتخاب کن. برنامه روی همون وای‌فای یا"
            + " سیم‌کارت مرتب تست می‌گیره، بدون اینکه شبکه رو تغییر بده."
      },
      {
        "حالت پرواز خودکار",
        "اگه از اینترنت سیم‌کارت استفاده می‌کنی، این گزینه با کمک شیزوکو حالت پرواز رو روشن و خاموش"
            + " می‌کنه و بعد از برگشت دیتا دوباره تست می‌گیره. در این فاصله هر دو سیم‌کارت موقتاً"
            + " از دسترس خارج می‌شن."
      },
      {
        "سوییچ سریع سیم‌کارت",
        "خطی که موقع انتخاب این گزینه اینترنتش فعاله، هدف جست‌وجو می‌مونه. شیزوکو موقتاً به خط دوم"
            + " می‌ره و سریع برمی‌گرده. تست فقط بعد از پایدار شدن اینترنت خط اصلی انجام می‌شه."
            + " ممکنه برنامه‌های دیگه از خط دوم اینترنت مصرف کنن."
      },
      {
        "جست‌وجو کی متوقف می‌شه؟",
        "توی جدول روی IPv4 یا IPv6 بزن. اگه مطمئن نیستی، با IPv4 شروع کن. وقتی هر سه سایت و حداقل"
            + " یکی از دو سایت مرجع روی همون ستون پاسخ بدن، جست‌وجو متوقف می‌شه و اتصال فعلی حفظ"
            + " می‌شه."
      }
    };
    for (int i = 0; i < items.length; i++) {
      LinearLayout c = box(content, false, CARD, 13);
      txt(c, items[i][0], 16, MINT, true);
      hint(c, items[i][1]);
    }
    hint(
        content,
        "برای توقف دستی از دکمهٔ توقف داخل برنامه یا اعلان استفاده کن. صدا و لرزش موقع موفقیت به"
            + " تنظیمات اعلان گوشی بستگی دارن.");
    btn(
        pane,
        "آموزش تصویری راه‌اندازی شیزوکو",
        MINT,
        () -> {
          d.dismiss();
          guide(0);
        });
    d.setContentView(pane);
    d.show();
  }

  Bitmap illustrate(Bitmap src, int i, boolean permission) {
    int[][] targets = {
      {419, 431, 662, 515},
      {254, 294, 592, 378},
      {37, 112, 130, 179},
      {234, 202, 674, 308},
      {128, 158, 670, 267},
      {422, 172, 667, 238},
      {185, 123, 515, 190},
      {32, 139, 677, 217},
      {442, 514, 662, 599},
      {37, 129, 671, 267},
      {93, 540, 337, 622}
    };
    int[] t = permission ? new int[] {37, 300, 669, 431} : targets[i];
    Bitmap out = Bitmap.createBitmap(709, i == 5 ? 365 : src.getHeight(), Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(out);
    canvas.drawColor(0xfffcfcff);
    canvas.drawBitmap(src, 0, 0, null);
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    if (i == 5) {
      p.setTextAlign(Paint.Align.RIGHT);
      p.setColor(0xff222629);
      p.setTextSize(39);
      canvas.drawText("123456", 650, 219, p);
      p.setTextSize(24);
      canvas.drawText("نشانی IP و درگاه", 650, 282, p);
      canvas.drawText("192.0.2.10:37211", 650, 331, p);
    }
    p.setColor(0xff00846d);
    p.setStrokeWidth(5);
    p.setStyle(Paint.Style.STROKE);
    canvas.drawRoundRect(t[0], t[1], t[2], t[3], 17, 17, p);
    int y = (t[1] + t[3]) / 2;
    if (t[0] > 80) {
      p.setStrokeCap(Paint.Cap.ROUND);
      canvas.drawLine(t[0] - 68, y, t[0] - 12, y, p);
      canvas.drawLine(t[0] - 29, y - 14, t[0] - 12, y, p);
      canvas.drawLine(t[0] - 29, y + 14, t[0] - 12, y, p);
    }
    return out;
  }

  void guide(int step) {
    String[] names = {
      "دانلود و نصب Shizuku",
      "فعال کردن گزینه‌های توسعه‌دهنده",
      "شروع جفت‌سازی",
      "اشکال‌زدایی بی‌سیم",
      "گرفتن کد شش‌رقمی",
      "وارد کردن کد در اعلان",
      "راه‌اندازی شیزوکو",
      "برگشت به فیلترترک و شروع جست‌وجو"
    };
    Dialog d = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
    LinearLayout wrap = new LinearLayout(this);
    wrap.setOrientation(1);
    wrap.setLayoutDirection(1);
    wrap.setBackgroundColor(BG);
    wrap.setPadding(dp(16), dp(12), dp(16), dp(16));
    LinearLayout bar = box(wrap, true, 0, 0);
    weighted(txt(bar, "شیزوکو   /   " + num(step + 1) + " از ۸", 14, MINT, true));
    TextView close = txt(bar, "بستن  ×", 14, DIM, true);
    fixed(close);
    close.setMinHeight(dp(44));
    tap(close, d::dismiss);
    LinearLayout track = box(wrap, true, 0, 0);
    for (int j = 0; j < 8; j++) {
      View v = new View(this);
      v.setBackground(shape(j <= step ? MINT : SUB, 3));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(4), 1);
      lp.setMarginEnd(dp(4));
      track.addView(v, lp);
    }
    ScrollView sv = new ScrollView(this);
    wrap.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
    LinearLayout page = new LinearLayout(this);
    page.setOrientation(1);
    sv.addView(page);
    LinearLayout c = box(page, false, CARD, 16);
    txt(c, names[step], 19, INK, true);
    Runnable launch =
        () -> {
          try {
            startActivity(
                getPackageManager().getLaunchIntentForPackage("moe.shizuku.privileged.api"));
          } catch (Exception e) {
            toast("شیزوکو رو از فهرست برنامه‌ها باز کن.");
          }
        };
    switch (step) {
      case 0:
        txt(c, "نصب و جفت‌سازی رو معمولاً فقط یک بار انجام می‌دی.", 15, MINT, true);
        hint(
            c,
            "بعد از خاموش و روشن کردن گوشی، معمولاً کافیه شیزوکو رو دوباره از مرحلهٔ ۷ راه‌اندازی"
                + " کنی.");
        hint(
            c,
            "برای تغییر خودکار شبکه به شیزوکو نیاز داری. تست معمولی و پایش پیوسته بدون شیزوکو"
                + " هم کار می‌کنن.");
        txt(c, "یکی از این راه‌ها رو برای نصب انتخاب کن.", 14, MINT, true);
        btn(
            c,
            "▶   دانلود از Google Play",
            SUB,
            () -> open("https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"));
        btn(
            c,
            "↓   دریافت APK از GitHub",
            SUB,
            () -> open("https://github.com/RikkaApps/Shizuku/releases/latest"));
        btn(c, "↗   سایت رسمی Shizuku", SUB, () -> open("https://shizuku.rikka.app/download/"));
        hint(c, "در GitHub بخش Assets رو باز کن و فایل با پسوند apk رو بگیر.");
        txt(
            c,
            "این آموزش برای اندروید ۱۱ به بالاست. تصاویر مربوط به سامسونگ هستن.",
            13,
            AMBER,
            false);
        btn(
            c,
            "راهنمای رسمی برای نسخه‌های دیگه",
            SUB,
            () -> open("https://shizuku.rikka.app/guide/setup/"));
        break;
      case 1:
        hint(
            c,
            "در سامسونگ برو به تنظیمات، درباره تلفن، اطلاعات نرم‌افزار. روی «شماره ساخت» (Build"
                + " number) هفت بار پشت سر هم بزن. اگه گوشی رمز خواست، رمز قفل صفحه رو همون‌جا وارد"
                + " کن.");
        hint(c, "برگرد به آخر تنظیمات و «گزینه‌های تهیه‌کننده» یا Developer options رو باز کن.");
        shot(c, 2, "کلید بالای صفحه باید روشن باشه");
        break;
      case 2:
        hint(
            c,
            "به یه وای‌فای مطمئن یا هات‌اسپات یه گوشی دیگه وصل شو. وای‌فای فقط برای راه‌اندازی"
                + " شیزوکو لازمه. تا پایان مرحلهٔ ۷ وصل بمون.\n\n"
                + "شیزوکو رو باز کن و در قسمت شروع از طریق اشکال‌زدایی بی‌سیم، روی «مرتبط کردن»"
                + " (Pairing) بزن.");
        shot(c, 0, "مرتبط کردن");
        hint(c, "اجازهٔ نمایش اعلان‌ها رو بده. بعد دکمهٔ زیر رو بزن تا تنظیمات گوشی باز بشه.");
        shot(c, 1, "گزینه‌های توسعه‌دهنده");
        btn(c, "باز کردن Shizuku", SUB, launch);
        break;
      case 3:
        hint(
            c,
            "در تنظیمات توسعه‌دهنده پایین برو. «اشکال‌زدایی بی‌سیم» (Wireless debugging) رو روشن"
                + " کن. فقط روی شبکه‌ای که بهش اعتماد داری اجازه بده.");
        shot(c, 3, "روی نوشتهٔ سمت راست بزن");
        txt(
            c,
            "فقط روشن کردن کلید کافی نیست. روی اسم گزینه بزن تا صفحهٔ بعد باز بشه.",
            14,
            AMBER,
            true);
        btn(
            c,
            "باز کردن گزینه‌های توسعه‌دهنده",
            SUB,
            () -> {
              try {
                startActivity(
                    new Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS));
              } catch (Exception e) {
                toast("از تنظیمات گوشی وارد شو.");
              }
            });
        break;
      case 4:
        hint(c, "گزینهٔ جفت کردن با کد (Pair device with pairing code) رو بزن.");
        shot(c, 4, "جفت کردن دستگاه با کد");
        shot(c, 5, "کد روی گوشی خودت رو بخون");
        txt(
            c,
            "این عددها نمونه‌ان. فقط کد شش‌رقمی گوشی خودت رو لازم داری. پنجره رو نبند.",
            14,
            AMBER,
            false);
        break;
      case 5:
        hint(c, "از بالای صفحه بکش پایین. روی «وارد کردن رمز مرتبط‌سازی» در اعلان Shizuku بزن.");
        shot(c, 6, "اعلان شیزوکو");
        hint(c, "همون کد شش‌رقمی رو اینجا بنویس و «ارسال» رو بزن.");
        shot(c, 7, "ورود کد و ارسال");
        txt(
            c,
            "اعلان نیومد؟ مجوز اعلان شیزوکو و اتصال وای‌فای رو بررسی کن و دوباره کد بگیر.",
            13,
            AMBER,
            false);
        break;
      case 6:
        hint(
            c,
            "بعد از جفت‌سازی به صفحهٔ اصلی شیزوکو برگرد و روی «راه‌اندازی» (Start) در قسمت بی‌سیم"
                + " بزن.");
        shot(c, 8, "راه‌اندازی");
        txt(c, "✓ باید پیام «در حال اجرا است» رو ببینی.", 14, MINT, true);
        shot(c, 9, "وضعیت اجرا و برنامه‌های مجاز");
        hint(
            c,
            "اگه روی جست‌وجو موند، از دکمهٔ زیر وارد تنظیمات شو و اشکال‌زدایی بی‌سیم رو یک بار"
                + " خاموش و روشن کن.");
        shot(c, 10, "گزینه‌های توسعه‌دهنده");
        btn(c, "باز کردن Shizuku", SUB, launch);
        break;
      case 7:
        hint(
            c,
            "داخل شیزوکو بخش «برنامه‌های مجاز» رو باز کن و FilterTrack رو فعال کن. اگه اسمش نبود،"
                + " از داخل فیلترترک درخواست اجازه بده.");
        shot(c, 9, "برنامه‌های مجاز");
        btn(c, "باز کردن Shizuku", SUB, launch);
        txt(c, "حالا برگرد به فیلترترک", 16, MINT, true);
        hint(
            c,
            "۱. وارد FilterTrack شو و «برگشت به خانه» رو بزن.\n\n"
                + "۲. از بالای صفحه بکش پایین، وای‌فای رو خاموش کن و دادهٔ همراه رو روشن کن. صبر کن"
                + " تا اینترنت سیم‌کارت وصل بشه.\n\n"
                + "۳. فیلترشکن و پروکسی رو خاموش کن.\n\n"
                + "۴. روی «جست‌وجوی خودکار» بزن و «حالت پرواز خودکار با Shizuku» رو انتخاب کن.\n\n"
                + "۵. اگه درخواست دسترسی اومد، بررسی و تأییدش کن. مجوز تلفن برای بررسی تماس فعاله."
                + " بعد شروع جست‌وجو رو تأیید کن.");
        txt(
            c,
            "حالت پرواز هر دو سیم‌کارت رو موقتاً قطع می‌کنه. فقط اگه به برنامه اعتماد داری دسترسی"
                + " شیزوکو رو بده.",
            14,
            AMBER,
            true);
        hint(
            c,
            "بعد از ری‌استارت گوشی، مرحلهٔ راه‌اندازی رو تکرار کن. وقتی دیگه نیازی نداری، دسترسی رو"
                + " لغو و اشکال‌زدایی بی‌سیم رو خاموش کن.");
        break;
    }
    LinearLayout nav = box(wrap, true, 0, 0);
    if (step > 0)
      btn(
          nav,
          "قبلی",
          SUB,
          () -> {
            d.dismiss();
            guide(step - 1);
          });
    btn(
        nav,
        step == 0 ? "نصب کردم، مرحله بعد" : step == 7 ? "برگشت به خانه" : "مرحله بعد",
        MINT,
        () -> {
          d.dismiss();
          if (step < 7) guide(step + 1);
          else go(0);
        });
    d.setContentView(wrap);
    d.show();
    wrap.setOnApplyWindowInsetsListener(
        (v, in) -> {
          v.setPadding(
              dp(16),
              dp(12) + in.getSystemWindowInsetTop(),
              dp(16),
              dp(16) + in.getSystemWindowInsetBottom());
          return in;
        });
    wrap.requestApplyInsets();
    page.setAlpha(0);
    page.animate().alpha(1).setDuration(170).start();
  }

  void shot(LinearLayout c, int i, String label) {
    try (InputStream stream = getAssets().open("steps/" + i + ".png")) {
      Bitmap b = illustrate(BitmapFactory.decodeStream(stream), i, label.equals("برنامه‌های مجاز"));
      txt(c, "↓  " + label, 13, MINT, true);
      ImageView iv = new ImageView(this);
      iv.setAdjustViewBounds(true);
      iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
      iv.setImageBitmap(b);
      iv.setContentDescription(label);
      iv.setBackground(shape(MINT, 10));
      iv.setPadding(4, 4, 4, 4);
      iv.setClipToOutline(true);
      c.addView(iv, -1, -2);
      tap(
          iv,
          () -> {
            Dialog full = new Dialog(this, android.R.style.Theme_Material_NoActionBar);
            FrameLayout frame = new FrameLayout(this);
            frame.setBackgroundColor(BG);
            ScrollView vertical = new ScrollView(this);
            HorizontalScrollView horizontal = new HorizontalScrollView(this);
            ImageView big = new ImageView(this);
            big.setImageBitmap(b);
            big.setAdjustViewBounds(true);
            int w = getResources().getDisplayMetrics().widthPixels;
            horizontal.addView(big, w, -2);
            vertical.addView(horizontal, -1, -2);
            frame.addView(vertical, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
            TextView exit = new TextView(this);
            exit.setText("بستن  ×     |     برای زوم روی عکس بزن");
            exit.setTextColor(MINT);
            exit.setGravity(17);
            exit.setBackgroundColor(CARD);
            exit.setOnClickListener(v -> full.dismiss());
            frame.setPadding(0, dp(38), 0, dp(38));
            vertical.setPadding(0, dp(50), 0, dp(50));
            frame.addView(exit, -1, dp(48));
            big.setOnClickListener(
                v -> {
                  ViewGroup.LayoutParams lp = big.getLayoutParams();
                  lp.width = lp.width == w ? w * 2 : w;
                  big.setLayoutParams(lp);
                });
            full.setContentView(frame);
            full.show();
          });
    } catch (IOException e) {
      hint(c, label);
    }
  }
}
