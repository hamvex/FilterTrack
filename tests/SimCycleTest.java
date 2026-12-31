package dev.netlens.mobile;

public class SimCycleTest implements SimCycle.Line {
  int id = 8, wait, back;
  boolean fail, stuck, slow;

  public int selected() {
    return id;
  }

  public void select(int target) {
    if (target == 8) {
      back++;
      if (stuck) return;
    }
    id = target;
    if (fail && target == 3) throw new IllegalStateException();
  }

  public boolean active(int target) {
    return !slow;
  }

  public void pause(int ms) {
    wait += ms;
  }

  static void check(boolean b) {
    if (!b) throw new AssertionError();
  }

  public static void main(String[] args) {
    SimCycleTest t = new SimCycleTest();
    check(SimCycle.other(3, 8, 8) == 3);
    check(SimCycle.other(3, 8, 3) == 8);
    check(SimCycle.roundTrip(t, 3, 8) == 0 && t.id == 8);
    check(SimCycle.roundTrip(t, 8, 3) == 1 && t.id == 8 && t.wait == 0);
    t.slow = true;
    check(SimCycle.roundTrip(t, 8, 3) == 1 && t.id == 8 && t.wait == 600);
    t.fail = true;
    check(SimCycle.roundTrip(t, 8, 3) == 0 && t.id == 8);
    t.stuck = true;
    t.back = 0;
    check(SimCycle.roundTrip(t, 8, 3) == -1 && t.back == 3);
    SimCycle s = new SimCycle();
    check(!s.stable("first", 0) && !s.stable("first", 899));
    check(!s.stable(null, 900) && !s.stable("first", 910));
    check(!s.stable("second", 1820) && s.stable("second", 2720));
    System.out.println("10 SIM return and stability checks passed");
  }
}
