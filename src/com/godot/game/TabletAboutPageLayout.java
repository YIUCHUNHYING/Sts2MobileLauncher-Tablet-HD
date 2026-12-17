package com.godot.game;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.google.android.material.card.MaterialCardView;

public final class TabletAboutPageLayout {
    private TabletAboutPageLayout() {
    }

    public static void populateWide(Context context, LinearLayout root, View[] cards) {
        if (cards == null || cards.length < 11) {
            return;
        }
        populateWide(
            context,
            root,
            cards[0],
            cards[1],
            cards[2],
            cards[3],
            cards[4],
            cards[5],
            cards[6],
            cards[7],
            cards[8],
            cards[9],
            cards[10]
        );
    }

    public static void populateWide(
        Context context,
        LinearLayout root,
        View authorCard,
        View updateCheckCard,
        View steamCard,
        View downloadCard,
        View issueCard,
        View friendHeader,
        View amethystCard,
        View quickRestartCard,
        View ritsuCard,
        View modMgrCard,
        View workshopCard
    ) {
        // Normalize inner sizing & align equal heights across each row
        TabletUiHelper.stretchCardToFill(authorCard, true);
        TabletUiHelper.centerSingleRowCardContent(updateCheckCard);
        normalizeLinkCards(context, steamCard, downloadCard, issueCard, amethystCard, quickRestartCard, ritsuCard, modMgrCard, workshopCard);

        // Row 1: Author Card + Update Check Card (2 equal-height columns)
        TabletUiHelper.addEqualGridRow(context, root, 16, 14, authorCard, updateCheckCard);

        // Row 2: Steam + Download + Issue Feedback (3 equal-height columns on tablet)
        if (TabletUiHelper.isLargeTabletLandscape(context)) {
            TabletUiHelper.addEqualGridRow(context, root, 16, 14, steamCard, downloadCard, issueCard);
        } else {
            TabletUiHelper.addEqualGridRow(context, root, 14, 14, steamCard, downloadCard);
            TabletUiHelper.addEqualGridRow(context, root, 14, 14, issueCard, null);
        }

        // Friend Links section header
        ExtraSettingsUi.addCardSpacing(root, friendHeader);

        // Friend Links grid (3 equal-height columns on large tablets, 2 on smaller landscape)
        if (TabletUiHelper.isLargeTabletLandscape(context)) {
            TabletUiHelper.addEqualGridRow(context, root, 16, 14, amethystCard, quickRestartCard, ritsuCard);
            TabletUiHelper.addEqualGridRow(context, root, 16, 14, modMgrCard, workshopCard, null);
        } else {
            TabletUiHelper.addEqualGridRow(context, root, 14, 14, amethystCard, quickRestartCard);
            TabletUiHelper.addEqualGridRow(context, root, 14, 14, ritsuCard, modMgrCard);
            TabletUiHelper.addEqualGridRow(context, root, 14, 14, workshopCard, null);
        }
    }

    private static void normalizeLinkCards(Context context, View... cards) {
        for (View cardView : cards) {
            if (!(cardView instanceof MaterialCardView)) {
                continue;
            }
            TabletUiHelper.centerSingleRowCardContent(cardView);
            LinearLayout inner = TabletUiHelper.getCardInnerLinear((MaterialCardView) cardView);
            if (inner == null || inner.getChildCount() == 0) {
                continue;
            }
            int hPad = ExtraSettingsUi.dp(context, 14);
            int vPad = ExtraSettingsUi.dp(context, 14);
            inner.setPadding(hPad, vPad, hPad, vPad);

            View row = inner.getChildAt(0);
            if (row instanceof LinearLayout) {
                LinearLayout rowLl = (LinearLayout) row;
                for (int i = 0; i < rowLl.getChildCount(); i++) {
                    View child = rowLl.getChildAt(i);
                    if (child instanceof LinearLayout && ((LinearLayout) child).getOrientation() == LinearLayout.VERTICAL) {
                        LinearLayout texts = (LinearLayout) child;
                        if (texts.getChildCount() > 0 && texts.getChildAt(0) instanceof TextView) {
                            TextView title = (TextView) texts.getChildAt(0);
                            title.setTextSize(14.5f);
                            title.setMaxLines(2);
                            title.setEllipsize(TextUtils.TruncateAt.END);
                        }
                        if (texts.getChildCount() > 1 && texts.getChildAt(1) instanceof TextView) {
                            TextView desc = (TextView) texts.getChildAt(1);
                            desc.setTextSize(12.5f);
                            desc.setMaxLines(2);
                            desc.setEllipsize(TextUtils.TruncateAt.END);
                        }
                    }
                }
            }
        }
    }
}
