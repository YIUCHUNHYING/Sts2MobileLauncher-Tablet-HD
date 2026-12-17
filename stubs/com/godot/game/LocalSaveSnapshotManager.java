package com.godot.game;

import android.content.Context;
import java.util.List;

public final class LocalSaveSnapshotManager {
    public static final class Snapshot {
        public String id;
        public String reason;
        public long createdAtMs;
        public long sizeBytes;
        public int fileCount;
        public String profileId;
        public String accountRoot;
    }

    public LocalSaveSnapshotManager(Context context) {}
    public Snapshot createManualSnapshot() throws Exception { return null; }
    public List<Snapshot> listSnapshots() { return null; }
}
