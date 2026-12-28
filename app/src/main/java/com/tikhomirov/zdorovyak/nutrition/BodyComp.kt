package com.tikhomirov.zdorovyak.nutrition

import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Состав тела: % жира и сухая (безжировая) масса — LBM. Чистый Kotlin, покрыт BodyCompTest.
 *
 * Откуда берём % жира, по убыванию доверия к выбору человека:
 *  1. Ручной ввод в профиле (DEXA, калипер, биоимпеданс в клинике).
 *  2. Последнее взвешивание с % жира (весы с биоимпедансом) — не старше [FRESH_DAYS].
 *  3. Формула ВМС США (US Navy) по талии и шее (женщинам — ещё бёдра). Ошибка ≈ ±3–4 п.п.
 *  4. RFM (Woolcott & Bergman, 2018) только по талии и росту. Ошибка больше, ≈ ±5 п.п.
 * Нет ничего — LBM неизвестна, нормы считаются по весу (Миффлин), как раньше.
 */
object BodyComp {
    const val FRESH_DAYS = 90

    enum class Source(val title: String) {
        MANUAL("введён вручную"),
        SCALE("с весов при взвешивании"),
        NAVY("по формуле ВМС США: талия и шея"),
        RFM("по формуле RFM: талия и рост"),
    }

    data class Estimate(val fatPct: Double, val leanKg: Double, val source: Source, val day: Long? = null)

    /** US Navy (Hodgdon & Beckett, 1984), сантиметры. */
    fun navy(sex: Sex, heightCm: Double, waistCm: Double, neckCm: Double, hipsCm: Double? = null): Double? = when (sex) {
        Sex.M -> if (waistCm - neckCm <= 0) null
            else 495 / (1.0324 - 0.19077 * log10(waistCm - neckCm) + 0.15456 * log10(heightCm)) - 450
        Sex.F -> if (hipsCm == null || waistCm + hipsCm - neckCm <= 0) null
            else 495 / (1.29579 - 0.35004 * log10(waistCm + hipsCm - neckCm) + 0.22100 * log10(heightCm)) - 450
    }

    /** Relative Fat Mass: мужчины 64 − 20 × рост/талия, женщины 76 − 20 × рост/талия. */
    fun rfm(sex: Sex, heightCm: Double, waistCm: Double): Double =
        (if (sex == Sex.M) 64.0 else 76.0) - 20 * heightCm / waistCm

    /** Katch-McArdle: основной обмен от сухой массы, не зависит от пола и возраста. */
    fun bmrKatch(leanKg: Double): Double = 370 + 21.6 * leanKg

    private fun sane(p: Double?) = p != null && p.isFinite() && p in 3.0..60.0

    /**
     * Лучшая доступная оценка.
     * @param scaleFat последнее взвешивание с % жира: (день, %)
     * @param waist/neck/hips последние замеры: (день, см)
     */
    fun estimate(
        sex: Sex, heightCm: Int, weightKg: Double, today: Long,
        manualPct: Double? = null,
        scaleFat: Pair<Long, Double>? = null,
        waist: Pair<Long, Double>? = null,
        neck: Pair<Long, Double>? = null,
        hips: Pair<Long, Double>? = null,
    ): Estimate? {
        fun fresh(p: Pair<Long, Double>?) = p?.takeIf { today - it.first <= FRESH_DAYS && it.second > 0 }
        fun of(pct: Double, src: Source, day: Long? = null) =
            Estimate(pct, weightKg * (1 - pct / 100), src, day)
        if (sane(manualPct)) return of(manualPct!!, Source.MANUAL)
        fresh(scaleFat)?.let { if (sane(it.second)) return of(it.second, Source.SCALE, it.first) }
        val w = fresh(waist) ?: return null
        val n = fresh(neck)
        if (n != null) {
            val nav = navy(sex, heightCm.toDouble(), w.second, n.second, fresh(hips)?.second)
            if (sane(nav)) return of(nav!!, Source.NAVY, w.first)
        }
        val r = rfm(sex, heightCm.toDouble(), w.second)
        return if (sane(r)) of(r, Source.RFM, w.first) else null
    }

    fun describe(e: Estimate): String =
        "Жир ${fmt(e.fatPct)} % (${e.source.title}) · сухая масса ${e.leanKg.roundToInt()} кг"

    private fun fmt(v: Double) = ("%.1f".format(java.util.Locale.US, v)).removeSuffix(".0").replace('.', ',')
}
