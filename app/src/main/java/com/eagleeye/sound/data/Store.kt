package com.eagleeye.sound.data

import android.content.Context
import com.eagleeye.sound.car.CarStyle
import org.json.JSONArray
import org.json.JSONObject

/** All user data stays in this app's private storage. */
class Store(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("eagle", Context.MODE_PRIVATE)

    var setup: SoundSetup
        get() = prefs.getString("setup", null)?.let { runCatching { decode(JSONObject(it)) }.getOrNull() }
            ?: SoundSetup()
        set(value) = prefs.edit().putString("setup", encode(value).toString()).apply()

    var lastAddress: String?
        get() = prefs.getString("address", null)
        set(value) = prefs.edit().putString("address", value).apply()

    var autoReconnect: Boolean
        get() = prefs.getBoolean("autoReconnect", true)
        set(value) = prefs.edit().putBoolean("autoReconnect", value).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean("keepScreenOn", false)
        set(value) = prefs.edit().putBoolean("keepScreenOn", value).apply()

    var darkTheme: Boolean
        get() = prefs.getBoolean("darkTheme", true)
        set(value) = prefs.edit().putBoolean("darkTheme", value).apply()

    /** Dashboard cards the user switched off. */
    var hiddenCards: Set<String>
        get() = prefs.getStringSet("hiddenCards", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("hiddenCards", value).apply()

    var carStyle: CarStyle
        get() = CarStyle(
            paint = prefs.getInt("paint", 0xF4F6F9),
            rim = prefs.getInt("rim", 0xB9C0CA),
            kit = prefs.getInt("kit", CarStyle.SPORT),
            plate = prefs.getString("plate", "HU-764") ?: "HU-764",
            blackRoof = prefs.getBoolean("blackRoof", false),
        )
        set(s) = prefs.edit().putInt("paint", s.paint).putInt("rim", s.rim)
            .putInt("kit", s.kit).putString("plate", s.plate)
            .putBoolean("blackRoof", s.blackRoof).apply()

    var showPhoto: Boolean
        get() = prefs.getBoolean("showPhoto", false)
        set(value) = prefs.edit().putBoolean("showPhoto", value).apply()

    var homeAddress: String
        get() = prefs.getString("homeAddress", "") ?: ""
        set(value) = prefs.edit().putString("homeAddress", value).apply()

    var workAddress: String
        get() = prefs.getString("workAddress", "") ?: ""
        set(value) = prefs.edit().putString("workAddress", value).apply()

    var driverName: String
        get() = prefs.getString("driverName", "Muhammad Ahsan") ?: ""
        set(value) = prefs.edit().putString("driverName", value).apply()

    var greeting: Boolean
        get() = prefs.getBoolean("greeting", true)
        set(value) = prefs.edit().putBoolean("greeting", value).apply()

    var welcomeText: String
        get() = prefs.getString("welcomeText", null)
            ?: "{greeting}\nWelcome, {name}\nYour journey begins\nFasten your seat belt, sit back and enjoy\nMay every road be smooth and every turn be kind\nDrive with care and arrive with a smile\nHave a safe and beautiful journey"
        set(value) = prefs.edit().putString("welcomeText", value).apply()

    var voiceName: String
        get() = prefs.getString("voiceName", "") ?: ""
        set(value) = prefs.edit().putString("voiceName", value).apply()

    var setupDone: Boolean
        get() = prefs.getBoolean("setupDone", false)
        set(value) = prefs.edit().putBoolean("setupDone", value).apply()

    var startWithCar: Boolean
        get() = prefs.getBoolean("startWithCar", false)
        set(value) = prefs.edit().putBoolean("startWithCar", value).apply()

    var carDevice: String
        get() = prefs.getString("carDevice", "") ?: ""
        set(value) = prefs.edit().putString("carDevice", value).apply()

    var carDeviceName: String
        get() = prefs.getString("carDeviceName", "") ?: ""
        set(value) = prefs.edit().putString("carDeviceName", value).apply()

    var beltReminder: Boolean
        get() = prefs.getBoolean("beltReminder", true)
        set(value) = prefs.edit().putBoolean("beltReminder", value).apply()

    var speedVoice: Boolean
        get() = prefs.getBoolean("speedVoice", true)
        set(value) = prefs.edit().putBoolean("speedVoice", value).apply()

    /** Live map and outside temperature. Off until the driver turns it on. */
    var online: Boolean
        get() = prefs.getBoolean("online", false)
        set(value) = prefs.edit().putBoolean("online", value).apply()

    var startSound: String
        get() = prefs.getString("startSound", "Chime") ?: "Chime"
        set(value) = prefs.edit().putString("startSound", value).apply()

    var waveStyle: String
        get() = prefs.getString("waveStyle", "Hills") ?: "Hills"
        set(value) = prefs.edit().putString("waveStyle", value).apply()

    /** True after "Turn off", until the driver opens the app again. */
    var paused: Boolean
        get() = prefs.getBoolean("paused", false)
        set(value) = prefs.edit().putBoolean("paused", value).apply()

    var speedLimit: Int
        get() = prefs.getInt("speedLimit", 100)
        set(value) = prefs.edit().putInt("speedLimit", value).apply()

    var autoSpin: Boolean
        get() = prefs.getBoolean("autoSpin", false)
        set(value) = prefs.edit().putBoolean("autoSpin", value).apply()

    /** Safety limit: the app never sends a volume above this. */
    var maxVolume: Int
        get() = prefs.getInt("maxVolume", 32)
        set(value) = prefs.edit().putInt("maxVolume", value).apply()

    var presets: List<Preset>
        get() = runCatching {
            val array = JSONArray(prefs.getString("presets", "[]"))
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                Preset(o.getString("name"), decode(o))
            }
        }.getOrDefault(emptyList())
        set(value) {
            val array = JSONArray()
            value.forEach { array.put(encode(it.setup).put("name", it.name)) }
            prefs.edit().putString("presets", array.toString()).apply()
        }

    private fun encode(s: SoundSetup) = JSONObject()
        .put("volume", s.volume)
        .put("bass", s.bass)
        .put("eq", s.eq.name)
        .put("lightsOn", s.lightsOn)
        .put("pattern", s.pattern.name)
        .put("color", s.color)

    private fun decode(o: JSONObject) = SoundSetup(
        volume = o.getInt("volume"),
        bass = o.getInt("bass"),
        eq = EqPreset.valueOf(o.getString("eq")),
        lightsOn = o.getBoolean("lightsOn"),
        pattern = LightPattern.valueOf(o.getString("pattern")),
        color = o.getInt("color"),
    )
}
