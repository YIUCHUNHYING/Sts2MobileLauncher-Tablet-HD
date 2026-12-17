package com.godot.game;

import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.text.InputType;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class TabletSnapshotHelper {
    private static final String PREFS = "tablet_snapshot_meta";
    private static final String KEY_NOTE_PREFIX = "note_";
    private static final String KEY_PINNED_SET = "pinned_ids";

    private TabletSnapshotHelper() {
    }

    public static void promptCreateManualSnapshot(final Context ctx, final ExtraSettingsActions actions) {
        if (ctx == null || actions == null) {
            return;
        }
        LinearLayout container = ExtraSettingsUi.vertical(ctx);
        container.setPadding(ExtraSettingsUi.dp(ctx, 20), ExtraSettingsUi.dp(ctx, 10), ExtraSettingsUi.dp(ctx, 20), 0);

        TextView hint = ExtraSettingsUi.body(
            ctx,
            TabletUiHelper.tr(
                ctx,
                "可为本次手动快照添加简短备注（例如“A20 碎心前”），勾选锁定可防止被后续自动快照清理。",
                "可為本次手動快照加入簡短備註（例如「A20 碎心前」），勾選鎖定可防止被後續自動快照清理。",
                "Add an optional note and optionally pin this snapshot to protect it from auto-pruning."
            )
        );
        container.addView(hint);

        final EditText noteInput = new EditText(ctx);
        noteInput.setSingleLine(true);
        noteInput.setInputType(InputType.TYPE_CLASS_TEXT);
        noteInput.setTextColor(ExtraSettingsUi.COLOR_ON_SURFACE);
        noteInput.setHintTextColor(ExtraSettingsUi.COLOR_MUTED);
        noteInput.setHint(TabletUiHelper.tr(ctx, "备注名称（可留空）", "備註名稱（可留空）", "Snapshot note (optional)"));
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.topMargin = ExtraSettingsUi.dp(ctx, 8);
        container.addView(noteInput, inLp);

        final CheckBox pinCb = new CheckBox(ctx);
        pinCb.setText(TabletUiHelper.tr(ctx, "📌 锁定快照（不被自动轮转清理）", "📌 鎖定快照（不被自動輪轉清理）", "📌 Pin snapshot (skip auto-prune)"));
        pinCb.setTextColor(ExtraSettingsUi.COLOR_ON_SURFACE);
        pinCb.setChecked(true);
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cbLp.topMargin = ExtraSettingsUi.dp(ctx, 6);
        container.addView(pinCb, cbLp);

        new MaterialAlertDialogBuilder(ctx)
            .setTitle(TabletUiHelper.tr(ctx, "创建本地存档快照", "建立本機存檔快照", "Create Save Snapshot"))
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(TabletUiHelper.tr(ctx, "立即创建", "立即建立", "Create"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    final String note = noteInput.getText() != null ? noteInput.getText().toString().trim() : "";
                    final boolean pin = pinCb.isChecked();
                    actions.runAsyncOperation(
                        TabletUiHelper.tr(ctx, "正在创建本地存档快照...", "正在建立本機存檔快照...", "Creating local save snapshot..."),
                        new ExtraSettingsRepository.ThrowingSupplier<String>() {
                            @Override
                            public String run() throws Exception {
                                LocalSaveSnapshotManager mgr = new LocalSaveSnapshotManager(ctx);
                                LocalSaveSnapshotManager.Snapshot snap = mgr.createManualSnapshot();
                                if (snap != null && !TextUtils.isEmpty(snap.id)) {
                                    if (!note.isEmpty()) {
                                        setNote(ctx, snap.id, note);
                                    }
                                    if (pin) {
                                        setPinned(ctx, snap.id, true);
                                    }
                                }
                                return TabletUiHelper.tr(ctx, "已创建快照", "已建立快照", "Snapshot created")
                                    + (!note.isEmpty() ? "：" + note : "");
                            }
                        }
                    );
                }
            })
            .show();
    }

    public static String decorateSnapshotDisplay(Context ctx, LocalSaveSnapshotManager.Snapshot snap, String baseLabel) {
        if (ctx == null || snap == null || TextUtils.isEmpty(snap.id)) {
            return baseLabel;
        }
        StringBuilder sb = new StringBuilder();
        if (isPinned(ctx, snap.id)) {
            sb.append("📌 ");
        }
        String note = getNote(ctx, snap.id);
        if (!note.isEmpty()) {
            sb.append("[").append(note).append("] · ");
        }
        sb.append(baseLabel != null ? baseLabel : "");
        return sb.toString();
    }

    public static void addPinButtonToRestoreDialog(
        AlertDialog.Builder builder,
        final Context ctx,
        final ExtraSettingsActions actions,
        final List<LocalSaveSnapshotManager.Snapshot> snapshots
    ) {
        if (builder == null || ctx == null || snapshots == null || snapshots.isEmpty()) {
            return;
        }
        builder.setNeutralButton(
            TabletUiHelper.tr(ctx, "📌 锁定/备注管理", "📌 鎖定/備註管理", "📌 Pin / Notes"),
            new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    showPinManagerDialog(ctx, actions, snapshots);
                }
            }
        );
    }

    private static void showPinManagerDialog(
        final Context ctx,
        final ExtraSettingsActions actions,
        final List<LocalSaveSnapshotManager.Snapshot> snapshots
    ) {
        LinearLayout root = ExtraSettingsUi.vertical(ctx);
        root.setPadding(ExtraSettingsUi.dp(ctx, 20), ExtraSettingsUi.dp(ctx, 10), ExtraSettingsUi.dp(ctx, 20), 0);

        TextView hint = ExtraSettingsUi.caption(
            ctx,
            TabletUiHelper.tr(ctx, "勾选要锁定的快照，自动清理时会跳过所有已锁定条目：", "勾選要鎖定的快照，自動清理時會跳過已鎖定項目：", "Checked snapshots will never be removed by auto-pruning:")
        );
        root.addView(hint);

        ScrollView scroll = new ScrollView(ctx);
        LinearLayout list = ExtraSettingsUi.vertical(ctx);
        scroll.addView(list);
        final boolean[] pinnedFlags = new boolean[snapshots.size()];
        for (int i = 0; i < snapshots.size(); i++) {
            final int idx = i;
            final LocalSaveSnapshotManager.Snapshot s = snapshots.get(i);
            pinnedFlags[i] = isPinned(ctx, s.id);
            CheckBox cb = new CheckBox(ctx);
            String note = getNote(ctx, s.id);
            cb.setText((!note.isEmpty() ? "[" + note + "] " : "") + s.id);
            cb.setTextColor(ExtraSettingsUi.COLOR_ON_SURFACE);
            cb.setChecked(pinnedFlags[i]);
            cb.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    pinnedFlags[idx] = ((CheckBox) v).isChecked();
                }
            });
            list.addView(cb);
        }
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ExtraSettingsUi.dp(ctx, 260));
        scLp.topMargin = ExtraSettingsUi.dp(ctx, 8);
        root.addView(scroll, scLp);

        new MaterialAlertDialogBuilder(ctx)
            .setTitle(TabletUiHelper.tr(ctx, "锁定重要存档快照", "鎖定重要存檔快照", "Manage Pinned Snapshots"))
            .setView(root)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    for (int i = 0; i < snapshots.size(); i++) {
                        setPinned(ctx, snapshots.get(i).id, pinnedFlags[i]);
                    }
                    if (actions != null) {
                        actions.refreshCurrentScreen();
                    }
                }
            })
            .show();
    }

    // --- Prune helper keeping pinned snapshots safe ---

    public static List<String> selectPruneFileIds(List<LocalSaveSnapshotManager.Snapshot> snapshots, int retentionLimit, Set<String> pinnedIds) {
        List<String> toDelete = new ArrayList<>();
        if (snapshots == null || retentionLimit < 0) {
            return toDelete;
        }
        int unpinnedSeen = 0;
        for (LocalSaveSnapshotManager.Snapshot s : snapshots) {
            if (s == null || s.id == null || s.id.isEmpty()) continue;
            if (pinnedIds != null && pinnedIds.contains(s.id)) {
                continue;
            }
            unpinnedSeen++;
            if (unpinnedSeen > retentionLimit) {
                toDelete.add(s.id);
            }
        }
        return toDelete;
    }

    public static void pruneUnpinnedSnapshots(Context ctx, File snapshotRootDir, List<LocalSaveSnapshotManager.Snapshot> snapshots, int retentionLimit) {
        if (snapshotRootDir == null || snapshots == null) {
            return;
        }
        Set<String> pinned = getPinnedSet(ctx);
        List<String> victims = selectPruneFileIds(snapshots, retentionLimit, pinned);
        for (String id : victims) {
            File f = new File(snapshotRootDir, id);
            if (f.isFile()) {
                f.delete();
            }
        }
    }

    public static void setNote(Context ctx, String id, String note) {
        if (ctx == null || TextUtils.isEmpty(id)) return;
        SharedPreferences prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (note == null || note.trim().isEmpty()) {
            prefs.edit().remove(KEY_NOTE_PREFIX + id).apply();
        } else {
            prefs.edit().putString(KEY_NOTE_PREFIX + id, note.trim()).apply();
        }
    }

    public static String getNote(Context ctx, String id) {
        if (ctx == null || TextUtils.isEmpty(id)) return "";
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_NOTE_PREFIX + id, "");
    }

    public static boolean isPinned(Context ctx, String id) {
        return ctx != null && !TextUtils.isEmpty(id) && getPinnedSet(ctx).contains(id);
    }

    public static void setPinned(Context ctx, String id, boolean pinned) {
        if (ctx == null || TextUtils.isEmpty(id)) return;
        Set<String> set = new LinkedHashSet<>(getPinnedSet(ctx));
        if (pinned) {
            set.add(id);
        } else {
            set.remove(id);
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY_PINNED_SET, set).apply();
    }

    private static Set<String> getPinnedSet(Context ctx) {
        if (ctx == null) return new LinkedHashSet<>();
        Set<String> stored = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(KEY_PINNED_SET, null);
        return stored != null ? new LinkedHashSet<>(stored) : new LinkedHashSet<String>();
    }
}
