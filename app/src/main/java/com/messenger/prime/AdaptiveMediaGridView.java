package com.messenger.prime;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.widget.ImageViewCompat;
import androidx.interpolator.view.animation.FastOutSlowInInterpolator;

/**
 * Lightweight, zero-allocation ViewGroup rendering 2..10 adaptive media tiles
 * without nested RecyclerViews or per-bind view inflation.
 */
public class AdaptiveMediaGridView extends ViewGroup {

    public static final int MAX_TILES = MultiMediaLayoutHelper.MAX_GRID_ITEMS;

    public static final class TileSlot {
        public final FrameLayout container;
        public final ImageView imageView;
        public final ImageView playBadge;
        public final TextView durationBadge;
        public final View highlightOverlay;
        public final View selectionOverlay;
        public final ImageView selectionCheck;
        boolean lastSelectionMode = false;
        boolean lastSelected = false;
        int lastAccentColor = 0;

        TileSlot(
                FrameLayout container,
                ImageView imageView,
                ImageView playBadge,
                TextView durationBadge,
                View highlightOverlay,
                View selectionOverlay,
                ImageView selectionCheck
        ) {
            this.container = container;
            this.imageView = imageView;
            this.playBadge = playBadge;
            this.durationBadge = durationBadge;
            this.highlightOverlay = highlightOverlay;
            this.selectionOverlay = selectionOverlay;
            this.selectionCheck = selectionCheck;
        }
    }

    private TileSlot[] slots = new TileSlot[0];
    private MultiMediaLayoutHelper.TileLayout[] tileLayouts = new MultiMediaLayoutHelper.TileLayout[0];
    private float[] aspects = new float[0];

    private int activeCount = 0;
    private int gapPx;
    private float topOuterRadiusPx;
    private float bottomOuterRadiusPx;
    private float seamRadiusPx;
    private float density;

    private final Path outerClipPath = new Path();
    private final RectF outerClipRect = new RectF();
    private final float[] outerRadii = new float[8];
    private int lastClipW = -1;
    private int lastClipH = -1;
    private float lastClipTopR = -1f;
    private float lastClipBottomR = -1f;
    private boolean useHardwareOuterOutline = false;

    private final ViewOutlineProvider seamOutlineProvider = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            int w = view.getWidth();
            int h = view.getHeight();
            if (w > 0 && h > 0) {
                outline.setRoundRect(0, 0, w, h, Math.max(0f, seamRadiusPx));
            }
        }
    };

    private final ViewOutlineProvider outerRoundOutlineProvider = new ViewOutlineProvider() {
        @Override
        public void getOutline(View view, Outline outline) {
            int w = view.getWidth();
            int h = view.getHeight();
            if (w > 0 && h > 0) {
                outline.setRoundRect(0, 0, w, h, Math.max(0f, topOuterRadiusPx));
            }
        }
    };

    public AdaptiveMediaGridView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public AdaptiveMediaGridView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AdaptiveMediaGridView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        density = context.getResources().getDisplayMetrics().density;
        gapPx = Math.max(2, Math.round(2.5f * density));
        seamRadiusPx = 3f * density;
        topOuterRadiusPx = 14f * density;
        bottomOuterRadiusPx = 14f * density;
    }

    private void ensureCapacity(int requiredCount) {
        if (requiredCount <= slots.length) return;
        Context context = getContext();
        int oldLen = slots.length;
        int newLen = Math.max(requiredCount, oldLen + 4);
        slots = java.util.Arrays.copyOf(slots, newLen);
        tileLayouts = java.util.Arrays.copyOf(tileLayouts, newLen);
        aspects = java.util.Arrays.copyOf(aspects, newLen);

        int playSize = Math.round(30 * density);
        int playPad = Math.round(6 * density);
        int durPadH = Math.round(5 * density);
        int durPadV = Math.round(2 * density);
        int durMargin = Math.round(5 * density);
        int checkSize = Math.round(22 * density);
        int checkMargin = Math.round(6 * density);
        int checkPad = Math.round(4.5f * density);

        for (int i = oldLen; i < newLen; i++) {
            tileLayouts[i] = new MultiMediaLayoutHelper.TileLayout();
            aspects[i] = 1f;

            FrameLayout tile = new FrameLayout(context);
            tile.setVisibility(GONE);
            tile.setOutlineProvider(seamOutlineProvider);
            tile.setClipToOutline(true);

            ImageView iv = new ImageView(context);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            tile.addView(iv, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            ImageView play = new ImageView(context);
            play.setImageResource(R.drawable.ic_media_play);
            play.setBackgroundResource(R.drawable.bg_circular_mode_active);
            play.setPadding(playPad, playPad, playPad, playPad);
            ImageViewCompat.setImageTintList(play, ColorStateList.valueOf(Color.WHITE));
            play.setVisibility(GONE);
            FrameLayout.LayoutParams playLp = new FrameLayout.LayoutParams(playSize, playSize);
            playLp.gravity = Gravity.CENTER;
            tile.addView(play, playLp);

            TextView dur = new TextView(context);
            dur.setTextColor(Color.WHITE);
            dur.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            dur.setFontFeatureSettings("tnum");
            dur.setTypeface(dur.getTypeface(), android.graphics.Typeface.BOLD);
            dur.setBackgroundColor(0x99000000);
            dur.setPadding(durPadH, durPadV, durPadH, durPadV);
            dur.setVisibility(GONE);
            FrameLayout.LayoutParams durLp = new FrameLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
            durLp.gravity = Gravity.BOTTOM | Gravity.START;
            durLp.setMargins(durMargin, durMargin, durMargin, durMargin);
            tile.addView(dur, durLp);

            View highlight = new View(context);
            highlight.setVisibility(GONE);
            highlight.setAlpha(0f);
            tile.addView(highlight, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            View selOverlay = new View(context);
            selOverlay.setVisibility(GONE);
            tile.addView(selOverlay, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

            ImageView selCheck = new ImageView(context);
            selCheck.setPadding(checkPad, checkPad, checkPad, checkPad);
            selCheck.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            selCheck.setVisibility(GONE);
            FrameLayout.LayoutParams checkLp = new FrameLayout.LayoutParams(checkSize, checkSize);
            checkLp.gravity = Gravity.TOP | Gravity.END;
            checkLp.setMargins(checkMargin, checkMargin, checkMargin, checkMargin);
            tile.addView(selCheck, checkLp);

            addView(tile);
            slots[i] = new TileSlot(tile, iv, play, dur, highlight, selOverlay, selCheck);
        }
    }

    public int getActiveCount() {
        return activeCount;
    }

    public TileSlot getSlot(int index) {
        if (index < 0) return null;
        ensureCapacity(index + 1);
        return slots[index];
    }

    public MultiMediaLayoutHelper.TileLayout getTileLayout(int index) {
        if (index < 0 || index >= activeCount || index >= tileLayouts.length) return null;
        return tileLayouts[index];
    }

    public void setGridSpec(int count, @NonNull float[] itemAspects, float topOuterR, float bottomOuterR, float seamR, int gap) {
        int clampedCount = Math.max(0, count);
        ensureCapacity(clampedCount);
        boolean changed = (clampedCount != activeCount)
                || Math.abs(topOuterR - topOuterRadiusPx) > 0.5f
                || Math.abs(bottomOuterR - bottomOuterRadiusPx) > 0.5f
                || Math.abs(seamR - seamRadiusPx) > 0.5f
                || gap != gapPx;

        for (int i = 0; i < clampedCount; i++) {
            float a = (i < itemAspects.length) ? MultiMediaLayoutHelper.clampAspect(itemAspects[i]) : 1f;
            if (Math.abs(a - aspects[i]) > 0.01f) {
                aspects[i] = a;
                changed = true;
            }
        }

        activeCount = clampedCount;
        topOuterRadiusPx = Math.max(0f, topOuterR);
        bottomOuterRadiusPx = Math.max(0f, bottomOuterR);
        seamRadiusPx = Math.max(0f, seamR);
        gapPx = Math.max(1, gap);

        for (int i = 0; i < slots.length; i++) {
            int vis = i < activeCount ? VISIBLE : GONE;
            if (slots[i].container.getVisibility() != vis) {
                slots[i].container.setVisibility(vis);
            }
            if (vis == GONE) {
                slots[i].container.setTag(R.id.tag_grid_load_key, null);
                slots[i].imageView.setImageDrawable(null);
                slots[i].highlightOverlay.setVisibility(GONE);
                slots[i].selectionOverlay.setVisibility(GONE);
                slots[i].selectionCheck.setVisibility(GONE);
                slots[i].lastSelectionMode = false;
                slots[i].lastSelected = false;
            }
        }

        boolean uniformOuter = Math.abs(topOuterRadiusPx - bottomOuterRadiusPx) <= 0.5f;
        if (uniformOuter != useHardwareOuterOutline) {
            useHardwareOuterOutline = uniformOuter;
            if (useHardwareOuterOutline) {
                setOutlineProvider(outerRoundOutlineProvider);
                setClipToOutline(true);
            } else {
                setClipToOutline(false);
                setOutlineProvider(null);
            }
        }
        if (useHardwareOuterOutline && changed) {
            invalidateOutline();
        }
        lastClipW = -1;

        if (changed) {
            requestLayout();
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (width <= 0) {
            width = Math.round(264 * density);
        }

        int totalH = MultiMediaLayoutHelper.computeGridLayout(
                activeCount,
                aspects,
                width,
                gapPx,
                density,
                topOuterRadiusPx,
                bottomOuterRadiusPx,
                seamRadiusPx,
                tileLayouts
        );

        for (int i = 0; i < activeCount; i++) {
            MultiMediaLayoutHelper.TileLayout t = tileLayouts[i];
            int wSpec = MeasureSpec.makeMeasureSpec(t.width(), MeasureSpec.EXACTLY);
            int hSpec = MeasureSpec.makeMeasureSpec(t.height(), MeasureSpec.EXACTLY);
            slots[i].container.measure(wSpec, hSpec);
        }

        setMeasuredDimension(width, Math.max(0, totalH));
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < activeCount; i++) {
            MultiMediaLayoutHelper.TileLayout tl = tileLayouts[i];
            slots[i].container.layout(tl.left, tl.top, tl.right, tl.bottom);
        }
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        if (useHardwareOuterOutline) {
            super.dispatchDraw(canvas);
            return;
        }
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            super.dispatchDraw(canvas);
            return;
        }
        if (lastClipW != w || lastClipH != h
                || Math.abs(lastClipTopR - topOuterRadiusPx) > 0.5f
                || Math.abs(lastClipBottomR - bottomOuterRadiusPx) > 0.5f) {
            outerClipPath.reset();
            outerClipRect.set(0f, 0f, w, h);
            outerRadii[0] = topOuterRadiusPx;
            outerRadii[1] = topOuterRadiusPx;
            outerRadii[2] = topOuterRadiusPx;
            outerRadii[3] = topOuterRadiusPx;
            outerRadii[4] = bottomOuterRadiusPx;
            outerRadii[5] = bottomOuterRadiusPx;
            outerRadii[6] = bottomOuterRadiusPx;
            outerRadii[7] = bottomOuterRadiusPx;
            outerClipPath.addRoundRect(outerClipRect, outerRadii, Path.Direction.CW);
            lastClipW = w;
            lastClipH = h;
            lastClipTopR = topOuterRadiusPx;
            lastClipBottomR = bottomOuterRadiusPx;
        }
        int save = canvas.save();
        canvas.clipPath(outerClipPath);
        super.dispatchDraw(canvas);
        canvas.restoreToCount(save);
    }

    public int findTileIndexAt(float localX, float localY) {
        for (int i = 0; i < activeCount; i++) {
            if (tileLayouts[i].contains(localX, localY)) {
                return i;
            }
        }
        return -1;
    }

    public int findTileIndexAtScreenPoint(float rawX, float rawY) {
        if (activeCount <= 0) return -1;
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        float localX = rawX - loc[0];
        float localY = rawY - loc[1];
        if (localX < 0 || localY < 0 || localX > getWidth() || localY > getHeight()) {
            return -1;
        }
        return findTileIndexAt(localX, localY);
    }

    public void blinkTile(int index, int accentColor) {
        if (index < 0 || index >= activeCount) return;
        TileSlot slot = slots[index];
        if (slot == null || slot.highlightOverlay == null) return;

        View overlay = slot.highlightOverlay;
        Object prevAnim = overlay.getTag(R.id.tag_highlight_animator);
        if (prevAnim instanceof Animator) {
            ((Animator) prevAnim).cancel();
        }

        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(Math.max(2f * density, seamRadiusPx));
        gd.setColor(ColorUtils.setAlphaComponent(accentColor, 95));
        gd.setStroke(Math.max(2, Math.round(2.5f * density)), ContextCompat.getColor(getContext(), R.color.white));
        overlay.setBackground(gd);
        overlay.setVisibility(VISIBLE);
        overlay.setAlpha(0f);

        if (PrimeTransitions.areAnimationsDisabled(getContext())) {
            overlay.setAlpha(0.75f);
            overlay.postDelayed(() -> {
                overlay.setAlpha(0f);
                overlay.setVisibility(GONE);
            }, 600);
            return;
        }

        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f, 0.15f, 1f, 0f);
        animator.setDuration(1500);
        animator.addUpdateListener(anim -> overlay.setAlpha((float) anim.getAnimatedValue()));
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                overlay.setAlpha(0f);
                overlay.setVisibility(GONE);
                overlay.setTag(R.id.tag_highlight_animator, null);
            }

            @Override
            public void onAnimationCancel(Animator animation) {
                overlay.setAlpha(0f);
                overlay.setVisibility(GONE);
                overlay.setTag(R.id.tag_highlight_animator, null);
            }
        });
        overlay.setTag(R.id.tag_highlight_animator, animator);
        animator.start();
    }

    public void updateSelectionState(boolean inSelectionMode, @Nullable boolean[] selectedFlags, int accentColor, int onAccentColor, boolean animateChange) {
        for (int i = 0; i < activeCount; i++) {
            TileSlot slot = slots[i];
            if (slot == null) continue;
            boolean isSelected = inSelectionMode && selectedFlags != null && i < selectedFlags.length && selectedFlags[i];

            if (slot.lastSelectionMode == inSelectionMode
                    && slot.lastSelected == isSelected
                    && (!inSelectionMode || slot.lastAccentColor == accentColor)) {
                continue;
            }

            boolean wasSelected = slot.lastSelected;
            slot.lastSelectionMode = inSelectionMode;
            slot.lastSelected = isSelected;
            slot.lastAccentColor = accentColor;

            if (!inSelectionMode) {
                slot.selectionOverlay.setVisibility(GONE);
                slot.selectionCheck.animate().cancel();
                slot.selectionCheck.setVisibility(GONE);
                slot.selectionCheck.setScaleX(1f);
                slot.selectionCheck.setScaleY(1f);
                continue;
            }

            slot.selectionCheck.setVisibility(VISIBLE);
            if (isSelected) {
                GradientDrawable ov = new GradientDrawable();
                ov.setShape(GradientDrawable.RECTANGLE);
                ov.setCornerRadius(Math.max(2f * density, seamRadiusPx));
                ov.setColor(ColorUtils.setAlphaComponent(Color.BLACK, 64));
                ov.setStroke(Math.max(2, Math.round(2.5f * density)), accentColor);
                slot.selectionOverlay.setBackground(ov);
                slot.selectionOverlay.setVisibility(VISIBLE);

                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(accentColor);
                circle.setStroke(Math.max(1, Math.round(1.5f * density)), Color.WHITE);
                slot.selectionCheck.setBackground(circle);
                slot.selectionCheck.setImageResource(R.drawable.ic_done);
                ImageViewCompat.setImageTintList(slot.selectionCheck, ColorStateList.valueOf(onAccentColor));
                slot.selectionCheck.setAlpha(1f);

                if (animateChange && !wasSelected && !PrimeTransitions.areAnimationsDisabled(getContext())) {
                    slot.selectionCheck.animate().cancel();
                    slot.selectionCheck.setScaleX(0.7f);
                    slot.selectionCheck.setScaleY(0.7f);
                    slot.selectionCheck.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(140)
                            .setInterpolator(new FastOutSlowInInterpolator())
                            .start();
                } else {
                    slot.selectionCheck.setScaleX(1f);
                    slot.selectionCheck.setScaleY(1f);
                }
            } else {
                slot.selectionOverlay.setVisibility(GONE);
                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(0x66000000);
                circle.setStroke(Math.max(1, Math.round(1.5f * density)), 0xE6FFFFFF);
                slot.selectionCheck.setBackground(circle);
                slot.selectionCheck.setImageDrawable(null);
                slot.selectionCheck.setAlpha(0.95f);
                slot.selectionCheck.setScaleX(1f);
                slot.selectionCheck.setScaleY(1f);
            }
        }
    }
}
