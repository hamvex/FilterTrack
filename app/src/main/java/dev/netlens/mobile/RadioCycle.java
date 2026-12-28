package dev.netlens.mobile;

/** A single requested pulse. Never take ownership of an already enabled airplane mode. */
final class RadioCycle {
  static final int OK = 1, FAILED = 0, CHECK_RADIO = -1;

  interface Radio {
    int state();

    boolean set(boolean enabled);

    void pause(long milliseconds) throws InterruptedException;
  }

  static int run(Radio radio) {
    if (radio.state() != 0) return FAILED;
    boolean observed = false, restored = false;
    try {
      if (radio.set(true)) {
        radio.pause(2300);
        observed = radio.state() == 1;
      }
    } catch (InterruptedException | RuntimeException ignored) {
      // Always attempt restoration before returning a failure.
    } finally {
      for (int i = 0; i < 3 && !restored; i++) {
        try {
          radio.set(false);
          radio.pause(450);
          restored = radio.state() == 0;
        } catch (InterruptedException | RuntimeException ignored) {
        }
      }
    }
    return !restored ? CHECK_RADIO : observed ? OK : FAILED;
  }
}
