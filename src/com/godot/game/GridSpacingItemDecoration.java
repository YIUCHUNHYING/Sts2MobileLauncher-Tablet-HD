package com.godot.game;

import android.graphics.Rect;
import android.view.View;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class GridSpacingItemDecoration extends RecyclerView.ItemDecoration {
    private final int spacing;

    public GridSpacingItemDecoration(int spacing) {
        this.spacing = spacing;
    }

    @Override
    public void getItemOffsets(Rect outRect, View view, RecyclerView parent, RecyclerView.State state) {
        int position = parent.getChildAdapterPosition(view);
        if (position < 0) {
            return;
        }
        RecyclerView.LayoutManager lm = parent.getLayoutManager();
        if (lm instanceof GridLayoutManager) {
            GridLayoutManager glm = (GridLayoutManager) lm;
            int spanCount = Math.max(1, glm.getSpanCount());
            GridLayoutManager.SpanSizeLookup ssl = glm.getSpanSizeLookup();
            int spanSize = 1;
            int spanIndex;
            if (ssl != null) {
                spanSize = ssl.getSpanSize(position);
                spanIndex = ssl.getSpanIndex(position, spanCount);
            } else {
                spanIndex = position % spanCount;
            }
            if (spanSize >= spanCount) {
                outRect.left = 0;
                outRect.right = 0;
            } else {
                outRect.left = spanIndex * spacing / spanCount;
                outRect.right = spacing - (spanIndex + 1) * spacing / spanCount;
            }
            outRect.top = 0;
            outRect.bottom = spacing;
            return;
        }
        outRect.left = 0;
        outRect.right = 0;
        outRect.top = 0;
        outRect.bottom = spacing;
    }
}
