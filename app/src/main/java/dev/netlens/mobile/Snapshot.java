package dev.netlens.mobile;

import android.Manifest;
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
    if (n == null) return "منتظر اتصال به اینترنت موبایل";
    NetworkCapabilities cap = cm.getNetworkCapabilities(n);
    if (cap == null) return "در انتظار مشخصات شبکه";
    if (cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        || !cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN))
      return "برای تست، VPN را خاموش کن";
    if (!cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        || cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI))
      return "وای‌فای را خاموش و دیتای سیم‌کارت را روشن کن";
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

  JSONObject take(Network n, String trigger, String apn) throws Exception {
    if (!issue(n).isEmpty() || !n.equals(cm.getActiveNetwork())) throw new IllegalStateException();
    JSONObject x =
        new JSONObject()
            .put("time", System.currentTimeMillis())
            .put("session", session(n))
            .put("trigger", trigger);
    x.put("elapsedMs", SystemClock.elapsedRealtime()).put("schema", 2);
    LinkProperties lp = cm.getLinkProperties(n);
    JSONArray dns = new JSONArray(), local = new JSONArray(), routes = new JSONArray();
    for (InetAddress a : lp.getDnsServers()) dns.put(a.getHostAddress());
    for (LinkAddress a : lp.getLinkAddresses()) local.put(a.toString());
    for (RouteInfo route : lp.getRoutes()) routes.put(route.toString());
    x.put("dns", dns)
        .put("addresses", local)
        .put("routes", routes)
        .put("interface", lp.getInterfaceName())
        .put("privateDns", lp.isPrivateDnsActive())
        .put("privateDnsHost", lp.getPrivateDnsServerName());
    String radio = "", carrier = "", detected = "";
    try {
      NetworkInfo info = cm.getNetworkInfo(n);
      if (info != null) {
        radio = info.getSubtypeName();
        detected = info.getExtraInfo();
      }
    } catch (Exception ignored) {
    }
    try {
      int sub = SubscriptionManager.getDefaultDataSubscriptionId();
      TelephonyManager tm = ctx.getSystemService(TelephonyManager.class);
      if (SubscriptionManager.isValidSubscriptionId(sub)) tm = tm.createForSubscriptionId(sub);
      carrier = tm.getNetworkOperatorName();
      x.put("mccMnc", tm.getNetworkOperator());
      if (can(Manifest.permission.READ_PHONE_STATE)) {
        int type = tm.getDataNetworkType();
        if (type == TelephonyManager.NETWORK_TYPE_NR) radio = "5G NR";
        if (type == TelephonyManager.NETWORK_TYPE_LTE) radio = "4G LTE";
      }
      if (can(Manifest.permission.ACCESS_FINE_LOCATION)) {
        List<CellInfo> cells = tm.getAllCellInfo();
        JSONArray all = new JSONArray();
        if (cells != null)
          for (CellInfo c : cells)
            if (c.isRegistered()) {
              JSONObject cell = new JSONObject();
              if (c instanceof CellInfoLte) {
                CellInfoLte l = (CellInfoLte) c;
                CellIdentityLte id = l.getCellIdentity();
                cell.put("type", "LTE")
                    .put("ci", id.getCi())
                    .put("pci", id.getPci())
                    .put("tac", id.getTac())
                    .put("dbm", l.getCellSignalStrength().getDbm());
              } else if (c instanceof CellInfoNr) {
                CellInfoNr nr = (CellInfoNr) c;
                CellIdentityNr id = (CellIdentityNr) nr.getCellIdentity();
                cell.put("type", "NR")
                    .put("nci", id.getNci())
                    .put("pci", id.getPci())
                    .put("tac", id.getTac())
                    .put("dbm", nr.getCellSignalStrength().getDbm());
              } else continue;
              cell.put(
                  "sampleAgeMs",
                  Math.max(0, SystemClock.elapsedRealtime() - c.getTimeStamp() / 1000000L));
              all.put(cell);
            }
        x.put("registeredCells", all);
      }
    } catch (Exception ignored) {
    }
    if (detected == null
        || detected.equalsIgnoreCase("unknown")
        || detected.contains("restricted")
        || detected.equalsIgnoreCase("default")) detected = "";
    x.put("operator", carrier == null || carrier.isEmpty() ? "نامشخص" : carrier);
    x.put("radio", radio == null || radio.equalsIgnoreCase("UNKNOWN") ? "" : radio);
    x.put("apn", apn.isEmpty() ? detected : apn)
        .put(
            "apnSource",
            apn.isEmpty() ? (detected.isEmpty() ? "unknown" : "networkInfo") : "manual");
    return x;
  }
}
