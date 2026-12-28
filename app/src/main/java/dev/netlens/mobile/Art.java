package dev.netlens.mobile;

import static dev.netlens.mobile.MainActivity.*;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.view.*;
import java.io.*;
import java.util.*;
import org.json.JSONObject;

final class Art {
  static float[][] land;

  static void load(InputStream input) throws IOException {
    try (DataInputStream in = new DataInputStream(new BufferedInputStream(input))) {
      int count = in.readInt();
      float[][] dots = new float[count][3];
      for (float[] a : dots) {
        a[0] = in.readShort() / 30000f;
        a[1] = in.readShort() / 30000f;
        a[2] = in.readUnsignedByte() / 255f;
      }
      land = dots;
    }
  }

  static class Sky extends Drawable {
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    public void setAlpha(int a) {
      p.setAlpha(a);
    }

    public void setColorFilter(ColorFilter f) {
      p.setColorFilter(f);
    }

    public int getOpacity() {
      return PixelFormat.TRANSLUCENT;
    }

    public void draw(Canvas c) {
      float w = getBounds().width(), h = getBounds().height();
      if (w < 1 || h < 1) return;
      float radius = Math.min(h * .14f, w * .07f);
      Path mask = new Path();
      mask.addRoundRect(new RectF(0, 0, w, h), radius, radius, Path.Direction.CW);
      c.save();
      c.clipPath(mask);
      p.setStyle(Paint.Style.FILL);
      p.setShader(
          new LinearGradient(
              0,
              h,
              w,
              0,
              new int[] {0xff0b3542, 0xff0b2330, 0xff102834},
              null,
              Shader.TileMode.CLAMP));
      c.drawRect(0, 0, w, h, p);
      p.setShader(null);
      Random r = new Random(285);
      for (int i = 0; i < 100; i++) {
        p.setColor(i % 4 == 0 ? 0x779cdfff : 0x389bcfdd);
        c.drawCircle(w * r.nextFloat(), h * r.nextFloat(), w * .00165f, p);
      }
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(w * .0014f);
      for (int i = 0; i < 20; i++) {
        float d = i / 20f;
        Path wave = new Path();
        wave.moveTo(0, h * (.55f + d * .34f));
        wave.cubicTo(
            w * .36f,
            h * (1.54f - .7f * d),
            w * .61f,
            h * (.48f + .78f * d),
            w,
            h * (1.14f - .46f * d));
        p.setShader(new LinearGradient(0, 0, w, 0, 0x7090bfff, 0x2843e6d1, Shader.TileMode.CLAMP));
        c.drawPath(wave, p);
      }
      p.setShader(null);
      p.setColor(0x4457c6db);
      p.setStrokeWidth(w * .004f);
      c.drawPath(mask, p);
      c.restore();
    }
  }

  static class Earth extends View {
    final boolean busy;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    Bitmap cache;

    final Paint tint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final boolean lit;

    Earth(Context ctx, boolean active, int score) {
      super(ctx);
      busy = active;
      lit = !busy && score == 3;
      if (!lit) {
        int col = busy ? BLUE : score < 0 ? 0xff8299aa : score == 0 ? 0xffed7883 : AMBER;
        tint.setColorFilter(
            new ColorMatrixColorFilter(
                new float[] {
                  0, Color.red(col) / 255f, 0, 0, 0,
                  0, Color.green(col) / 255f, 0, 0, 0,
                  0, Color.blue(col) / 255f, 0, 0, 0,
                  0, 0, 0, 1, 0
                }));
        tint.setAlpha(busy ? 220 : score < 0 ? 154 : 205);
      }
      setContentDescription(
          busy
              ? "در حال تست"
              : lit
                  ? "هر سه سایت پاسخ دادند"
                  : score < 0 ? "نتیجهٔ معتبر نداریم" : "دسترسی کامل نیست");
      if (land == null)
        try {
          load(ctx.getAssets().open("globe.dat"));
        } catch (IOException ignored) {
        }
    }

    void glow(Canvas c, float x, float y, float r, int col) {
      p.setStyle(Paint.Style.FILL);
      p.setShader(new RadialGradient(x, y, r, col, col & 0xffffff, Shader.TileMode.CLAMP));
      c.drawCircle(x, y, r, p);
      p.setShader(null);
    }

    void node(Canvas c, float x, float y, float r) {
      if (!lit) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xb8def3ff);
        c.drawCircle(x, y, r * 1.2f, p);
        return;
      }
      glow(c, x, y, 10 * r, 0xff29fbdc);
      p.setColor(0xffedffff);
      c.drawCircle(x, y, r * 1.6f, p);
    }

    void build(Canvas c) {
      c.scale(cache.getWidth() / 200f, cache.getWidth() / 200f);
      c.translate(100, 100);
      if (lit) glow(c, 0, 0, 100, 0xff18c8c1);
      p.setShader(
          new RadialGradient(
              -28,
              -48,
              127,
              new int[] {0xff197e8e, 0xff0d4261, 0xff06172d},
              null,
              Shader.TileMode.CLAMP));
      c.drawCircle(0, 0, 75, p);
      p.setShader(null);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(.44f);
      p.setColor(0x5284dfed);
      c.save();
      c.rotate(-13);
      for (int j = -3; j <= 3; j++) {
        float l = j * 18f, dx = (float) Math.sqrt(75 * 75 - l * l);
        c.drawOval(-dx, l - dx * .18f, dx, l + dx * .18f, p);
      }
      for (int i = 1; i <= 4; i++) c.drawOval(-i * 17f, -75, i * 17f, 75, p);
      c.restore();
      p.setStyle(Paint.Style.FILL);
      if (land != null)
        for (float[] a : land) {
          int col =
              Color.rgb(
                  (int) (30 + 73 * a[2]),
                  (int) (170 + 76 * a[2] - 26 * a[1]),
                  (int) (209 + 30 * a[1]));
          p.setColor(col);
          p.setAlpha((int) (104 + 105 * a[2] - 32 * a[1]));
          c.drawCircle(a[0] * 75, a[1] * 75, .45f + .11f * a[2], p);
        }
      p.setStyle(Paint.Style.STROKE);
      p.setColor(0xaa71f6ee);
      p.setStrokeWidth(.85f);
      c.drawCircle(0, 0, 75, p);
      p.setColor(0x4994deff);
      p.setStrokeWidth(.45f);
      c.drawCircle(0, 0, 78, p);
      c.save();
      c.rotate(-23);
      p.setColor(0xbd87ddff);
      p.setStrokeWidth(.9f);
      c.drawArc(-101, -29, 101, 29, -44, 268, false, p);
      node(c, -87, 14, 1.5f);
      node(c, 94, 10, 1.2f);
      c.restore();
      float[][] links = {
        {-55, -21, 5, -75, 45, -19},
        {-55, -21, -45, -59, 8, -13},
        {8, -13, 25, -52, 63, 4},
        {-29, 36, -39, -19, 8, -13},
        {45, -19, 36, 3, 40, 46},
        {8, -13, -10, 5, -6, 61}
      };
      for (float[] a : links) {
        Path path = new Path();
        path.moveTo(a[0], a[1]);
        path.quadTo(a[2], a[3], a[4], a[5]);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(0xd2aefff7);
        p.setStrokeWidth(.88f);
        c.drawPath(path, p);
        node(c, a[0], a[1], 1.35f);
        node(c, a[4], a[5], 1.35f);
      }
    }

    protected void onDraw(Canvas c) {
      int size = Math.min(getWidth(), getHeight());
      if (size <= 0) return;
      if (cache == null || cache.getWidth() != size) {
        cache = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        build(new Canvas(cache));
      }
      c.translate((getWidth() - size) * .5f, (getHeight() - size) * .5f);
      c.drawBitmap(cache, 0, 0, tint);
      if (busy && ValueAnimator.areAnimatorsEnabled()) {
        c.scale(size / 200f, size / 200f);
        c.translate(100, 100);
        c.rotate(android.os.SystemClock.uptimeMillis() % 2000 * .18f);
        p.setColor(BLUE);
        p.setStrokeWidth(2);
        p.setStyle(Paint.Style.STROKE);
        c.drawArc(-82, -82, 82, 82, 0, 87, false, p);
        node(c, 4.3f, 82, 2);
        postInvalidateOnAnimation();
      }
    }
  }

  static class Icon extends View {
    final int index, color;

    Icon(Context ctx, int index, int color) {
      super(ctx);
      this.index = index;
      this.color = color;
    }

    protected void onDraw(Canvas c) {
      float s = Math.min(getWidth(), getHeight());
      c.translate((getWidth() - s) / 2, (getHeight() - s) / 2);
      c.scale(s / 24, s / 24);
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setColor(color);
      p.setStrokeWidth(1.85f);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeCap(Paint.Cap.ROUND);
      p.setStrokeJoin(Paint.Join.ROUND);
      Path path = new Path();
      switch (index) {
        case 0:
          path.moveTo(3, 10);
          path.lineTo(12, 3);
          path.lineTo(21, 10);
          path.lineTo(21, 19);
          path.quadTo(21, 21, 19, 21);
          path.lineTo(5, 21);
          path.quadTo(3, 21, 3, 19);
          path.close();
          c.drawPath(path, p);
          c.drawLine(9, 16, 15, 16, p);
          break;
        case 1:
          c.drawArc(3, 3, 21, 21, -147, 306, false, p);
          c.drawLine(2, 3, 2, 8, p);
          c.drawLine(2, 8, 7, 8, p);
          c.drawLine(12, 7, 12, 12, p);
          c.drawLine(12, 12, 15, 14, p);
          break;
        case 2:
          c.drawLine(4, 20, 4, 13, p);
          c.drawLine(9, 20, 9, 5, p);
          c.drawLine(14, 20, 14, 11, p);
          c.drawLine(19, 20, 19, 3, p);
          break;
        case 3:
          for (int i = 0; i < 3; i++) {
            float y = 5 + 7 * i, x = i == 1 ? 16 : 8;
            c.drawLine(2, y, x - 2.5f, y, p);
            c.drawLine(x + 2.5f, y, 22, y, p);
            c.drawCircle(x, y, 2.4f, p);
          }
          break;
        case 4:
          p.setStyle(Paint.Style.FILL);
          p.setShader(
              new LinearGradient(0, 3, 20, 21, 0xff8effd3, 0xff28dada, Shader.TileMode.CLAMP));
          for (int i = 0; i < 3; i++) {
            float y = 3 + i * 7, w = new float[] {24, 16, 10}[i];
            path.moveTo(3, y);
            path.lineTo(w, y);
            path.lineTo(w - 3, y + 4.3f);
            path.lineTo(0, y + 4.3f);
            path.close();
          }
          c.drawPath(path, p);
          p.setShader(null);
          p.setColor(BLUE);
          c.drawCircle(20, 12.2f, 2.12f, p);
          c.drawCircle(14, 19.2f, 2.12f, p);
          break;
        case 5:
          for (int i = 0; i < 2; i++) {
            path.reset();
            path.moveTo(12, 6);
            path.quadTo(8, 3, 2, 4);
            path.lineTo(2, 19);
            path.quadTo(8, 18, 12, 21);
            path.close();
            c.drawPath(path, p);
            c.scale(-1, 1, 12, 12);
          }
          break;
        case 6:
          c.drawCircle(12, 12, 9, p);
          c.drawCircle(12, 12, 5, p);
          c.drawLine(12, 12, 20, 4, p);
          break;
        case 7:
          p.setStyle(Paint.Style.FILL);
          p.setColor(0xff39aff2);
          c.drawCircle(12, 12, 11, p);
          p.setColor(Color.WHITE);
          path.moveTo(4.7f, 11.9f);
          path.lineTo(19, 6);
          path.lineTo(16.2f, 18.5f);
          path.lineTo(10, 14);
          path.lineTo(16, 8.7f);
          path.lineTo(8.4f, 13);
          path.close();
          c.drawPath(path, p);
          break;
        case 8:
          p.setStyle(Paint.Style.FILL);
          p.setColor(0xffff394d);
          c.drawRoundRect(1, 4, 23, 20, 5, 5, p);
          p.setColor(Color.WHITE);
          path.moveTo(10, 8);
          path.lineTo(16, 12);
          path.lineTo(10, 16);
          path.close();
          c.drawPath(path, p);
          break;
        case 9:
          p.setStyle(Paint.Style.FILL);
          p.setShader(
              new LinearGradient(
                  2,
                  23,
                  18,
                  0,
                  new int[] {0xffffc24a, 0xfff53267, 0xff8a43ea},
                  null,
                  Shader.TileMode.CLAMP));
          c.drawRoundRect(2, 2, 22, 22, 6, 6, p);
          p.setShader(null);
          p.setStyle(Paint.Style.STROKE);
          p.setColor(Color.WHITE);
          p.setStrokeWidth(1.4f);
          c.drawRoundRect(5.2f, 5.2f, 18.8f, 18.8f, 4, 4, p);
          c.drawCircle(12, 12, 3.25f, p);
          p.setStrokeWidth(2);
          c.drawPoint(16, 8, p);
          break;
        case 10:
          for (int i = 0; i < 4; i++) c.drawLine(4 + 5 * i, 19, 4 + 5 * i, 16 - 4 * i, p);
          break;
        case 11:
          c.drawLine(5, 10, 12, 16, p);
          c.drawLine(12, 16, 19, 10, p);
          break;
        default:
          c.drawLine(15, 6, 9, 12, p);
          c.drawLine(9, 12, 15, 18, p);
      }
    }
  }

  static class Trace extends View {
    final List<JSONObject> rows;
    final int f, n;
    final java.util.function.IntConsumer onPick;
    int active;
    final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

    Trace(Context ctx, List<JSONObject> data, int family, java.util.function.IntConsumer pick) {
      super(ctx);
      rows = data;
      f = family;
      n = Math.min(24, data.size());
      onPick = pick;
      setClickable(true);
      setFocusable(true);
      setContentDescription("نمودار تعداد سایت‌های پاسخ‌دهنده. برای مرور تست‌ها چپ یا راست بزنید.");
    }

    float pad() {
      return getResources().getDisplayMetrics().density * 9;
    }

    float x(int i) {
      return n == 1 ? getWidth() / 2f : getWidth() - pad() - i * (getWidth() - pad() * 2) / (n - 1);
    }

    float y(int s) {
      return pad() + (3 - Math.max(0, s)) * (getHeight() - pad() * 2) / 3f;
    }

    int score(int i) {
      return Analysis.score(rows.get(i), f);
    }

    void pick(int i) {
      active = Math.min(n - 1, Math.max(0, i));
      onPick.accept(active);
      invalidate();
    }

    public boolean onKeyDown(int key, KeyEvent ev) {
      if (key == KeyEvent.KEYCODE_DPAD_LEFT || key == KeyEvent.KEYCODE_DPAD_RIGHT) {
        pick(active + (key == KeyEvent.KEYCODE_DPAD_LEFT ? 1 : -1));
        return true;
      }
      return super.onKeyDown(key, ev);
    }

    public boolean onTouchEvent(MotionEvent e) {
      if (e.getActionMasked() == MotionEvent.ACTION_UP) {
        pick(Math.round((getWidth() - pad() - e.getX()) * (n - 1) / (getWidth() - 2 * pad())));
        performClick();
      }
      return true;
    }

    public boolean performClick() {
      super.performClick();
      return true;
    }

    protected void onDraw(Canvas c) {
      float d = pad() / 9;
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(d * .65f);
      p.setColor(0x384c7687);
      p.setPathEffect(new DashPathEffect(new float[] {4 * d, 4 * d}, 0));
      for (int j = 0; j < 4; j++) c.drawLine(pad(), y(j), getWidth() - pad(), y(j), p);
      p.setPathEffect(null);
      for (int i = n - 1; i > 0; i--) {
        int m = score(i), b = score(i - 1);
        if (m < 0 || b < 0) continue;
        float l = x(i), r = x(i - 1), k = (l + r) * .5f;
        Path a = new Path();
        a.moveTo(l, y(m));
        a.cubicTo(k, y(m), k, y(b), r, y(b));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * d);
        p.setColor(Color.WHITE);
        p.setShader(new LinearGradient(l, 0, r, 0, shade(m), shade(b), Shader.TileMode.CLAMP));
        c.drawPath(a, p);
        a.lineTo(r, getHeight());
        a.lineTo(l, getHeight());
        a.close();
        p.setStyle(Paint.Style.FILL);
        p.setShader(
            new LinearGradient(
                0, 0, 0, getHeight(), 0x4e3ad2c1, 0x0065bbff, Shader.TileMode.CLAMP));
        c.drawPath(a, p);
      }
      p.setShader(null);
      p.setStyle(Paint.Style.FILL);
      p.setColor(0x99738da2);
      c.drawRect(x(active) - d * .4f, 0, x(active) + d * .4f, getHeight(), p);
      for (int i = 0; i < n; i++) {
        int s = score(i);
        float r = i == active ? 4.6f : 2.6f;
        if (i == active) {
          p.setColor(0x449ee8ff);
          c.drawCircle(x(i), y(s), 9 * d, p);
        }
        p.setColor(CARD);
        c.drawCircle(x(i), y(s), (r + 1.3f) * d, p);
        p.setColor(shade(s));
        c.drawCircle(x(i), y(s), r * d, p);
      }
    }
  }

  static class Ring extends View {
    final int[] counts;
    final Typeface font;
    final String caption;

    Ring(Context ctx, int[] data, Typeface face, String label) {
      super(ctx);
      counts = data;
      font = face;
      caption = label;
      setContentDescription(label + " موفقیت کامل");
    }

    protected void onDraw(Canvas c) {
      int total = 0;
      for (int n : counts) total += n;
      float w = Math.min(getWidth(), getHeight()), m = w / 2;
      Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
      p.setStyle(Paint.Style.STROKE);
      p.setStrokeWidth(.096f * w);
      p.setColor(SUB);
      c.drawCircle(m, m, w * .42f, p);
      int[] colors = {MINT, AMBER, ROSE};
      float angle = -90;
      for (int i = 0; i < 3 && total > 0; i++) {
        float arc = 360f * counts[i] / total;
        float gap = arc < 360 ? Math.min(arc * .14f, 4f) : 0;
        p.setColor(colors[i]);
        c.drawArc(w * .08f, w * .08f, w * .92f, w * .92f, angle + gap / 2, arc - gap, false, p);
        angle += arc;
      }
      p.setStyle(Paint.Style.FILL);
      p.setTextAlign(Paint.Align.CENTER);
      p.setTypeface(font);
      p.setTextSize(w * .215f);
      p.setColor(INK);
      c.drawText(caption, m, w * .58f, p);
    }
  }
}
