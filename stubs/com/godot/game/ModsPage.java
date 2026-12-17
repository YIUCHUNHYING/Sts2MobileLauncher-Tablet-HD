package com.godot.game;

import android.content.Context;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public final class ModsPage {
    public ModsListAdapter adapter;
    public Context context;
    public ExtraSettingsRepository repository;
    public ExtraSettingsActions actions;

    public void tabletReloadMods() {}
    public void tabletShowMessage(String message) {}

    public static final class ModsListAdapter extends RecyclerView.Adapter<Object> {
    }

    public static class ModSpanSizeLookup extends GridLayoutManager.SpanSizeLookup {
        public ModSpanSizeLookup(ModsPage page, int spanCount) {}
        @Override public int getSpanSize(int position) { return 1; }
    }
}
