package com.godot.game;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class TabletGamePageLayout {
    private TabletGamePageLayout() {
    }

    public static void populateWide(
        Context context,
        LinearLayout content,
        View heroCard,
        View statusRow,
        TextView maintTitle,
        View maintGrid,
        TextView advTitle,
        View advGrid
    ) {
        LinearLayout columns = ExtraSettingsUi.horizontal(context);
        columns.setGravity(Gravity.TOP);
        columns.setBaselineAligned(false);

        LinearLayout left = ExtraSettingsUi.vertical(context);
        LinearLayout right = ExtraSettingsUi.vertical(context);

        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.05f);
        columns.addView(left, leftParams);

        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.0f);
        rightParams.setMarginStart(ExtraSettingsUi.dp(context, 20));
        columns.addView(right, rightParams);

        // Left Column: Hero Card stretches to match right column height + Status Row flush at bottom
        TabletUiHelper.stretchCardToFill(heroCard, true);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        left.addView(heroCard, heroLp);

        if (statusRow instanceof LinearLayout) {
            LinearLayout sr = (LinearLayout) statusRow;
            int cardMinH = ExtraSettingsUi.dp(context, 132);
            for (int i = 0; i < sr.getChildCount(); i++) {
                View child = sr.getChildAt(i);
                child.setMinimumHeight(cardMinH);
                ViewGroup.LayoutParams clp = child.getLayoutParams();
                if (clp != null) {
                    clp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                    child.setLayoutParams(clp);
                }
            }
        }
        left.addView(statusRow, matchWrap(context, 16));

        // Right Column: Reformat ActionItemView tiles to horizontal icon+label cards for zero-scroll tablet fit
        restyleActionGridForLandscape(context, maintGrid);
        restyleActionGridForLandscape(context, advGrid);

        right.addView(maintTitle, matchWrap(context, 0));
        right.addView(maintGrid, matchWrap(context, 10));
        right.addView(advTitle, matchWrap(context, 18));
        right.addView(advGrid, matchWrap(context, 10));

        content.addView(columns, matchWrap(context, 4));
        centerDashboardInScrollViewport(context, content);
    }

    private static void centerDashboardInScrollViewport(Context context, LinearLayout content) {
        int hPad = content.getPaddingLeft();
        int rPad = content.getPaddingRight();
        content.setPadding(hPad, ExtraSettingsUi.dp(context, 12), rPad, ExtraSettingsUi.dp(context, 20));

        ViewParent parent = content.getParent();
        if (parent instanceof FrameLayout) {
            FrameLayout container = (FrameLayout) parent;
            ViewGroup.LayoutParams contentLp = content.getLayoutParams();
            if (contentLp instanceof FrameLayout.LayoutParams) {
                ((FrameLayout.LayoutParams) contentLp).gravity = Gravity.CENTER_VERTICAL;
                content.setLayoutParams(contentLp);
            }
            ViewParent grandParent = container.getParent();
            if (grandParent instanceof ScrollView) {
                ((ScrollView) grandParent).setFillViewport(true);
            }
        }
    }

    private static void restyleActionGridForLandscape(Context context, View gridView) {
        if (!(gridView instanceof ViewGroup)) {
            return;
        }
        ViewGroup grid = (ViewGroup) gridView;
        for (int r = 0; r < grid.getChildCount(); r++) {
            View rowView = grid.getChildAt(r);
            if (!(rowView instanceof ViewGroup)) {
                continue;
            }
            ViewGroup row = (ViewGroup) rowView;
            for (int c = 0; c < row.getChildCount(); c++) {
                View tile = row.getChildAt(c);
                if (tile instanceof FrameLayout) {
                    restyleSingleTile(context, (FrameLayout) tile);
                }
            }
        }
    }

    private static void restyleSingleTile(Context context, FrameLayout tile) {
        if (tile.getChildCount() == 0 || !(tile.getChildAt(0) instanceof LinearLayout)) {
            return;
        }
        LinearLayout inner = (LinearLayout) tile.getChildAt(0);
        if (inner.getChildCount() < 2) {
            return;
        }
        inner.setOrientation(LinearLayout.HORIZONTAL);
        inner.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        inner.setPadding(
            ExtraSettingsUi.dp(context, 16),
            ExtraSettingsUi.dp(context, 16),
            ExtraSettingsUi.dp(context, 14),
            ExtraSettingsUi.dp(context, 16)
        );
        tile.setMinimumHeight(ExtraSettingsUi.dp(context, 68));

        View labelView = inner.getChildAt(1);
        if (labelView instanceof TextView) {
            TextView tv = (TextView) labelView;
            tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            tv.setTextSize(14f);
            tv.setMaxLines(2);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.topMargin = 0;
            lp.setMarginStart(ExtraSettingsUi.dp(context, 12));
            tv.setLayoutParams(lp);
        }
    }

    private static LinearLayout.LayoutParams matchWrap(Context context, int topMarginDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        if (topMarginDp > 0) {
            lp.topMargin = ExtraSettingsUi.dp(context, topMarginDp);
        }
        return lp;
    }
}
