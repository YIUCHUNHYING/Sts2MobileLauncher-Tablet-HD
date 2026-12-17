package com.godot.game;

import android.text.Html;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;
import org.json.JSONObject;

public final class WorkshopCommentModels {
    private static final int MAX_CACHE_SIZE = 64;
    private static final ConcurrentHashMap<String, CommentThreadState> CACHE = new ConcurrentHashMap<>();

    private static final Pattern THREAD_ID_PATTERN = Pattern.compile(
        "PublishedFile_Public_(\\d+)_(\\d+)"
    );
    private static final Pattern TOTAL_COUNT_JSON_PATTERN = Pattern.compile(
        "\"total_count\"\\s*:\\s*(\\d+)"
    );
    private static final Pattern TOTAL_COUNT_SPAN_PATTERN = Pattern.compile(
        "id\\s*=\\s*\"commentthread_[^\"]*_totalcount\"[^>]*>\\s*([\\d,]+)\\s*<",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern COMMENTS_CONTAINER_OPEN = Pattern.compile(
        "<div\\b[^>]*class\\s*=\\s*\"[^\"]*\\bcommentthread_comments\\b[^\"]*\"[^>]*>",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern SINGLE_COMMENT_OPEN = Pattern.compile(
        "<div\\b[^>]*class\\s*=\\s*\"[^\"]*\\bcommentthread_comment\\b[^\"]*\"[^>]*>",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern COMMENT_ID_ATTR = Pattern.compile(
        "\\bid\\s*=\\s*\"comment_(\\d+)\"",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern AVATAR_BLOCK_PATTERN = Pattern.compile(
        "<div\\b[^>]*class\\s*=\\s*\"[^\"]*\\bcommentthread_comment_avatar\\b[^\"]*\"[^>]*>[\\s\\S]*?<img\\b[^>]*\\bsrc\\s*=\\s*\"([^\"]+)\"",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern AUTHOR_LINK_PATTERN = Pattern.compile(
        "<a\\b[^>]*class\\s*=\\s*\"[^\"]*\\bcommentthread_author_link\\b[^\"]*\"[^>]*>([\\s\\S]*?)</a>",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern AUTHOR_BADGE_PATTERN = Pattern.compile(
        "commentthread_comment_author_isauthor|commentthread_workshop_authorbadge",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern TIMESTAMP_PATTERN = Pattern.compile(
        "<span\\b[^>]*class\\s*=\\s*\"[^\"]*\\bcommentthread_comment_timestamp\\b[^\"]*\"([^>]*)>([\\s\\S]*?)</span>",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern TITLE_ATTR_PATTERN = Pattern.compile(
        "\\btitle\\s*=\\s*\"([^\"]*)\"",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern COMMENT_TEXT_OPEN = Pattern.compile(
        "<div\\b[^>]*class\\s*=\\s*\"[^\"]*\\bcommentthread_comment_text\\b[^\"]*\"[^>]*>",
        Pattern.CASE_INSENSITIVE
    );

    private WorkshopCommentModels() {
    }

    public static final class CommentItem {
        public final String commentId;
        public final String authorName;
        public final String avatarUrl;
        public final boolean isAuthor;
        public final String timestampText;
        public final String bodyText;

        public CommentItem(
            String commentId,
            String authorName,
            String avatarUrl,
            boolean isAuthor,
            String timestampText,
            String bodyText
        ) {
            this.commentId = commentId;
            this.authorName = authorName;
            this.avatarUrl = avatarUrl;
            this.isAuthor = isAuthor;
            this.timestampText = timestampText;
            this.bodyText = bodyText;
        }
    }

    public static final class CommentThreadState {
        public final String publishedFileId;
        public final String ownerSteamId;
        public int totalCount;
        public int nextStart;
        public boolean hasMore;
        public boolean parsedFromPage;
        public final List<CommentItem> comments = new ArrayList<>();
        private final Set<String> seenIds = new HashSet<>();

        public CommentThreadState(String publishedFileId, String ownerSteamId, int totalCount) {
            this.publishedFileId = publishedFileId != null ? publishedFileId : "";
            this.ownerSteamId = ownerSteamId != null ? ownerSteamId : "";
            this.totalCount = Math.max(0, totalCount);
        }

        public synchronized void appendComments(List<CommentItem> incoming, int newTotalCount, int requestedStart, int requestedCount) {
            if (newTotalCount >= 0) {
                this.totalCount = Math.max(this.totalCount, newTotalCount);
            }
            if (incoming != null) {
                for (CommentItem item : incoming) {
                    if (item == null) {
                        continue;
                    }
                    String dedupKey = (item.commentId != null && !item.commentId.isEmpty())
                        ? item.commentId
                        : (item.authorName + "|" + item.timestampText + "|" + item.bodyText);
                    if (seenIds.add(dedupKey)) {
                        comments.add(item);
                    }
                }
            }
            if (requestedStart >= 0 && requestedCount > 0) {
                int candidateNext = requestedStart + (incoming != null ? incoming.size() : 0);
                this.nextStart = Math.max(this.nextStart, Math.max(comments.size(), candidateNext));
            } else {
                this.nextStart = Math.max(this.nextStart, comments.size());
            }
            this.hasMore = this.totalCount > this.nextStart && (incoming == null || !incoming.isEmpty() || requestedStart < 0);
        }
    }

    public static void cacheFromCommunityHtml(String publishedFileId, String html) {
        if (publishedFileId == null || publishedFileId.isEmpty() || html == null || html.isEmpty()) {
            return;
        }
        try {
            CommentThreadState state = parseCommunityCommentsFromPage(html, publishedFileId);
            if (CACHE.size() >= MAX_CACHE_SIZE) {
                CACHE.clear();
            }
            CACHE.put(publishedFileId, state);
        } catch (Throwable ignored) {
        }
    }

    public static CommentThreadState getCachedState(String publishedFileId) {
        if (publishedFileId == null || publishedFileId.isEmpty()) {
            return null;
        }
        return CACHE.get(publishedFileId);
    }

    public static void putCachedState(CommentThreadState state) {
        if (state == null || state.publishedFileId.isEmpty()) {
            return;
        }
        if (CACHE.size() >= MAX_CACHE_SIZE) {
            CACHE.clear();
        }
        CACHE.put(state.publishedFileId, state);
    }

    public static CommentThreadState parseCommunityCommentsFromPage(String html, String publishedFileId) {
        String ownerId = "";
        int totalCount = 0;

        if (html != null && !html.isEmpty()) {
            Matcher threadMatcher = THREAD_ID_PATTERN.matcher(html);
            if (threadMatcher.find()) {
                ownerId = threadMatcher.group(1);
                if (publishedFileId == null || publishedFileId.isEmpty()) {
                    publishedFileId = threadMatcher.group(2);
                }
            }

            Matcher countSpanMatcher = TOTAL_COUNT_SPAN_PATTERN.matcher(html);
            if (countSpanMatcher.find()) {
                totalCount = parseIntSafe(countSpanMatcher.group(1).replace(",", ""), 0);
            }
            Matcher countJsonMatcher = TOTAL_COUNT_JSON_PATTERN.matcher(html);
            if (countJsonMatcher.find()) {
                totalCount = Math.max(totalCount, parseIntSafe(countJsonMatcher.group(1), 0));
            }
        }

        CommentThreadState state = new CommentThreadState(publishedFileId, ownerId, totalCount);
        state.parsedFromPage = true;

        if (html == null || html.isEmpty()) {
            return state;
        }

        String commentsInner = extractCommentsContainerInnerHtml(html);
        List<CommentItem> parsed = parseCommentHtmlList(commentsInner != null && !commentsInner.isEmpty() ? commentsInner : html);
        state.appendComments(parsed, totalCount, 0, parsed.size());
        if (state.totalCount < parsed.size()) {
            state.totalCount = parsed.size();
        }
        state.hasMore = !state.ownerSteamId.isEmpty() && state.totalCount > state.nextStart;
        return state;
    }

    public static List<CommentItem> fetchCommentPage(
        OkHttpClient client,
        CommentThreadState state,
        int start,
        int count
    ) throws IOException {
        if (client == null || state == null || state.ownerSteamId.isEmpty() || state.publishedFileId.isEmpty()) {
            throw new IOException("Missing workshop comment thread owner or file id");
        }
        String url = "https://steamcommunity.com/comment/PublishedFile_Public/render/"
            + state.ownerSteamId + "/" + state.publishedFileId
            + "/?start=" + Math.max(0, start)
            + "&count=" + Math.max(1, count)
            + "&feature2=-1";

        Request request = new Request.Builder()
            .url(url)
            .header("User-Agent", "WorkshopOnAndroid/1.0")
            .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
            .header("X-Requested-With", "XMLHttpRequest")
            .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new IOException("HTTP " + response.code());
            }
            ResponseBody body = response.body();
            String raw = body != null ? body.string() : "";
            if (raw.isEmpty()) {
                return new ArrayList<>();
            }
            try {
                JSONObject json = new JSONObject(raw);
                int total = json.optInt("total_count", state.totalCount);
                String commentsHtml = json.optString("comments_html", "");
                List<CommentItem> items = parseCommentHtmlList(commentsHtml);
                state.appendComments(items, total, start, count);
                return items;
            } catch (Exception e) {
                throw new IOException("Failed to parse Steam comments JSON", e);
            }
        }
    }

    private static String extractCommentsContainerInnerHtml(String html) {
        Matcher m = COMMENTS_CONTAINER_OPEN.matcher(html);
        if (!m.find()) {
            return null;
        }
        return extractBalancedDivInner(html, m.end());
    }

    public static List<CommentItem> parseCommentHtmlList(String html) {
        List<CommentItem> list = new ArrayList<>();
        if (html == null || html.isEmpty()) {
            return list;
        }
        Matcher m = SINGLE_COMMENT_OPEN.matcher(html);
        int pos = 0;
        while (pos < html.length() && m.find(pos)) {
            String openTag = m.group();
            int innerStart = m.end();
            int closeIdx = findMatchingDivClose(html, innerStart);
            if (closeIdx < 0) {
                pos = innerStart;
                continue;
            }
            String commentBlock = html.substring(innerStart, closeIdx);
            pos = closeIdx + 5;

            String commentId = "";
            Matcher idM = COMMENT_ID_ATTR.matcher(openTag);
            if (idM.find()) {
                commentId = idM.group(1);
            }

            String avatarUrl = "";
            Matcher avM = AVATAR_BLOCK_PATTERN.matcher(commentBlock);
            if (avM.find()) {
                avatarUrl = normalizeAvatarUrl(avM.group(1));
            }

            String authorName = "";
            Matcher auM = AUTHOR_LINK_PATTERN.matcher(commentBlock);
            if (auM.find()) {
                authorName = cleanInlineHtml(auM.group(1));
            }
            if (authorName.isEmpty()) {
                authorName = "Steam User";
            }

            boolean isAuthor = AUTHOR_BADGE_PATTERN.matcher(openTag).find()
                || AUTHOR_BADGE_PATTERN.matcher(commentBlock).find();

            String timestampText = "";
            Matcher tsM = TIMESTAMP_PATTERN.matcher(commentBlock);
            if (tsM.find()) {
                String attrs = tsM.group(1);
                String innerTs = cleanInlineHtml(tsM.group(2));
                if (!innerTs.isEmpty()) {
                    timestampText = innerTs;
                } else if (attrs != null) {
                    Matcher titleM = TITLE_ATTR_PATTERN.matcher(attrs);
                    if (titleM.find()) {
                        timestampText = cleanInlineHtml(titleM.group(1));
                    }
                }
            }

            String bodyText = "";
            Matcher txtM = COMMENT_TEXT_OPEN.matcher(commentBlock);
            if (txtM.find()) {
                String bodyHtml = extractBalancedDivInner(commentBlock, txtM.end());
                if (bodyHtml != null) {
                    bodyText = TabletUiHelper.cleanWorkshopHtmlToText(bodyHtml);
                }
            }
            if (bodyText.isEmpty()) {
                continue;
            }
            list.add(new CommentItem(commentId, authorName, avatarUrl, isAuthor, timestampText, bodyText));
        }
        return list;
    }

    private static String extractBalancedDivInner(String html, int innerStart) {
        int closeIdx = findMatchingDivClose(html, innerStart);
        if (closeIdx < 0) {
            return null;
        }
        return html.substring(innerStart, closeIdx);
    }

    private static int findMatchingDivClose(String html, int innerStart) {
        String lower = html.toLowerCase(Locale.ROOT);
        int cursor = innerStart;
        int depth = 1;
        int len = lower.length();
        while (cursor < len && depth > 0) {
            int nextOpen = findDivTagBoundary(lower, "<div", cursor);
            int nextClose = findDivTagBoundary(lower, "</div", cursor);
            if (nextClose < 0) {
                return -1;
            }
            if (nextOpen >= 0 && nextOpen < nextClose) {
                depth++;
                cursor = nextOpen + 4;
            } else {
                depth--;
                if (depth == 0) {
                    return nextClose;
                }
                cursor = nextClose + 5;
            }
        }
        return -1;
    }

    private static int findDivTagBoundary(String lower, String prefix, int fromIndex) {
        int idx = fromIndex;
        int prefixLen = prefix.length();
        while (true) {
            int found = lower.indexOf(prefix, idx);
            if (found < 0) {
                return -1;
            }
            int nextPos = found + prefixLen;
            if (nextPos >= lower.length()) {
                return found;
            }
            char c = lower.charAt(nextPos);
            if (c == '>' || c == '/' || Character.isWhitespace(c)) {
                return found;
            }
            idx = nextPos;
        }
    }

    private static String normalizeAvatarUrl(String url) {
        if (url == null) {
            return "";
        }
        String u = url.trim();
        if (u.startsWith("//")) {
            return "https:" + u;
        }
        return u;
    }

    @SuppressWarnings("deprecation")
    private static String cleanInlineHtml(String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        String decoded = android.os.Build.VERSION.SDK_INT >= 24
            ? Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString()
            : Html.fromHtml(html).toString();
        return decoded.replace("\uFFFC", "").replace('\u00A0', ' ').replaceAll("\\s+", " ").trim();
    }

    private static int parseIntSafe(String raw, int fallback) {
        if (raw == null || raw.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
