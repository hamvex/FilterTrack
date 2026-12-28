package dev.netlens.mobile;

import android.Manifest;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.view.WindowManager;
import org.json.JSONObject;
import rikka.shizuku.Shizuku;

/** Foreground-only, explicit session. All state changes except the IPC run on the main thread. */
final class Search {
  static final int MAX = 10, PHONE = 41, ACCESS = 42;
  static final String WARNING =
      "خاموش شدن حالت پرواز تأیید نشد. وضعیت آن را در پنل سریع گوشی بررسی کن.";
  final MainActivity a;
  volatile boolean active;
  boolean flight, pulsing;
  int family, count;
  String message = "", previous = "", candidate = "";
  long deadline, stableSince;
  IBinder remote;
  ServiceConnection connection;
  Shizuku.UserServiceArgs args;
  final Handler timer = new Handler(Looper.getMainLooper());

  Search(MainActivity a) {
    this.a = a;
  }

  boolean allowed() {
    try {
      return Shizuku.pingBinder()
          && Shizuku.getVersion() >= 13
          && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
    } catch (RuntimeException e) {
      return false;
    }
  }

  void setup(boolean useFlight) {
    if (!a.visible || active || pulsing || a.job != null) return;
    if (useFlight && !allowed()) {
      boolean running = false;
      try {
        running = Shizuku.pingBinder() && Shizuku.getVersion() >= 13;
      } catch (RuntimeException ignored) {
      }
      final boolean grant = running;
      new AlertDialog.Builder(a)
          .setTitle(grant ? "اجازهٔ Shizuku" : "راه‌اندازی حالت پرواز خودکار")
          .setMessage(
              grant
                  ? "برای تغییر حالت پرواز باید به فیلترترک در Shizuku اجازه بدهی. این دسترسی"
                        + " گسترده است و می‌توانی بعداً آن را در Shizuku لغو کنی."
                  : "اندروید به‌طور عادی اجازهٔ تغییر حالت پرواز را نمی‌دهد. برای این کار Shizuku"
                        + " نسخهٔ ۱۳ یا بالاتر را نصب و اجرا کن، بعد به این صفحه برگرد. بدون آن هم"
                        + " می‌توانی از پنل سریع گوشی حالت پرواز را خودت تغییر بدهی.")
          .setPositiveButton(
              grant ? "درخواست اجازه" : "راهنمای Shizuku",
              (d, w) -> {
                try {
                  if (grant) Shizuku.requestPermission(ACCESS);
                  else
                    a.startActivity(
                        new Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://shizuku.rikka.app/guide/setup/")));
                } catch (RuntimeException e) {
                  a.toast("Shizuku و اجازهٔ فیلترترک را بررسی کن.");
                }
              })
          .setNeutralButton("تغییر دستی", (d, w) -> setup(false))
          .setNegativeButton("لغو", null)
          .show();
      return;
    }
    if (useFlight && !a.snap.can(Manifest.permission.READ_PHONE_STATE)) {
      new AlertDialog.Builder(a)
          .setTitle("بررسی تماس قبل از حالت پرواز")
          .setMessage(
              "برای اینکه هنگام تماس حالت پرواز روشن نشود، اجازهٔ تلفن لازم است. از این مجوز برای"
                  + " ثبت نوع شبکه هم استفاده می‌شود. تست عادی و روش دستی بدون این اجازه کار"
                  + " می‌کنند.")
          .setPositiveButton(
              "ادامه",
              (d, w) ->
                  a.requestPermissions(new String[] {Manifest.permission.READ_PHONE_STATE}, PHONE))
          .setNegativeButton("لغو", null)
          .show();
      return;
    }
    String explanation =
        useFlight
            ? "اگر تست موفق نباشد، هر بار حالت پرواز حدود ۳ ثانیه روشن می‌شود. با برگشت دیتا دوباره"
                  + " تست می‌گیریم. حداکثر ۱۰ بار و فقط تا وقتی برنامه باز است.\n\n"
                  + "هر دو سیم‌کارت موقتاً از دسترس خارج می‌شوند. ممکن است تماس یا پیامک را از دست"
                  + " بدهی. در زمان نیاز به تماس، شروع نکن."
            : "اگر تست موفق نباشد، از پنل سریع گوشی حالت پرواز را روشن و خاموش کن یا سیم‌کارت دیتا"
                  + " را عوض کن. بعد از برگشت اینترنت، برنامه خودش تست می‌گیرد. برنامه را باز نگه"
                  + " دار.";
    new AlertDialog.Builder(a)
        .setTitle(useFlight ? "حالت پرواز خودکار" : "تغییر دستی، تست خودکار")
        .setMessage(
            "اول همین اتصال را تست می‌کنیم. به محض پاسخ هر ۳ سایت روی IPv"
                + a.family
                + "، تکرار متوقف می‌شود و اتصال را نگه می‌داریم.\n\n"
                + explanation
                + "\n\nهر تست از حجم اینترنت مصرف می‌کند.")
        .setPositiveButton("شروع", (d, w) -> begin(useFlight))
        .setNegativeButton("لغو", null)
        .show();
  }

  final Shizuku.OnRequestPermissionResultListener permission = this::onPermission;

  void onPermission(int code, int grant) {
    if (code != ACCESS || !a.visible || a.isFinishing()) return;
    if (grant == PackageManager.PERMISSION_GRANTED && allowed()) setup(true);
    else a.toast("در Shizuku به فیلترترک اجازه بده یا از روش دستی استفاده کن.");
  }

  void begin(boolean automatic) {
    if (active || pulsing || !a.visible || a.job != null) return;
    String issue = a.snap.issue(a.snap.cm.getActiveNetwork());
    if (!issue.isEmpty()) {
      a.toast(issue);
      return;
    }
    if (automatic && !allowed()) {
      a.toast("اجازهٔ Shizuku در دسترس نیست.");
      return;
    }
    a.auto = false;
    a.interval = 0;
    a.main.removeCallbacks(a.delayed);
    a.arm();
    a.page = 0;
    family = a.family;
    active = true;
    flight = automatic;
    count = 0;
    a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    test();
  }

  void test() {
    message = "در حال تست اتصال";
    a.start(true);
    if (a.job == null) stop("دیتای موبایل در دسترس نیست.");
  }

  void complete(JSONObject row) {
    if (!active) return;
    int score = Analysis.score(row, family);
    if (score == 3) {
      stop("هر سه سایت روی IPv" + family + " پاسخ دادند. پایش متوقف شد و اتصال حفظ شد.");
      return;
    }
    if (flight && score < 0) {
      stop("نتیجهٔ تست قابل ارزیابی نبود. برای جلوگیری از قطع بی‌دلیل، حالت پرواز تکرار نشد.");
      return;
    }
    if (flight && count >= MAX) {
      stop("۱۰ بار تلاش تمام شد. هر سه سایت با هم پاسخ ندادند.");
      return;
    }
    previous = a.startedLink;
    if (!flight) {
      waitForNetwork();
      return;
    }
    message = "تا ۸ ثانیهٔ دیگر حالت پرواز روشن می‌شود.";
    long end = SystemClock.elapsedRealtime() + 8000;
    timer.postDelayed(
        new Runnable() {
          public void run() {
            if (!active) return;
            long remaining = end - SystemClock.elapsedRealtime();
            if (remaining <= 0) {
              prepare();
              return;
            }
            message =
                "تا " + a.num((remaining + 999) / 1000) + " ثانیهٔ دیگر حالت پرواز روشن می‌شود.";
            if (a.searchLabel != null) a.searchLabel.setText(label());
            timer.postDelayed(this, 1000);
          }
        },
        1000);
  }

  String label() {
    return "IPv"
        + family
        + "   ·   "
        + (flight ? "حالت پرواز   " + a.num(count) + " از ۱۰" : "تغییر دستی")
        + "\n"
        + message;
  }

  boolean safe() {
    try {
      return a.visible
          && a.hasWindowFocus()
          && allowed()
          && Settings.Global.getInt(a.getContentResolver(), Settings.Global.AIRPLANE_MODE_ON, -1)
              == 0
          && !a.getSystemService(TelecomManager.class).isInCall()
          && a.getSystemService(AudioManager.class).getMode() == AudioManager.MODE_NORMAL;
    } catch (RuntimeException e) {
      return false;
    }
  }

  boolean check() {
    if (!active || !flight || pulsing || a.job != null) return false;
    if (count >= MAX) {
      stop("۱۰ بار تلاش تمام شد.");
      return false;
    }
    Network n = a.snap.cm.getActiveNetwork();
    if (!a.snap.issue(n).isEmpty() || !a.snap.fingerprint(n).equals(previous)) {
      waitForNetwork();
      return false;
    }
    if (!safe()) {
      stop("حالت پرواز اجرا نشد. باز بودن برنامه، وضعیت تماس و دسترسی Shizuku را بررسی کن.");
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
    message = "در حال اتصال به Shizuku…";
    a.draw();
    args =
        new Shizuku.UserServiceArgs(new ComponentName(a, AirService.class))
            .daemon(false)
            .processNameSuffix("air")
            .version(4)
            .debuggable(false);
    connection =
        new ServiceConnection() {
          public void onServiceConnected(ComponentName name, IBinder binder) {
            if (this != connection || !active || remote != null) return;
            timer.removeCallbacksAndMessages(null);
            remote = binder;
            pulse();
          }

          public void onServiceDisconnected(ComponentName name) {
            if (this == connection && active) stop(pulsing ? WARNING : "ارتباط با Shizuku قطع شد.");
          }
        };
    timer.postDelayed(() -> stop("Shizuku پاسخ نداد. می‌توانی از روش دستی استفاده کنی."), 12000);
    try {
      Shizuku.bindUserService(args, connection);
    } catch (RuntimeException e) {
      stop("اجرای حالت پرواز روی این گوشی در دسترس نیست.");
    }
  }

  void pulse() {
    if (!check()) return;
    IBinder target = remote;
    pulsing = true;
    count++;
    a.testedLink = "";
    message = "منتظر خاموش شدن حالت پرواز…";
    a.draw();
    a.workers.execute(
        () -> {
          int result = RadioCycle.CHECK_RADIO;
          Parcel data = Parcel.obtain(), reply = Parcel.obtain();
          try {
            data.writeInterfaceToken(AirService.TOKEN);
            if (active && target.transact(IBinder.FIRST_CALL_TRANSACTION, data, reply, 0)) {
              reply.readException();
              result = reply.readInt();
            }
          } catch (Exception ignored) {
          } finally {
            data.recycle();
            reply.recycle();
          }
          int code = result;
          a.main.post(
              () -> {
                pulsing = false;
                if (!active) {
                  release();
                  if (code == RadioCycle.CHECK_RADIO) a.notice = WARNING;
                  if (a.visible) a.draw();
                  return;
                }
                if (code != RadioCycle.OK)
                  stop(
                      code == RadioCycle.CHECK_RADIO
                          ? WARNING
                          : "تغییر حالت پرواز تأیید نشد. از روش دستی استفاده کن.");
                else waitForNetwork();
              });
        });
  }

  void waitForNetwork() {
    candidate = "";
    deadline = SystemClock.elapsedRealtime() + (flight ? 60000 : 300000);
    message =
        flight
            ? "منتظر برگشت دیتای سیم‌کارت…"
            : "از پنل سریع، حالت پرواز را روشن و خاموش کن یا سیم‌کارت دیتا را تغییر بده.";
    a.draw();
    timer.postDelayed(this::poll, 750);
  }

  void poll() {
    if (!active || !a.visible) return;
    long now = SystemClock.elapsedRealtime();
    if (now >= deadline) {
      stop("اتصال جدید پیدا نشد. وضعیت حالت پرواز و دیتای سیم‌کارت را بررسی کن.");
      return;
    }
    Network n = a.snap.cm.getActiveNetwork();
    String current = a.snap.issue(n).isEmpty() ? a.snap.fingerprint(n) : "";
    if (current.isEmpty() || current.equals(previous)) candidate = "";
    else if (!current.equals(candidate)) {
      candidate = current;
      stableSince = now;
      message = "اتصال جدید پیدا شد. منتظر پایداری شبکه…";
      a.draw();
    } else if (now - stableSince >= 3000) {
      test();
      return;
    }
    timer.postDelayed(this::poll, 750);
  }

  void stop(String text) {
    if (!active) return;
    active = false;
    timer.removeCallbacksAndMessages(null);
    a.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    if (a.job != null) a.stopJob(text);
    a.notice = text;
    if (!pulsing) release();
    if (a.visible) a.draw();
  }

  void release() {
    ServiceConnection old = connection;
    connection = null;
    remote = null;
    if (old != null)
      try {
        Shizuku.unbindUserService(args, old, true);
      } catch (RuntimeException ignored) {
      }
  }
}
