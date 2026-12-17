package androidx.recyclerview.widget;

import android.content.Context;

public class GridLayoutManager extends LinearLayoutManager {
    public GridLayoutManager(Context context, int spanCount) { super(context); }
    public int getSpanCount() { return 1; }
    public void setSpanCount(int spanCount) {}
    public SpanSizeLookup getSpanSizeLookup() { return null; }
    public void setSpanSizeLookup(SpanSizeLookup lookup) {}

    public static abstract class SpanSizeLookup {
        public abstract int getSpanSize(int position);
        public int getSpanIndex(int position, int spanCount) { return 0; }
    }
}
