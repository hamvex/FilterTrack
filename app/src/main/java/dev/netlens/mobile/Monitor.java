package dev.netlens.mobile;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.telephony.*;
import java.util.concurrent.*;
import org.json.*;
import rikka.shizuku.Shizuku;

public final class Monitor extends Service {
  static Monitor live;
  static Runnable observer, onStored;
  static String status = "برای شروع، تست اتصال رو بزن", link = "";
  boolean once;
  static long tested;
  static int family = 4;
  static JSONObject row;
  static long tries;
  static boolean won;
  static final ExecutorService records = Executors.newSingleThreadExecutor();
  static volatile boolean storageError;

  int pref(String k, int def) {
    return getSharedPreferences("timing", 0).getInt(k, def);
  }

  JSONObject copy(JSONObject q) throws JSONException {
    JSONObject o = new JSONObject();
    for (String key :
        new String[] {
          "http", "error", "stage", "elapsed", "dnsMs", "tcpMs", "tlsMs", "httpMs", "tls"
        }) if (q.has(key)) o.put(key, q.get(key));
    return o;
  }

  long restoredAt;

  void metadata(JSONObject r, Network n) {
    try {
      r.put("session", snap.session(n));
      LinkProperties l = snap.cm.getLinkProperties(n);
      if (l != null) {
        StringBuilder dns = new StringBuilder();
        for (java.net.InetAddress a : l.getDnsServers()) {
          if (dns.length() > 0) dns.append(" · ");
          dns.append(a.getHostAddress());
        }
        r.put("dnsText", dns.toString())
            .put(
                "private",
                l.isPrivateDnsActive()
                    ? l.getPrivateDnsServerName() == null ? "فعال" : l.getPrivateDnsServerName()
                    : "غیرفعال");
      }
      if (!mobile(n)) return;
      android.telephony.TelephonyManager tm =
          getSystemService(android.telephony.TelephonyManager.class)
              .createForSubscriptionId(
                  android.telephony.SubscriptionManager.getDefaultDataSubscriptionId());
      String op = tm.getNetworkOperatorName();
      if (!op.isEmpty()) r.put("operator", op);
      try {
        android.telephony.SignalStrength sig = tm.getSignalStrength();
        if (sig != null)
          for (android.telephony.CellSignalStrength c : sig.getCellSignalStrengths()) {
            int d = c.getDbm();
            if (d < 0 && d > -160) {
              r.put("dbm", d);
              break;
            }
          }
      } catch (Exception ignored) {
      }
      int t = tm.getDataNetworkType();
      String radio =
          t == 13
              ? "LTE"
              : t == 20
                  ? "5G"
                  : t == 3 || t == 8 || t == 9 || t == 10 || t == 15
                      ? "3G"
                      : t == 1 || t == 2 ? "2G" : "";
      r.put("radio", radio);
    } catch (Exception ignored) {
    }
  }

  void record(JSONObject r, int ip, Network n, long duration) {
    long stamp = System.currentTimeMillis();
    String network = mobile(n) ? "سیم‌کارت" : "وای‌فای";
    long attempt = tries;
    String mode = once ? "دستی" : flight ? label(method) : "پیوسته";
    long recovery = restoredAt == 0 ? 0 : Probe.ms() - duration - restoredAt;
    restoredAt = 0;
    records.execute(
        () -> {
          try (Store db = new Store(getApplicationContext())) {
            JSONObject item =
                new JSONObject()
                    .put("time", stamp)
                    .put("family", ip)
                    .put("dual", true)
                    .put("operator", network)
                    .put("mode", mode)
                    .put("attempt", attempt)
                    .put("recovery", recovery)
                    .put("ip4", r == null ? "" : r.optString("ip4"))
                    .put("ip6", r == null ? "" : r.optString("ip6"))
                    .put("durationMs", duration)
                    .put("air", flight && method == 1);
            for (int i = 0; i < 5; i++) {
              for (int fam : new int[] {4, 6}) {
                String key = "p" + fam + i;
                JSONObject q = r == null ? null : r.optJSONObject(key);
                item.put(key, q == null ? new JSONObject().put("error", "deadline") : copy(q));
              }
            }
            metadata(item, n);
            db.add(item);
            storageError = false;
          } catch (Exception e) {
            storageError = true;
          }
          main.post(
              () -> {
                if (onStored != null) onStored.run();
              });
        });
  }

  static void refresh() {
    if (observer != null) observer.run();
  }

  final Handler main = new Handler(Looper.getMainLooper());
  final ExecutorService work = Executors.newSingleThreadExecutor();
  Snapshot snap;
  NotificationManager nm;
  volatile boolean active;
  boolean flight, pulsing;
  int method, expected = -1;

  static String label(int method) {
    return method == 2 ? "سوییچ سیم‌کارت" : "حالت پرواز";
  }

  int current() {
    return SubscriptionManager.getDefaultDataSubscriptionId();
  }

  int other(int id) {
    try {
      java.util.List<SubscriptionInfo> cards =
          getSystemService(SubscriptionManager.class).getActiveSubscriptionInfoList();
      if (cards == null || cards.size() != 2) return -1;
      return SimCycle.other(cards.get(0).getSubscriptionId(), cards.get(1).getSubscriptionId(), id);
    } catch (Exception e) {
      return -1;
    }
  }

  boolean matched(Network n, int id) {
    try {
      if (n == null || id < 0 || current() != id) return false;
      if (Build.VERSION.SDK_INT >= 30 && SubscriptionManager.getActiveDataSubscriptionId() != id)
        return false;
      NetworkCapabilities caps = snap.cm.getNetworkCapabilities(n);
      if (caps == null) return false;
      if (Build.VERSION.SDK_INT >= 31
          && !caps.getSubscriptionIds().isEmpty()
          && !caps.getSubscriptionIds().contains(id)) return false;
      TelephonyManager tm = getSystemService(TelephonyManager.class).createForSubscriptionId(id);
      return tm.isDataEnabled() && tm.getDataState() == TelephonyManager.DATA_CONNECTED;
    } catch (Exception e) {
      return false;
    }
  }

  Probe job;
  String previous = "";
  final Recovery recovery = new Recovery();
  IBinder remote;
  ServiceConnection connection;
  Shizuku.UserServiceArgs args;
  static final String WARN = "وضعیت حالت پرواز را در پنل سریع بررسی کن.";

  public IBinder onBind(Intent i) {
    return null;
  }

  public void onCreate() {
    super.onCreate();
    snap = new Snapshot(this);
    nm = getSystemService(NotificationManager.class);
    nm.createNotificationChannel(new NotificationChannel("run", "پایش فعال", 2));
    NotificationChannel c = new NotificationChannel("found", "هشدار موفقیت", 4);
    c.enableVibration(true);
    c.setVibrationPattern(new long[] {0, 450, 150, 550});
    c.setSound(
        Settings.System.DEFAULT_ALARM_ALERT_URI,
        new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
    nm.createNotificationChannel(c);
  }

  Notification note(boolean success, boolean ongoing) {
    int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
    Notification.Builder b =
        new Notification.Builder(this, success ? "found" : "run")
            .setSmallIcon(getApplicationInfo().icon)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(ongoing)
            .setContentTitle(success ? "اتصال موفق • FilterTrack" : "FilterTrack  ·  " + tries)
            .setContentText(status)
            .setStyle(new Notification.BigTextStyle().bigText(status))
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    flags));
    if (ongoing)
      b.addAction(
          new Notification.Action.Builder(
                  null,
                  "توقف",
                  PendingIntent.getService(
                      this, 1, new Intent(this, Monitor.class).setAction("stop"), flags))
              .build());
    return b.build();
  }

  public int onStartCommand(Intent i, int f, int id) {
    if (i == null || !"start".equals(i.getAction())) {
      if (active) finish("جست‌وجو متوقف شد", false);
      else if (!pulsing) stopSelf();
      return START_NOT_STICKY;
    }
    if (live != null) return START_NOT_STICKY;
    live = this;
    active = true;
    won = false;
    row = null;
    tries = 0;
    family = i.getIntExtra("ip", 4);
    once = i.getBooleanExtra("once", false);
    flight = i.getBooleanExtra("air", false);
    method = flight ? i.getIntExtra("method", 1) : 0;
    expected = method == 2 ? i.getIntExtra("target", -1) : -1;
    status = "آماده‌سازی تست";
    if (!once) nm.cancel(2);
    startForeground(1, note(false, true));
    if (method == 2) {
      Network n = net();
      if (!valid(n) || !matched(n, expected) || other(expected) < 0)
        finish("دو خط فعال و اینترنت روی خط انتخاب‌شده لازمه.", false);
      else {
        previous = snap.fingerprint(n);
        prepare();
      }
    } else test();
    return START_NOT_STICKY;
  }

  void show(String s) {
    status = s;
    nm.notify(1, note(false, true));
    refresh();
  }

  Network net() {
    return snap.cm.getActiveNetwork();
  }

  boolean mobile(Network n) {
    NetworkCapabilities c = snap.cm.getNetworkCapabilities(n);
    return c != null && c.hasTransport(0) && !c.hasTransport(1);
  }

  boolean valid(Network n) {
    return n != null && snap.issue(n).isEmpty() && (!flight || mobile(n));
  }

  void test() {
    if (!active) return;
    Network n = net();
    if (!valid(n)) {
      if (once) {
        finish("اتصال در دسترس نیست", false);
        return;
      }
      if (flight && n != null && !mobile(n)) {
        finish("با تغییر شبکه جست‌وجو متوقف شد", false);
        return;
      }
      show("منتظر اینترنت مناسب بدون VPN");
      main.postDelayed(this::test, 1500);
      return;
    }
    if (method == 2 && !matched(n, expected)) {
      finish("خط فعال تأیید نشد. وضعیت دیتای گوشی رو بررسی کن.", false);
      return;
    }
    if (method == 2 && other(expected) < 0) {
      finish("برای سوییچ دو سیم‌کارت فعال لازمه.", false);
      return;
    }
    String key = snap.fingerprint(n);
    if (method == 2 && !stability.stable(key, SystemClock.elapsedRealtime())) {
      waitData(SystemClock.elapsedRealtime() + Recovery.WINDOW);
      return;
    }
    tries++;
    long started = Probe.ms();
    Probe p = job = new Probe(n);
    show("در حال تست " + (mobile(n) ? "سیم‌کارت" : "وای‌فای") + " • IPv" + family);
    work.execute(
        () -> {
          JSONObject result;
          try {
            result = p.measure(family, pref("timeout", 4800), once, pref("publicIp", 1) == 1);
          } catch (Exception e) {
            result = null;
          }
          JSONObject r = result;
          main.post(
              () -> {
                if (!active || p != job) return;
                job = null;
                if ((method == 2 && !matched(n, expected))
                    || !valid(net())
                    || !n.equals(net())
                    || !key.equals(snap.fingerprint(n))) {
                  if (once) {
                    finish("شبکه تغییر کرد", false);
                    return;
                  }
                  if (method == 2) {
                    stability = new SimCycle();
                    waitData(SystemClock.elapsedRealtime() + Recovery.WINDOW);
                    return;
                  }
                  main.postDelayed(this::test, 800);
                  return;
                }
                record(r, family, n, Probe.ms() - started);
                tested = System.currentTimeMillis();
                row = r;
                link = key;
                int score = r == null ? -1 : Analysis.score(r, family);
                if (once) {
                  finish("تست تمام شد", false);
                  return;
                }
                if (score == 3) {
                  finish("هر سه سایت روی IPv" + family + " پاسخ دادند. پایش متوقف شد.", true);
                  return;
                }
                if (flight && recovery.retry(score, key)) {
                  show("نتیجه نامشخص • یک تست دوباره روی همین اتصال");
                  main.postDelayed(this::test, 600);
                  return;
                }
                if (flight) {
                  previous = key;
                  show("تلاش بعدی با " + label(method));
                  main.postDelayed(this::prepare, pref("pause", 1500));
                } else {
                  show(
                      score < 0
                          ? "نتیجه نامشخص • تکرار بدون تغییر اتصال"
                          : "تست دوباره روی همین شبکه");
                  main.postDelayed(
                      this::test,
                      score < 0 ? Math.max(2500, pref("pause", 1500)) : pref("pause", 1500));
                }
              });
        });
  }

  boolean safe() {
    try {
      return Settings.Global.getInt(getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, -1) == 0
          && !getSystemService(TelecomManager.class).isInCall()
          && getSystemService(AudioManager.class).getMode() == 0
          && Shizuku.pingBinder()
          && Shizuku.checkSelfPermission() == 0;
    } catch (Exception e) {
      return false;
    }
  }

  boolean check() {
    if (!active || pulsing) return false;
    if (!valid(net()) || !previous.equals(snap.fingerprint(net()))) {
      if (method == 2) {
        finish("اتصال قبل از سوییچ تغییر کرد. دوباره شروع کن.", false);
        return false;
      }
      test();
      return false;
    }
    if (!safe()) {
      finish("پایش متوقف شد. تماس و مجوزهای Shizuku را بررسی کن.", false);
      return false;
    }
    return true;
  }

  void prepare() {
    if (!check()) return;
    if (remote != null) {
      pulse();
      return;
    }
    args =
        new Shizuku.UserServiceArgs(new ComponentName(this, AirService.class))
            .daemon(false)
            .processNameSuffix("air")
            .version(13)
            .debuggable(false);
    connection =
        new ServiceConnection() {
          public void onServiceConnected(ComponentName n, IBinder b) {
            if (!active || remote != null) return;
            main.removeCallbacksAndMessages(null);
            remote = b;
            pulse();
          }

          public void onServiceDisconnected(ComponentName n) {
            if (active && !pulsing) finish("ارتباط شیزوکو قطع شد", false);
          }
        };
    main.postDelayed(() -> finish("شیزوکو پاسخ نداد", false), 10000);
    try {
      Shizuku.bindUserService(args, connection);
    } catch (Exception e) {
      finish("خطای شیزوکو", false);
    }
  }

  void pulse() {
    if (!check()) return;
    int from = expected, to = method == 2 ? other(from) : from;
    if (method == 2 && (to < 0 || !matched(net(), from))) {
      finish("وضعیت سیم‌کارت تغییر کرد", false);
      return;
    }

    pulsing = true;
    row = null;
    show("تغییر اتصال • " + label(method));
    work.execute(
        () -> {
          Parcel d = Parcel.obtain(), r = Parcel.obtain();
          int code = -1;
          try {
            d.writeInterfaceToken(AirService.TOKEN);
            d.writeInt(pref("flight", 1100));
            d.writeInt(method);
            d.writeInt(from);
            d.writeInt(to);
            if (active && remote.transact(1, d, r, 0)) {
              r.readException();
              code = r.readInt();
            } else code = 0;
          } catch (Exception ignored) {
          } finally {
            d.recycle();
            r.recycle();
          }
          int out = code;
          main.post(
              () -> {
                pulsing = false;
                if (!active || out != 1) {
                  finish(
                      method == 2 && out != 1
                          ? "سوییچ تأیید نشد. سیم‌کارت پیش‌فرض اینترنت رو بررسی کن."
                          : out < 0
                              ? WARN
                              : active ? "تغییر حالت پرواز تأیید نشد" : "جست‌وجو متوقف شد",
                      false);
                  return;
                }
                stability = new SimCycle();
                restoredAt = Probe.ms();
                show(method == 2 ? "منتظر پایداری اینترنت خط اصلی" : "منتظر برگشت دیتا");
                waitData(SystemClock.elapsedRealtime() + Recovery.WINDOW);
              });
        });
  }

  SimCycle stability = new SimCycle();

  void waitData(long until) {
    if (!active) return;
    Network n = net();
    NetworkCapabilities caps = n == null ? null : snap.cm.getNetworkCapabilities(n);
    if (caps != null
        && (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN))) {
      finish("با تغییر شبکه جست‌وجو متوقف شد", false);
      return;
    }
    long remaining = until - SystemClock.elapsedRealtime();
    boolean usable =
        valid(n) && caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    if (method == 2) {
      boolean home = usable && matched(n, expected);
      boolean stable =
          stability.stable(home ? snap.fingerprint(n) : null, SystemClock.elapsedRealtime());
      if (stable
          && (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) || remaining <= 0)) {
        test();
        return;
      }
      if (remaining <= -12000) {
        finish("برگشت اینترنت خط اصلی تأیید نشد. تنظیمات سیم‌کارت رو بررسی کن.", false);
        return;
      }
      main.postDelayed(() -> waitData(until), 150);
      return;
    }
    boolean ready = usable && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
    long delay = Recovery.delay(remaining, usable, ready);
    if (delay == 0) {
      test();
      return;
    }
    if (remaining <= 0 && remaining > -300 && until != 0)
      show("دیتای سیم‌کارت هنوز برنگشته؛ منتظر شبکه");
    long next = remaining <= 0 ? 0 : until;
    main.postDelayed(() -> waitData(next), delay);
  }

  void finish(String s, boolean success) {
    active = false;
    main.removeCallbacksAndMessages(null);
    if (job != null) {
      Probe p = job;
      job = null;
      work.execute(p::cancel);
    }
    if (pulsing) {
      show("توقف بعد از پایان تغییر شبکه");
      return;
    }
    won = success;
    status = s;
    release();
    live = null;
    stopForeground(STOP_FOREGROUND_REMOVE);
    stopSelf();
    if (!once) nm.notify(2, note(success, false));
    refresh();
  }

  void release() {
    if (connection != null)
      try {
        Shizuku.unbindUserService(args, connection, true);
      } catch (Exception ignored) {
      }
    connection = null;
  }

  public void onDestroy() {
    active = false;
    if (live == this) live = null;
    if (!pulsing) {
      main.removeCallbacksAndMessages(null);
      release();
    }
    if (job != null) job.cancel();
    work.shutdown();
    super.onDestroy();
  }
}
