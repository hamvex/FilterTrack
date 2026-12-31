package dev.netlens.mobile;

import android.os.*;
import java.io.*;
import java.util.concurrent.TimeUnit;

/** Instantiated by Shizuku in a separate process. No command text comes from IPC. */
public final class AirService extends Binder implements RadioCycle.Radio {
  static final String TOKEN = "dev.netlens.mobile.AirService";

  public AirService() {}

  @Override
  protected synchronized boolean onTransact(int code, Parcel data, Parcel reply, int flags)
      throws RemoteException {
    if (code == 16777115) {
      System.exit(0);
      return true;
    }
    if (code != FIRST_CALL_TRANSACTION) return super.onTransact(code, data, reply, flags);
    data.enforceInterface(TOKEN);
    int duration = data.readInt(),
        method = data.readInt(),
        from = data.readInt(),
        to = data.readInt();
    int result = 0;
    if (method == 1) result = RadioCycle.run(this, duration);
    else if (method == 2 && from >= 0 && to >= 0 && from != to) result = switchTo(from, to);
    reply.writeNoException();
    reply.writeInt(result);
    return true;
  }

  private int switchTo(int from, int to) {
    try {
      Class<?> sm = Class.forName("android.os.ServiceManager");
      Object binder = sm.getMethod("getService", String.class).invoke(null, "isub");
      Class<?> api = Class.forName("com.android.internal.telephony.ISub");
      Object sub =
          Class.forName(api.getName() + "$Stub")
              .getMethod("asInterface", IBinder.class)
              .invoke(null, binder);
      return SimCycle.roundTrip(
          new SimCycle.Line() {
            public int selected() throws Exception {
              return (Integer) api.getMethod("getDefaultDataSubId").invoke(sub);
            }

            public void select(int id) throws Exception {
              api.getMethod("setDefaultDataSubId", int.class).invoke(sub, id);
            }

            public boolean active(int id) {
              return Build.VERSION.SDK_INT >= 30
                  && android.telephony.SubscriptionManager.getActiveDataSubscriptionId() == id;
            }

            public void pause(int ms) {
              SystemClock.sleep(ms);
            }
          },
          from,
          to);
    } catch (Exception | LinkageError failure) {
      return 0;
    }
  }

  private String run(String... command) {
    java.lang.Process proc = null;
    try {
      proc = new ProcessBuilder(command).start();
      if (!proc.waitFor(4, TimeUnit.SECONDS) || proc.exitValue() != 0) return null;
      try (BufferedReader reader =
          new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
        String first = reader.readLine();
        return first == null ? "" : first.trim();
      }
    } catch (Exception ignored) {
      return null;
    } finally {
      if (proc != null && proc.isAlive()) proc.destroyForcibly();
    }
  }

  public int state() {
    String value = run("/system/bin/settings", "get", "global", "airplane_mode_on");
    return "0".equals(value) ? 0 : "1".equals(value) ? 1 : -1;
  }

  public boolean set(boolean enabled) {
    return run("/system/bin/cmd", "connectivity", "airplane-mode", enabled ? "enable" : "disable")
        != null;
  }

  public void pause(long ms) throws InterruptedException {
    Thread.sleep(ms);
  }
}
