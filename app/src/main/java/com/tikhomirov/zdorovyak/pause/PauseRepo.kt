package com.tikhomirov.zdorovyak.pause

import com.tikhomirov.zdorovyak.data.AppDatabase
import com.tikhomirov.zdorovyak.data.PauseLog
import com.tikhomirov.zdorovyak.data.Settings
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Данные «Паузы»: программа, журнал пауз, недельная сводка и карта триггеров, текст для коуча. */
class PauseRepo(private val db: AppDatabase, private val settings: Settings) {

    val program get() = settings.pause

    /** Тег «почему ем», который подставится в следующую запись еды (переход из «Паузы» в дневник). Не сохраняется. */
    var pendingWhy: Why? = null

    fun start(today: Long = LocalDate.now().toEpochDay()) = settings.savePause(settings.pause.value.copy(startDay = today, reviewedWeek = 0))
    fun stop() = settings.savePause(settings.pause.value.copy(startDay = null))

    fun addAlt(text: String, need: Need) {
        val p = settings.pause.value
        settings.savePause(p.copy(alts = p.alts + Alt("u${System.currentTimeMillis()}", text.trim(), need.name, 10, custom = true)))
    }
    fun removeAlt(id: String) { val p = settings.pause.value; settings.savePause(p.copy(alts = p.alts.filterNot { it.id == id })) }
    fun resetAlts() { val p = settings.pause.value; settings.savePause(p.copy(alts = DEFAULT_ALTS + p.alts.filter { it.custom })) }
    fun addPlan(text: String) { val p = settings.pause.value; settings.savePause(p.copy(plans = p.plans + text.trim())) }
    fun removePlan(i: Int) { val p = settings.pause.value; settings.savePause(p.copy(plans = p.plans.filterIndexed { j, _ -> j != i })) }
    fun markReviewed(week: Int) = settings.savePause(settings.pause.value.copy(reviewedWeek = week))

    /** Пауза пишется одной записью, когда известен исход. Брошенные на полпути паузы не сохраняем. */
    suspend fun save(day: Long, time: Long, hunger: Int, feeling: String, need: Need?, alt: Alt?, outcome: Outcome): Long =
        db.pause().insert(PauseLog(day = day, time = time, hunger = hunger, feeling = feeling, need = need?.name.orEmpty(),
            altId = alt?.id, outcome = outcome.name, note = alt?.text.orEmpty()))

    private fun hourOf(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).hour

    data class Week(val stats: Pause.Stats, val triggers: List<String>, val untagged: Int)

    /** Сводка за 7 дней + триггеры за 28 дней (на неделе мало данных для выводов). */
    suspend fun week(today: Long = LocalDate.now().toEpochDay()): Week {
        val food7 = db.food().range(today - 6, today)
        // Приём пищи = записи одного приёма в один день: тег ставят на приём, а не на каждую ложку
        val meals7 = food7.groupBy { it.day to it.meal }
        val mealTags = meals7.values.mapNotNull { l -> l.firstNotNullOfOrNull { Why.of(it.why) }?.let { Pause.Tag(l.first().day, hourOf(l.first().time), it) } }
        val pauses = db.pause().range(today - 6, today).map { Pause.P(it.day, hourOf(it.time), Outcome.entries.firstOrNull { o -> o.name == it.outcome }) }
        val stats = Pause.stats(meals7.size, mealTags, pauses)

        val food28 = db.food().range(today - 27, today)
        val tags28 = food28.groupBy { it.day to it.meal }.values.mapNotNull { l ->
            l.firstNotNullOfOrNull { Why.of(it.why) }?.let { Pause.Tag(l.first().day, hourOf(l.first().time), it) }
        }
        val garmin = db.garmin().lastDaysNow(40).filter { it.day >= today - 27 }.associate { it.day to Pause.Day(it.stressAvg, it.sleepMinutes) }
        val triggers = Pause.triggers(tags28, (today - 27..today).toList(), garmin)
        return Week(stats, triggers, meals7.size - mealTags.size)
    }

    /** Строки для снимка данных коуча. Пусто — если программа не начата и тегов нет. */
    suspend fun coachLines(today: Long = LocalDate.now().toEpochDay()): String {
        val p = settings.pause.value
        val w = week(today)
        if (!p.active && w.stats.tagged == 0 && w.stats.pauses == 0) return ""
        val sb = StringBuilder()
        Pause.stage(p.startDay, today)?.let { sb.appendLine("Программа «Пауза» (эмоциональное заедание): неделя ${it.week} из ${Pause.WEEKS}, этап «${it.title}»: ${it.focus}") }
        val s = w.stats
        if (s.tagged > 0) sb.appendLine("Почему ел за 7 дней (по приёмам пищи): " + s.byWhy.entries.sortedByDescending { it.value }.joinToString { "${it.key.short} ${it.value}" } +
            "; не от голода ${s.emotionalPct}%, без отметки ${w.untagged}")
        if (s.pauses > 0) sb.appendLine("Паузы за 7 дней: ${s.pauses}, отпустило ${s.letGo}, съел осознанно ${s.mindful}, съел ${s.ate}")
        if (w.triggers.isNotEmpty()) sb.appendLine("Найденные триггеры (за 4 недели): " + w.triggers.joinToString(" "))
        if (p.plans.isNotEmpty()) sb.appendLine("Его планы «если — то»: " + p.plans.joinToString("; "))
        val custom = p.alts.filter { it.custom }
        if (custom.isNotEmpty()) sb.appendLine("Свои альтернативы еде: " + custom.joinToString("; ") { it.text })
        return sb.toString().trimEnd()
    }

    /** Сообщение коучу «разбери мою неделю». Факты считает код, коуч их обсуждает. */
    suspend fun reviewMessage(today: Long = LocalDate.now().toEpochDay()): String {
        val p = settings.pause.value
        val st = Pause.stage(p.startDay, today)
        val w = week(today)
        val s = w.stats
        return buildString {
            append("Разбор недели${st?.let { " ${it.week} программы «Пауза» (этап «${it.title}»)" } ?: ""}. ")
            append("Приёмов пищи ${s.entries}, с отметкой «почему ем» ${s.tagged}, не от голода ${s.emotional}")
            s.top?.let { append(", чаще всего — ${it.short}") }
            append(". Пауз ${s.pauses}: отпустило ${s.letGo}, осознанно ${s.mindful}, съел ${s.ate}. ")
            if (w.triggers.isNotEmpty()) append("Триггеры: ${w.triggers.joinToString(" ")} ")
            append("Помоги разобрать: что сработало, что было трудно, и одно маленькое задание на следующую неделю.")
        }
    }
}
