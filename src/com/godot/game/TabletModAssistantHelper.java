package com.godot.game;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Base64;
import android.view.Menu;
import android.view.MenuItem;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AlertDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;

public final class TabletModAssistantHelper {
    public static final int MENU_SHARE_PROFILE = 0xbbb;
    public static final int MENU_IMPORT_PROFILE = 0xbbc;
    public static final int MENU_BISECT_WIZARD = 0xbbe;

    private static final String SHARE_PREFIX = "STS2MODS:";
    private static final String BISECT_PREFS = "tablet_mod_bisect";
    private static final String KEY_ACTIVE = "active";
    private static final String KEY_ORIG_IDS = "orig_ids";
    private static final String KEY_SUSPECT_IDS = "suspect_ids";
    private static final String KEY_STEP = "step";

    public static final class ModRef {
        public final String modId;
        public final String name;

        public ModRef(String modId, String name) {
            this.modId = modId != null ? modId : "";
            this.name = name != null ? name : "";
        }
    }

    public static final class SharePayload {
        public final String profileName;
        public final List<ModRef> mods;

        public SharePayload(String profileName, List<ModRef> mods) {
            this.profileName = profileName != null ? profileName : "";
            this.mods = mods != null ? mods : new ArrayList<ModRef>();
        }
    }

    public static final class ShareDiff {
        public final List<ExtraSettingsRepository.ModEntry> matched;
        public final List<ModRef> missing;

        public ShareDiff(List<ExtraSettingsRepository.ModEntry> matched, List<ModRef> missing) {
            this.matched = matched;
            this.missing = missing;
        }
    }

    private TabletModAssistantHelper() {
    }

    public static void augmentProfilesMenu(ModsPage page, Menu menu) {
        if (page == null || page.context == null || menu == null) {
            return;
        }
        Context ctx = page.context;
        MenuItem shareItem = menu.add(0, MENU_SHARE_PROFILE, 900,
            TabletUiHelper.tr(ctx, "分享当前方案（复制口令）", "分享目前方案（複製口令）", "Share Profile (Copy Code)"));
        MaterialSymbols.applyMenuIcon(ctx, shareItem, R.drawable.ic_layers_24, ExtraSettingsUi.COLOR_PRIMARY, 24);

        MenuItem importItem = menu.add(0, MENU_IMPORT_PROFILE, 910,
            TabletUiHelper.tr(ctx, "导入 / 比对分享口令", "匯入 / 比對分享口令", "Import Share Code"));
        MaterialSymbols.applyMenuIcon(ctx, importItem, R.drawable.ic_add_circle_24, ExtraSettingsUi.COLOR_PRIMARY, 24);

        boolean bisectOn = isBisectActive(ctx);
        String bisectLabel = bisectOn
            ? TabletUiHelper.tr(ctx, "冲突排障进行中（查看进度）", "衝突排障進行中（檢視進度）", "Mod Bisect Active (Resume)")
            : TabletUiHelper.tr(ctx, "冲突二分法排障助手", "衝突二分法排障助手", "Mod Conflict Bisect");
        MenuItem bisectItem = menu.add(0, MENU_BISECT_WIZARD, 920, bisectLabel);
        MaterialSymbols.applyMenuIcon(
            ctx,
            bisectItem,
            R.drawable.ic_bolt_24,
            bisectOn ? ExtraSettingsUi.COLOR_WARNING : ExtraSettingsUi.COLOR_ON_SURFACE_VARIANT,
            24
        );
    }

    public static boolean handleProfilesMenuItem(ModsPage page, int itemId) {
        if (page == null || page.context == null) {
            return false;
        }
        if (itemId == MENU_SHARE_PROFILE) {
            showShareCurrentProfile(page);
            return true;
        }
        if (itemId == MENU_IMPORT_PROFILE) {
            showImportShareCodeDialog(page);
            return true;
        }
        if (itemId == MENU_BISECT_WIZARD) {
            showBisectWizardDialog(page);
            return true;
        }
        return false;
    }

    // --- O-3: Clean modal full description in multi-column landscape grid ---

    public static void showModDescriptionDialog(Context ctx, ExtraSettingsRepository.ModEntry entry) {
        if (ctx == null || entry == null) {
            return;
        }
        String title = !TextUtils.isEmpty(entry.displayName) ? entry.displayName : entry.modId;
        String cleanedDesc = TabletUiHelper.formatWorkshopDetailDescription(entry.description);
        if (cleanedDesc.isEmpty()) {
            cleanedDesc = TabletUiHelper.tr(ctx, "没有提供描述。", "沒有提供描述。", "No description provided.");
        }

        LinearLayout body = ExtraSettingsUi.vertical(ctx);
        body.setPadding(ExtraSettingsUi.dp(ctx, 20), ExtraSettingsUi.dp(ctx, 8), ExtraSettingsUi.dp(ctx, 20), 0);

        StringBuilder meta = new StringBuilder();
        if (!TextUtils.isEmpty(entry.authors)) {
            meta.append(TabletUiHelper.tr(ctx, "作者：", "作者：", "Authors: ")).append(entry.authors.trim());
        }
        if (!TextUtils.isEmpty(entry.version)) {
            if (meta.length() > 0) meta.append(" · ");
            meta.append("v").append(entry.version.trim());
        }
        if (!TextUtils.isEmpty(entry.modId)) {
            if (meta.length() > 0) meta.append("\n");
            meta.append("ID: ").append(entry.modId.trim());
        }
        if (meta.length() > 0) {
            TextView metaView = ExtraSettingsUi.caption(ctx, meta.toString());
            body.addView(metaView);
        }

        ScrollView scroll = new ScrollView(ctx);
        TextView descView = ExtraSettingsUi.body(ctx, cleanedDesc);
        descView.setTextColor(ExtraSettingsUi.COLOR_ON_SURFACE);
        scroll.addView(descView);
        LinearLayout.LayoutParams scLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        scLp.topMargin = ExtraSettingsUi.dp(ctx, 10);
        body.addView(scroll, scLp);

        new MaterialAlertDialogBuilder(ctx)
            .setTitle(title)
            .setView(body)
            .setPositiveButton(android.R.string.ok, null)
            .show();
    }

    // --- Share Code Encoding / Decoding / Diff ---

    public static String encodeShareCode(String profileName, List<ExtraSettingsRepository.ModEntry> enabledMods) {
        try {
            JSONObject root = new JSONObject();
            root.put("v", 1);
            root.put("n", profileName != null ? profileName : "Shared Profile");
            JSONArray arr = new JSONArray();
            if (enabledMods != null) {
                for (ExtraSettingsRepository.ModEntry e : enabledMods) {
                    if (e == null || e.modId == null || e.modId.trim().isEmpty()) {
                        continue;
                    }
                    JSONObject o = new JSONObject();
                    o.put("id", e.modId.trim());
                    o.put("name", e.displayName != null ? e.displayName.trim() : e.modId.trim());
                    arr.put(o);
                }
            }
            root.put("mods", arr);
            byte[] bytes = root.toString().getBytes(StandardCharsets.UTF_8);
            return SHARE_PREFIX + Base64.encodeToString(bytes, Base64.NO_WRAP);
        } catch (Exception e) {
            return "";
        }
    }

    public static SharePayload decodeShareCode(String rawInput) {
        if (rawInput == null) {
            return null;
        }
        String trimmed = rawInput.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String jsonStr = null;
        int idx = trimmed.indexOf(SHARE_PREFIX);
        if (idx >= 0) {
            StringBuilder token = new StringBuilder();
            for (int i = idx + SHARE_PREFIX.length(); i < trimmed.length(); i++) {
                char c = trimmed.charAt(i);
                if (Character.isWhitespace(c)) {
                    break;
                }
                token.append(c);
            }
            try {
                byte[] decoded = Base64.decode(token.toString(), Base64.DEFAULT);
                jsonStr = new String(decoded, StandardCharsets.UTF_8);
            } catch (Exception ignored) {
                return null;
            }
        } else if (trimmed.startsWith("{")) {
            jsonStr = trimmed;
        }
        if (jsonStr == null || jsonStr.isEmpty()) {
            return null;
        }
        try {
            JSONObject obj = new JSONObject(jsonStr);
            String name = obj.optString("n", "").trim();
            JSONArray arr = obj.optJSONArray("mods");
            if (arr == null) {
                return null;
            }
            List<ModRef> refs = new ArrayList<>();
            Set<String> seen = new LinkedHashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) {
                    continue;
                }
                String id = item.optString("id", "").trim();
                String modName = item.optString("name", id).trim();
                if (!id.isEmpty() && seen.add(id.toLowerCase(Locale.ROOT))) {
                    refs.add(new ModRef(id, modName.isEmpty() ? id : modName));
                }
            }
            return new SharePayload(name, refs);
        } catch (Exception e) {
            return null;
        }
    }

    public static ShareDiff diffSharePayload(SharePayload payload, List<ExtraSettingsRepository.ModEntry> installed) {
        Map<String, ExtraSettingsRepository.ModEntry> byId = new LinkedHashMap<>();
        if (installed != null) {
            for (ExtraSettingsRepository.ModEntry e : installed) {
                if (e != null && e.modId != null && !e.modId.trim().isEmpty()) {
                    byId.put(e.modId.trim().toLowerCase(Locale.ROOT), e);
                }
            }
        }
        List<ExtraSettingsRepository.ModEntry> matched = new ArrayList<>();
        List<ModRef> missing = new ArrayList<>();
        if (payload != null && payload.mods != null) {
            for (ModRef ref : payload.mods) {
                ExtraSettingsRepository.ModEntry hit = byId.get(ref.modId.toLowerCase(Locale.ROOT));
                if (hit != null) {
                    matched.add(hit);
                } else {
                    missing.add(ref);
                }
            }
        }
        return new ShareDiff(matched, missing);
    }

    private static void showShareCurrentProfile(final ModsPage page) {
        final Context ctx = page.context;
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject settings = page.repository.loadSettingsJson();
                    List<ExtraSettingsRepository.ModEntry> allMods = page.repository.listInstalledModManifests();
                    ExtraSettingsRepository.ModProfileState pState = page.repository.loadModProfileState();
                    String activeName = TabletUiHelper.tr(ctx, "分享方案", "分享方案", "Shared Profile");
                    if (pState != null && pState.profiles != null) {
                        for (ExtraSettingsRepository.ModProfile p : pState.profiles) {
                            if (p != null && pState.activeProfileId != null && pState.activeProfileId.equals(p.id) && !TextUtils.isEmpty(p.name)) {
                                activeName = p.name;
                                break;
                            }
                        }
                    }
                    final List<ExtraSettingsRepository.ModEntry> enabled = new ArrayList<>();
                    if (allMods != null) {
                        for (ExtraSettingsRepository.ModEntry e : allMods) {
                            if (e != null && !page.repository.isModDisabled(settings, e)) {
                                enabled.add(e);
                            }
                        }
                    }
                    final String code = encodeShareCode(activeName, enabled);
                    final String finalActiveName = activeName;
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (enabled.isEmpty() || code.isEmpty()) {
                                page.tabletShowMessage(TabletUiHelper.tr(ctx, "当前没有已启用的 MOD 可分享。", "目前沒有已啟用的 MOD 可分享。", "No enabled mods to share."));
                                return;
                            }
                            copyToClipboard(ctx, code);
                            StringBuilder preview = new StringBuilder();
                            preview.append(TabletUiHelper.tr(ctx, "已复制口令到剪贴板（共 " + enabled.size() + " 个 MOD）：\n\n", "已複製口令到剪貼簿（共 " + enabled.size() + " 個 MOD）：\n\n", "Share code copied (" + enabled.size() + " mods):\n\n"));
                            int limit = Math.min(enabled.size(), 12);
                            for (int i = 0; i < limit; i++) {
                                ExtraSettingsRepository.ModEntry e = enabled.get(i);
                                preview.append("• ").append(!TextUtils.isEmpty(e.displayName) ? e.displayName : e.modId).append("\n");
                            }
                            if (enabled.size() > limit) {
                                preview.append("... ").append(TabletUiHelper.tr(ctx, "等其余 " + (enabled.size() - limit) + " 项", "等其餘 " + (enabled.size() - limit) + " 項", "and " + (enabled.size() - limit) + " more"));
                            }
                            new MaterialAlertDialogBuilder(ctx)
                                .setTitle(TabletUiHelper.tr(ctx, "分享方案：" + finalActiveName, "分享方案：" + finalActiveName, "Share: " + finalActiveName))
                                .setMessage(preview.toString())
                                .setNeutralButton(TabletUiHelper.tr(ctx, "再次复制", "再次複製", "Copy Again"), new DialogInterface.OnClickListener() {
                                    @Override
                                    public void onClick(DialogInterface dialog, int which) {
                                        copyToClipboard(ctx, code);
                                        page.tabletShowMessage(TabletUiHelper.tr(ctx, "口令已复制到剪贴板", "口令已複製到剪貼簿", "Copied to clipboard"));
                                    }
                                })
                                .setPositiveButton(android.R.string.ok, null)
                                .show();
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletShowMessage("Export failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private static void showImportShareCodeDialog(final ModsPage page) {
        final Context ctx = page.context;
        LinearLayout container = ExtraSettingsUi.vertical(ctx);
        container.setPadding(ExtraSettingsUi.dp(ctx, 20), ExtraSettingsUi.dp(ctx, 10), ExtraSettingsUi.dp(ctx, 20), 0);

        TextView hint = ExtraSettingsUi.body(
            ctx,
            TabletUiHelper.tr(
                ctx,
                "粘贴好友分享的 STS2MODS:... 口令，系统将比对本机已安装 MOD 并一键启用对齐。",
                "貼上好友分享的 STS2MODS:... 口令，系統將比對本機已安裝 MOD 並一鍵啟用對齊。",
                "Paste a STS2MODS:... share code to compare installed mods and apply."
            )
        );
        container.addView(hint);

        final EditText input = new EditText(ctx);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setMaxLines(4);
        input.setTextColor(ExtraSettingsUi.COLOR_ON_SURFACE);
        input.setHintTextColor(ExtraSettingsUi.COLOR_MUTED);
        input.setHint("STS2MODS:...");

        String clip = readFromClipboard(ctx);
        if (clip.contains(SHARE_PREFIX)) {
            input.setText(clip.trim());
        }
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        inLp.topMargin = ExtraSettingsUi.dp(ctx, 10);
        container.addView(input, inLp);

        new MaterialAlertDialogBuilder(ctx)
            .setTitle(TabletUiHelper.tr(ctx, "导入 / 比对 MOD 方案", "匯入 / 比對 MOD 方案", "Import Mod Profile"))
            .setView(container)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(TabletUiHelper.tr(ctx, "解析比对", "解析比對", "Inspect"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    String raw = input.getText() != null ? input.getText().toString() : "";
                    final SharePayload payload = decodeShareCode(raw);
                    if (payload == null || payload.mods.isEmpty()) {
                        page.tabletShowMessage(TabletUiHelper.tr(ctx, "未能识别有效的 STS2MODS 分享口令。", "未能辨識有效的 STS2MODS 分享口令。", "Invalid STS2MODS share code."));
                        return;
                    }
                    previewAndApplyImportedProfile(page, payload);
                }
            })
            .show();
    }

    private static void previewAndApplyImportedProfile(final ModsPage page, final SharePayload payload) {
        final Context ctx = page.context;
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final List<ExtraSettingsRepository.ModEntry> installed = page.repository.listInstalledModManifests();
                    final ShareDiff diff = diffSharePayload(payload, installed);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            StringBuilder msg = new StringBuilder();
                            msg.append(TabletUiHelper.tr(ctx, "方案名称：", "方案名稱：", "Profile: "))
                                .append(!payload.profileName.isEmpty() ? payload.profileName : "Shared")
                                .append("\n");
                            msg.append(TabletUiHelper.tr(ctx, "✅ 本机已安装（将启用）：", "✅ 本機已安裝（將啟用）：", "✅ Installed (will enable): "))
                                .append(diff.matched.size()).append("\n");
                            msg.append(TabletUiHelper.tr(ctx, "⚠️ 本机缺少：", "⚠️ 本機缺少：", "⚠️ Missing locally: "))
                                .append(diff.missing.size()).append("\n");
                            if (!diff.missing.isEmpty()) {
                                msg.append("\n");
                                int cap = Math.min(diff.missing.size(), 15);
                                for (int i = 0; i < cap; i++) {
                                    ModRef m = diff.missing.get(i);
                                    msg.append("• ").append(m.name).append(" (").append(m.modId).append(")\n");
                                }
                                if (diff.missing.size() > cap) {
                                    msg.append("... +").append(diff.missing.size() - cap);
                                }
                            }

                            AlertDialog.Builder b = new MaterialAlertDialogBuilder(ctx)
                                .setTitle(TabletUiHelper.tr(ctx, "方案比对结果", "方案比對結果", "Profile Diff"))
                                .setMessage(msg.toString())
                                .setNegativeButton(android.R.string.cancel, null);
                            if (!diff.matched.isEmpty()) {
                                b.setPositiveButton(
                                    TabletUiHelper.tr(ctx, "应用并保存为新方案", "套用並儲存為新方案", "Apply & Save Profile"),
                                    new DialogInterface.OnClickListener() {
                                        @Override
                                        public void onClick(DialogInterface dialog, int which) {
                                            applyDiffAsNewProfile(page, payload.profileName, installed, diff.matched);
                                        }
                                    }
                                );
                            }
                            b.show();
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletShowMessage("Diff failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private static void applyDiffAsNewProfile(
        final ModsPage page,
        final String rawName,
        final List<ExtraSettingsRepository.ModEntry> installed,
        final List<ExtraSettingsRepository.ModEntry> toEnable
    ) {
        final Context ctx = page.context;
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Set<String> enableIds = new LinkedHashSet<>();
                    for (ExtraSettingsRepository.ModEntry e : toEnable) {
                        enableIds.add(e.modId.toLowerCase(Locale.ROOT));
                    }
                    List<ExtraSettingsRepository.ModEntry> toDisable = new ArrayList<>();
                    if (installed != null) {
                        for (ExtraSettingsRepository.ModEntry e : installed) {
                            if (e != null && e.modId != null && !enableIds.contains(e.modId.toLowerCase(Locale.ROOT))) {
                                toDisable.add(e);
                            }
                        }
                    }
                    page.repository.setModsEnabled(toDisable, false);
                    page.repository.setModsEnabled(toEnable, true);
                    String profileName = !TextUtils.isEmpty(rawName)
                        ? rawName + " (" + TabletUiHelper.tr(ctx, "导入", "匯入", "Imported") + ")"
                        : TabletUiHelper.tr(ctx, "导入方案", "匯入方案", "Imported Profile");
                    page.repository.createModProfileFromCurrent(profileName);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletReloadMods();
                            page.tabletShowMessage(TabletUiHelper.tr(ctx, "已按分享口令启用 " + toEnable.size() + " 个 MOD 并保存方案", "已依分享口令啟用 " + toEnable.size() + " 個 MOD 並儲存方案", "Applied " + toEnable.size() + " mods"));
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletShowMessage("Apply failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    // --- Conflict Bisect Wizard ---

    public static List<String> getBisectTestHalf(List<String> suspects) {
        if (suspects == null || suspects.isEmpty()) {
            return new ArrayList<>();
        }
        int half = Math.max(1, suspects.size() / 2);
        return new ArrayList<>(suspects.subList(0, half));
    }

    public static List<String> bisectStepNext(List<String> suspects, boolean issueInTestHalf) {
        if (suspects == null || suspects.size() <= 1) {
            return suspects != null ? new ArrayList<>(suspects) : new ArrayList<String>();
        }
        int half = Math.max(1, suspects.size() / 2);
        if (issueInTestHalf) {
            return new ArrayList<>(suspects.subList(0, half));
        }
        return new ArrayList<>(suspects.subList(half, suspects.size()));
    }

    private static boolean isBisectActive(Context ctx) {
        return ctx != null && ctx.getSharedPreferences(BISECT_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ACTIVE, false);
    }

    private static void showBisectWizardDialog(final ModsPage page) {
        final Context ctx = page.context;
        if (!isBisectActive(ctx)) {
            new MaterialAlertDialogBuilder(ctx)
                .setTitle(TabletUiHelper.tr(ctx, "冲突二分法排障助手", "衝突二分法排障助手", "Mod Conflict Bisect"))
                .setMessage(TabletUiHelper.tr(
                    ctx,
                    "开太多 MOD 进游戏闪退时，助手会自动记录您当前已启用的所有 MOD，并保留前置库，分批只启用一半内容 MOD 让您启动测试。\n\n只需约 log2(N) 轮即可定位问题 MOD，结束或中途取消可一键恢复原本列表。",
                    "開太多 MOD 進遊戲閃退時，助手會自動記錄您目前啟用的所有 MOD，並保留前置庫，分批只啟用一半內容 MOD 讓您啟動測試。\n\n只需約 log2(N) 輪即可定位問題 MOD，結束或中途取消可一鍵還原原本清單。",
                    "Snapshots your enabled mods, keeps core libraries active, and tests half of your content mods each step to isolate crash culprits in log2(N) steps."
                ))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(TabletUiHelper.tr(ctx, "开始第 1 轮测试", "開始第 1 輪測試", "Start Bisect"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        startBisectSession(page);
                    }
                })
                .show();
            return;
        }

        SharedPreferences prefs = ctx.getSharedPreferences(BISECT_PREFS, Context.MODE_PRIVATE);
        final List<String> origIds = jsonToList(prefs.getString(KEY_ORIG_IDS, "[]"));
        final List<String> suspects = jsonToList(prefs.getString(KEY_SUSPECT_IDS, "[]"));
        final int step = prefs.getInt(KEY_STEP, 1);
        final List<String> testHalf = getBisectTestHalf(suspects);

        if (suspects.size() <= 1) {
            final String culpritId = suspects.isEmpty() ? "?" : suspects.get(0);
            new MaterialAlertDialogBuilder(ctx)
                .setTitle(TabletUiHelper.tr(ctx, "已锁定问题 MOD！", "已鎖定問題 MOD！", "Culprit Isolated!"))
                .setMessage(TabletUiHelper.tr(
                    ctx,
                    "经过 " + Math.max(1, step - 1) + " 轮排查，嫌疑唯一锁定为：\n\n• " + culpritId + "\n\n您可以恢复初始列表后单独禁用它，或仅保持当前排除。",
                    "經過 " + Math.max(1, step - 1) + " 輪排查，嫌疑唯一鎖定為：\n\n• " + culpritId + "\n\n您可以還原初始清單後單獨停用它。",
                    "Isolated suspect after " + Math.max(1, step - 1) + " steps:\n\n• " + culpritId
                ))
                .setNegativeButton(TabletUiHelper.tr(ctx, "仅退出助手", "僅退出助手", "Keep Current"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        clearBisectPrefs(ctx);
                    }
                })
                .setPositiveButton(TabletUiHelper.tr(ctx, "恢复原列表（并禁用它）", "還原原清單（並停用它）", "Restore & Disable Culprit"), new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        List<String> restoredMinusCulprit = new ArrayList<>();
                        for (String id : origIds) {
                            if (!id.equalsIgnoreCase(culpritId)) {
                                restoredMinusCulprit.add(id);
                            }
                        }
                        applyEnabledIdSet(page, restoredMinusCulprit, true);
                    }
                })
                .show();
            return;
        }

        String msg = TabletUiHelper.tr(
            ctx,
            "当前第 " + step + " 轮排查：\n• 嫌疑池剩余：" + suspects.size() + " 个 MOD\n• 本轮启用测试：" + testHalf.size() + " 个\n\n请先点击「游戏 → 启动游戏」测试这 " + testHalf.size() + " 个 MOD；回来后告知结果：",
            "目前第 " + step + " 輪排查：\n• 嫌疑池剩餘：" + suspects.size() + " 個 MOD\n• 本輪啟用測試：" + testHalf.size() + " 個\n\n請先點擊「遊戲 → 啟動遊戲」測試；回來後回報結果：",
            "Step " + step + "\n• Remaining suspects: " + suspects.size() + "\n• Active test half: " + testHalf.size() + "\n\nLaunch game to test, then report:"
        );

        new MaterialAlertDialogBuilder(ctx)
            .setTitle(TabletUiHelper.tr(ctx, "排障助手 · 第 " + step + " 轮", "排障助手 · 第 " + step + " 輪", "Bisect Step " + step))
            .setMessage(msg)
            .setNegativeButton(TabletUiHelper.tr(ctx, "还是闪退（问题在这半）", "還是閃退（問題在這半）", "Crashed (In This Half)"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    advanceBisectStep(page, suspects, step, true);
                }
            })
            .setPositiveButton(TabletUiHelper.tr(ctx, "启动正常（问题在另一半）", "啟動正常（問題在另一半）", "Worked (In Other Half)"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    advanceBisectStep(page, suspects, step, false);
                }
            })
            .setNeutralButton(TabletUiHelper.tr(ctx, "恢复原列表并退出", "還原原清單並退出", "Restore Original"), new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface d, int w) {
                    applyEnabledIdSet(page, origIds, true);
                }
            })
            .show();
    }

    private static void startBisectSession(final ModsPage page) {
        final Context ctx = page.context;
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject settings = page.repository.loadSettingsJson();
                    List<ExtraSettingsRepository.ModEntry> allMods = page.repository.listInstalledModManifests();
                    List<String> origIds = new ArrayList<>();
                    List<String> contentSuspects = new ArrayList<>();
                    if (allMods != null) {
                        for (ExtraSettingsRepository.ModEntry e : allMods) {
                            if (e == null || e.modId == null) continue;
                            if (!page.repository.isModDisabled(settings, e)) {
                                origIds.add(e.modId);
                                if (!"core".equalsIgnoreCase(e.category) && !"library".equalsIgnoreCase(e.category)) {
                                    contentSuspects.add(e.modId);
                                }
                            }
                        }
                    }
                    if (contentSuspects.size() < 2) {
                        contentSuspects = new ArrayList<>(origIds);
                    }
                    if (contentSuspects.size() < 2) {
                        mainHandler.post(new Runnable() {
                            @Override
                            public void run() {
                                page.tabletShowMessage(TabletUiHelper.tr(ctx, "当前已启用的 MOD 不足 2 个，无需二分排查。", "目前啟用的 MOD 不足 2 個。", "Need at least 2 enabled mods to bisect."));
                            }
                        });
                        return;
                    }
                    ctx.getSharedPreferences(BISECT_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putBoolean(KEY_ACTIVE, true)
                        .putString(KEY_ORIG_IDS, listToJson(origIds))
                        .putString(KEY_SUSPECT_IDS, listToJson(contentSuspects))
                        .putInt(KEY_STEP, 1)
                        .apply();
                    final List<String> finalSuspects = contentSuspects;
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            applyBisectTestSelection(page, finalSuspects, 1);
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletShowMessage("Bisect init failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private static void advanceBisectStep(ModsPage page, List<String> currentSuspects, int currentStep, boolean issueInTestHalf) {
        Context ctx = page.context;
        List<String> nextSuspects = bisectStepNext(currentSuspects, issueInTestHalf);
        int nextStep = currentStep + 1;
        ctx.getSharedPreferences(BISECT_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SUSPECT_IDS, listToJson(nextSuspects))
            .putInt(KEY_STEP, nextStep)
            .apply();
        if (nextSuspects.size() <= 1) {
            showBisectWizardDialog(page);
            return;
        }
        applyBisectTestSelection(page, nextSuspects, nextStep);
    }

    private static void applyBisectTestSelection(final ModsPage page, final List<String> suspects, final int step) {
        final List<String> testHalf = getBisectTestHalf(suspects);
        final Context ctx = page.context;
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    List<ExtraSettingsRepository.ModEntry> allMods = page.repository.listInstalledModManifests();
                    Set<String> testSet = new LinkedHashSet<>();
                    for (String id : testHalf) testSet.add(id.toLowerCase(Locale.ROOT));
                    List<ExtraSettingsRepository.ModEntry> enableList = new ArrayList<>();
                    List<ExtraSettingsRepository.ModEntry> disableList = new ArrayList<>();
                    if (allMods != null) {
                        for (ExtraSettingsRepository.ModEntry e : allMods) {
                            if (e == null || e.modId == null) continue;
                            boolean isCore = "core".equalsIgnoreCase(e.category) || "library".equalsIgnoreCase(e.category);
                            if (isCore || testSet.contains(e.modId.toLowerCase(Locale.ROOT))) {
                                enableList.add(e);
                            } else {
                                disableList.add(e);
                            }
                        }
                    }
                    page.repository.setModsEnabled(disableList, false);
                    page.repository.setModsEnabled(enableList, true);
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletReloadMods();
                            page.tabletShowMessage(TabletUiHelper.tr(
                                ctx,
                                "第 " + step + " 轮：已启用 " + testHalf.size() + " 个测试 MOD（含前置库）。请启动游戏验证！",
                                "第 " + step + " 輪：已啟用 " + testHalf.size() + " 個測試 MOD。請啟動遊戲驗證！",
                                "Step " + step + ": Enabled " + testHalf.size() + " test mods. Launch game to verify!"
                            ));
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletShowMessage("Bisect step failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private static void applyEnabledIdSet(final ModsPage page, final List<String> enabledIds, final boolean clearSession) {
        final Context ctx = page.context;
        final Handler mainHandler = new Handler(Looper.getMainLooper());
        Executors.newSingleThreadExecutor().execute(new Runnable() {
            @Override
            public void run() {
                try {
                    List<ExtraSettingsRepository.ModEntry> allMods = page.repository.listInstalledModManifests();
                    Set<String> keep = new LinkedHashSet<>();
                    for (String id : enabledIds) keep.add(id.toLowerCase(Locale.ROOT));
                    List<ExtraSettingsRepository.ModEntry> enableList = new ArrayList<>();
                    List<ExtraSettingsRepository.ModEntry> disableList = new ArrayList<>();
                    if (allMods != null) {
                        for (ExtraSettingsRepository.ModEntry e : allMods) {
                            if (e == null || e.modId == null) continue;
                            if (keep.contains(e.modId.toLowerCase(Locale.ROOT))) {
                                enableList.add(e);
                            } else {
                                disableList.add(e);
                            }
                        }
                    }
                    page.repository.setModsEnabled(disableList, false);
                    page.repository.setModsEnabled(enableList, true);
                    if (clearSession) {
                        clearBisectPrefs(ctx);
                    }
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletReloadMods();
                            page.tabletShowMessage(TabletUiHelper.tr(ctx, "已恢复初始 MOD 启用列表", "已還原初始 MOD 啟用清單", "Restored original mod selection"));
                        }
                    });
                } catch (final Exception e) {
                    mainHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            page.tabletShowMessage("Restore failed: " + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private static void clearBisectPrefs(Context ctx) {
        if (ctx != null) {
            ctx.getSharedPreferences(BISECT_PREFS, Context.MODE_PRIVATE).edit().clear().apply();
        }
    }

    private static String listToJson(List<String> items) {
        JSONArray arr = new JSONArray();
        if (items != null) {
            for (String s : items) arr.put(s);
        }
        return arr.toString();
    }

    private static List<String> jsonToList(String raw) {
        List<String> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                String s = arr.optString(i, "").trim();
                if (!s.isEmpty()) out.add(s);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void copyToClipboard(Context ctx, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("STS2 Mods", text));
            }
        } catch (Exception ignored) {
        }
    }

    private static String readFromClipboard(Context ctx) {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence cs = cm.getPrimaryClip().getItemAt(0).coerceToText(ctx);
                return cs != null ? cs.toString() : "";
            }
        } catch (Exception ignored) {
        }
        return "";
    }
}
