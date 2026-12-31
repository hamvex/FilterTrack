package dev.netlens.mobile;

import android.Manifest;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.os.*;
import rikka.shizuku.Shizuku;

final class Search {
  static final int PHONE = 41, ACCESS = 42;
  final MainActivity a;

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
    if (!a.visible || Monitor.live != null) return;
    if (useFlight && !allowed()) {
      boolean running = false;
      try {
        running = Shizuku.pingBinder() && Shizuku.getVersion() >= 13;
      } catch (RuntimeException ignored) {
      }
      final boolean grant = running;
      new AlertDialog.Builder(a)
          .setTitle(grant ? "اجازهٔ Shizuku" : "راه‌اندازی شیزوکو")
          .setMessage(
              grant
                  ? "برای تغییر شبکه باید به فیلترترک در Shizuku اجازه بدهی. این دسترسی"
                      + " گسترده است و می‌توانی بعداً آن را در Shizuku لغو کنی."
                  : "اندروید به‌طور عادی اجازهٔ تغییر شبکه را نمی‌دهد. برای این کار Shizuku"
                      + " نسخهٔ ۱۳ یا بالاتر را نصب و اجرا کن، بعد به این صفحه برگرد. بدون آن هم"
                      + " می‌توانی از پنل سریع گوشی حالت پرواز را خودت تغییر بدهی.")
          .setPositiveButton(
              grant ? "درخواست اجازه" : "راهنمای Shizuku",
              (d, w) -> {
                try {
                  if (grant) Shizuku.requestPermission(ACCESS);
                  else a.guide(0);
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
          .setTitle("بررسی تماس قبل از تغییر شبکه")
          .setMessage(
              "برای اینکه هنگام تماس شبکه تغییر نکند، اجازهٔ تلفن لازم است. از این مجوز برای"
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
    new AlertDialog.Builder(a)
        .setTitle(useFlight ? Monitor.label(a.method) : "جست‌وجوی پیوسته")
        .setMessage(
            "تلگرام، یوتیوب، اینستاگرام، example.com و ویکی‌پدیا آی‌پی‌ات را می‌بینند. تست‌ها در"
                + " پس‌زمینه هم تکرار می‌شوند و باتری و اینترنت مصرف می‌کنند. با اولین موفقیت یا"
                + " زدن توقف، جست‌وجو تمام می‌شود."
                + (useFlight && a.method == 2
                    ? "\n\n"
                          + "فقط اینترنت خط فعلی تست می‌شه. شیزوکو هر بار لحظه‌ای به خط دوم سوییچ"
                          + " می‌کنه و به خط اصلی برمی‌گرده. مصرف اینترنت و هزینهٔ رومینگ روی خط"
                          + " دوم ممکنه. در صورت خطا خط پیش‌فرض رو بررسی کن."
                    : useFlight
                        ? "\n\n"
                            + "حالت پرواز بدون سقف دفعات تکرار می‌شود و هر دو سیم‌کارت موقتاً"
                            + " قطع می‌شوند. ممکن است تماس یا پیامک از دست برود. اگر منتظر"
                            + " تماس هستی شروع نکن."
                        : ""))
        .setPositiveButton("شروع", (d, w) -> a.launch(useFlight))
        .setNegativeButton("لغو", null)
        .show();
  }

  final Shizuku.OnRequestPermissionResultListener permission = this::onPermission;

  void onPermission(int code, int grant) {
    if (code != ACCESS || !a.visible || a.isFinishing()) return;
    if (grant == PackageManager.PERMISSION_GRANTED && allowed()) setup(true);
    else a.toast("در Shizuku به فیلترترک اجازه بده یا از روش دستی استفاده کن.");
  }
}
