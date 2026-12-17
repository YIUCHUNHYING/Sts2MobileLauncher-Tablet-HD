package com.google.android.material.bottomsheet;

import android.content.Context;
import android.widget.FrameLayout;
import androidx.appcompat.app.AppCompatDialog;

public class BottomSheetDialog extends AppCompatDialog {
    public BottomSheetDialog(Context context) { super(context); }
    public BottomSheetBehavior<FrameLayout> getBehavior() { return null; }
}
