package com.smartalarm.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.smartalarm.domain.model.Alarm
import com.smartalarm.domain.model.AlarmState
import com.smartalarm.domain.model.AudioHapticProfile
import com.smartalarm.domain.model.Challenge
import com.smartalarm.domain.model.ChallengeBinding
import com.smartalarm.domain.model.ChallengeConfig
import com.smartalarm.domain.model.ChallengeType
import com.smartalarm.domain.model.CompositeMode
import com.smartalarm.domain.model.SnoozePolicy
import org.json.JSONArray
import org.json.JSONObject

class AlarmDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_ALARMS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_HOUR INTEGER NOT NULL,
                $COL_MINUTE INTEGER NOT NULL,
                $COL_LABEL TEXT NOT NULL,
                $COL_ENABLED INTEGER NOT NULL,
                $COL_DAYS_CSV TEXT NOT NULL,
                $COL_SPONTANEOUS INTEGER NOT NULL,
                $COL_ZONE_ID TEXT NOT NULL,
                $COL_RINGTONE_URI TEXT,
                $COL_VOLUME_PERCENT INTEGER NOT NULL,
                $COL_CRESCENDO INTEGER NOT NULL,
                $COL_VIBRATE INTEGER NOT NULL,
                $COL_SNOOZE_ENABLED INTEGER NOT NULL,
                $COL_SNOOZE_DURATION INTEGER NOT NULL,
                $COL_SNOOZE_MAX_COUNT INTEGER NOT NULL,
                $COL_CHALLENGE_JSON TEXT NOT NULL,
                $COL_STATE TEXT NOT NULL,
                $COL_EXTRA_OPTIONS_JSON TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_CHALLENGE_POOL (
                $COL_ID TEXT PRIMARY KEY,
                $COL_TITLE TEXT NOT NULL,
                $COL_TYPE TEXT NOT NULL,
                $COL_ACTIVE INTEGER NOT NULL,
                $COL_CATALOG_ITEM_ID TEXT,
                $COL_PARAMS_JSON TEXT NOT NULL
            )
            """.trimIndent()
        )

        seedInitialPool(db)
        seedInitialAlarms(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_ALARMS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CHALLENGE_POOL")
        onCreate(db)
    }

    private fun seedInitialPool(db: SQLiteDatabase) {
        val defaults = listOf(
            Challenge(
                id = "pool_math_easy",
                title = "Quick Math",
                type = ChallengeType.ARITHMETIC,
                isActiveInPool = true,
                parameters = mapOf("difficulty" to "EASY", "count" to "2")
            ),
            Challenge(
                id = "pool_phrase",
                title = "Wake-Up Phrase",
                type = ChallengeType.TEXT_TRANSCRIPTION,
                isActiveInPool = true,
                parameters = mapOf("count" to "1", "caseSensitive" to "true")
            ),
            Challenge(
                id = "pool_coffee_mug",
                title = "Coffee Mug",
                type = ChallengeType.VLM_OBJECT_SCAN,
                isActiveInPool = true,
                catalogItemId = "vlm_coffee_mug"
            ),
            Challenge(
                id = "pool_bathroom_qr",
                title = "Bathroom QR",
                type = ChallengeType.OPTICAL_CODE,
                isActiveInPool = true,
                catalogItemId = "qr_bathroom"
            ),
            Challenge(
                id = "pool_squats",
                title = "15 Squats",
                type = ChallengeType.PHYSICAL_MOTION,
                isActiveInPool = true,
                catalogItemId = "motion_squats_15"
            ),
            Challenge(
                id = "pool_memory_game",
                title = "Memory Game",
                type = ChallengeType.COGNITIVE_PUZZLE,
                isActiveInPool = false,
                parameters = mapOf("count" to "1")
            )
        )
        defaults.forEach { insertChallengeInternal(db, it) }
    }

    private fun seedInitialAlarms(db: SQLiteDatabase) {
        val starters = listOf(
            Alarm(
                id = "seed_alarm_1",
                hour = 7,
                minute = 30,
                label = "Normal volume",
                isEnabled = true,
                daysOfWeek = setOf(1, 2, 3, 4, 5),
                isSpontaneousRandom = true,
                challengeBinding = ChallengeBinding.SpontaneousPool,
                state = AlarmState.SCHEDULED
            ),
            Alarm(
                id = "seed_alarm_2",
                hour = 9,
                minute = 15,
                label = "Weekends",
                isEnabled = false,
                daysOfWeek = setOf(6, 7),
                isSpontaneousRandom = true,
                challengeBinding = ChallengeBinding.SpontaneousPool,
                state = AlarmState.DISABLED
            ),
            Alarm(
                id = "seed_alarm_3",
                hour = 8,
                minute = 15,
                label = "Lab Morning",
                isEnabled = true,
                daysOfWeek = setOf(1, 3, 5),
                isSpontaneousRandom = false,
                challengeBinding = ChallengeBinding.Single(
                    ChallengeConfig(
                        type = ChallengeType.ARITHMETIC,
                        parameters = mapOf("difficulty" to "EASY", "count" to "2")
                    )
                ),
                state = AlarmState.SCHEDULED
            )
        )
        starters.forEach { upsertAlarmInternal(db, it) }
    }

    // --- Alarms CRUD ---

    fun getAllAlarms(): List<Alarm> {
        val result = mutableListOf<Alarm>()
        readableDatabase.query(
            TABLE_ALARMS,
            null,
            null,
            null,
            null,
            null,
            "$COL_HOUR ASC, $COL_MINUTE ASC"
        ).use { c ->
            while (c.moveToNext()) result.add(cursorToAlarm(c))
        }
        return result
    }

    fun getAlarmById(id: String): Alarm? {
        readableDatabase.query(
            TABLE_ALARMS,
            null,
            "$COL_ID = ?",
            arrayOf(id),
            null,
            null,
            null
        ).use { c ->
            return if (c.moveToFirst()) cursorToAlarm(c) else null
        }
    }

    fun upsertAlarm(alarm: Alarm) {
        upsertAlarmInternal(writableDatabase, alarm)
    }

    fun updateAlarmEnabledAndState(id: String, isEnabled: Boolean, state: AlarmState) {
        val values = ContentValues().apply {
            put(COL_ENABLED, if (isEnabled) 1 else 0)
            put(COL_STATE, state.name)
        }
        writableDatabase.update(TABLE_ALARMS, values, "$COL_ID = ?", arrayOf(id))
    }

    fun deleteAlarm(id: String) {
        writableDatabase.delete(TABLE_ALARMS, "$COL_ID = ?", arrayOf(id))
    }

    // --- Challenge Pool CRUD ---

    fun getAllChallenges(): List<Challenge> {
        val result = mutableListOf<Challenge>()
        readableDatabase.query(TABLE_CHALLENGE_POOL, null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) result.add(cursorToChallenge(c))
        }
        return result
    }

    fun updateChallengeActive(id: String, isActive: Boolean) {
        val values = ContentValues().apply { put(COL_ACTIVE, if (isActive) 1 else 0) }
        writableDatabase.update(TABLE_CHALLENGE_POOL, values, "$COL_ID = ?", arrayOf(id))
    }

    private fun insertChallengeInternal(db: SQLiteDatabase, challenge: Challenge) {
        val values = ContentValues().apply {
            put(COL_ID, challenge.id)
            put(COL_TITLE, challenge.title)
            put(COL_TYPE, challenge.type.name)
            put(COL_ACTIVE, if (challenge.isActiveInPool) 1 else 0)
            put(COL_CATALOG_ITEM_ID, challenge.catalogItemId)
            put(COL_PARAMS_JSON, JSONObject(challenge.parameters).toString())
        }
        db.insertWithOnConflict(TABLE_CHALLENGE_POOL, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun upsertAlarmInternal(db: SQLiteDatabase, alarm: Alarm) {
        val values = ContentValues().apply {
            put(COL_ID, alarm.id)
            put(COL_HOUR, alarm.hour)
            put(COL_MINUTE, alarm.minute)
            put(COL_LABEL, alarm.label)
            put(COL_ENABLED, if (alarm.isEnabled) 1 else 0)
            put(COL_DAYS_CSV, alarm.daysOfWeek.sorted().joinToString(","))
            put(COL_SPONTANEOUS, if (alarm.isSpontaneousRandom) 1 else 0)
            put(COL_ZONE_ID, alarm.zoneId)
            put(COL_RINGTONE_URI, alarm.audioHaptic.ringtoneUri)
            put(COL_VOLUME_PERCENT, alarm.audioHaptic.volumePercent)
            put(COL_CRESCENDO, if (alarm.audioHaptic.crescendoEnabled) 1 else 0)
            put(COL_VIBRATE, if (alarm.audioHaptic.vibrate) 1 else 0)
            put(COL_SNOOZE_ENABLED, if (alarm.snoozePolicy.enabled) 1 else 0)
            put(COL_SNOOZE_DURATION, alarm.snoozePolicy.durationMinutes)
            put(COL_SNOOZE_MAX_COUNT, alarm.snoozePolicy.maxCount)
            put(COL_CHALLENGE_JSON, serializeBinding(alarm.challengeBinding))
            put(COL_STATE, alarm.state.name)
            put(COL_EXTRA_OPTIONS_JSON, JSONObject(alarm.extraOptions).toString())
        }
        db.insertWithOnConflict(TABLE_ALARMS, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun cursorToAlarm(c: Cursor): Alarm {
        val daysCsv = c.getString(c.getColumnIndexOrThrow(COL_DAYS_CSV))
        val days = if (daysCsv.isBlank()) {
            emptySet()
        } else {
            daysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        }
        val stateName = c.getString(c.getColumnIndexOrThrow(COL_STATE))
        val state = runCatching { AlarmState.valueOf(stateName) }.getOrDefault(AlarmState.DISABLED)
        val ringtoneIdx = c.getColumnIndexOrThrow(COL_RINGTONE_URI)
        return Alarm(
            id = c.getString(c.getColumnIndexOrThrow(COL_ID)),
            hour = c.getInt(c.getColumnIndexOrThrow(COL_HOUR)),
            minute = c.getInt(c.getColumnIndexOrThrow(COL_MINUTE)),
            label = c.getString(c.getColumnIndexOrThrow(COL_LABEL)),
            isEnabled = c.getInt(c.getColumnIndexOrThrow(COL_ENABLED)) == 1,
            daysOfWeek = days,
            isSpontaneousRandom = c.getInt(c.getColumnIndexOrThrow(COL_SPONTANEOUS)) == 1,
            zoneId = c.getString(c.getColumnIndexOrThrow(COL_ZONE_ID)),
            audioHaptic = AudioHapticProfile(
                ringtoneUri = if (c.isNull(ringtoneIdx)) null else c.getString(ringtoneIdx),
                volumePercent = c.getInt(c.getColumnIndexOrThrow(COL_VOLUME_PERCENT)),
                crescendoEnabled = c.getInt(c.getColumnIndexOrThrow(COL_CRESCENDO)) == 1,
                vibrate = c.getInt(c.getColumnIndexOrThrow(COL_VIBRATE)) == 1
            ),
            snoozePolicy = SnoozePolicy(
                enabled = c.getInt(c.getColumnIndexOrThrow(COL_SNOOZE_ENABLED)) == 1,
                durationMinutes = c.getInt(c.getColumnIndexOrThrow(COL_SNOOZE_DURATION)),
                maxCount = c.getInt(c.getColumnIndexOrThrow(COL_SNOOZE_MAX_COUNT))
            ),
            challengeBinding = deserializeBinding(
                c.getString(c.getColumnIndexOrThrow(COL_CHALLENGE_JSON))
            ),
            state = state,
            extraOptions = deserializeStringMap(
                c.getString(c.getColumnIndexOrThrow(COL_EXTRA_OPTIONS_JSON))
            )
        )
    }

    private fun cursorToChallenge(c: Cursor): Challenge {
        val type = runCatching {
            ChallengeType.valueOf(c.getString(c.getColumnIndexOrThrow(COL_TYPE)))
        }.getOrDefault(ChallengeType.ARITHMETIC)
        val catIdx = c.getColumnIndexOrThrow(COL_CATALOG_ITEM_ID)
        return Challenge(
            id = c.getString(c.getColumnIndexOrThrow(COL_ID)),
            title = c.getString(c.getColumnIndexOrThrow(COL_TITLE)),
            type = type,
            isActiveInPool = c.getInt(c.getColumnIndexOrThrow(COL_ACTIVE)) == 1,
            catalogItemId = if (c.isNull(catIdx)) null else c.getString(catIdx),
            parameters = deserializeStringMap(c.getString(c.getColumnIndexOrThrow(COL_PARAMS_JSON)))
        )
    }

    private fun serializeBinding(binding: ChallengeBinding): String {
        val obj = JSONObject()
        when (binding) {
            ChallengeBinding.SpontaneousPool -> obj.put("kind", "SPONTANEOUS")
            is ChallengeBinding.Single -> {
                obj.put("kind", "SINGLE")
                obj.put("config", serializeConfig(binding.config))
            }
            is ChallengeBinding.Composite -> {
                obj.put("kind", "COMPOSITE")
                obj.put("mode", binding.mode.name)
                val arr = JSONArray()
                binding.steps.forEach { arr.put(serializeConfig(it)) }
                obj.put("steps", arr)
            }
        }
        return obj.toString()
    }

    private fun deserializeBinding(json: String): ChallengeBinding {
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return ChallengeBinding.SpontaneousPool
        return when (obj.optString("kind", "SPONTANEOUS")) {
            "SINGLE" -> ChallengeBinding.Single(deserializeConfig(obj.getJSONObject("config")))
            "COMPOSITE" -> {
                val mode = runCatching { CompositeMode.valueOf(obj.getString("mode")) }
                    .getOrDefault(CompositeMode.ALL_IN_ORDER)
                val arr = obj.optJSONArray("steps") ?: JSONArray()
                val steps = (0 until arr.length()).map { deserializeConfig(arr.getJSONObject(it)) }
                ChallengeBinding.Composite(mode, steps)
            }
            else -> ChallengeBinding.SpontaneousPool
        }
    }

    private fun serializeConfig(config: ChallengeConfig): JSONObject =
        JSONObject().apply {
            put("type", config.type.name)
            if (config.catalogItemId != null) put("catalogItemId", config.catalogItemId)
            put("parameters", JSONObject(config.parameters))
        }

    private fun deserializeConfig(obj: JSONObject): ChallengeConfig {
        val type = runCatching { ChallengeType.valueOf(obj.getString("type")) }
            .getOrDefault(ChallengeType.ARITHMETIC)
        val catId = if (obj.has("catalogItemId") && !obj.isNull("catalogItemId")) {
            obj.getString("catalogItemId")
        } else {
            null
        }
        return ChallengeConfig(
            type = type,
            catalogItemId = catId,
            parameters = deserializeStringMap(obj.optJSONObject("parameters")?.toString().orEmpty())
        )
    }

    private fun deserializeStringMap(json: String): Map<String, String> {
        if (json.isBlank()) return emptyMap()
        val obj = runCatching { JSONObject(json) }.getOrNull() ?: return emptyMap()
        val map = mutableMapOf<String, String>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            map[k] = obj.optString(k, "")
        }
        return map
    }

    companion object {
        private const val DB_NAME = "smart_alarm.db"
        private const val DB_VERSION = 1

        private const val TABLE_ALARMS = "alarms"
        private const val TABLE_CHALLENGE_POOL = "challenge_pool"

        private const val COL_ID = "id"
        private const val COL_HOUR = "hour"
        private const val COL_MINUTE = "minute"
        private const val COL_LABEL = "label"
        private const val COL_ENABLED = "is_enabled"
        private const val COL_DAYS_CSV = "days_csv"
        private const val COL_SPONTANEOUS = "is_spontaneous"
        private const val COL_ZONE_ID = "zone_id"
        private const val COL_RINGTONE_URI = "ringtone_uri"
        private const val COL_VOLUME_PERCENT = "volume_percent"
        private const val COL_CRESCENDO = "crescendo"
        private const val COL_VIBRATE = "vibrate"
        private const val COL_SNOOZE_ENABLED = "snooze_enabled"
        private const val COL_SNOOZE_DURATION = "snooze_duration_min"
        private const val COL_SNOOZE_MAX_COUNT = "snooze_max_count"
        private const val COL_CHALLENGE_JSON = "challenge_binding_json"
        private const val COL_STATE = "state"
        private const val COL_EXTRA_OPTIONS_JSON = "extra_options_json"

        private const val COL_TITLE = "title"
        private const val COL_TYPE = "type"
        private const val COL_ACTIVE = "is_active"
        private const val COL_CATALOG_ITEM_ID = "catalog_item_id"
        private const val COL_PARAMS_JSON = "params_json"
    }
}
