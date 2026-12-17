package com.godot.game;

import java.util.List;
import okhttp3.OkHttpClient;

public final class SteamWorkshopCatalog {
    public static final class Item {
        public String getPublishedFileId() { return ""; }
        public long getCreatorSteamId() { return 0L; }
        public String getAuthorName() { return ""; }
    }

    public static final class Detail {
        public Item getItem() { return null; }
        public List<String> getScreenshotUrls() { return null; }
    }

    public OkHttpClient tabletHttpClient() {
        return null;
    }
}
