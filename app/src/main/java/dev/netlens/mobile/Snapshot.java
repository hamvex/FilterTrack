package dev.netlens.mobile;

import android.content.*;
import android.content.pm.PackageManager;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.telephony.*;
import java.net.InetAddress;
import java.util.*;
import org.json.*;

@SuppressWarnings("deprecation")
final class Snapshot {
  final ConnectivityManager cm;
  final Context ctx;

  Snapshot(Context c) {
    ctx = c;
    cm = c.getSystemService(ConnectivityManager.class);
  }

  String issue(Network n) {
    if (n == null) return "منتظر اتصال اینترنت";
    NetworkCapabilities cap = cm.getNetworkCapabilities(n);
    if (cap == null) return "در انتظار مشخصات شبکه";
    if (cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        || !cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))
      return "برای تست، VPN را خاموش کن";
    if (!cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        && !cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "شبکه پشتیبانی نمی‌شود";
    LinkProperties lp = cm.getLinkProperties(n);
    if (lp == null || lp.getLinkAddresses().isEmpty()) return "منتظر دریافت آدرس شبکه";
    if (lp.getHttpProxy() != null) return "پروکسی شبکه فعال است. تست متوقف شد.";
    return "";
  }

  boolean can(String p) {
    return ctx.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED;
  }

  String session(Network n) {
    int boot = -1;
    try {
      boot = Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.BOOT_COUNT, -1);
    } catch (SecurityException ignored) {
    }
    return boot + "-" + n.getNetworkHandle();
  }

  String fingerprint(Network n) {
    if (n == null) return "";
    LinkProperties lp = cm.getLinkProperties(n);
    if (lp == null) return session(n);
    SortedSet<String> local = new TreeSet<>(), dns = new TreeSet<>();
    for (LinkAddress a : lp.getLinkAddresses()) local.add(a.toString());
    for (InetAddress a : lp.getDnsServers()) dns.add(a.getHostAddress());
    return session(n)
        + "|"
        + lp.getInterfaceName()
        + "|"
        + local
        + "|"
        + dns
        + "|"
        + lp.isPrivateDnsActive()
        + "|"
        + lp.getPrivateDnsServerName();
  }
}
