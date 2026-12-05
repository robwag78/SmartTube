package com.liskovsoft.smartyoutubetv2.common.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup;
import com.liskovsoft.mediaserviceinterfaces.data.ItemGroup.Item;
import com.liskovsoft.smartyoutubetv2.common.app.presenters.dialogs.menu.providers.channelgroup.ChannelGroupServiceWrapper;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Import browser group backups without importing credentials or replacing app settings. */
public final class TubeFlowGroupImport {
    private static final int MAX_BYTES = 16 * 1024 * 1024;
    private static final String CHANNEL_ID = "UC[A-Za-z0-9_-]{22}";

    public static final class Result {
        public final List<ItemGroup> groups = new ArrayList<>();
        final Map<String, JSONArray> rulesByLocalGroup = new LinkedHashMap<>();
        public int activeRules;
        public int unresolved, empty, existing, updated, addedChannels;
    }

    private static final class Group {
        String name, parent, path;
        JSONArray rules;
        final Map<String, Item> channels = new LinkedHashMap<>();
    }

    private static String path(String id, Map<String, Group> groups) {
        List<String> names = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        while (!id.isEmpty()) {
            Group g = groups.get(id);
            if (g == null || !visited.add(id) || visited.size() > 64)
                throw new IllegalArgumentException("Invalid group hierarchy");
            names.add(0, g.name);
            id = g.parent;
        }
        StringBuilder title = new StringBuilder("TubeFlow: ");
        for (String name : names) {
            if (title.length() > 10) title.append(" / ");
            title.append(name);
        }
        return title.toString();
    }

    private static JSONObject read(InputStream in) throws Exception {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) {
                if (out.size() + n > MAX_BYTES) throw new IllegalArgumentException("Backup too large");
                out.write(buffer, 0, n);
            }
            return new JSONObject(out.toString("UTF-8"));
        }
    }

    public static Result importFile(File file, ChannelGroupServiceWrapper service) throws Exception {
        try (InputStream input = new FileInputStream(file)) {
            return importStream(input, service);
        }
    }

    public static Result importStream(InputStream input, ChannelGroupServiceWrapper service) throws Exception {
        return importGroups(input, service, false);
    }

    public static Result mergeStream(InputStream input, ChannelGroupServiceWrapper service) throws Exception {
        return importGroups(input, service, true);
    }

    private static Result importGroups(InputStream input, ChannelGroupServiceWrapper service,
                                       boolean mergeExisting) throws Exception {
        JSONObject root = read(input);
        JSONArray array = root.getJSONArray("groups");
        JSONObject channels = root.getJSONObject("channels");
        Map<String, Group> groups = new LinkedHashMap<>();
        Set<String> titles = new HashSet<>();
        JSONObject browserRules = mergeExisting ? root.optJSONObject("tfLabsRulesV1") : null;
        Result result = new Result();
        if (array.length() > 1000 || channels.length() > 20000)
            throw new IllegalArgumentException("Too many groups or channels");
        for (int i = 0; i < array.length(); i++) {
            JSONObject record = array.getJSONObject(i);
            String id = record.getString("id");
            Group g = new Group();
            g.name = record.getString("name").trim();
            g.parent = record.isNull("parent") ? "" : record.optString("parent", "");
            if (id.isEmpty() || g.name.isEmpty() || groups.put(id, g) != null)
                throw new IllegalArgumentException("Invalid or duplicate group");
        }
        for (String id : groups.keySet()) {
            Group g = groups.get(id);
            g.path = path(id, groups);
            if (browserRules != null) {
                g.rules = new JSONArray();
                JSONArray source = browserRules.optJSONArray(id);
                if (source != null) {
                    for (int i = 0; i < Math.min(source.length(), 100); i++) {
                        JSONObject rule = source.optJSONObject(i);
                        if (rule != null && !rule.optString("name").trim().isEmpty()) g.rules.put(rule);
                    }
                }
            }
            if (!titles.add(g.path)) throw new IllegalArgumentException("Duplicate group path: " + g.path);
        }
        for (Iterator<String> it = channels.keys(); it.hasNext();) {
            String key = it.next();
            JSONObject c = channels.getJSONObject(key);
            JSONArray membership = c.optJSONArray("groups");
            if (membership == null || membership.length() == 0) continue;
            String id = c.optString("channelId", "");
            String canonical = key.startsWith("/channel/") ? key.substring(9) : "";
            if (!id.matches(CHANNEL_ID)) id = canonical;
            if (!id.matches(CHANNEL_ID) || (canonical.matches(CHANNEL_ID) && !canonical.equals(id))) {
                result.unresolved++;
                continue;
            }
            Item item = service.createChannel(c.optString("name", id), null, id);
            for (int j = 0; j < membership.length(); j++) {
                String groupId = membership.getString(j);
                if (!groups.containsKey(groupId)) throw new IllegalArgumentException("Unknown group ID");
                while (!groupId.isEmpty()) {
                    Group g = groups.get(groupId);
                    g.channels.put(id, item);
                    groupId = g.parent;
                }
            }
        }
        // Validate the source hierarchy before updating any local group.
        List<Group> ordered = new ArrayList<>(groups.values());
        java.util.Collections.sort(ordered, (a, b) -> a.path.compareToIgnoreCase(b.path));
        for (Group g : ordered) {
            ItemGroup current = service.findChannelGroupByTitle(g.path);
            if (current != null) {
                rememberRules(result, current, g.rules);
                if (!mergeExisting || !mergeChannels(service, current, g.channels, result)) {
                    result.existing++;
                }
                continue;
            }
            if (g.channels.isEmpty()) { result.empty++; continue; }
            ItemGroup target = service.createChannelGroup(g.path, null, new ArrayList<>(g.channels.values()));
            service.addChannelGroup(target);
            result.groups.add(target);
            rememberRules(result, target, g.rules);
        }
        return result;
    }

    private static void rememberRules(Result result, ItemGroup group, JSONArray rules) {
        if (rules != null && group.getId() != null) {
            result.rulesByLocalGroup.put(group.getId(), rules);
            result.activeRules += rules.length();
        }
    }

    public static void saveRules(Context context, Result result) {
        SharedPreferences.Editor editor = rulesPreferences(context).edit();
        for (Map.Entry<String, JSONArray> entry : result.rulesByLocalGroup.entrySet()) {
            editor.putString(entry.getKey(), entry.getValue().toString());
        }
        editor.apply();
    }

    public static JSONArray getRules(Context context, String groupId) {
        if (groupId == null) return new JSONArray();
        try {
            return new JSONArray(rulesPreferences(context).getString(groupId, "[]"));
        } catch (org.json.JSONException ignored) {
            return new JSONArray();
        }
    }

    private static SharedPreferences rulesPreferences(Context context) {
        return context.getSharedPreferences("tubeflow_group_filter_rules", Context.MODE_PRIVATE);
    }

    private static boolean mergeChannels(ChannelGroupServiceWrapper service, ItemGroup group,
                                         Map<String, Item> channels, Result result) {
        String[] currentIds = service.findChannelIdsForGroup(group.getId());
        Set<String> known = new HashSet<>();
        if (currentIds != null) {
            known.addAll(Arrays.asList(currentIds));
        }
        int added = 0;
        for (Map.Entry<String, Item> channel : channels.entrySet()) {
            if (known.add(channel.getKey())) {
                group.add(channel.getValue());
                added++;
            }
        }
        if (added == 0) {
            return false;
        }
        service.addChannelGroup(group);
        result.updated++;
        result.addedChannels += added;
        return true;
    }

    private TubeFlowGroupImport() {}
}
