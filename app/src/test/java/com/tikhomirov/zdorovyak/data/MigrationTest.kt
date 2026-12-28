package com.tikhomirov.zdorovyak.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Обновление базы 0.1.0 → 0.2.0 не теряет данные и правильно помечает источники продуктов. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate1to2() {
        helper.createDatabase("m.db", 1).apply {
            execSQL("INSERT INTO food_item (name, kcal100, protein100, fat100, carbs100, barcode, lastUsed) VALUES ('Творог с пачки', 121, 17, 5, 2, NULL, 1)")
            execSQL("INSERT INTO food_item (name, kcal100, protein100, fat100, carbs100, barcode, lastUsed) VALUES ('Кефир', 53, 3, 2.5, 4, '4600000000001', 1)")
            execSQL("INSERT INTO food_item (name, kcal100, protein100, fat100, carbs100, barcode, lastUsed) VALUES ('плов', 190, 6, 9, 21, NULL, 1)")
            execSQL("INSERT INTO food (day, time, meal, name, grams, kcal, protein, fat, carbs, source, barcode) VALUES (1, 1, 'Обед', 'плов', 300, 570, 18, 27, 63, 'photo', NULL)")
            close()
        }
        val db = helper.runMigrationsAndValidate("m.db", 2, true, AppDatabase.MIGRATION_1_2)
        val c = db.query("SELECT name, source FROM food_item ORDER BY name")
        val got = buildMap { while (c.moveToNext()) put(c.getString(0), c.getString(1)) }
        assertEquals(mapOf("Кефир" to "off", "Творог с пачки" to "user", "плов" to "ai"), got)
        val f = db.query("SELECT COUNT(*) FROM food"); f.moveToFirst()
        assertEquals(1, f.getInt(0))
    }

    @Test fun migrate2to3() {
        helper.createDatabase("m3.db", 2).apply {
            execSQL("INSERT INTO weight (day, weightKg, bodyFatPct, note) VALUES (20000, 92.5, NULL, '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m3.db", 3, true, AppDatabase.MIGRATION_2_3)
        val w = db.query("SELECT COUNT(*) FROM weight"); w.moveToFirst()
        assertEquals(1, w.getInt(0))
        db.execSQL("INSERT INTO lab_report (day, lab, title, filePath, mime, addedAt) VALUES (20400, 'Инвитро', 'Биохимия', '', 'application/pdf', 1)")
        val r = db.query("SELECT COUNT(*) FROM lab_result"); r.moveToFirst()
        assertEquals(0, r.getInt(0))
    }

    @Test fun migrate3to4() {
        helper.createDatabase("m4.db", 3).apply {
            execSQL("INSERT INTO workout (day, startedAt, finishedAt, dayName, calibration, note) VALUES (20400, 1, 2, 'A', 0, '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m4.db", 4, true, AppDatabase.MIGRATION_3_4)
        val w = db.query("SELECT COUNT(*) FROM workout"); w.moveToFirst()
        assertEquals(1, w.getInt(0))
        db.execSQL("INSERT INTO training_mark (day, status, note, createdAt) VALUES (20401, 'SKIPPED', '', 1)")
        val m = db.query("SELECT status FROM training_mark WHERE day = 20401"); m.moveToFirst()
        assertEquals("SKIPPED", m.getString(0))
    }

    @Test fun migrate4to5() {
        helper.createDatabase("m5.db", 4).apply {
            execSQL("INSERT INTO weight (day, weightKg, bodyFatPct, note) VALUES (20400, 95.0, NULL, '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m5.db", 5, true, AppDatabase.MIGRATION_4_5)
        val w = db.query("SELECT COUNT(*) FROM weight"); w.moveToFirst()
        assertEquals(1, w.getInt(0))
        db.execSQL("INSERT INTO body_photo (day, pose, filePath, takenAt) VALUES (20400, 'FRONT', '/x.jpg', 1)")
        val p = db.query("SELECT pose FROM body_photo"); p.moveToFirst()
        assertEquals("FRONT", p.getString(0))
    }

    @Test fun migrate5to6() {
        helper.createDatabase("m6.db", 5).apply {
            execSQL("INSERT INTO food (day, time, meal, name, grams, kcal, protein, fat, carbs, source, barcode) VALUES (20400, 1, 'Ужин', 'Шоколад', 50, 270, 3, 15, 28, 'manual', NULL)")
            close()
        }
        val db = helper.runMigrationsAndValidate("m6.db", 6, true, AppDatabase.MIGRATION_5_6)
        val f = db.query("SELECT name, why FROM food"); f.moveToFirst()
        assertEquals("Шоколад", f.getString(0))
        assertEquals(true, f.isNull(1))
        db.execSQL("UPDATE food SET why = 'STRESS'")
        db.execSQL("INSERT INTO pause_log (day, time, hunger, feeling, need, altId, outcome, note) VALUES (20400, 1, 3, 'Напряжение', 'CALM', 'walk', 'LET_GO', '')")
        val p = db.query("SELECT outcome FROM pause_log"); p.moveToFirst()
        assertEquals("LET_GO", p.getString(0))
    }

    @Test fun migrate6to7() {
        helper.createDatabase("m7.db", 6).apply {
            execSQL("INSERT INTO weight (day, weightKg, bodyFatPct, note) VALUES (20400, 117.0, NULL, '')")
            close()
        }
        val db = helper.runMigrationsAndValidate("m7.db", 7, true, AppDatabase.MIGRATION_6_7)
        val w = db.query("SELECT weightKg FROM weight"); w.moveToFirst()
        assertEquals(117.0, w.getDouble(0), 0.0)
        db.execSQL("INSERT INTO bp_reading (day, time, slot, sys, dia, pulse) VALUES (20400, 1, 'AM', 138, 88, NULL)")
        db.execSQL("INSERT INTO glucose_reading (day, mmol, time) VALUES (20400, 5.6, 1)")
        val b = db.query("SELECT sys FROM bp_reading"); b.moveToFirst()
        assertEquals(138, b.getInt(0))
    }
}
