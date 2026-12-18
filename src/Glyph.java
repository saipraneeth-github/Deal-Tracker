package local.dealwatch;

import android.content.Context;
import android.graphics.*;
import android.view.View;

class Glyph extends View {

  Paint paint = new Paint(3);
  Path path;

  Glyph(Context c, int id, int color) {
    super(c);
    path = new Path();
    android.graphics.Path p = path;
    switch (id) {
      case 0:
        p.addRoundRect(3, 5, 21, 19, 3, 3, Path.Direction.CW);
        p.moveTo(9, 15);
        p.lineTo(15, 9);
        p.addCircle(9, 9, .5f, Path.Direction.CW);
        p.addCircle(15, 15, .5f, Path.Direction.CW);
        break;
      case 1:
        p.moveTo(6, 21);
        p.lineTo(6, 4);
        p.lineTo(18, 4);
        p.lineTo(18, 21);
        p.lineTo(12, 17);
        p.close();
        break;
      case 2:
        p.moveTo(4, 18);
        p.quadTo(6, 15, 6, 10);
        p.cubicTo(6, 1, 18, 1, 18, 10);
        p.quadTo(18, 15, 20, 18);
        p.close();
        p.moveTo(11, 21);
        p.lineTo(13, 21);
        break;
      case 3:
        p.addArc(4, 4, 20, 20, 32, 300);
        p.moveTo(20, 4);
        p.lineTo(20, 10);
        p.lineTo(14, 10);
        break;
      case 4:
        p.moveTo(9, 6);
        p.lineTo(15, 12);
        p.lineTo(9, 18);
        break;
      case 5:
        p.moveTo(5, 12);
        p.lineTo(10, 17);
        p.lineTo(20, 7);
        break;
      case 6:
        p.moveTo(5, 5);
        p.lineTo(19, 19);
        p.moveTo(19, 5);
        p.lineTo(5, 19);
        break;
      case 7:
        p.addCircle(10, 10, 6, Path.Direction.CW);
        p.moveTo(15, 15);
        p.lineTo(21, 21);
    }
    paint.setStyle(Paint.Style.STROKE);
    paint.setStrokeWidth(1.9f);
    paint.setColor(color);
    paint.setStrokeJoin(Paint.Join.ROUND);
    paint.setStrokeCap(Paint.Cap.ROUND);
    if (id == 1 && color == Main.purple) paint.setStyle(Paint.Style.FILL_AND_STROKE);
  }

  protected void onDraw(Canvas c) {
    float s = Math.min(getWidth(), getHeight()) * .55f / 24;
    c.translate(getWidth() / 2f - 12 * s, getHeight() / 2f - 12 * s);
    c.scale(s, s);
    c.drawPath(path, paint);
  }
}
