package com.google.android.material.button;

import android.content.Context;
import android.widget.LinearLayout;

public class MaterialButtonToggleGroup extends LinearLayout {
    public interface OnButtonCheckedListener {
        void onButtonChecked(MaterialButtonToggleGroup group, int checkedId, boolean isChecked);
    }
    public MaterialButtonToggleGroup(Context context) { super(context); }
    public void setSingleSelection(boolean singleSelection) {}
    public void setSelectionRequired(boolean selectionRequired) {}
    public void check(int id) {}
    public void addOnButtonCheckedListener(OnButtonCheckedListener listener) {}
}
