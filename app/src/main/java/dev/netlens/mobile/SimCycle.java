package dev.netlens.mobile;

final class SimCycle {
  interface Line {
    int selected() throws Exception;

    void select(int id) throws Exception;

    boolean active(int id) throws Exception;

    void pause(int ms);
  }

  static int other(int a, int b, int current) {
    if (a < 0 || b < 0 || a == b) return -1;
    return current == a ? b : current == b ? a : -1;
  }

  static int roundTrip(Line line, int home, int away) {
    if (home < 0 || away < 0 || home == away) return 0;
    boolean requested = false, confirmed = false, back = false;
    try {
      if (line.selected() != home) return 0;
      requested = true;
      line.select(away);
      for (int i = 0; i < 30; i++) {
        if (line.selected() == away) {
          confirmed = true;
          if (line.active(away)) break;
        }
        line.pause(20);
      }
    } catch (Exception | LinkageError ignored) {
    } finally {
      if (requested)
        for (int i = 0; i < 3 && !back; i++) {
          try {
            line.select(home);
            for (int j = 0; j < 10; j++) {
              if (line.selected() == home) {
                back = true;
                break;
              }
              line.pause(40);
            }
          } catch (Exception | LinkageError ignored) {
          }
        }
    }
    return !requested ? 0 : !back ? -1 : confirmed ? 1 : 0;
  }

  private String last;
  private long since;

  boolean stable(String key, long now) {
    if (key == null || !key.equals(last)) {
      last = key;
      since = now;
      return false;
    }
    return now - since >= 900;
  }
}
