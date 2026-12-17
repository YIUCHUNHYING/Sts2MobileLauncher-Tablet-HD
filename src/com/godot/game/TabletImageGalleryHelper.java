package com.godot.game;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

public final class TabletImageGalleryHelper {
    private static final String EXTRA_URLS = "tablet_gallery_urls";
    private static final String EXTRA_INDEX = "tablet_gallery_index";

    private TabletImageGalleryHelper() {
    }

    public static void attachGalleryExtras(Intent intent, SteamWorkshopCatalog.Detail detail, String currentUrl) {
        if (intent == null || detail == null) {
            return;
        }
        List<String> raw = detail.getScreenshotUrls();
        if (raw == null || raw.isEmpty()) {
            return;
        }
        ArrayList<String> cleaned = new ArrayList<>();
        int matchedIdx = -1;
        String target = currentUrl != null ? currentUrl.trim() : "";
        for (String u : raw) {
            if (u == null) continue;
            String trimmed = u.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.equals(target) && matchedIdx < 0) {
                matchedIdx = cleaned.size();
            }
            cleaned.add(trimmed);
        }
        if (cleaned.size() <= 1) {
            return;
        }
        if (matchedIdx < 0) {
            matchedIdx = 0;
        }
        intent.putStringArrayListExtra(EXTRA_URLS, cleaned);
        intent.putExtra(EXTRA_INDEX, matchedIdx);
    }

    public static void attachGalleryOverlay(final WorkshopImageViewerActivity activity, FrameLayout root, View touchView) {
        if (activity == null || root == null) {
            return;
        }
        Intent intent = activity.getIntent();
        if (intent == null) {
            return;
        }
        final ArrayList<String> urls = intent.getStringArrayListExtra(EXTRA_URLS);
        if (urls == null || urls.size() <= 1) {
            return;
        }
        final int[] index = new int[] {
            Math.max(0, Math.min(urls.size() - 1, intent.getIntExtra(EXTRA_INDEX, 0)))
        };

        LinearLayout pill = ExtraSettingsUi.horizontal(activity);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(ExtraSettingsUi.dp(activity, 10), ExtraSettingsUi.dp(activity, 6), ExtraSettingsUi.dp(activity, 10), ExtraSettingsUi.dp(activity, 6));
        pill.setBackground(TabletUiHelper.makeRoundedBg(
            Color.argb(215, 16, 20, 24),
            Color.argb(95, 255, 255, 255),
            ExtraSettingsUi.dp(activity, 1),
            ExtraSettingsUi.dp(activity, 999)
        ));

        final TextView prevBtn = ExtraSettingsUi.text(activity, "‹ " + TabletUiHelper.tr(activity, "上一张", "上一張", "Prev"), 13f, Color.WHITE, Typeface.BOLD);
        prevBtn.setPadding(ExtraSettingsUi.dp(activity, 10), ExtraSettingsUi.dp(activity, 4), ExtraSettingsUi.dp(activity, 10), ExtraSettingsUi.dp(activity, 4));
        pill.addView(prevBtn);

        final TextView counter = ExtraSettingsUi.text(activity, (index[0] + 1) + " / " + urls.size(), 13f, Color.rgb(160, 235, 190), Typeface.BOLD);
        counter.setPadding(ExtraSettingsUi.dp(activity, 12), 0, ExtraSettingsUi.dp(activity, 12), 0);
        pill.addView(counter);

        final TextView nextBtn = ExtraSettingsUi.text(activity, TabletUiHelper.tr(activity, "下一张", "下一張", "Next") + " ›", 13f, Color.WHITE, Typeface.BOLD);
        nextBtn.setPadding(ExtraSettingsUi.dp(activity, 10), ExtraSettingsUi.dp(activity, 4), ExtraSettingsUi.dp(activity, 10), ExtraSettingsUi.dp(activity, 4));
        pill.addView(nextBtn);

        final Runnable updateUi = new Runnable() {
            @Override
            public void run() {
                counter.setText((index[0] + 1) + " / " + urls.size());
                prevBtn.setAlpha(index[0] > 0 ? 1.0f : 0.4f);
                nextBtn.setAlpha(index[0] < urls.size() - 1 ? 1.0f : 0.4f);
            }
        };
        updateUi.run();

        final Runnable switchImage = new Runnable() {
            @Override
            public void run() {
                activity.imageUrl = urls.get(index[0]);
                updateUi.run();
                activity.tabletReloadImage();
            }
        };

        prevBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (index[0] > 0) {
                    index[0]--;
                    switchImage.run();
                }
            }
        });
        nextBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (index[0] < urls.size() - 1) {
                    index[0]++;
                    switchImage.run();
                }
            }
        });

        FrameLayout.LayoutParams pillLp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
        );
        pillLp.bottomMargin = ExtraSettingsUi.dp(activity, 28);
        SystemBarInsetsHelper.applySystemBarPadding(pill, false, false, false, true);
        root.addView(pill, pillLp);

        if (touchView != null) {
            final GestureDetector detector = new GestureDetector(activity, new GestureDetector.SimpleOnGestureListener() {
                @Override
                public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                    if (e1 == null || e2 == null) return false;
                    float dx = e2.getX() - e1.getX();
                    float dy = e2.getY() - e1.getY();
                    if (Math.abs(dx) > ExtraSettingsUi.dp(activity, 64) && Math.abs(dx) > Math.abs(dy) * 1.5f) {
                        if (dx < 0 && index[0] < urls.size() - 1) {
                            index[0]++;
                            switchImage.run();
                            return true;
                        }
                        if (dx > 0 && index[0] > 0) {
                            index[0]--;
                            switchImage.run();
                            return true;
                        }
                    }
                    return false;
                }
            });
            touchView.setOnTouchListener(new View.OnTouchListener() {
                @Override
                public boolean onTouch(View v, MotionEvent event) {
                    detector.onTouchEvent(event);
                    return false;
                }
            });
        }
    }
}
