package com.godot.game;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executors;

public final class TabletCrashDiagnosticsHelper {
    public static final class CrashReport {
        public final List<String> errorLines;
        public final List<ExtraSettingsRepository.ModEntry> suspectedMods;

        public CrashReport(List<String> errorLines, List<ExtraSettingsRepository.ModEntry> suspectedMods) {
            this.errorLines = errorLines != null ? errorLines : new ArrayList<String>();
            this.suspectedMods = suspectedMods != null ? suspectedMods : new ArrayList<ExtraSettingsRepository.ModEntry>();
        }
    }

    private static final String SAFE_MODE_BACKUP_PREFIX = "安全模式前备份";
    private static volatile boolean launchWarningChecked = false;

    private TabletCrashDiagnosticsHelper() {
    }

    public static void attachToGamePage(final Context context, final ExtraSettingsActions actions, LinearLayout content) {
        if (context == null || actions == null || content == null) {
            return;
        }
        MaterialCardView card = ExtraSettingsUi.clickableCard(context);
        card.setRadius(ExtraSettingsUi.dp(context, 14));
        LinearLayout inner = ExtraSettingsUi.cardContent(context, card);
        LinearLayout row = ExtraSettingsUi.horizontal(context);
        row.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout textCol = ExtraSettingsUi.vertical(context);
        TextView title = ExtraSettingsUi.text(
            context,
            TabletUiHelper.tr(context, "运行异常诊断 & 安全模式启动", "執行異常診斷 & 安全模式啟動", "Crash Diagnostics & Safe Mode"),
            14.5f,
            ExtraSettingsUi.COLOR_ON_SURFACE,
            Typeface.BOLD
        );
        textCol.addView(title);
        textCol.addView(ExtraSettingsUi.caption(
            context,
            TabletUiHelper.tr(
                context,
                "扫描最近日志中的报错与疑似冲突 MOD，并支持备份当前配置后以安全模式启动。",
                "掃描最近日誌中的報錯與疑似衝突 MOD，並支援備份目前配置後以安全模式啟動。",
                "Scan recent logs for errors & suspected mods, or launch in safe mode with profile backup."
            )
        ));
        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView actionLabel = ExtraSettingsUi.text(
            context,
            TabletUiHelper.tr(context, "立即检查", "立即檢查", "Diagnose"),
            13f,
            ExtraSettingsUi.COLOR_PRIMARY,
            Typeface.BOLD
        );
        row.addView(actionLabel);
        inner.addView(row);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                runAndShowDiagnosticsDialog(context, actions, null);
            }
        });
        ExtraSettingsUi.addCardSpacing(content, card);

        if (!launchWarningChecked) {
            launchWarningChecked = true;
            String warning = StartupHealthTracker.consumePendingLaunchWarning(context);
            if (!TextUtils.isEmpty(warning)) {
                runAndShowDiagnosticsDialog(context, actions, warning);
            }
        }
    }

    public static CrashReport analyzeLogs(List<String> lines, List<ExtraSettingsRepository.ModEntry> installedMods) {
        List<String> errorLines = new ArrayList<>();
        Map<String, Integer> hitScores = new LinkedHashMap<>();
        Map<String, ExtraSettingsRepository.ModEntry> modByKey = new LinkedHashMap<>();

        if (installedMods != null) {
            for (ExtraSettingsRepository.ModEntry e : installedMods) {
                if (e != null && !TextUtils.isEmpty(e.modId)) {
                    String k = e.modId.trim().toLowerCase(Locale.ROOT);
                    modByKey.put(k, e);
                }
            }
        }

        if (lines != null) {
            for (String raw : lines) {
                if (raw == null) continue;
                String line = raw.trim();
                if (line.isEmpty()) continue;
                String lower = line.toLowerCase(Locale.ROOT);
                boolean isErr = lower.contains("exception")
                    || lower.contains("fatal")
                    || lower.contains("nullreference")
                    || lower.contains("error:")
                    || lower.contains("script error")
                    || lower.contains("shader compilation")
                    || lower.contains("segmentation fault");
                if (isErr && errorLines.size() < 4 && !errorLines.contains(line)) {
                    errorLines.add(line.length() > 180 ? line.substring(0, 180) + "..." : line);
                }
                int weight = isErr ? 4 : (lower.contains("mods/") || lower.contains("mod_") ? 2 : 0);
                if (weight > 0) {
                    for (Map.Entry<String, ExtraSettingsRepository.ModEntry> me : modByKey.entrySet()) {
                        String idKey = me.getKey();
                        if (idKey.length() >= 3 && lower.contains(idKey)) {
                            hitScores.put(idKey, hitScores.getOrDefault(idKey, 0) + weight);
                        }
                    }
                }
            }
        }

        List<Map.Entry<String, Integer>> sorted = new ArrayList<>(hitScores.entrySet());
        sorted.sort(new java.util.Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                return Integer.compare(b.getValue(), a.getValue());
            }
        });
        List<ExtraSettingsRepository.ModEntry> suspects = new ArrayList<>();
        for (int i = 0; i < sorted.size() && i < 5; i++) {
            suspects.add(modByKey.get(sorted.get(i).getKey()));
        }
        return new CrashReport(errorLines, suspects);
    }

    private static void runAndShowDiagnosticsDialog(
        final Context ctx,
        final ExtraSettingsActions actions,
        final String launchWarning
    ) {
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(new Runnable() {
            @Override
            public void run() {
                final ExtraSettingsRepository repo = new ExtraSettingsRepository(ctx);
                List<File> logFiles = RuntimeLogFiles.latest(ctx);
                List<String> tailLines = readRecentLines(logFiles, 450);
                List<ExtraSettingsRepository.ModEntry> installed = new ArrayList<>();
                try {
                    List<ExtraSettingsRepository.ModEntry> tmp = repo.listInstalledModManifests();
                    if (tmp != null) installed = tmp;
                } catch (Exception ignored) {
                }
                final CrashReport report = analyzeLogs(tailLines, installed);
                final String backupId = findLatestSafeBackupProfileId(repo);

                mainHandler.post(new Runnable() {
                    @Override
                    public void run() {
                        showDiagnosticsDialog(ctx, actions, repo, launchWarning, report, backupId);
                    }
                });
            }
        });
    }

    private static void showDiagnosticsDialog(
        final Context ctx,
        final ExtraSettingsActions actions,
        final ExtraSettingsRepository repo,
        String launchWarning,
        CrashReport report,
        final String backupProfileId
    ) {
        StringBuilder msg = new StringBuilder();
        if (!TextUtils.isEmpty(launchWarning)) {
            msg.append("⚠️ ").append(launchWarning.trim()).append("\n\n");
        }
        if (report.suspectedMods.isEmpty()) {
            msg.append(TabletUiHelper.tr(ctx, "🔍 疑似相关 MOD：日志中未点名具体 MOD ID。", "🔍 疑似相關 MOD：日誌中未點名具體 MOD ID。", "🔍 Suspected Mods: None explicitly named in logs.\n"));
        } else {
            msg.append(TabletUiHelper.tr(ctx, "🔍 日志中高频出现的疑似 MOD：\n", "🔍 日誌中高頻出現的疑似 MOD：\n", "🔍 Suspected Mods from logs:\n"));
            for (ExtraSettingsRepository.ModEntry e : report.suspectedMods) {
                String name = !TextUtils.isEmpty(e.displayName) ? e.displayName : e.modId;
                msg.append("• ").append(name).append(" (").append(e.modId).append(")\n");
            }
        }
        msg.append("\n");
        if (report.errorLines.isEmpty()) {
            msg.append(TabletUiHelper.tr(ctx, "📄 最近运行日志未发现明显 Exception / Fatal 关键词。", "📄 最近執行日誌未發現明顯異常關鍵字。", "📄 No explicit Exception/Fatal lines in latest logs."));
        } else {
            msg.append(TabletUiHelper.tr(ctx, "📄 关键报错摘录：\n", "📄 關鍵報錯摘錄：\n", "📄 Recent error excerpts:\n"));
            for (String err : report.errorLines) {
                msg.append("› ").append(err).append("\n");
            }
        }

        AlertDialog.Builder b = new MaterialAlertDialogBuilder(ctx)
            .setTitle(TabletUiHelper.tr(ctx, "启动诊断与安全模式", "啟動診斷與安全模式", "Crash Diagnostics & Safe Mode"))
            .setMessage(msg.toString().trim())
            .setNegativeButton(android.R.string.ok, null)
            .setPositiveButton(TabletUiHelper.tr(ctx, "安全模式启动（仅留前置库）", "安全模式啟動（僅留前置庫）", "Safe Mode Launch"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    launchInSafeMode(ctx, actions, repo);
                }
            });
        if (!TextUtils.isEmpty(backupProfileId)) {
            b.setNeutralButton(TabletUiHelper.tr(ctx, "恢复安全模式前备份", "還原安全模式前備份", "Restore Pre-Safe Backup"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    actions.runAsyncOperation(
                        TabletUiHelper.tr(ctx, "正在恢复安全模式前的 MOD 方案...", "正在還原安全模式前的 MOD 方案...", "Restoring backup profile..."),
                        new ExtraSettingsRepository.ThrowingSupplier<String>() {
                            @Override
                            public String run() throws Exception {
                                repo.applyModProfile(backupProfileId);
                                return TabletUiHelper.tr(ctx, "已恢复进入安全模式前的 MOD 启用配置", "已還原進入安全模式前的 MOD 啟用配置", "Restored pre-safe-mode mod profile");
                            }
                        }
                    );
                }
            });
        }
        b.show();
    }

    private static void launchInSafeMode(final Context ctx, final ExtraSettingsActions actions, final ExtraSettingsRepository repo) {
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    repo.createModProfileFromCurrent(SAFE_MODE_BACKUP_PREFIX);
                    List<ExtraSettingsRepository.ModEntry> allMods = repo.listInstalledModManifests();
                    List<ExtraSettingsRepository.ModEntry> disableTargets = new ArrayList<>();
                    if (allMods != null) {
                        for (ExtraSettingsRepository.ModEntry e : allMods) {
                            if (e == null) continue;
                            boolean keep = "core".equalsIgnoreCase(e.category) || "library".equalsIgnoreCase(e.category);
                            if (!keep) {
                                disableTargets.add(e);
                            }
                        }
                    }
                    repo.setModsEnabled(disableTargets, false);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            actions.showMessage(TabletUiHelper.tr(
                                ctx,
                                "已保存“安全模式前备份”方案并禁用内容 MOD，正在启动游戏...",
                                "已儲存備份方案並停用內容 MOD，正在啟動遊戲...",
                                "Saved backup profile & disabled content mods. Launching..."
                            ));
                            actions.launchGame();
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            actions.showError(e);
                        }
                    });
                }
            }
        });
    }

    private static String findLatestSafeBackupProfileId(ExtraSettingsRepository repo) {
        try {
            ExtraSettingsRepository.ModProfileState state = repo.loadModProfileState();
            if (state != null && state.profiles != null) {
                for (int i = state.profiles.size() - 1; i >= 0; i--) {
                    ExtraSettingsRepository.ModProfile p = state.profiles.get(i);
                    if (p != null && p.name != null && p.name.startsWith(SAFE_MODE_BACKUP_PREFIX)) {
                        return p.id;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static List<String> readRecentLines(List<File> files, int maxLines) {
        List<String> collected = new ArrayList<>();
        if (files == null || files.isEmpty()) {
            return collected;
        }
        int perFileCap = Math.max(120, maxLines / Math.max(1, Math.min(files.size(), 3)));
        for (int fIdx = 0; fIdx < files.size() && fIdx < 3; fIdx++) {
            File f = files.get(fIdx);
            if (f == null || !f.isFile() || f.length() <= 0) continue;
            List<String> ring = new ArrayList<>();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    ring.add(line);
                    if (ring.size() > perFileCap) {
                        ring.remove(0);
                    }
                }
                collected.addAll(ring);
            } catch (Exception ignored) {
            }
        }
        return collected;
    }
}
