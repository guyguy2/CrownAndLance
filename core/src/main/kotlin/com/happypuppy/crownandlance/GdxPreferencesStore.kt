package com.happypuppy.crownandlance

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences

class GdxPreferencesStore(
    private val prefName: String = "crownandlance_prefs",
) : PreferencesStore {
    private val prefs: Preferences by lazy { Gdx.app.getPreferences(prefName) }

    override fun getString(key: String, defaultValue: String): String =
        prefs.getString(key, defaultValue)

    override fun putString(key: String, value: String) {
        prefs.putString(key, value)
    }

    override fun flush() {
        prefs.flush()
    }
}
