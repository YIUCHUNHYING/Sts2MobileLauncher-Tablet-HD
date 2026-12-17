package com.godot.game;

import android.content.Context;
import java.util.List;
import java.util.Set;
import org.json.JSONObject;

public final class ExtraSettingsRepository {
    public interface ThrowingSupplier<T> {
        T run() throws Exception;
    }

    public static final class ModEntry {
        public String modId;
        public String displayName;
        public String category;
        public String version;
        public String authors;
        public String description;
        public List<String> dependencies;
    }

    public static final class ModProfile {
        public String id;
        public String name;
        public Set<String> enabledModIds;
    }

    public static final class ModProfileState {
        public String activeProfileId;
        public List<ModProfile> profiles;
    }

    public ExtraSettingsRepository(Context context) {}
    public JSONObject loadSettingsJson() { return new JSONObject(); }
    public List<ModEntry> listInstalledModManifests() { return null; }
    public boolean isModDisabled(JSONObject settings, ModEntry entry) { return false; }
    public boolean isModDisabled(JSONObject settings, String modId) { return false; }
    public void setModsEnabled(List<ModEntry> modEntries, boolean enabled) {}
    public ModProfile createModProfileFromCurrent(String name) { return null; }
    public void applyModProfile(String profileId) {}
    public ModProfileState loadModProfileState() { return null; }
}
