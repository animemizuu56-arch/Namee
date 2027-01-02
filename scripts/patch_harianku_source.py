#!/usr/bin/env python3
import os
from pathlib import Path
import re

root = Path(".build/harianku/harianku-android")
gradle = root / "app/build.gradle.kts"
text = gradle.read_text()
old_version = 'versionName = "2.4"'
if old_version not in text:
    raise SystemExit("Expected Harianku 2.4 version declaration was not found")
text = text.replace(old_version, 'versionName = "2.3"', 1)

# Remove the compromised, hard-coded release signing configuration from the extracted build.
text, count = re.subn(
    r'\n    signingConfigs \{\n        create\("release"\) \{.*?\n        \}\n    \}\n',
    '\n',
    text,
    count=1,
    flags=re.S,
)
if count != 1:
    raise SystemExit("Expected release signing block was not found")
text = text.replace('            signingConfig = signingConfigs.getByName("release")\n', "")

# Optional release signing is enabled only when a private key is supplied by CI secrets.
if os.environ.get("HARIANKU_KEYSTORE"):
    signing = '''    signingConfigs {
        create("release") {
            val signingStore = System.getenv("HARIANKU_KEYSTORE")
                ?: throw GradleException("HARIANKU_KEYSTORE is required")
            storeFile = file(signingStore)
            storeType = "PKCS12"
            storePassword = System.getenv("HARIANKU_STORE_PASSWORD")
                ?: throw GradleException("HARIANKU_STORE_PASSWORD is required")
            keyAlias = "harianku-release"
            keyPassword = System.getenv("HARIANKU_KEY_PASSWORD")
                ?: throw GradleException("HARIANKU_KEY_PASSWORD is required")
        }
    }

'''
    text = text.replace("    buildTypes {\n", signing + "    buildTypes {\n", 1)
    text = text.replace('        release {\n', '        release {\n            signingConfig = signingConfigs.getByName("release")\n', 1)
gradle.write_text(text)

# The release keystore was embedded in the public source archive; never carry it into a build.
keystore = root / "app/keystore/harianku-release.jks"
if keystore.exists():
    keystore.unlink()

# An explicitly empty reminder list must stay empty; defaults apply only on first install.
reminders = root / "app/src/main/java/id/affmstudio/harianku/Reminders.kt"
text = reminders.read_text()
old = '''        if (raw != null) try {
            val a = JSONArray(raw)
            for (i in 0 until a.length()) {
                val o = a.optJSONObject(i) ?: continue
                val t = o.optString("t")
                if (D.isTime(t)) out.add(t to o.optBoolean("on", true))
            }
        } catch (_: Exception) {
        }
        if (out.isEmpty()) return DEFAULT.map { it to true }
        return out.sortedBy { it.first }'''
new = '''        if (raw == null) return DEFAULT.map { it to true }
        val a = try { JSONArray(raw) } catch (_: Exception) {
            return DEFAULT.map { it to true }
        }
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val t = o.optString("t")
            if (D.isTime(t)) out.add(t to o.optBoolean("on", true))
        }
        return out.sortedBy { it.first }'''
if old not in text:
    raise SystemExit("Expected Daily.list implementation was not found")
reminders.write_text(text.replace(old, new, 1))

# Regression test: deleting every reminder must not silently recreate the defaults.
test = root / "app/src/test/java/id/affmstudio/harianku/DailyEmptyTest.kt"
test.write_text('''package id.affmstudio.harianku

import android.app.AlarmManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DailyEmptyTest {
    private lateinit var app: android.content.Context

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("harianku-daily", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun removingEveryReminderKeepsTheListEmpty() {
        val defaults = Daily.list(app).map { it.first }
        assertTrue(defaults.isNotEmpty())
        defaults.forEach { Daily.remove(app, it) }

        assertTrue(Daily.list(app).isEmpty())
        val alarms = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms
        assertTrue(alarms.isEmpty())

        assertTrue(Daily.add(app, "09:30"))
        assertEquals(listOf("09:30"), Daily.list(app).map { it.first })
    }

    @Test
    fun corruptStoredSettingsRestoreTheDefaults() {
        app.getSharedPreferences("harianku-daily", android.content.Context.MODE_PRIVATE)
            .edit().putString("times", "not-json").commit()
        assertEquals(Daily.DEFAULT, Daily.list(app).map { it.first })
    }
}
''')
print("Patched versionName=2.3, removed embedded release signing material from build output, fixed empty daily reminders, and added regression test.")
