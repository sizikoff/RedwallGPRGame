package com.amicus.redwallgprgame;

import android.content.Context;
import android.content.SharedPreferences;

public class RelationshipStore {
    private static final String PREFS_NAME = "relationship_store";
    private static final String KEY_PREFIX = "relationship_";

    private final SharedPreferences prefs;

    public RelationshipStore(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public int getLevel(String characterName) {
        if (characterName == null) return 0;
        return prefs.getInt(KEY_PREFIX + characterName, 0);
    }

    public void setLevel(String characterName, int level) {
        if (characterName == null) return;
        prefs.edit().putInt(KEY_PREFIX + characterName, level).apply();
    }

    public void resetLevel(String characterName) {
        setLevel(characterName, 0);
    }

    public void resetAll() {
        prefs.edit().clear().apply();
    }
}

