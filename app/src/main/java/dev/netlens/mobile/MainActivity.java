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
import java.nio.charset.StandardCharsets;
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
  final ExecutorService workers = Executors.newCachedThreadPool();
  Snapshot snap;
  Store store;
  SharedPreferences settings;
  List<JSONObject> rows = new ArrayList<>();
  LinearLayout root, body;
  ScrollView scroll;
  int page = 0, family = 4, group = 0, limit = 20;
  boolean visible, auto, callbackSet;
  String lastSession = "", notice = "";
  Network running;
  String startedLink = "", testedLink = "";
  final Search search = new Search(this);
  TextView searchLabel;
  Probe job;
  long began;
  TextView time;
  final String[] keys = {"prefix", "radio", "apn"};
  final String[] labels = {"رنج IP", "نوع شبکه", "APN"};
  final Runnable tick =
      new Runnable() {
        public void run() {
          if (job == null) return;
          if (time != null)
            time.setText("در حال اندازه‌گیری   ·   " + num((Probe.ms() - began) / 1000) + " ثانیه");
          main.postDelayed(this, 1000);
        }
      };
  final Runnable delayed =
      () -> {
        Network n = snap.cm.getActiveNetwork();
        if (visible
            && auto
            && job == null
            && snap.issue(n).isEmpty()
            && !snap.fingerprint(n).equals(lastSession)) start(true);
      };
  final ConnectivityManager.NetworkCallback cb =
      new ConnectivityManager.NetworkCallback() {
        public void onAvailable(Network n) {
          changed();
        }

        public void onLost(Network n) {
          changed();
        }

        public void onCapabilitiesChanged(Network n, NetworkCapabilities caps) {
          changed();
        }

        public void onLinkPropertiesChanged(Network n, LinkProperties lp) {
          changed();
        }
      };
  String current = "";

  void changed() {
    if (!visible) return;
    Network n = snap.cm.getActiveNetwork();
    String issue = snap.issue(n);
    String link = snap.fingerprint(n);
    String identity = link + issue;
    if (job != null && (!running.equals(n) || !startedLink.equals(link) || !issue.isEmpty())) {
      lastSession = "";
      stopJob("اتصال عوض شد. تست ناتمام کنار گذاشته شد.");
    }
    if (current.equals(identity)) return;
    if (!issue.isEmpty() || !testedLink.equals(link)) {
      if (!testedLink.isEmpty() && notice.startsWith("هر سه سایت روی")) notice = "";
      testedLink = "";
    }
    current = identity;
    main.removeCallbacks(delayed);
    arm();
    if (auto && issue.isEmpty()) main.postDelayed(delayed, 2500);
    if (page == 0) draw();
  }

  public void onCreate(Bundle state) {
    super.onCreate(state);
    fonts();
    snap = new Snapshot(this);
    settings = getSharedPreferences("prefs", MODE_PRIVATE);
    store = new Store(this);
    rows = store.load();
    if (state != null) {
      page = state.getInt("page");
      guideSection = state.getInt("guide");
      interval = state.getInt("interval");
      family = state.getInt("family", 4);
      auto = state.getBoolean("auto");
      lastSession = state.getString("last", "");
    }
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

  protected void onSaveInstanceState(Bundle b) {
    super.onSaveInstanceState(b);
    b.putInt("page", page);
    b.putInt("guide", guideSection);
    b.putInt("interval", interval);
    b.putInt("family", family);
    b.putBoolean("auto", auto);
    b.putString("last", lastSession);
  }

  protected void onStart() {
    super.onStart();
    visible = true;
    rikka.shizuku.Shizuku.addRequestPermissionResultListener(search.permission);
    current = "";
    try {
      snap.cm.registerDefaultNetworkCallback(cb, main);
      callbackSet = true;
    } catch (Exception e) {
      notice = "پایش خودکار در دسترس نیست.";
      auto = false;
    }
    changed();
  }

  protected void onStop() {
    visible = false;
    rikka.shizuku.Shizuku.removeRequestPermissionResultListener(search.permission);
    search.stop("با خروج از برنامه، پایش متوقف شد.");
    testedLink = "";
    if (notice.startsWith("هر سه سایت روی")) notice = "";
    if (callbackSet) snap.cm.unregisterNetworkCallback(cb);
    callbackSet = false;
    main.removeCallbacks(periodic);
    main.removeCallbacks(delayed);
    if (job != null) {
      lastSession = "";
      stopJob("تست با خروج از برنامه متوقف شد.");
    }
    super.onStop();
  }

  protected void onDestroy() {
    workers.shutdownNow();
    store.close();
    super.onDestroy();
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

  TextView mono(LinearLayout p, String s, int size, int color) {
    TextView t = txt(p, s, size, color, false);
    t.setTypeface(Typeface.MONOSPACE);
    t.setTextDirection(View.TEXT_DIRECTION_LTR);
    t.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
    t.setTextIsSelectable(true);
    return t;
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

  int interval = 0, subPage = 0, historyMode = 0, groupLimit = 15;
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

  final Runnable periodic =
      () -> {
        if (visible
            && auto
            && interval > 0
            && job == null
            && snap.issue(snap.cm.getActiveNetwork()).isEmpty()) start(true);
      };

  void arm() {
    main.removeCallbacks(periodic);
    if (visible && auto && interval > 0 && job == null)
      main.postDelayed(periodic, interval * 60000L);
  }

  int guideSection = 0, priorPage = 0;

  void draw() {
    root.removeAllViews();
    time = null;
    searchLabel = null;
    LinearLayout header = box(root, true, 0, 0);
    header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    header.addView(new Art.Icon(this, 4, INK), dp(32), dp(32));
    TextView h = txt(header, "FilterTrack", 23, INK, true);
    weighted(h);
    h.setPadding(dp(7), 0, 0, 0);
    h.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
    h.setLetterSpacing(-.035f);
    LinearLayout tool = box(header, true, 0, 0);
    tool.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
    tool.setMinimumHeight(dp(44));
    tool.setPadding(dp(10), 0, dp(10), 0);
    tool.addView(new Art.Icon(this, page == 4 ? 12 : 5, MINT), dp(19), dp(19));
    TextView label = txt(tool, page == 4 ? "بازگشت" : "راهنما", 14, MINT, true);
    label.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
    label.setPadding(dp(7), 0, 0, 0);
    tap(
        tool,
        () -> {
          if (page == 4) navigate(priorPage);
          else help();
        });
    if (search.active || search.pulsing) {
      LinearLayout panel = box(root, true, 0xff142e40, 8);
      searchLabel =
          txt(
              panel,
              search.active ? search.label() : "تکرار لغو شد. منتظر خاموش شدن حالت پرواز…",
              13,
              BLUE,
              true);
      weighted(searchLabel);
      if (search.active) {
        TextView end = btn(panel, "توقف", 0xff462635, () -> search.stop("پایش را متوقف کردی."));
        fixed(end);
        end.setMinWidth(dp(71));
        end.setTextColor(ROSE);
      }
    }
    scroll = new ScrollView(this);
    scroll.setVerticalScrollBarEnabled(false);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    body = new LinearLayout(this);
    body.setOrientation(LinearLayout.VERTICAL);
    body.setPadding(0, 0, 0, dp(20));
    scroll.addView(body);
    rule(root);
    LinearLayout tabs = box(root, true, 0, 0);
    tabs.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    String[] names = {"خانه", "تاریخچه", "تحلیل", "تنظیمات"};
    for (int i = 0; i < 4; i++) {
      final int j = i;
      int color = page == i ? MINT : DIM;
      LinearLayout col = box(tabs, false, 0, 4);
      weighted(col);
      col.setGravity(Gravity.CENTER);
      if (i == page) col.setBackground(shape(0xff10302f, 16));
      col.addView(new Art.Icon(this, i, color), dp(22), dp(22));
      TextView t = txt(col, names[i], 12, color, page == i);
      t.setGravity(Gravity.CENTER);
      t.setPadding(0, dp(3), 0, 0);
      col.setSelected(page == i);
      tap(col, () -> navigate(j));
    }
    if (page == 0) home();
    else if (page == 1) history();
    else if (page == 2) compare();
    else if (page == 3) preferences();
    else guide();
  }

  void navigate(int next) {
    page = next;
    draw();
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

  TextView link(LinearLayout parent, String text, Runnable action) {
    TextView t = txt(parent, text, 13, MINT, true);
    fixed(t);
    t.setPadding(dp(6), dp(7), dp(6), dp(7));
    t.setMinHeight(dp(41));
    tap(t, action);
    return t;
  }

  void summaryBar(LinearLayout p, int full, int partial, int none) {
    LinearLayout r = box(p, true, 0, 0);
    LinearLayout keys = box(r, false, 0, 0);
    weighted(keys);
    int n = full + partial + none;
    int[] counts = {full, partial, none};
    int[] shades = {MINT, AMBER, ROSE};
    String[] titles = {"هر سه سایت", "یک یا دو سایت", "هیچ‌کدام"};
    for (int i = 0; i < 3; i++) {
      LinearLayout row = box(keys, true, 0, 0);
      TextView dot = txt(row, "●  ", 11, shades[i], true);
      fixed(dot);
      weighted(txt(row, titles[i], 13, INK, false));
      fixed(txt(row, num(counts[i]), 14, shades[i], true));
    }
    int side = dp(104);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(side, side);
    lp.setMarginStart(dp(18));
    r.addView(
        new Art.Ring(this, counts, strong, n > 0 ? num(Math.round(100.0 * full / n)) + "٪" : "—"),
        lp);
  }

  String clock(JSONObject r) {
    return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date(r.optLong("time")));
  }

  String elapsed(long ms) {
    long sec = ms / 1000;
    if (sec < 60) return num(sec) + " ثانیه";
    if (sec < 3600) return num(sec / 60) + " دقیقه و " + num(sec % 60) + " ثانیه";
    return num(sec / 3600) + " ساعت و " + num((sec % 3600) / 60) + " دقیقه";
  }

  void section(String s) {
    TextView t = txt(body, s, 19, INK, true);
    t.setPadding(dp(2), dp(16), dp(2), 0);
  }

  void pair(LinearLayout parent, String name, String value, int color) {
    LinearLayout r = box(parent, true, 0, 0);
    TextView a = txt(r, name, 14, INK, false);
    weighted(a);
    TextView b = txt(r, value, 13, color, true);
    weighted(b);
    b.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
  }

  void chip(LinearLayout p, String label, int color) {
    TextView t = txt(p, label, 12, color, true);
    t.setGravity(Gravity.CENTER);
    t.setPadding(dp(7), dp(5), dp(7), dp(5));
    t.setBackground(shape((color & 0xffffff) | 0x18000000, 9));
    weighted(t);
    ((LinearLayout.LayoutParams) t.getLayoutParams()).setMarginStart(dp(5));
  }

  void familyPicker() {
    LinearLayout r = box(body, true, CARD, 4);
    r.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    for (int f : new int[] {4, 6})
      btn(
              r,
              "IPv" + f,
              f == family ? SUB : 0,
              () -> {
                if (search.active) {
                  toast("برای تغییر نسخهٔ IP اول پایش را متوقف کن.");
                  return;
                }
                family = f;
                draw();
              })
          .setTextColor(f == family ? INK : DIM);
  }

  void mode() {
    if (search.active || search.pulsing || job != null) {
      toast("ابتدا تست یا پایش را متوقف کن.");
      return;
    }
    String[] items = {
      "خاموش",
      "فقط با تغییر اتصال",
      "تغییر اتصال و هر دقیقه",
      "تغییر اتصال و هر ۵ دقیقه",
      "تغییر اتصال و هر ۱۵ دقیقه",
      "تا موفقیت با تغییر دستی",
      "حالت پرواز خودکار با Shizuku"
    };
    int which = !auto ? 0 : interval == 0 ? 1 : interval == 1 ? 2 : interval == 5 ? 3 : 4;
    new AlertDialog.Builder(this)
        .setTitle("پایش هنگام نمایش برنامه")
        .setSingleChoiceItems(
            items,
            which,
            (d, i) -> {
              d.dismiss();
              if (i >= 5) {
                consent(() -> search.setup(i == 6));
                return;
              }
              if (i == 0) {
                auto = false;
                interval = 0;
                main.removeCallbacks(delayed);
                arm();
                draw();
                return;
              }
              consent(
                  () -> {
                    if (!callbackSet) {
                      toast("پایش در دسترس نیست");
                      return;
                    }
                    auto = true;
                    interval = new int[] {0, 0, 1, 5, 15}[i];
                    lastSession = "";
                    current = "";
                    changed();
                    arm();
                    draw();
                  });
            })
        .setNegativeButton("بستن", null)
        .show();
  }

  String modeName() {
    if (search.active) return search.flight ? "حالت پرواز" : "تا موفقیت";
    return !auto ? "خاموش" : interval == 0 ? "با تغییر اتصال" : "هر " + num(interval) + " دقیقه";
  }

  String status(JSONObject q) {
    if (q == null) return "—";
    if (Analysis.ok(q)) return "پاسخ داد";
    if (q.has("http")) return "خطای سایت";
    if (q.optString("error").equals("deadline")) return "ناتمام";
    if (q.optString("error").equals("no_address")) return "بدون آدرس";
    return "وصل نشد";
  }

  String outcome(int s) {
    return s < 0
        ? "نتیجه نامشخص"
        : s == 3
            ? "۳ سایت پاسخ دادند"
            : s == 0 ? "بدون پاسخ موفق" : s == 1 ? "۱ سایت پاسخ داد" : "۲ سایت پاسخ دادند";
  }

  void home() {
    Network n = snap.cm.getActiveNetwork();
    String issue = snap.issue(n);
    JSONObject r = rows.isEmpty() ? null : rows.get(0);
    boolean same =
        r != null
            && n != null
            && !testedLink.isEmpty()
            && testedLink.equals(snap.fingerprint(n))
            && r.optString("session").equals(snap.session(n))
            && issue.isEmpty();
    int s = r == null ? -1 : Analysis.score(r, family);
    LinearLayout hero = box(body, true, 0, 0);
    hero.setPadding(dp(7), dp(9), dp(15), dp(9));
    hero.setBackground(new Art.Sky());
    hero.setMinimumHeight(dp(166));
    LinearLayout words = box(hero, false, 0, 0);
    weighted(words);
    if (job != null) {
      txt(words, "در حال آزمایش", 21, INK, true);
      time = txt(words, "لطفاً صبر کن…", 13, 0xffcbebf6, false);
      txt(words, "اتصال را تغییر نده.", 13, DIM, false);
    } else if (r == null) {
      txt(words, "سنجش اینترنت موبایل", 12, MINT, true);
      txt(words, "کدام سایت‌ها باز می‌شوند؟", 22, INK, true);
      txt(words, "دسترسی به سه سایت را با دیتای سیم‌کارت بررسی کن.", 13, 0xffc5dae5, false);
    } else {
      txt(
          words,
          (same ? "تست این اتصال" : "آخرین تست") + "    ·    IPv" + family,
          12,
          0xffb5d6e3,
          false);
      txt(words, outcome(s), 18, !same ? DIM : s < 0 ? INK : shade(s), true);
      TextView m =
          txt(words, r.optString("operator") + "   ·   " + value(r, "radio"), 13, INK, true);
      m.setTextDirection(View.TEXT_DIRECTION_LTR);
      String day =
          new SimpleDateFormat("yyyy/MM/dd", Locale.US).format(new Date(r.optLong("time")));
      TextView stamp = txt(words, day + "    " + clock(r), 12, 0xffbbd2df, false);
      stamp.setTextDirection(View.TEXT_DIRECTION_LTR);
    }
    int size = dp(getResources().getConfiguration().screenWidthDp < 355 ? 120 : 153);
    hero.addView(new Art.Earth(this, job != null, same ? s : -1), size, size);
    if (!issue.isEmpty() && !search.pulsing) txt(body, issue, 14, AMBER, true);
    if (!same && r != null && issue.isEmpty() && job == null && !search.active)
      hint(body, "این نتیجه مربوط به تست قبلی است. برای بررسی اتصال فعلی دوباره تست بگیر.");
    if (!notice.isEmpty())
      txt(body, notice, 13, notice.startsWith("هر سه سایت روی") ? MINT : AMBER, false);
    if (!search.active && !search.pulsing) {
      LinearLayout actions = box(body, true, 0, 0);
      actions.setPadding(0, dp(6), 0, 0);
      if (job != null)
        btn(
                actions,
                "توقف تست",
                SUB,
                () -> {
                  stopJob("تست لغو شد.");
                  arm();
                  draw();
                })
            .setTextColor(ROSE);
      else if (issue.isEmpty()) {
        TextView go =
            btn(
                actions,
                r == null ? "شروع تست" : "تست دوباره",
                MINT,
                () -> consent(() -> start(false)));
        go.setTextSize(16);
        ((LinearLayout.LayoutParams) go.getLayoutParams()).weight = 1.25f;
      }
      TextView watch =
          btn(actions, auto ? "پایش  ·  " + modeName() : "پایش خودکار", SUB, () -> mode());
      if (auto) {
        watch.setTextColor(MINT);
        hint(body, "پایش هنگام نمایش برنامه فعال است و اینترنت مصرف می‌کند.");
      }
    }
    if (job != null && r == null) {
      hint(
          body,
          "اول آدرس سایت‌ها را پیدا می‌کنیم و بعد اتصال امن و پاسخ هر سایت را بررسی می‌کنیم.");
      return;
    }
    if (r == null) {
      section("قبل از شروع");
      LinearLayout intro = card();
      step(
          intro,
          1,
          "دیتای سیم‌کارت را روشن کن",
          "وای‌فای و VPN را خاموش کن تا نتیجه مربوط به اپراتورت باشد.");
      rule(intro);
      step(
          intro,
          2,
          "«شروع تست» را بزن",
          "برنامه را باز نگه دار. تا پایان تست سیم‌کارت را تغییر نده.");
      rule(intro);
      step(
          intro,
          3,
          "نتیجه را بخوان",
          "پاسخ وب‌سایت‌های تلگرام، یوتیوب و اینستاگرام جداگانه نمایش داده می‌شود.");
      btn(
          intro,
          "راهنمای خواندن نتایج",
          SUB,
          () -> {
            priorPage = 0;
            guideSection = 1;
            navigate(4);
          });
      return;
    }
    LinearLayout head = box(body, true, 0, 0);
    weighted(txt(head, job != null ? "تست قبلی" : "وضعیت سایت‌ها", 17, INK, true));
    link(head, "جزئیات تست  ‹", () -> details(r));
    LinearLayout sites = box(body, false, CARD, 0);
    sites.setPadding(dp(12), dp(5), dp(12), dp(6));
    LinearLayout top = box(sites, true, 0, 0);
    TextView th = txt(top, "وب‌سایت", 12, DIM, false);
    weighted(th);
    ((LinearLayout.LayoutParams) th.getLayoutParams()).weight = 1.26f;
    for (int f : new int[] {4, 6}) {
      TextView t = txt(top, "IPv" + f, 13, f == family ? MINT : DIM, true);
      weighted(t);
      t.setGravity(Gravity.CENTER);
      t.setMinHeight(dp(40));
      if (f == family) t.setBackground(shape(0xff163b40, 12));
      tap(
          t,
          () -> {
            if (search.active) {
              toast("برای تغییر نسخهٔ IP اول پایش را متوقف کن.");
              return;
            }
            family = f;
            draw();
          });
    }
    for (int i = 2; i < 5; i++) {
      if (i > 2) rule(sites);
      LinearLayout site = box(sites, true, 0, 0);
      site.setMinimumHeight(dp(47));
      LinearLayout name = box(site, true, 0, 0);
      weighted(name);
      ((LinearLayout.LayoutParams) name.getLayoutParams()).weight = 1.26f;
      name.addView(new Art.Icon(this, i + 5, INK), dp(23), dp(23));
      TextView t = txt(name, Analysis.LABEL[i], 13, INK, true);
      weighted(t);
      t.setPadding(0, 0, dp(5), 0);
      for (int f : new int[] {4, 6}) {
        JSONObject q = r.optJSONObject("p" + f + i);
        int color = Analysis.ok(q) ? MINT : Analysis.score(r, f) < 0 ? DIM : ROSE;
        TextView result = txt(site, status(q), 12, color, true);
        weighted(result);
        result.setGravity(Gravity.CENTER);
      }
      final int target = i;
      tap(site, () -> explain(r, target));
    }
    if (s < 0)
      hint(
          body,
          "تست ناقص بوده یا سایت‌های مرجع پاسخ نداده‌اند. برای نتیجهٔ مطمئن‌تر دوباره تست کن.");
    else if (s < 3)
      hint(
          body, "وصل نشدن به‌تنهایی فیلتر بودن را ثابت نمی‌کند. برای بررسی علت، روی نام سایت بزن.");
    trace(body, rows);
    if (rows.size() > 1) delta(body, r, rows.get(1), family);
  }

  void explain(JSONObject r, int i) {
    StringBuilder text = new StringBuilder(Analysis.HOSTS[i]);
    for (int f : new int[] {4, 6}) {
      JSONObject p = r.optJSONObject("p" + f + i);
      text.append("\n\nIPv").append(f).append("   ·   ").append(status(p)).append("\n");
      if (p == null || "deadline".equals(p.optString("error")))
        text.append("تست در زمان تعیین‌شده کامل نشد.");
      else if (Analysis.ok(p))
        text.append("وب‌سایت به درخواست اولیه پاسخ داد. عملکرد خود اپ بررسی نشده است.");
      else if (Analysis.internal(p))
        text.append("برای این سایت آدرس خصوصی به دست آمد و اتصال موفق نبود.");
      else if (p.has("http"))
        text.append("ارتباط برقرار شد، ولی سایت کد خطای ")
            .append(p.optInt("http"))
            .append(" فرستاد.");
      else
        switch (p.optString("stage")) {
          case "DNS":
            text.append("برای این نوع اتصال آدرس قابل استفاده پیدا نشد.");
            break;
          case "TCP":
            text.append("آدرس پیدا شد، ولی ارتباط با سرور برقرار نشد.");
            break;
          case "TLS":
            text.append("ارتباط اولیه برقرار شد، ولی اتصال امن کامل نشد.");
            break;
          default:
            text.append("پاسخ معتبر وب‌سایت در زمان تعیین‌شده نرسید.");
        }
    }
    new AlertDialog.Builder(this)
        .setTitle(Analysis.LABEL[i])
        .setMessage(text.toString())
        .setPositiveButton("بستن", null)
        .setNeutralButton("جزئیات فنی", (d, w) -> details(r))
        .show();
  }

  void trace(LinearLayout parent, List<JSONObject> data) {
    if (data.isEmpty()) return;
    LinearLayout v = box(parent, false, CARD, 14);
    LinearLayout row = box(v, true, 0, 0);
    weighted(txt(row, "روند دسترسی", 16, INK, true));
    fixed(txt(row, "IPv" + family, 13, MINT, true));
    LinearLayout pick = box(v, true, 0, 0);
    TextView value = txt(pick, "", 13, INK, true);
    weighted(value);
    TextView stamp = txt(pick, "", 13, DIM, false);
    fixed(stamp);
    java.util.function.IntConsumer browse =
        index -> {
          JSONObject r = data.get(index);
          int score = Analysis.score(r, family);
          value.setText(score < 0 ? "نامشخص" : num(score) + " از ۳ سایت");
          value.setTextColor(shade(score));
          stamp.setText(clock(r));
        };
    browse.accept(0);
    v.addView(new Art.Trace(this, data, family, browse), -1, dp(77));
    hint(
        v,
        Math.min(24, data.size()) == 1
            ? "اولین تست ثبت شد."
            : "جدیدترین تست سمت راست است. روی هر نقطه بزن.");
  }

  void delta(LinearLayout parent, JSONObject a, JSONObject b, int f) {
    LinearLayout d = box(parent, false, CARD, 14);
    title(d, parent == body ? "تغییرات نسبت به تست قبل" : "مقایسهٔ اولین و آخرین تست");
    for (String[] k :
        new String[][] {
          {"اتصال", "session"},
          {"اپراتور", "operator"},
          {"آی‌پی عمومی " + f, "ip" + f},
          {"سرورهای DNS", "dns"}
        }) pair(d, k[0], Analysis.diff(b.optString(k[1]), a.optString(k[1])), BLUE);
    pair(d, "سلول‌های ثبت‌شده", Analysis.diff(Analysis.cells(b), Analysis.cells(a)), BLUE);
    for (int i = 2; i < 5; i++) {
      JSONObject p = a.optJSONObject("p" + f + i), q = b.optJSONObject("p" + f + i);
      String status = Analysis.dnsDiff(q, p);
      pair(d, "DNS " + Analysis.LABEL[i], status, Analysis.internal(p) ? AMBER : DIM);
    }
    hint(d, "برای تست‌های قدیمی فقط آدرسی که برای اتصال انتخاب شده مقایسه می‌شود.");
  }

  void preferences() {
    section("پایش و حریم خصوصی");
    LinearLayout c = card();
    title(c, "زمان‌بندی تست‌ها");
    btn(c, "پایش  ·  " + modeName(), SUB, () -> mode());
    hint(c, "تست دوره‌ای از دیتای موبایل استفاده می‌کند. با خروج از برنامه پایش متوقف می‌شود.");
    LinearLayout extra = card();
    title(extra, "اطلاعات تکمیلی");
    hint(
        extra,
        "مجوزها اختیاری‌اند. برای ثبت اطلاعات سلول شبکه، اجازهٔ دسترسی به مکان دقیق لازم است."
            + " شناسهٔ سلول می‌تواند موقعیت تقریبی را نشان دهد.");
    String apn = settings.getString("apn", "");
    btn(extra, apn.isEmpty() ? "APN  ·  تشخیص خودکار" : "APN  ·  " + apn, SUB, () -> apn());
    if (!snap.can(Manifest.permission.READ_PHONE_STATE))
      btn(
          extra,
          "مجوز تلفن برای شبکه و بررسی تماس",
          SUB,
          () -> requestPermissions(new String[] {Manifest.permission.READ_PHONE_STATE}, 10));
    else pair(extra, "مجوز تلفن", "فعال", MINT);
    if (!snap.can(Manifest.permission.ACCESS_FINE_LOCATION))
      btn(
          extra,
          "مجوز مکان برای سلول‌ها",
          SUB,
          () ->
              requestPermissions(
                  new String[] {
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                  },
                  11));
    else pair(extra, "مجوز مکان", "فعال", MINT);
    btn(
        extra,
        "تنظیمات برنامه در اندروید",
        SUB,
        () ->
            startActivity(
                new Intent(
                    android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + getPackageName()))));
    LinearLayout data = card();
    title(data, "داده‌های روی گوشی");
    hint(data, "۵۰۰ تست آخر ذخیره می‌شوند. فایل کامل را عمومی منتشر نکن.");
    if (!rows.isEmpty()) {
      btn(data, "خروجی JSON", MINT, () -> exportMenu());
      btn(
              data,
              "پاک کردن تاریخچه",
              SUB,
              () ->
                  new AlertDialog.Builder(this)
                      .setTitle("همهٔ تست‌ها پاک شوند؟")
                      .setNegativeButton("لغو", null)
                      .setPositiveButton(
                          "پاک کردن",
                          (dlg, w) -> {
                            search.stop("پایش متوقف شد.");
                            testedLink = "";
                            if (job != null) stopJob("");
                            auto = false;
                            arm();
                            main.removeCallbacks(delayed);
                            store.clear();
                            rows.clear();
                            draw();
                          })
                      .show())
          .setTextColor(ROSE);
    }
    btn(body, "راهنمای استفاده", SUB, () -> help());
    TextView credit = txt(body, "FilterTrack  1.3.0    ·    by Firstham", 13, DIM, false);
    credit.setGravity(Gravity.CENTER);
    credit.setPadding(0, dp(18), 0, dp(8));
  }

  public void onRequestPermissionsResult(int code, String[] p, int[] g) {
    super.onRequestPermissionsResult(code, p, g);
    if (code == Search.PHONE) {
      if (g.length > 0 && g[0] == 0) search.setup(true);
      else toast("برای تست بدون مجوز تلفن، روش دستی را انتخاب کن.");
    }
    draw();
  }

  void consent(Runnable next) {
    if (settings.getBoolean("consent", false)) {
      next.run();
      return;
    }
    new AlertDialog.Builder(this)
        .setTitle("قبل از شروع تست")
        .setMessage(
            "هر تست کمی از حجم اینترنتت را مصرف می‌کند. سایت‌های زیر آی‌پی تو را می‌بینند و اپراتور"
                + " هم ممکن است متوجه این ارتباط شود.\n\n"
                + String.join("\n", Analysis.HOSTS)
                + "\n"
                + "api.ipify.org\n"
                + "api6.ipify.org\n\n"
                + "گزارش‌ها روی گوشی می‌مانند. پایش خودکار فقط هنگام نمایش برنامه انجام می‌شود.")
        .setNegativeButton("لغو", null)
        .setPositiveButton(
            "شروع",
            (d, w) -> {
              settings.edit().putBoolean("consent", true).apply();
              next.run();
            })
        .show();
  }

  void apn() {
    EditText e = new EditText(this);
    e.setSingleLine();
    e.setText(settings.getString("apn", ""));
    e.setHint("خالی برای تشخیص خودکار");
    e.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(64)});
    new AlertDialog.Builder(this)
        .setTitle("برچسب دستی برای همهٔ سیم‌کارت‌ها")
        .setMessage(
            "این برچسب فقط در گزارش ثبت می‌شود و تنظیمات گوشی را تغییر نمی‌دهد. بعد از تعویض"
                + " سیم‌کارت آن را بررسی کن.")
        .setView(e)
        .setPositiveButton(
            "ذخیره",
            (d, w) -> {
              settings.edit().putString("apn", e.getText().toString().trim()).apply();
              draw();
            })
        .setNegativeButton("لغو", null)
        .show();
  }

  void start(boolean automatic) {
    Network n = snap.cm.getActiveNetwork();
    if (job != null || !visible || !snap.issue(n).isEmpty()) {
      draw();
      return;
    }
    main.removeCallbacks(delayed);
    main.removeCallbacks(periodic);
    testedLink = "";
    final Probe p = new Probe(n);
    job = p;
    running = n;
    lastSession = startedLink = snap.fingerprint(n);
    notice = "";
    began = Probe.ms();
    final String apn = settings.getString("apn", "");
    if (page == 0) draw();
    main.post(tick);
    workers.execute(
        () -> {
          try {
            JSONObject r = snap.take(n, automatic ? "auto" : "manual", apn);
            p.collect(r);
            main.post(() -> finishTest(p, n, r));
          } catch (Exception e) {
            p.cancel();
            main.post(() -> finishTest(p, n, null));
          }
        });
  }

  void finishTest(Probe p, Network n, JSONObject r) {
    if (p != job || !visible) return;
    main.removeCallbacks(tick);
    job = null;
    running = null;
    if (r == null
        || !startedLink.equals(snap.fingerprint(n))
        || !n.equals(snap.cm.getActiveNetwork())
        || !snap.issue(n).isEmpty())
      notice = "اتصال پایدار نبود یا تست کامل نشد. دوباره امتحان کن.";
    else
      try {
        store.add(r);
        rows.add(0, r);
        if (rows.size() > 500) rows.remove(rows.size() - 1);
        toast("تست ذخیره شد");
      } catch (Exception e) {
        notice = "ذخیره نشد. فضای گوشی را بررسی کن.";
      }
    if (notice.isEmpty()) {
      testedLink = startedLink;
      search.complete(r);
    } else search.stop(notice);
    arm();
    int y = scroll.getScrollY();
    draw();
    if (page != 0) scroll.post(() -> scroll.scrollTo(0, y));
  }

  void stopJob(String msg) {
    Probe p = job;
    job = null;
    running = null;
    notice = msg;
    main.removeCallbacks(tick);
    if (p != null) workers.execute(p::cancel);
    search.stop(msg);
  }

  String value(JSONObject r, String k) {
    String s = r.optString(k);
    return s.isEmpty() ? "—" : s;
  }

  static int shade(int score) {
    return score < 0 ? DIM : score == 3 ? MINT : score == 0 ? ROSE : AMBER;
  }

  void history() {
    List<Analysis.Span> sessions = Analysis.spans(rows, family);
    LinearLayout intro = box(body, true, 0, 0);
    weighted(txt(intro, "تاریخچه", 21, INK, true));
    if (!rows.isEmpty()) link(intro, "خروجی JSON  ‹", this::exportMenu);
    hint(body, num(rows.size()) + " تست ثبت‌شده در " + num(sessions.size()) + " اتصال");
    LinearLayout tabs = box(body, true, CARD, 4);
    btn(
        tabs,
        "تست‌ها",
        historyMode == 0 ? SUB : 0,
        () -> {
          historyMode = 0;
          limit = 20;
          draw();
        });
    btn(
        tabs,
        "اتصال‌ها",
        historyMode == 1 ? SUB : 0,
        () -> {
          historyMode = 1;
          limit = 20;
          draw();
        });
    if (rows.isEmpty()) {
      hint(body, "هنوز تستی ثبت نشده.");
      return;
    }
    if (historyMode == 1) {
      familyPicker();
      hint(body, "بازه، فاصلهٔ اولین و آخرین تست ثبت‌شده است. وضعیت بین تست‌ها مشخص نیست.");
    }
    int max = historyMode == 1 ? sessions.size() : rows.size();
    for (int i = 0; i < Math.min(limit, max); i++) {
      Analysis.Span s = historyMode == 1 ? sessions.get(i) : null;
      JSONObject r = s != null ? s.newest : rows.get(i);
      LinearLayout v = card();
      LinearLayout first = box(v, true, 0, 0);
      weighted(txt(first, r.optString("operator") + "   " + value(r, "radio"), 15, INK, true));
      TextView stamp = txt(first, when(r), 12, DIM, false);
      stamp.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
      LinearLayout marks = box(v, true, 0, 0);
      for (int f : new int[] {4, 6}) {
        int score = Analysis.score(r, f);
        chip(marks, "IPv" + f + "   ·   " + (score < 0 ? "؟" : num(score) + " از ۳"), shade(score));
      }
      if (s == null) {
        pair(
            v,
            Analysis.prefix(r.optString("ip4")).isEmpty()
                ? "رنج نامشخص"
                : Analysis.prefix(r.optString("ip4")),
            (r.optString("trigger").equals("manual") ? "دستی" : "خودکار") + "   ‹",
            BLUE);
        tap(v, () -> details(r));
      } else {
        pair(v, num(s.count) + " تست", s.count == 1 ? "تک‌نمونه" : elapsed(s.duration()), BLUE);
        if (s.count > 1)
          pair(
              v,
              "تغییر امتیاز IPv" + family,
              s.validPairs == 0
                  ? "نامشخص"
                  : num(s.changes) + " از " + num(s.validPairs) + " مقایسه",
              INK);
        pair(
            v,
            "تغییر سلول",
            s.cellPairs == 0
                ? "نامشخص"
                : num(s.cellChanges) + " از " + num(s.cellPairs) + " مقایسه",
            INK);
        hint(v, "امتیازها مربوط به آخرین تست این اتصال هستند.");
        btn(v, "بررسی اتصال", SUB, () -> sessionDetails(s));
      }
    }
    if (max > limit)
      btn(
          body,
          "موارد قدیمی‌تر",
          SUB,
          () -> {
            int y = scroll.getScrollY();
            limit += 20;
            draw();
            scroll.post(() -> scroll.scrollTo(0, y));
          });
  }

  void sessionDetails(Analysis.Span s) {
    int begin = rows.indexOf(s.newest);
    List<JSONObject> subset = new ArrayList<>(rows.subList(begin, begin + s.count));
    ScrollView sv = new ScrollView(this);
    LinearLayout pane = new LinearLayout(this);
    pane.setOrientation(LinearLayout.VERTICAL);
    pane.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    pane.setPadding(dp(14), 0, dp(14), dp(16));
    sv.addView(pane);
    sv.setBackgroundColor(BG);
    title(pane, num(s.count) + " تست  ·  IPv" + family);
    hint(pane, "شروع نمونه‌ها   " + when(s.oldest));
    if (s.count > 1) {
      hint(pane, "پایان نمونه‌ها   " + when(s.newest));
      trace(pane, subset);
      delta(pane, s.newest, s.oldest, family);
    }
    for (JSONObject r : subset) {
      int score = Analysis.score(r, family);
      TextView t =
          btn(
              pane,
              clock(r) + "   ·   " + (score < 0 ? "نامشخص" : num(score) + " سایت از ۳"),
              SUB,
              () -> details(r));
      t.setTextColor(shade(score));
    }
    new AlertDialog.Builder(this)
        .setTitle("تست‌های یک اتصال")
        .setView(sv)
        .setPositiveButton("بستن", null)
        .show();
  }

  void details(JSONObject r) {
    ScrollView sc = new ScrollView(this);
    LinearLayout p = new LinearLayout(this);
    p.setOrientation(LinearLayout.VERTICAL);
    p.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
    p.setPadding(dp(18), 0, dp(18), dp(10));
    sc.addView(p);
    sc.setBackgroundColor(BG);
    hint(p, when(r) + "   ·   " + num(r.optLong("durationMs")) + " میلی‌ثانیه");
    title(p, r.optString("operator") + "   " + value(r, "radio"));
    for (int f : new int[] {4, 6}) {
      mono(p, "IPv" + f + "   " + value(r, "ip" + f), 15, MINT);
      JSONObject echo = r.optJSONObject("echo" + f);
      if (r.optString("ip" + f).isEmpty() && echo != null)
        mono(p, "ipify  " + value(echo, "stage") + "  " + value(echo, "error"), 12, DIM);
      for (int i = 0; i < 5; i++) {
        JSONObject a = r.optJSONObject("p" + f + i);
        if (a == null) continue;
        LinearLayout v = box(p, false, CARD, 10);
        mono(v, Analysis.HOSTS[i], 14, INK);
        mono(
            v,
            a.has("http")
                ? "HTTP " + a.optInt("http")
                : value(a, "stage") + "  " + value(a, "error"),
            13,
            Analysis.ok(a) ? MINT : AMBER);
        mono(
            v,
            "DNS "
                + value(a, "dnsMs")
                + "   TCP "
                + value(a, "tcpMs")
                + "   TLS "
                + value(a, "tlsMs")
                + "   HTTP "
                + value(a, "httpMs")
                + " ms",
            12,
            DIM);
        if (a.has("remote")) {
          hint(v, Analysis.internal(a) ? "مقصد انتخاب‌شده خصوصی است" : "مقصد انتخاب‌شده");
          mono(v, a.optString("remote"), 13, Analysis.internal(a) ? AMBER : DIM);
          SortedSet<String> more = Analysis.answers(a);
          more.remove(a.optString("remote"));
          if (!more.isEmpty()) {
            hint(v, "سایر آدرس‌های دریافتی");
            mono(v, String.join("\n", more), 12, DIM);
          }
        }
      }
    }
    int index = rows.indexOf(r);
    if (index >= 0 && index + 1 < rows.size()) {
      LinearLayout diff = box(p, false, CARD, 12);
      title(diff, "مقایسه با تست قبلی");
      JSONObject prev = rows.get(index + 1);
      pair(diff, "اتصال", Analysis.diff(prev.optString("session"), r.optString("session")), BLUE);
      pair(diff, "سلول‌ها", Analysis.diff(Analysis.cells(prev), Analysis.cells(r)), BLUE);
      for (int f : new int[] {4, 6})
        for (int i = 2; i < 5; i++)
          pair(
              diff,
              Analysis.LABEL[i] + "  IPv" + f,
              Analysis.dnsDiff(prev.optJSONObject("p" + f + i), r.optJSONObject("p" + f + i)),
              BLUE);
    }
    title(p, "مشخصات شبکه");
    for (String k :
        new String[] {
          "interface",
          "apn",
          "apnSource",
          "addresses",
          "dns",
          "privateDns",
          "privateDnsHost",
          "routes",
          "registeredCells"
        }) mono(p, k + "   " + value(r, k).replace("\\/", "/"), 13, INK);
    new AlertDialog.Builder(this)
        .setTitle("جزئیات اتصال")
        .setView(sc)
        .setPositiveButton("بستن", null)
        .show();
  }

  void compare() {
    section("تحلیل دسترسی");
    familyPicker();
    if (rows.isEmpty()) {
      hint(body, "پس از اولین تست، نتیجه را اینجا می‌بینی.");
      return;
    }
    LinearLayout tabs = box(body, true, 0, 0);
    String[] titles = {"اتصال‌ها", "پاسخ DNS", "خطاها"};
    for (int i = 0; i < 3; i++) {
      final int j = i;
      btn(
              tabs,
              titles[i],
              i == subPage ? SUB : 0,
              () -> {
                subPage = j;
                draw();
              })
          .setTextColor(i == subPage ? BLUE : DIM);
    }
    if (subPage == 1) {
      LinearLayout top = card();
      title(top, "آدرس‌های مقصد  ·  IPv" + family);
      hint(
          top,
          "یک سایت می‌تواند چند آدرس داشته باشد. تغییر آدرس یا دریافت آدرس خصوصی به‌تنهایی نشانهٔ"
              + " قطعی فیلترینگ نیست.");
      for (int i = 2; i < 5; i++) {
        LinearLayout v = card();
        LinearLayout siteTitle = box(v, true, 0, 0);
        siteTitle.addView(new Art.Icon(this, i + 5, INK), dp(26), dp(26));
        weighted(txt(siteTitle, "  " + Analysis.LABEL[i], 16, INK, true));
        int changed = 0, compared = 0, local = 0, known = 0;
        JSONObject previous = null;
        for (JSONObject r : rows) {
          JSONObject a = r.optJSONObject("p" + family + i);
          if (a != null && a.has("remote")) known++;
          if (Analysis.internal(a)) local++;
          String diff = Analysis.dnsDiff(previous, a);
          if (!diff.equals("نامشخص")) compared++;
          if (diff.equals("تغییر کرد")) changed++;
          previous = a;
        }
        pair(
            v,
            "تغییر پاسخ",
            compared == 0 ? "نامشخص" : num(changed) + " از " + num(compared) + " مقایسه",
            BLUE);
        pair(
            v,
            "مقصد خصوصی",
            known == 0 ? "نامشخص" : num(local) + " از " + num(known) + " تست",
            local > 0 ? AMBER : INK);
        hint(v, "پاسخ آخرین تست");
        JSONObject last = rows.get(0).optJSONObject("p" + family + i);
        String list = String.join("\n", Analysis.answers(last));
        mono(v, list.isEmpty() ? "—" : list, 13, Analysis.internal(last) ? AMBER : MINT);
        if (rows.size() > 1) {
          hint(v, "پاسخ تست قبل");
          String prev =
              String.join("\n", Analysis.answers(rows.get(1).optJSONObject("p" + family + i)));
          mono(v, prev.isEmpty() ? "—" : prev, 13, DIM);
        }
      }
      return;
    }
    if (subPage == 2) {
      hint(body, "مرحلهٔ آخر هر درخواست  •  شامل همهٔ تست‌ها، حتی تست‌های تکراری و بدون مرجع موفق");
      for (int i = 2; i < 5; i++) {
        LinearLayout v = card();
        LinearLayout siteTitle = box(v, true, 0, 0);
        siteTitle.addView(new Art.Icon(this, i + 5, INK), dp(26), dp(26));
        weighted(txt(siteTitle, "  " + Analysis.LABEL[i], 16, INK, true));
        int[] n = Analysis.stages(rows, family, i);
        String[] names = {
          "موفق", "دریافت آدرس DNS", "اتصال TCP", "اتصال امن TLS", "پاسخ HTTPS", "مهلت یا نامشخص"
        };
        int[] colors = {MINT, AMBER, ROSE, 0xffca9dff, 0xff82b9ff, DIM};
        bar(v, n, colors);
        for (int k = 0; k < n.length; k++)
          if (n[k] > 0 || k == 0)
            pair(v, names[k], num(n[k]) + " از " + num(rows.size()), colors[k]);
      }
      hint(
          body,
          "این خطاها نشان می‌دهند تست در کدام مرحله متوقف شده است. علت دقیق اختلال ممکن است متفاوت"
              + " باشد.");
      return;
    }
    List<Analysis.Group> gs = Analysis.groups(rows, keys[group], family);
    int valid = 0, full = 0, unknown = 0;
    for (Analysis.Group g : gs) {
      valid += g.valid();
      full += g.full;
      unknown += g.unknown;
    }
    LinearLayout c = card();
    title(c, "سهم موفقیت هر سه سایت");
    int partial = 0;
    for (Analysis.Group g : gs) partial += g.partial;
    summaryBar(c, full, partial, valid - full - partial);
    txt(c, num(full) + " از " + num(valid) + " اتصال قابل مقایسه", 16, MINT, true);
    hint(
        c,
        "فقط آخرین تست هر اتصال حساب می‌شود. "
            + num(unknown)
            + " اتصال نامشخص کنار گذاشته شده است.");
    int[] t = Analysis.transitions(rows, family);
    for (int i = 0; i <= 2; i += 2)
      pair(
          c,
          i == 0 ? "آی‌پی ثابت" : "آی‌پی متفاوت",
          t[i] == 0 ? "دادهٔ ناکافی" : num(t[i + 1]) + " تغییر از " + num(t[i]),
          BLUE);
    hint(
        c,
        "تغییر یعنی جابه‌جایی بین صفر و سه سایت موفق در دو تست متوالی از یک اپراتور با آی‌پی"
            + " معلوم.");
    LinearLayout selector = box(body, true, 0, 0);
    for (int i = 0; i < 3; i++) {
      final int j = i;
      btn(
          selector,
          labels[i],
          group == i ? SUB : 0,
          () -> {
            group = j;
            groupLimit = 15;
            draw();
          });
    }
    if (group == 0) hint(body, "گروه‌بندی بر اساس سه بخش اول IPv4 عمومی، حتی برای نتایج IPv6");
    for (int j = 0; j < Math.min(gs.size(), groupLimit); j++) {
      Analysis.Group g = gs.get(j);
      LinearLayout v = card();
      txt(v, g.name, 15, INK, true);
      int n = g.valid();
      if (n > 0) {
        bar(v, new int[] {g.full, g.partial, g.none}, new int[] {MINT, AMBER, ROSE});
        pair(
            v,
            num(g.full) + " موفق از " + num(n),
            num(Math.round(g.full * 100f / n)) + "٪ موفقیت",
            g.full == n ? MINT : g.none == n ? ROSE : AMBER);
        hint(
            v,
            num(g.partial)
                + " جزئی   ·   "
                + num(g.none)
                + " ناموفق"
                + (n < 3 ? "   ·   نمونهٔ کم" : ""));
      }
      if (g.unknown > 0) hint(v, num(g.unknown) + " نامشخص");
    }
    if (gs.size() > groupLimit)
      btn(
          body,
          "گروه‌های بیشتر",
          SUB,
          () -> {
            int y = scroll.getScrollY();
            groupLimit += 15;
            draw();
            scroll.post(() -> scroll.scrollTo(0, y));
          });
    hint(body, "این مقایسه علت تغییر دسترسی را مشخص نمی‌کند.");
  }

  void bar(LinearLayout v, int[] counts, int[] colors) {
    LinearLayout line = box(v, true, 0, 0);
    line.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
    line.setBackground(shape(SUB, 7));
    line.setClipToOutline(true);
    for (int i = 0; i < counts.length; i++)
      if (counts[i] > 0) {
        View part = new View(this);
        part.setBackgroundColor(colors[i]);
        line.addView(part, new LinearLayout.LayoutParams(0, dp(10), counts[i]));
      }
  }

  void exportMenu() {
    new AlertDialog.Builder(this)
        .setTitle("خروجی گرفتن از تاریخچه")
        .setMessage(
            "فایل کم‌جزئیات شامل رنج آی‌پی، نام اپراتور، نوع شبکه و نتیجه‌هاست و کاملاً ناشناس"
                + " نیست. فایل کامل شامل آدرس‌های دقیق، زمان، DNS، APN و گاهی شناسهٔ سلول است. آن"
                + " را عمومی منتشر نکن.")
        .setPositiveButton("کم‌جزئیات", (d, w) -> save(false))
        .setNeutralButton("کامل", (d, w) -> save(true))
        .setNegativeButton("لغو", null)
        .show();
  }

  void save(boolean full) {
    Intent i =
        new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("application/json")
            .addCategory(Intent.CATEGORY_OPENABLE);
    i.putExtra(Intent.EXTRA_TITLE, full ? "FilterTrack-private.json" : "FilterTrack-summary.json");
    startActivityForResult(i, full ? 21 : 20);
  }

  protected void onActivityResult(int request, int result, Intent data) {
    super.onActivityResult(request, result, data);
    if (result != RESULT_OK
        || data == null
        || data.getData() == null
        || (request != 20 && request != 21)) return;
    List<JSONObject> copy = new ArrayList<>(rows);
    workers.execute(
        () -> {
          try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
            out.write(
                Analysis.export(copy, request == 21).toString().getBytes(StandardCharsets.UTF_8));
          } catch (Exception e) {
            main.post(() -> toast("ذخیرهٔ فایل انجام نشد"));
            return;
          }
          main.post(() -> toast("فایل JSON ذخیره شد"));
        });
  }

  void help() {
    priorPage = page;
    guideSection = 0;
    navigate(4);
  }

  void step(LinearLayout p, int i, String title, String text) {
    LinearLayout r = box(p, true, 0, 0);
    r.setGravity(Gravity.TOP);
    r.setPadding(0, dp(7), 0, dp(8));
    TextView badge = txt(r, num(i), 14, MINT, true);
    badge.setGravity(Gravity.CENTER);
    badge.setBackground(shape(0xff18383c, 12));
    badge.setPadding(0, 0, 0, 0);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(30), dp(30));
    lp.setMarginEnd(dp(11));
    lp.topMargin = dp(3);
    badge.setLayoutParams(lp);
    LinearLayout copy = box(r, false, 0, 0);
    weighted(copy);
    txt(copy, title, 15, INK, true);
    hint(copy, text);
  }

  void info(LinearLayout p, String h, String text) {
    txt(p, h, 15, INK, true);
    TextView t = txt(p, text, 14, DIM, false);
    t.setLineSpacing(dp(2), 1.08f);
    t.setPadding(0, dp(2), 0, dp(10));
  }

  void guide() {
    section("راهنمای FilterTrack");
    LinearLayout menu = box(body, true, CARD, 4);
    String[] names = {"شروع", "نتیجه‌ها", "حریم خصوصی"};
    for (int i = 0; i < 3; i++) {
      int j = i;
      TextView b =
          btn(
              menu,
              names[i],
              j == guideSection ? SUB : 0,
              () -> {
                guideSection = j;
                draw();
              });
      b.setTextSize(13);
      b.setTextColor(j == guideSection ? MINT : DIM);
    }
    if (guideSection == 0) {
      LinearLayout top = card();
      title(top, "این برنامه چه کار می‌کند؟");
      txt(
          top,
          "فیلترترک بررسی می‌کند که وب‌سایت‌های تلگرام، یوتیوب و اینستاگرام با اینترنت سیم‌کارتت"
              + " پاسخ می‌دهند یا نه. نتیجه را ذخیره می‌کند تا بتوانی وضعیت اینترنت را در زمان‌های"
              + " مختلف مقایسه کنی.",
          14,
          DIM,
          false);
      hint(
          top,
          "برنامه VPN نیست. فقط اگر خودت حالت پرواز خودکار را انتخاب و تأیید کنی، اتصال گوشی را"
              + " موقتاً قطع می‌کند.");
      LinearLayout steps = card();
      step(
          steps,
          1,
          "اینترنت موبایل را آماده کن",
          "وای‌فای و VPN را خاموش و دیتای سیم‌کارت موردنظر را روشن کن. برای تست معمولی نیازی به"
              + " مجوز مکان یا تلفن نداری.");
      rule(steps);
      step(
          steps,
          2,
          "از خانه تست بگیر",
          "دکمهٔ تست را بزن و تا پایان، برنامه را باز نگه دار. هر تست کمی از حجم اینترنتت را مصرف"
              + " می‌کند.");
      rule(steps);
      step(
          steps,
          3,
          "پاسخ هر سایت را ببین",
          "روی ردیف هر سایت بزن تا توضیح سادهٔ نتیجه را ببینی. با لمس عنوان IPv4 یا IPv6، نتیجهٔ"
              + " بالای صفحه و نمودار عوض می‌شوند.");
      rule(steps);
      step(
          steps,
          4,
          "تغییرات را دنبال کن",
          "در «تاریخچه» می‌توانی تست‌های یک اتصال را کنار هم ببینی. برای تکرار خودکار، از صفحهٔ"
              + " خانه «پایش خودکار» را بزن. تا وقتی برنامه روی صفحه است تست‌ها تکرار می‌شوند.");
      LinearLayout until = card();
      title(until, "چطور تا اولین موفقیت تست بگیرم؟");
      step(
          until,
          1,
          "اول نسخهٔ IP را انتخاب کن",
          "در خانه بالای جدول روی IPv4 یا IPv6 بزن. اگر مطمئن نیستی، IPv4 را انتخاب کن. بعد «پایش"
              + " خودکار» را بزن.");
      step(
          until,
          2,
          "روش دستی",
          "«تا موفقیت با تغییر دستی» را بزن. بعد از تست، اگر هر سه سایت پاسخ ندادند، پنل سریع را"
              + " پایین بکش و حالت پرواز را روشن و خاموش کن. با برگشت دیتا، تست بعدی خودکار شروع"
              + " می‌شود.");
      step(
          until,
          3,
          "روش خودکار",
          "Shizuku را راه‌اندازی کن و در فیلترترک «حالت پرواز خودکار» را بزن. اجازهٔ Shizuku برای"
              + " تغییر حالت پرواز و اجازهٔ تلفن برای بررسی تماس است. پس از تأیید، برنامه تا ۱۰ بار"
              + " حالت پرواز را روشن و خاموش می‌کند. ممکن است تماس یا پیامکی را از دست بدهی.");
      hint(
          until,
          "با پاسخ هر سه سایت، تکرار قطع می‌شود و اتصال باقی می‌ماند. دکمهٔ «توقف» یا خروج از"
              + " برنامه هم جلوی تکرار را می‌گیرد. اگر حالت پرواز خاموش نشد، آن را از پنل سریع"
              + " خاموش کن.");
      btn(body, "رفتن به خانه", MINT, () -> navigate(0));
    } else if (guideSection == 1) {
      LinearLayout c = card();
      title(c, "رنگ‌ها چه معنایی دارند؟");
      hint(
          c,
          "کرهٔ خاکستری یعنی برای این اتصال نتیجهٔ معتبر نداریم. هنگام تست آبی است. با صفر پاسخ"
              + " قرمز و با یک یا دو پاسخ نارنجی می‌شود. فقط وقتی هر سه سایت در همین تست پاسخ"
              + " بدهند، کره فیروزه‌ای و روشن می‌شود.");
      String[] titles = {
        "۳ سایت پاسخ دادند",
        "یک یا ۲ سایت پاسخ دادند",
        "هیچ سایتی پاسخ موفق نداد",
        "نتیجه نامشخص است"
      };
      int[] colors = {MINT, AMBER, ROSE, DIM};
      for (int i = 0; i < 4; i++) txt(c, "●   " + titles[i], 14, colors[i], true);
      hint(
          c,
          "رنگ‌ها برای هر نوع اتصال جدا هستند. خاکستری یعنی تست ناقص بوده یا سایت‌های مرجع هم پاسخ"
              + " نداده‌اند.");
      LinearLayout x = card();
      info(
          x,
          "چرا دو ستون داریم؟",
          "IPv4 و IPv6 دو روش آدرس‌دهی در اینترنت هستند. ممکن است اپراتورت فقط یکی را پشتیبانی کند."
              + " اگر یک ستون موفق بود، سایت از همان مسیر پاسخ داده است.");
      info(
          x,
          "آیا «وصل نشد» یعنی فیلتر است؟",
          "به‌تنهایی خیر. ضعف اینترنت، اختلال سایت یا محدودیت شبکه هم می‌تواند همین نتیجه را بدهد."
              + " برنامه برای مقایسه example.com و ویکی‌پدیا را هم آزمایش می‌کند.");
      info(
          x,
          "چرا سایت پاسخ می‌دهد ولی اپ باز نمی‌شود؟",
          "فیلترترک فقط پاسخ اولیهٔ وب‌سایت را بررسی می‌کند. پخش فیلم، ورود به حساب و پیام‌رسانی"
              + " ممکن است به سرورهای دیگری وابسته باشند.");
      info(
          x,
          "تست و اتصال چه فرقی دارند؟",
          "هر بار بررسی یک تست است. تا وقتی اندروید همان شبکه را گزارش می‌کند، چند تست می‌توانند"
              + " مربوط به یک اتصال باشند. در آمار رنج‌ها فقط آخرین تست هر اتصال شمرده می‌شود.");
      info(
          x,
          "آی‌پی و رنج یعنی چه؟",
          "آی‌پی عمومی آدرسی است که یک سرویس اینترنتی از اتصال تو می‌بیند. برای مقایسه، آدرس‌های"
              + " IPv4 با سه بخش اول یکسان در یک گروه قرار می‌گیرند. این شباهت علت دسترسی را ثابت"
              + " نمی‌کند.");
      LinearLayout t = card();
      title(t, "از آدرس تا پاسخ سایت");
      step(t, 1, "DNS", "گوشی آدرس سایت را پیدا می‌کند.");
      step(t, 2, "TCP", "گوشی تلاش می‌کند با سرور ارتباط بگیرد.");
      step(t, 3, "TLS", "گوشی و سرور یک ارتباط امن برقرار می‌کنند.");
      step(
          t,
          4,
          "HTTPS",
          "وب‌سایت یک کد پاسخ می‌فرستد. کدهای ۲۰۰ تا ۳۹۹ در این برنامه موفق حساب می‌شوند.");
    } else {
      LinearLayout x = card();
      info(
          x,
          "چه کسی تست‌ها را می‌بیند؟",
          "درخواست مستقیم به سه سایت، دو سایت مرجع و سرویس ipify فرستاده می‌شود. این سرویس‌ها آی‌پی"
              + " تو را می‌بینند و اپراتور هم ممکن است متوجه ارتباط شود. گزارش برای سازنده ارسال"
              + " نمی‌شود.");
      info(
          x,
          "چه چیزهایی ذخیره می‌شود؟",
          "۵۰۰ تست آخر روی گوشی می‌مانند. برای گرفتن فایل از «تاریخچه» و برای حذف داده‌ها از"
              + " «تنظیمات» استفاده کن. حذف تاریخچه فایل‌هایی را که قبلاً ذخیره کرده‌ای پاک"
              + " نمی‌کند.");
      info(
          x,
          "چرا مجوز مکان و تلفن می‌خواهد؟",
          "اندروید برای نمایش اطلاعات سلول‌های موبایل به مجوز مکان و برای بعضی اطلاعات شبکه به مجوز"
              + " تلفن نیاز دارد. تست عادی بدون این مجوزها هم کار می‌کند. فقط برای حالت پرواز"
              + " خودکار، مجوز تلفن برای بررسی تماس لازم است. شناسهٔ سلول می‌تواند موقعیت تقریبی را"
              + " نشان بدهد.");
      info(
          x,
          "کدام فایل را به اشتراک بگذارم؟",
          "گزارش کامل شامل زمان دقیق، آی‌پی، DNS و گاهی شناسهٔ سلول است. آن را عمومی منتشر نکن."
              + " گزارش کم‌جزئیات هم نام اپراتور و رنج آی‌پی را دارد. پیش از ارسال، فایل را بررسی"
              + " کن.");
    }
  }

  @Override
  public void onBackPressed() {
    if (page == 4) navigate(priorPage);
    else if (page != 0) navigate(0);
    else super.onBackPressed();
  }
}
