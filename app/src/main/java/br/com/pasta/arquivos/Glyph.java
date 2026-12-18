package br.com.pasta.arquivos;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

final class Glyph extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color;
    private final int size;
    private final MainActivity activity;
    private String kind;

    Glyph(MainActivity activity, String kind, int color, int fill, int radius, int size) {
        super(activity);
        this.activity = activity;
        this.kind = kind;
        this.color = color;
        this.size = size;
        if (fill != Color.TRANSPARENT) {
            setBackground(activity.shape(fill, radius));
        }
    }

    void setKind(String kind) {
        this.kind = kind;
        invalidate();
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (isClickable()) {
            info.setClassName(android.widget.Button.class.getName());
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if ("hero".equals(kind)) {
            float width = Math.min(getWidth(), activity.dp(260));
            float scale = Math.min(width / 260, getHeight() / 200f);
            canvas.save();
            canvas.translate((getWidth() - 260 * scale) / 2, (getHeight() - 200 * scale) / 2);
            canvas.scale(scale, scale);
            drawHero(canvas);
            canvas.restore();
            return;
        }
        float pixels = activity.dp(size);
        canvas.save();
        canvas.translate((getWidth() - pixels) / 2, (getHeight() - pixels) / 2);
        canvas.scale(pixels / 24, pixels / 24);
        stroke(color, 1.7f);
        switch (kind) {
            case "folder":
            case "connect":
                float top = "folder".equals(kind) ? 8 : 7;
                Path folder = new Path();
                folder.moveTo(3, 6);
                folder.quadTo(3, 4.5f, 4.5f, 4.5f);
                folder.lineTo(9, 4.5f);
                folder.lineTo(12, top);
                folder.lineTo(19, top);
                folder.quadTo(21, top, 21, top + 2);
                folder.lineTo(21, 18);
                folder.quadTo(21, 20, 19, 20);
                folder.lineTo(5, 20);
                folder.quadTo(3, 20, 3, 18);
                folder.close();
                if ("folder".equals(kind)) {
                    fill(color);
                    canvas.drawPath(folder, paint);
                    if (color == Color.WHITE) {
                        fill(0xFFCFC6FF);
                    } else {
                        fill(activity.illustrationColor(0xFFA998F2, 0.65f));
                    }
                    canvas.drawRoundRect(4, 10, 20, 19, 2.1f, 2.1f, paint);
                } else {
                    canvas.drawPath(folder, paint);
                    canvas.drawLine(9.5f, 13.5f, 14.5f, 13.5f, paint);
                    canvas.drawLine(12, 11, 12, 16, paint);
                }
                break;
            case "theme":
                canvas.drawCircle(12, 12, 8.5f, paint);
                fill(color);
                canvas.drawArc(3.5f, 3.5f, 20.5f, 20.5f, -90, 180, true, paint);
                break;
            case "search":
                canvas.drawCircle(10, 10, 5.5f, paint);
                canvas.drawLine(14, 14, 19.5f, 19.5f, paint);
                break;
            case "up":
            case "down":
                boolean up = "up".equals(kind);
                float tip = up ? 5 : 19;
                float shoulders = up ? 10 : 14;
                canvas.drawLine(12, tip, 12, up ? 19 : 5, paint);
                canvas.drawLine(12, tip, 7, shoulders, paint);
                canvas.drawLine(12, tip, 17, shoulders, paint);
                break;
            case "close":
                canvas.drawLine(7, 7, 17, 17, paint);
                canvas.drawLine(17, 7, 7, 17, paint);
                break;
            case "checked":
            case "unchecked":
                canvas.drawRoundRect(4, 4, 20, 20, 4, 4, paint);
                if ("checked".equals(kind)) {
                    canvas.drawLine(8, 12, 11, 15, paint);
                    canvas.drawLine(11, 15, 16, 9, paint);
                }
                break;
            case "grip":
                fill(color);
                for (int y = 6; y <= 18; y += 6) {
                    canvas.drawCircle(9, y, 1.4f, paint);
                    canvas.drawCircle(15, y, 1.4f, paint);
                }
                break;
            case "dots":
                fill(color);
                canvas.drawCircle(12, 5, 1.5f, paint);
                canvas.drawCircle(12, 12, 1.5f, paint);
                canvas.drawCircle(12, 19, 1.5f, paint);
                break;
            case "lock":
                canvas.drawRoundRect(6, 10, 18, 20, 2, 2, paint);
                canvas.drawArc(8, 3, 16, 13, 180, 180, false, paint);
                canvas.drawLine(8, 8, 8, 10, paint);
                canvas.drawLine(16, 8, 16, 10, paint);
                canvas.drawLine(12, 14, 12, 16, paint);
                break;
            case "image":
                canvas.drawRoundRect(3.5f, 4, 20.5f, 20, 3, 3, paint);
                canvas.drawCircle(9, 9, 1.25f, paint);
                Path mountains = new Path();
                mountains.moveTo(4, 17);
                mountains.lineTo(9, 13);
                mountains.lineTo(12, 15);
                mountains.lineTo(16.5f, 11);
                mountains.lineTo(20, 14);
                canvas.drawPath(mountains, paint);
                break;
            default:
                Path file = new Path();
                file.moveTo(7, 3);
                file.lineTo(13, 3);
                file.lineTo(19, 9);
                file.lineTo(19, 19);
                file.quadTo(19, 21, 17, 21);
                file.lineTo(7, 21);
                file.quadTo(5, 21, 5, 19);
                file.lineTo(5, 5);
                file.quadTo(5, 3, 7, 3);
                canvas.drawPath(file, paint);
                canvas.drawLine(13, 3, 13, 9, paint);
                canvas.drawLine(13, 9, 19, 9, paint);
                canvas.drawLine(9, 13, 15, 13, paint);
                canvas.drawLine(9, 16.5f, 15, 16.5f, paint);
        }
        canvas.restore();
    }

    private void drawHero(Canvas canvas) {
        fill(activity.illustrationColor(activity.isDarkTheme() ? 0xFF463663 : 0xFFDDD3FF, 0.22f));
        canvas.drawCircle(133, 99, 75, paint);
        stroke(activity.illustrationColor(activity.isDarkTheme() ? 0xFF8A73BC : 0xFFB4A5EE, 0.53f), 1.2f);
        canvas.drawOval(43, 65, 223, 139, paint);
        fill(activity.illustrationColor(0xFFC2B3F9, 0.55f));
        canvas.drawCircle(202, 52, 8, paint);
        fill(activity.illustrationColor(0xFF9F8AE8, 0.67f));
        canvas.drawCircle(53, 134, 4, paint);
        fill(activity.illustrationColor(activity.isDarkTheme() ? 0xFFAB94DC : 0xFFF7F3FF, 0.46f));
        canvas.drawCircle(213, 129, 5, paint);
        stroke(activity.illustrationColor(0xFF8E75E1, 0.78f), 2f);
        canvas.drawLine(48, 63, 62, 63, paint);
        canvas.drawLine(55, 56, 55, 70, paint);
        canvas.drawLine(211, 93, 221, 93, paint);
        canvas.drawLine(216, 88, 216, 98, paint);

        canvas.save();
        canvas.rotate(-9, 128, 109);
        Path back = new Path();
        back.moveTo(76, 75);
        back.quadTo(76, 64, 87, 64);
        back.lineTo(111, 64);
        back.quadTo(118, 64, 124, 71);
        back.lineTo(132, 79);
        back.lineTo(173, 79);
        back.quadTo(184, 79, 184, 90);
        back.lineTo(184, 135);
        back.quadTo(184, 149, 170, 149);
        back.lineTo(87, 149);
        back.quadTo(76, 149, 76, 138);
        back.close();
        fill(activity.illustrationColor(0xFF634FC3, 0.92f));
        canvas.drawPath(back, paint);

        canvas.save();
        canvas.rotate(14, 145, 94);
        fill(0xFFFAF8FF);
        canvas.drawRoundRect(113, 65, 166, 119, 8, 8, paint);
        stroke(activity.illustrationColor(0xFFA694E9, 0.58f), 2.4f);
        canvas.drawLine(124, 78, 154, 78, paint);
        canvas.drawLine(124, 87, 148, 87, paint);
        canvas.restore();

        Path front = new Path();
        front.moveTo(84, 95);
        front.lineTo(182, 95);
        front.quadTo(192, 95, 190, 106);
        front.lineTo(182, 138);
        front.quadTo(179, 149, 169, 149);
        front.lineTo(87, 149);
        front.quadTo(76, 149, 76, 138);
        front.lineTo(76, 104);
        front.quadTo(76, 95, 84, 95);
        front.close();
        fill(activity.illustrationColor(0xFF8974E6, 0.76f));
        canvas.drawPath(front, paint);
        stroke(activity.illustrationColor(0xFFD5CBFF, 0.43f), 3);
        canvas.drawLine(93, 116, 112, 116, paint);
        canvas.restore();
    }

    private void fill(int color) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
    }

    private void stroke(int color, float width) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(width);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
    }
}
