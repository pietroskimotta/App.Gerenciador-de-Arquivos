package br.com.pasta.arquivos;

import android.graphics.drawable.Drawable;
import android.view.DragEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import java.util.function.IntConsumer;

final class FavoriteDrag implements View.OnDragListener {
    private final ScrollView scroll;
    private final LinearLayout shortcuts;
    private final int edgeSize;
    private final int scrollStep;
    private final Drawable targetBackground;
    private final Runnable scrollFrame = this::scrollNearEdge;
    private IntConsumer onDrop;
    private int source;
    private float pointerY;
    private View highlighted;

    FavoriteDrag(ScrollView scroll, LinearLayout shortcuts, int edgeSize, int scrollStep,
                 Drawable targetBackground) {
        this.scroll = scroll;
        this.shortcuts = shortcuts;
        this.edgeSize = edgeSize;
        this.scrollStep = scrollStep;
        this.targetBackground = targetBackground;
        scroll.setOnDragListener(this);
    }

    boolean start(View handle, int index, IntConsumer onDrop) {
        if (!handle.startDragAndDrop(null, new View.DragShadowBuilder(handle), this, 0)) {
            return false;
        }
        source = index;
        this.onDrop = onDrop;
        return true;
    }

    @Override
    public boolean onDrag(View view, DragEvent event) {
        if (event.getLocalState() != this) {
            return false;
        }
        switch (event.getAction()) {
            case DragEvent.ACTION_DRAG_LOCATION:
                pointerY = event.getY();
                updateHighlight();
                scroll.removeCallbacks(scrollFrame);
                scroll.postOnAnimation(scrollFrame);
                break;
            case DragEvent.ACTION_DROP:
                int target = indexAt(event.getY());
                IntConsumer drop = onDrop;
                clear();
                if (drop == null || target < 0) {
                    return false;
                }
                drop.accept(target);
                break;
            case DragEvent.ACTION_DRAG_EXITED:
                scroll.removeCallbacks(scrollFrame);
                highlight(null);
                break;
            case DragEvent.ACTION_DRAG_ENDED:
                clear();
                break;
            default:
                break;
        }
        return true;
    }

    void clear() {
        onDrop = null;
        scroll.removeCallbacks(scrollFrame);
        highlight(null);
    }

    private void scrollNearEdge() {
        if (onDrop == null) {
            return;
        }
        int step = pointerY < edgeSize ? -scrollStep
            : pointerY > scroll.getHeight() - edgeSize ? scrollStep : 0;
        int previous = scroll.getScrollY();
        scroll.scrollBy(0, step);
        if (previous != scroll.getScrollY()) {
            updateHighlight();
            scroll.postOnAnimation(scrollFrame);
        }
    }

    private void updateHighlight() {
        int target = indexAt(pointerY);
        highlight(target < 0 || target == source ? null : shortcuts.getChildAt(target));
    }

    private int indexAt(float y) {
        float contentY = y + scroll.getScrollY();
        for (int index = 0; index < shortcuts.getChildCount(); index++) {
            if (contentY < shortcuts.getChildAt(index).getBottom()) {
                return index;
            }
        }
        return -1;
    }

    private void highlight(View target) {
        if (highlighted != target) {
            if (highlighted != null) {
                highlighted.setBackground(null);
            }
            highlighted = target;
            if (highlighted != null) {
                highlighted.setBackground(targetBackground);
            }
        }
    }
}
