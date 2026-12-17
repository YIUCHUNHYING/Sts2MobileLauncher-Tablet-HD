package com.godot.game;

import android.app.Activity;
import android.widget.FrameLayout;
import android.widget.ImageView;

public class SteamWorkshopActivity extends Activity {
    public static final class WorkshopImageLoader {
        void load(String url, ImageView target) {}
    }

    public SteamWorkshopCatalog catalog;
    public WorkshopImageLoader imageLoader;
    public FrameLayout screenHost;
    public String currentQuery;
    public boolean showingSubscriptions;
    public SteamWorkshopCatalog.Item pendingDetail;
    public SteamWorkshopCatalog.Detail lastDetailResult;
    public volatile int detailGeneration;
    public volatile boolean destroyed;

    public void tabletOpenWorkshopUrl(String url) {}
    public void tabletRunBg(String name, Runnable task) {}
    public void tabletOpenItemById(String fileId) {}
    public void tabletEnqueueDownloadById(String fileId) {}
    public void tabletRequestFirstPage(String query, boolean subscriptions) {}
    public void tabletShowToast(String message) {}
}
