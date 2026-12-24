package app.morphe.extension.newx.timeline;

import java.util.List;
import java.util.Locale;

abstract class TimelineModelAccess {
    boolean isModuleItem(Object value) {
        return false;
    }

    boolean isPost(Object value) {
        return false;
    }

    boolean isModule(Object value) {
        return false;
    }

    boolean isRtbImageAd(Object value) {
        return false;
    }

    Object getModuleItem(Object wrapper) {
        return null;
    }

    boolean isModuleItemDispensable(Object wrapper) {
        return false;
    }

    Object copyModuleItem(Object wrapper, Object item, boolean dispensable) {
        return wrapper;
    }

    List<?> getModuleChildren(Object module) {
        return null;
    }

    Object getModuleDisplayType(Object module) {
        return null;
    }

    Object copyModule(Object module, List<?> children, Object displayType) {
        return module;
    }

    Object getPostId(Object post) {
        return null;
    }

    Object getPostRepliedPostId(Object post) {
        return null;
    }

    boolean isVerticalConversation(Object displayType) {
        return false;
    }

    List<?> getVerticalConversationPostIds(Object displayType) {
        return null;
    }

    Object copyVerticalConversation(Object displayType, List<?> postIds) {
        return displayType;
    }

    String getModuleEntryId(Object module) {
        return null;
    }

    Object getModuleClientEventInfo(Object module) {
        return null;
    }

    String getPostEntryId(Object post) {
        return null;
    }

    Object getPostClientEventInfo(Object post) {
        return null;
    }

    Object getPostPromotedMetadata(Object post) {
        return null;
    }

    boolean isTrend(Object value) {
        return false;
    }

    String getTrendEntryId(Object trend) {
        return null;
    }

    Object getTrendClientEventInfo(Object trend) {
        return null;
    }

    Object getTrendPromotedMetadata(Object trend) {
        return null;
    }

    String getTrendPromotedDescription(Object trend) {
        return null;
    }

    boolean isEventSummary(Object value) {
        return false;
    }

    String getEventSummaryEntryId(Object eventSummary) {
        return null;
    }

    Object getEventSummaryClientEventInfo(Object eventSummary) {
        return null;
    }

    Object getEventSummaryPromotedMetadata(Object eventSummary) {
        return null;
    }

    boolean isPromotedClientEventInfo(Object eventInfo) {
        return eventInfo != null
                && eventInfo.toString().toLowerCase(Locale.ROOT).contains("promoted");
    }

    String getPostText(Object post) {
        return null;
    }

    List<?> getPostMentions(Object post) {
        return null;
    }

    int getMentionStartIdx(Object mention) {
        return 0;
    }

    int getMentionEndIdx(Object mention) {
        return 0;
    }

    String getMentionScreenName(Object mention) {
        return null;
    }

    String getPostAuthorScreenName(Object post) {
        return null;
    }

    Object getPostAuthorVerifiedType(Object post) {
        return null;
    }

    String getPostAuthorId(Object post) {
        return null;
    }

    String getPostTextForFilter(Object post) {
        String text = getPostText(post);
        if (text == null || text.isEmpty()) return text;

        List<?> mentions = getPostMentions(post);
        if (mentions == null || mentions.isEmpty()) return text;

        int cursor = 0;
        for (Object mention : mentions) {
            int start = getMentionStartIdx(mention);
            int end = getMentionEndIdx(mention);
            if (start < cursor || end <= start || end > text.length()) break;
            if (start > cursor && !isWhitespaceRegion(text, cursor, start)) break;
            cursor = end;
        }
        if (cursor <= 0) return text;

        int bodyStart = cursor;
        while (bodyStart < text.length() && Character.isWhitespace(text.charAt(bodyStart))) {
            bodyStart++;
        }
        if (bodyStart >= text.length()) return "";
        return text.substring(bodyStart);
    }

    private static boolean isWhitespaceRegion(String text, int from, int to) {
        for (int index = from; index < to; index++) {
            if (!Character.isWhitespace(text.charAt(index))) return false;
        }
        return true;
    }

    // ---- JP zombie filter bridges -------------------------------------
    // These are concrete (not overridden by the generated subclass) and
    // navigate the post model reflectively, so the zombie filter needs no
    // patch-side bridge generation. Model map verified against the X
    // 12.41 dex: UrtTimelinePost holds a PostResult; ContextualPost holds
    // the CanonicalPost; CanonicalPost has an entity-list field whose
    // lists are (mentions, urls, media, hashtags, cashtags, timestamps),
    // a quoted-status permalink string, and two PostId-typed fields
    // (id and quotedStatusId).

    private static final String CANONICAL_POST_CLASS = "com.x.models.v0";
    private static final String ENTITY_LIST_CLASS = "com.x.models.text.g0";
    private static final String POST_ID_CLASS = "com.x.models.i6";
    private static final int CANONICAL_SEARCH_DEPTH = 4;

    /** True when the post carries at least one URL entity. */
    boolean getPostHasUrl(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical == null) {
                String text = getPostText(post);
                return text != null && text.contains("http");
            }
            Object entityList = fieldValueOfType(canonical, ENTITY_LIST_CLASS);
            if (entityList == null) return false;
            java.util.List<?> urls = listFieldAt(entityList, 1);
            if (urls != null) return !urls.isEmpty();
            String text = getPostText(post);
            return text != null && text.contains("http");
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return false;
        }
    }

    // JP v7: expanded-URL bridges for the category mute. The body
    // text the matchers see carries t.co-wrapped URLs; the real link
    // destination lives only in the URL entities (com.x.models.text.m1:
    // a = displayUrl, b = expandedUrl, c = the t.co url, d/e = the text
    // indices it occupies). Navigation reuses the getPostHasUrl route:
    // canonical post -> entity list (g0) -> its urls list (index 1).

    /**
     * The post's link URLs in expanded form (entity field b, falling
     * back to the display URL in field a when b is empty). Empty when
     * the post carries no URL entity or the model is unreachable; never
     * throws into the filter.
     */
    java.util.List<String> getPostExpandedUrls(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical == null) return java.util.Collections.emptyList();
            return expandedUrlsOfCanonical(canonical);
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return java.util.Collections.emptyList();
        }
    }

    /**
     * The quoted post's link URLs in expanded form, navigated exactly
     * like {@link #getPostQuotedText}: contextual post -> quoted post
     * result -> quoted canonical post -> its entity list.
     */
    java.util.List<String> getPostQuotedExpandedUrls(Object post) {
        try {
            Object contextual = findModelObject(post, CONTEXTUAL_POST_CLASS, "ContextualPost(");
            if (contextual == null) return java.util.Collections.emptyList();
            Object quotedResult = fieldValueOfType(contextual, POST_RESULT_CLASS);
            if (quotedResult == null) return java.util.Collections.emptyList();
            Object quotedCanonical = findCanonicalPost(quotedResult);
            if (quotedCanonical == null) return java.util.Collections.emptyList();
            return expandedUrlsOfCanonical(quotedCanonical);
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return java.util.Collections.emptyList();
        }
    }

    private static java.util.List<String> expandedUrlsOfCanonical(Object canonical)
            throws ReflectiveOperationException {
        Object entityList = fieldValueOfType(canonical, ENTITY_LIST_CLASS);
        if (entityList == null) return java.util.Collections.emptyList();
        java.util.List<?> urls = listFieldAt(entityList, 1);
        if (urls == null || urls.isEmpty()) return java.util.Collections.emptyList();
        java.util.List<String> expanded = new java.util.ArrayList<>();
        for (Object entity : urls) {
            if (entity == null) continue;
            try {
                Object value = fieldByName(entity, "b");
                if (!(value instanceof String text) || text.isEmpty()) {
                    value = fieldByName(entity, "a");
                }
                if (value instanceof String text && !text.isEmpty()) {
                    expanded.add(text);
                }
            } catch (RuntimeException exception) {
                // One malformed entity must not void the others.
            }
        }
        return expanded;
    }

    /** True when the post quotes another post. */
    boolean getPostIsQuote(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical == null) return false;
            int postIdFields = 0;
            for (java.lang.reflect.Field field : allFields(canonical.getClass())) {
                Object value = readField(field, canonical);
                if (value == null) continue;
                if (field.getType().getName().equals(POST_ID_CLASS)) {
                    postIdFields++;
                    if (postIdFields >= 2) return true;
                } else if (value instanceof String string
                        && string.startsWith("http") && string.contains("/status/")) {
                    return true;
                }
            }
            return false;
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return false;
        }
    }

    private static final String CONTEXTUAL_POST_CLASS = "com.x.models.s1";
    private static final String POST_RESULT_CLASS = "com.x.models.q6";
    private static final String USER_CLASS = "com.x.models.g5";
    private static final String USER_DISPLAY_NAME_FIELD = "c";

    /**
     * The post author's display name, or null when the user model is not
     * reachable from the post item. Reflective like the other JP
     * bridges; the MinimalUser model carries the display name in field
     * c (verified against the 12.41 dex in Phase 0). The breadth-first
     * search returns the shallowest user model, which is the post's own
     * author (a quoted post's author sits deeper in the graph).
     */
    String getPostAuthorDisplayName(Object post) {
        try {
            Object user = findModelObject(post, USER_CLASS, null);
            if (user == null) return null;
            for (java.lang.reflect.Field field : allFields(user.getClass())) {
                if (field.getName().equals(USER_DISPLAY_NAME_FIELD)
                        && field.getType() == String.class) {
                    Object value = readField(field, user);
                    return value instanceof String name ? name : null;
                }
            }
            return null;
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    /**
     * Text of the post this post quotes, or null when it quotes nothing or
     * the quoted model is not attached. The contextual post model carries
     * the quoted post result alongside the canonical post; navigation is
     * reflective like the other zombie bridges.
     */
    String getPostQuotedText(Object post) {
        try {
            Object contextual = findModelObject(post, CONTEXTUAL_POST_CLASS, "ContextualPost(");
            if (contextual == null) return null;
            Object quotedResult = fieldValueOfType(contextual, POST_RESULT_CLASS);
            if (quotedResult == null) return null;
            Object quotedCanonical = findCanonicalPost(quotedResult);
            if (quotedCanonical == null) return null;
            for (java.lang.reflect.Field field : allFields(quotedCanonical.getClass())) {
                if (field.getType() == String.class) {
                    Object value = readField(field, quotedCanonical);
                    if (value instanceof String text && !text.isEmpty()) return text;
                }
            }
            return null;
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    private static Object findModelObject(Object root, String className, String toStringPrefix)
            throws ReflectiveOperationException {
        if (root == null) return null;
        java.util.ArrayDeque<Object> queue = new java.util.ArrayDeque<>();
        java.util.Set<Object> visited =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        queue.add(root);
        int depth = 0;
        while (!queue.isEmpty() && depth <= CANONICAL_SEARCH_DEPTH) {
            int levelSize = queue.size();
            for (int i = 0; i < levelSize; i++) {
                Object current = queue.poll();
                if (current == null || !visited.add(current)) continue;
                Class<?> type = current.getClass();
                if (type.getName().equals(className)) return current;
                if (!type.getName().startsWith("com.x.models.")) continue;
                for (java.lang.reflect.Field field : allFields(type)) {
                    Object value = readField(field, current);
                    if (value == null) continue;
                    if (value instanceof java.util.List<?> list) {
                        for (Object element : list) {
                            if (element != null) queue.add(element);
                        }
                    } else if (!isLeafValue(value)) {
                        queue.add(value);
                    }
                }
            }
            depth++;
        }
        return null;
    }

    private static Object findCanonicalPost(Object root)
            throws ReflectiveOperationException {
        if (root == null) return null;
        java.util.ArrayDeque<Object> queue = new java.util.ArrayDeque<>();
        java.util.Set<Object> visited =
                java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        queue.add(root);
        int depth = 0;
        while (!queue.isEmpty() && depth <= CANONICAL_SEARCH_DEPTH) {
            int levelSize = queue.size();
            for (int i = 0; i < levelSize; i++) {
                Object current = queue.poll();
                if (current == null || !visited.add(current)) continue;
                Class<?> type = current.getClass();
                if (type.getName().equals(CANONICAL_POST_CLASS)) return current;
                if (!type.getName().startsWith("com.x.models.")) continue;
                for (java.lang.reflect.Field field : allFields(type)) {
                    Object value = readField(field, current);
                    if (value == null) continue;
                    if (value instanceof java.util.List<?> list) {
                        for (Object element : list) {
                            if (element != null) queue.add(element);
                        }
                    } else if (!isLeafValue(value)) {
                        queue.add(value);
                    }
                }
            }
            depth++;
        }
        return null;
    }

    private static boolean isLeafValue(Object value) {
        return value instanceof String || value instanceof Number
                || value instanceof Boolean || value instanceof Character
                || value.getClass().isEnum();
    }

    private static Object fieldValueOfType(Object target, String typeName)
            throws ReflectiveOperationException {
        for (java.lang.reflect.Field field : allFields(target.getClass())) {
            if (field.getType().getName().equals(typeName)) {
                return readField(field, target);
            }
        }
        return null;
    }

    private static java.util.List<?> listFieldAt(Object target, int listIndex)
            throws ReflectiveOperationException {
        int seen = 0;
        for (java.lang.reflect.Field field : allFields(target.getClass())) {
            if (java.util.List.class.isAssignableFrom(field.getType())) {
                if (seen == listIndex) {
                    Object value = readField(field, target);
                    return value instanceof java.util.List<?> list ? list : null;
                }
                seen++;
            }
        }
        return null;
    }

    private static java.util.List<java.lang.reflect.Field> allFields(Class<?> type) {
        java.util.List<java.lang.reflect.Field> fields = new java.util.ArrayList<>();
        for (Class<?> current = type; current != null && current != Object.class;
             current = current.getSuperclass()) {
            fields.addAll(java.util.Arrays.asList(current.getDeclaredFields()));
        }
        return fields;
    }

    private static Object readField(java.lang.reflect.Field field, Object target)
            throws ReflectiveOperationException {
        if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) return null;
        field.setAccessible(true);
        return field.get(target);
    }

    // ---- JP designated-author bridges (v5) ----------------------
    // The quoted and reposted posts attached to a ContextualPost carry
    // their own canonical post, whose author reference resolves exactly
    // like a post's own author (canonical field f -> xh.getId() -> gh,
    // whose field a is the numeric ID). Field names verified against
    // the 12.41 dex (serializer element names in com.x.models.q1):
    // s1.c = quotedPost, s1.l = displayQuotedPost, s1.d = rePostedPost
    // (q8.a = the reposted canonical post, q8.b = its post result).

    /** Author ID of the post this post quotes, or null when unresolvable. */
    String getPostQuotedAuthorId(Object post) {
        try {
            Object contextual = findModelObject(post, CONTEXTUAL_POST_CLASS, "ContextualPost(");
            if (contextual == null) return null;
            String fromQuoted = authorIdOfPostResult(fieldByName(contextual, "c"));
            if (fromQuoted != null) return fromQuoted;
            return authorIdOfPostResult(fieldByName(contextual, "l"));
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    // ---- JP v10 self-related exemption bridges --------------
    // The in-reply-to user ID is a first-class field of the canonical
    // post: v0.x, "repliedToUserId" in the model's toString property
    // order, typed as a UserIdentifier (gh) exactly like the author
    // reference. The mention entity (com.x.models.text.y) likewise
    // carries its user as a gh in field a. Both resolve through the
    // gh numeric field a, so the results share the ID space of
    // authorIdOfCanonical and of the viewer ID (CurrentViewer).

    /** In-reply-to user ID of the post, or null when it replies to nobody / unresolvable. */
    String getPostRepliedToUserId(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical == null) return null;
            return userIdString(fieldByName(canonical, "x"));
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    /** User ID a mention entity points at, or null when unresolvable. */
    String getMentionUserId(Object mention) {
        try {
            if (mention == null) return null;
            return userIdString(fieldByName(mention, "a"));
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    private static String userIdString(Object userIdentifier)
            throws ReflectiveOperationException {
        if (userIdentifier == null) return null;
        Object numeric = fieldByName(userIdentifier, "a");
        return numeric instanceof Number number
                ? String.valueOf(number.longValue())
                : userIdentifier.toString();
    }

    /** Author ID of the original post this post reposts, or null. */
    String getPostRepostedAuthorId(Object post) {
        try {
            Object contextual = findModelObject(post, CONTEXTUAL_POST_CLASS, "ContextualPost(");
            if (contextual == null) return null;
            Object reposted = fieldByName(contextual, "d");
            if (reposted == null) return null;
            Object canonical = fieldByName(reposted, "a");
            if (canonical != null) {
                String authorId = authorIdOfCanonical(canonical);
                if (authorId != null) return authorId;
            }
            return authorIdOfPostResult(fieldByName(reposted, "b"));
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    private static String authorIdOfPostResult(Object postResult)
            throws ReflectiveOperationException {
        if (postResult == null) return null;
        if (!postResult.getClass().getName().equals(CONTEXTUAL_POST_CLASS)) return null;
        Object canonical = fieldByName(postResult, "b");
        return canonical == null ? null : authorIdOfCanonical(canonical);
    }

    private static String authorIdOfCanonical(Object canonical)
            throws ReflectiveOperationException {
        Object author = fieldByName(canonical, "f");
        if (author == null) return null;
        Object id = invokeNoArg(author, "getId");
        if (id == null) return null;
        Object numeric = fieldByName(id, "a");
        return numeric instanceof Number number
                ? String.valueOf(number.longValue())
                : id.toString();
    }

    private static Object fieldByName(Object target, String name)
            throws ReflectiveOperationException {
        if (target == null) return null;
        for (java.lang.reflect.Field field : allFields(target.getClass())) {
            if (field.getName().equals(name)) return readField(field, target);
        }
        return null;
    }

    private static Object invokeNoArg(Object target, String methodName) {
        Class<?> type = target.getClass();
        while (type != null && type != Object.class) {
            try {
                java.lang.reflect.Method method = type.getDeclaredMethod(methodName);
                method.setAccessible(true);
                return method.invoke(target);
            } catch (NoSuchMethodException exception) {
                type = type.getSuperclass();
            } catch (ReflectiveOperationException exception) {
                return null;
            }
        }
        for (Class<?> iface : target.getClass().getInterfaces()) {
            try {
                java.lang.reflect.Method method = iface.getMethod(methodName);
                return method.invoke(target);
            } catch (ReflectiveOperationException ignored) {
                // Try the next interface; absence fails open to null.
            }
        }
        return null;
    }

    // ---- JP v7 recommendation-keep bridges -------------------
    // Model fields verified against the 12.41 dex (toString decodes):
    // MinimalUser g5: h = friendship (i3), i = profileDescription,
    // o = relationshipCounts (w8). Friendship i3: a = isFollowedByMe,
    // o = isSuperFollowedByMe. CanonicalPost v0: d = media list,
    // e = entityList (g0), q = language. Hashtag entity text/s: a = text.

    private static final String USER_FRIENDSHIP_FIELD = "h";
    private static final String USER_BIO_FIELD = "i";
    private static final String USER_COUNTS_FIELD = "o";
    private static final String COUNTS_FOLLOWERS_FIELD = "b";
    private static final String FRIENDSHIP_FOLLOWED_FIELD = "a";
    private static final String FRIENDSHIP_SUPER_FOLLOWED_FIELD = "o";
    private static final String CANONICAL_MEDIA_FIELD = "d";
    private static final String CANONICAL_LANGUAGE_FIELD = "q";
    private static final String HASHTAG_CLASS = "com.x.models.text.s";
    private static final String HASHTAG_TEXT_FIELD = "a";

    /**
     * The post author's MinimalUser, navigated deterministically:
     * canonical post -> author wrapper (oh) -> user (g5). The generic
     * findModelObject walk is depth-capped at 4 and the user sits five
     * hops below a timeline item (item -> result -> contextual ->
     * canonical -> author -> user), so it is only a fallback here.
     */
    private static Object findAuthorUser(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical != null) {
                Object author = fieldByName(canonical, "f");
                if (author != null) {
                    Object user = fieldByName(author, "a");
                    if (user != null) return user;
                }
            }
        } catch (RuntimeException | ReflectiveOperationException exception) {
            // fall through to the generic walk
        }
        try {
            return findModelObject(post, USER_CLASS, null);
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    /**
     * The post author's display name. The canonical post's author
     * field (f) IS the user model (com.x.models.oh: g5 MinimalUser /
     * i8 ProfileUser / tg delegate), so the display name is read via
     * getName() directly on the author. The previous navigation
     * (author -> field a -> field c) always returned null because
     * author.a is the UserIdentifier, not a user wrapper (verified
     * on device; see SPEC section 63 / BUILD B64).
     */
    String getPostAuthorNameForFilter(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical == null) return null;
            Object author = fieldByName(canonical, "f");
            if (author == null) return null;
            Object name = author.getClass().getMethod("getName").invoke(author);
            return name instanceof String text ? text : null;
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    /**
     * Whether the viewer follows (or super-follows) the post's author:
     * TRUE / FALSE from the model's friendship field, or null when the
     * friendship object is absent — "unknown" must never be read as
     * "not followed" (RECOMMEND_FILTER_SPEC §1.3).
     */
    Boolean getPostAuthorFollowed(Object post) {
        try {
            Object user = findAuthorUser(post);
            if (user == null) return null;
            Object friendship = fieldByName(user, USER_FRIENDSHIP_FIELD);
            if (friendship == null) return null;
            Object followed = fieldByName(friendship, FRIENDSHIP_FOLLOWED_FIELD);
            if (!(followed instanceof Boolean)) return null;
            Object superFollowed =
                    fieldByName(friendship, FRIENDSHIP_SUPER_FOLLOWED_FIELD);
            return (Boolean) followed || Boolean.TRUE.equals(superFollowed);
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    /** The post author's bio (profile description), or null. */
    String getPostAuthorBio(Object post) {
        try {
            Object user = findAuthorUser(post);
            if (user == null) return null;
            Object bio = fieldByName(user, USER_BIO_FIELD);
            return bio instanceof String text ? text : null;
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    /** The post author's follower count, or -1 when unavailable. */
    long getPostAuthorFollowersCount(Object post) {
        try {
            Object user = findAuthorUser(post);
            if (user == null) return -1;
            Object counts = fieldByName(user, USER_COUNTS_FIELD);
            if (counts == null) return -1;
            Object followers = fieldByName(counts, COUNTS_FOLLOWERS_FIELD);
            return followers instanceof Number number ? number.longValue() : -1;
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return -1;
        }
    }

    /** The post's server-assigned language ("ja"/"zh"/"ko"/"en"/"und"), or null. */
    String getPostLanguage(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical == null) return null;
            Object language = fieldByName(canonical, CANONICAL_LANGUAGE_FIELD);
            return language instanceof String text ? text : null;
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    /** True when the post carries at least one media element. */
    boolean getPostHasMedia(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical == null) return false;
            Object media = fieldByName(canonical, CANONICAL_MEDIA_FIELD);
            return media instanceof java.util.List<?> list && !list.isEmpty();
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return false;
        }
    }

    /** The post's hashtag texts (without '#'), or null when unavailable. */
    java.util.List<String> getPostHashtags(Object post) {
        try {
            Object canonical = findCanonicalPost(post);
            if (canonical == null) return null;
            Object entityList = fieldValueOfType(canonical, ENTITY_LIST_CLASS);
            if (entityList == null) return null;
            java.util.List<?> hashtags = listFieldAt(entityList, 3);
            if (hashtags == null || hashtags.isEmpty()) return null;
            java.util.List<String> texts = new java.util.ArrayList<>();
            for (Object hashtag : hashtags) {
                if (hashtag == null) continue;
                Object text = null;
                if (hashtag.getClass().getName().equals(HASHTAG_CLASS)) {
                    text = fieldByName(hashtag, HASHTAG_TEXT_FIELD);
                } else {
                    for (java.lang.reflect.Field field : allFields(hashtag.getClass())) {
                        Object value = readField(field, hashtag);
                        if (value instanceof String) {
                            text = value;
                            break;
                        }
                    }
                }
                if (text instanceof String value && !value.isEmpty()) {
                    texts.add(value);
                }
            }
            return texts.isEmpty() ? null : texts;
        } catch (RuntimeException | ReflectiveOperationException exception) {
            return null;
        }
    }

    Object getContentDisclosure(Object post) {
        return null;
    }

    boolean hasAiGeneratedDisclosure(Object disclosure) {
        return false;
    }

    Object getAiDetectionSource(Object disclosure) {
        return null;
    }
}
