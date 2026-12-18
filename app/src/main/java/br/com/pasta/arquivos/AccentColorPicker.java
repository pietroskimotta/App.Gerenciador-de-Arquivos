package br.com.pasta.arquivos;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

final class AccentColorPicker extends LinearLayout {
    private static final int[] SPECTRUM = {
        Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN, Color.BLUE, Color.MAGENTA, Color.RED
    };

    private final Channel hue;
    private final Channel saturation;
    private final Channel lightness;
    private final TextView preview;
    private final GradientDrawable previewBackground;
    private final float[] hsl = new float[3];
    private int color;

    AccentColorPicker(Context context, int initialColor) {
        super(context);
        setOrientation(VERTICAL);
        setPadding(dp(24), dp(8), dp(24), dp(12));
        hue = new Channel("Matiz", 359);
        saturation = new Channel("Saturação", 100);
        lightness = new Channel("Luminosidade", 100);
        hue.track.setColors(SPECTRUM);
        preview = new TextView(context);
        preview.setGravity(Gravity.CENTER);
        preview.setTextSize(16);
        previewBackground = new GradientDrawable();
        previewBackground.setCornerRadius(dp(12));
        preview.setBackground(previewBackground);
        LayoutParams previewSize = new LayoutParams(LayoutParams.MATCH_PARENT, dp(52));
        previewSize.topMargin = dp(8);
        addView(preview, previewSize);
        setSelectedColor(initialColor);

        listen(hue, 0, 1f);
        listen(saturation, 1, 100f);
        listen(lightness, 2, 100f);
    }

    int selectedColor() {
        return color;
    }

    void setSelectedColor(int selectedColor) {
        color = selectedColor;
        Color.colorToHSV(selectedColor, hsl);
        float value = hsl[2];
        float light = value * (1f - hsl[1] / 2f);
        hsl[1] = light == 0f || light == 1f ? 0f : (value - light) / Math.min(light, 1f - light);
        hsl[2] = light;

        hue.setProgress(Math.min(359, Math.round(hsl[0])));
        saturation.setProgress(Math.round(hsl[1] * 100f));
        lightness.setProgress(Math.round(hsl[2] * 100f));
        updatePreview();
    }

    private void listen(Channel channel, int index, float scale) {
        channel.slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (!fromUser) {
                    return;
                }
                channel.updateLabel();
                hsl[index] = progress / scale;
                color = fromHsl(hsl[0], hsl[1], hsl[2]);
                updatePreview();
            }
        });
    }

    private void updatePreview() {
        saturation.track.setColors(new int[] {fromHsl(hsl[0], 0f, hsl[2]), fromHsl(hsl[0], 1f, hsl[2])});
        lightness.track.setColors(new int[] {Color.BLACK, fromHsl(hsl[0], hsl[1], 0.5f), Color.WHITE});
        previewBackground.setColor(color);
        previewBackground.setStroke(dp(1), Color.luminance(color) >= 0.179f ? 0x33000000 : 0x55FFFFFF);
        preview.setTextColor(Color.luminance(color) >= 0.179f ? Color.BLACK : Color.WHITE);
        preview.setText(AccentChoice.formatHex(color));
        preview.setContentDescription("Prévia " + AccentChoice.formatHex(color));
    }

    private static int fromHsl(float hue, float saturation, float lightness) {
        float value = lightness + saturation * Math.min(lightness, 1f - lightness);
        float hsvSaturation = value == 0f ? 0f : 2f * (1f - lightness / value);
        return Color.HSVToColor(new float[] {hue, hsvSaturation, value});
    }

    private int dp(int size) {
        return Math.round(size * getResources().getDisplayMetrics().density);
    }

    private final class Channel {
        final String name;
        final TextView label;
        final SeekBar slider;
        final ColorTrack track;

        Channel(String name, int max) {
            this.name = name;
            label = new TextView(getContext());
            label.setTextSize(14);
            addView(label, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

            slider = new SeekBar(getContext());
            slider.setContentDescription(name);
            slider.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            slider.setMax(max);
            slider.setKeyProgressIncrement(5);
            slider.setSplitTrack(false);
            slider.setPadding(dp(11), 0, dp(11), 0);
            track = new ColorTrack(dp(10));
            slider.setProgressDrawable(track);
            slider.setProgressTintList(null);
            slider.setProgressBackgroundTintList(null);

            GradientDrawable thumb = new GradientDrawable();
            thumb.setShape(GradientDrawable.OVAL);
            thumb.setSize(dp(22), dp(22));
            thumb.setColor(Color.WHITE);
            thumb.setStroke(dp(2), 0xFF303038);
            slider.setThumb(thumb);
            slider.setThumbTintList(null);
            slider.setThumbOffset(dp(11));
            addView(slider, new LayoutParams(LayoutParams.MATCH_PARENT, dp(48)));
        }

        void setProgress(int value) {
            slider.setProgress(value);
            updateLabel();
        }

        void updateLabel() {
            String unit = slider.getMax() == 359 ? "°" : "%";
            label.setText(name + " · " + slider.getProgress() + unit);
        }
    }

    private static final class ColorTrack extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int height;
        private int[] colors;

        ColorTrack(int height) {
            this.height = height;
        }

        void setColors(int[] colors) {
            this.colors = colors;
            onBoundsChange(getBounds());
            invalidateSelf();
        }

        @Override protected void onBoundsChange(Rect bounds) {
            if (colors != null && bounds.width() > 0) {
                paint.setShader(new LinearGradient(bounds.left, 0, bounds.right, 0, colors, null, Shader.TileMode.CLAMP));
            }
        }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty() || paint.getShader() == null) {
                return;
            }
            float radius = height / 2f;
            float center = bounds.exactCenterY();
            canvas.drawRoundRect(bounds.left, center - radius, bounds.right, center + radius, radius, radius, paint);
        }

        @Override public int getIntrinsicHeight() {
            return height;
        }

        @Override public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
            invalidateSelf();
        }

        @Override public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
