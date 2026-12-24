package app.morphe.extension.newx.timeline;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Keyword username matching must cover every related author
 * (poster + retweeter + original author + quoted author) and both
 * the @handle and the display name (SPEC section 63, BUILD B64).
 * Collects display names / screen names of ALL canonical posts
 * (com.x.models.v0) reachable from the timeline item, joined with
 * '\n'. The BFS expands THROUGH canonical posts (stopping at the
 * first canonical can hide a nested reposted canonical), depth 8,
 * plus explicit ContextualPost routes (s1.d rePostedPost -> q8.a,
 * s1.c/l quoted -> canonical field b). Reflection only;
 * fail-open (null).
 */
public final class AuthorNamesForFilter {
    private AuthorNamesForFilter() {}

    public static String allDisplayNames(Object post) {
        return collect(post, true);
    }

    public static String allScreenNames(Object post) {
        return collect(post, false);
    }

    private static String collect(Object post, boolean display) {
        try {
            List<Object> canonicals = findAllCanonicalPosts(post);
            Set<String> names = new LinkedHashSet<String>();
            for (Object canonical : canonicals) {
                try {
                    Object author = fieldByName(canonical, "f");
                    if (author == null) continue;
                    // The author (v0.f, com.x.models.oh) IS the user
                    // model (g5 MinimalUser / i8 ProfileUser / tg);
                    // display name is getName() (field c), screen name
                    // E() (field b). Reading author.a.c instead always
                    // yields null: author.a is the UserIdentifier (gh),
                    // not a user wrapper (verified on device).
                    Method m = author.getClass().getMethod(display ? "getName" : "E");
                    Object value = m.invoke(author);
                    String name = value instanceof String ? (String) value : null;
                    if (name != null && !name.isEmpty()) names.add(name);
                } catch (Throwable ignored) {
                    // skip this author, keep the rest
                }
            }
            String joined = null;
            if (!names.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (String name : names) {
                    if (sb.length() > 0) sb.append('\n');
                    sb.append(name);
                }
                joined = sb.toString();
            }
            return joined;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static List<Object> findAllCanonicalPosts(Object root) {
        List<Object> result = new ArrayList<Object>();
        Set<Object> seenCanonical =
                Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        if (root == null) return result;
        ArrayDeque<Object> queue = new ArrayDeque<Object>();
        Set<Object> visited =
                Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        queue.add(root);
        int depth = 0;
        while (!queue.isEmpty() && depth <= 8 && visited.size() < 12000) {
            int levelSize = queue.size();
            for (int i = 0; i < levelSize; i++) {
                Object current = queue.poll();
                if (current == null || !visited.add(current)) continue;
                Class<?> type = current.getClass();
                String typeName = type.getName();
                if (typeName.equals("com.x.models.v0")
                        && seenCanonical.add(current)) {
                    result.add(current);
                    // Do NOT stop here; a reposted/quoted canonical
                    // may be nested under this one.
                }
                if (typeName.equals("com.x.models.s1")) {
                    addExplicit(current, "d", "a", result, seenCanonical);
                    addExplicit(current, "c", "b", result, seenCanonical);
                    addExplicit(current, "l", "b", result, seenCanonical);
                }
                if (!typeName.startsWith("com.x.models.")) continue;
                for (Field field : allFields(type)) {
                    Object value;
                    try {
                        field.setAccessible(true);
                        value = field.get(current);
                    } catch (Throwable ignored) {
                        continue;
                    }
                    if (value == null) continue;
                    if (value instanceof List) {
                        for (Object element : (List<?>) value) {
                            if (element != null && !isLeaf(element)) queue.add(element);
                        }
                    } else if (!isLeaf(value)) {
                        queue.add(value);
                    }
                }
            }
            depth++;
        }
        return result;
    }

    private static void addExplicit(Object contextual, String field,
            String innerField, List<Object> result, Set<Object> seen) {
        try {
            Object holder = fieldByName(contextual, field);
            if (holder == null) return;
            Object canonical = fieldByName(holder, innerField);
            if (canonical != null
                    && canonical.getClass().getName().equals("com.x.models.v0")
                    && seen.add(canonical)) {
                result.add(canonical);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isLeaf(Object value) {
        return value instanceof String
                || value instanceof Number
                || value instanceof Boolean
                || value instanceof Enum;
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> fields = new ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) fields.add(f);
            }
        }
        return fields;
    }

    private static Object fieldByName(Object target, String name) throws Exception {
        for (Class<?> c = target.getClass(); c != null && c != Object.class;
                c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException ignored) {
                // try superclass
            }
        }
        return null;
    }
}
