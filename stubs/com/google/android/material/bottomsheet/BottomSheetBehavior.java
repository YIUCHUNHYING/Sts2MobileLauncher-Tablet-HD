package com.google.android.material.bottomsheet;

import android.view.View;
import androidx.coordinatorlayout.widget.CoordinatorLayout;

public class BottomSheetBehavior<V extends View> extends CoordinatorLayout.Behavior<V> {
    public static final int STATE_EXPANDED = 3;
    public void setState(int state) {}
    public void setDraggable(boolean draggable) {}
}
