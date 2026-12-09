package com.tikhomirov.zdorovyak.pause

import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/*
 * «Пауза» — работа с эмоциональным и наградным заеданием у здорового человека (0.7.0).
 * Это НЕ лечение РПП. Механика — привычка «триггер → еда → облегчение»; меняем её тремя доказательными ходами:
 *  1) замечать триггер (самонаблюдение, тег «почему ем»; называние чувства словами — affect labeling);
 *  2) пауза между тягой и едой (отсрочка 10 минут, «сёрфинг на волне» тяги: тяга нарастает и спадает сама);
 *  3) другая награда под настоящую потребность + планы «если — то» (implementation intentions)
 *     и запланированное удовольствие от еды вместо запретов (жёсткие запреты усиливают заедание).
 * Источники и честные оговорки — docs/research/emotional-eating-pause.md.
 * Здесь только чистая логика без Android: её проверяет PauseTest.
 */

/** Почему ем. HUNGER — физический голод, остальное — «не от голода». */
enum class Why(val ru: String, val short: String) {
    HUNGER("Голод", "голод"),
    STRESS("Стресс", "стресс"),
    BOREDOM("Скука", "скука"),
    TIRED("Усталость", "усталость"),
    LOW("Тоска, недовольство", "тоска"),
    REWARD("Награда", "награда"),
    CELEBRATE("Праздник", "праздник"),
    SOCIAL("За компанию", "компания"),
    HABIT("Привычка, на автомате", "автомат");

    val emotional get() = this != HUNGER

    companion object {
        fun of(s: String?): Why? = s?.let { v -> entries.firstOrNull { it.name == v } }
    }
}

/** Чего на самом деле хочется. От этого зависит, какая альтернатива сработает. */
enum class Need(val ru: String, val hint: String) {
    CALM("Успокоиться", "снять напряжение"),
    REST("Отдохнуть", "сил нет"),
    DISTRACT("Отвлечься", "скучно, пусто"),
    JOY("Порадоваться", "хочется приятного"),
    CONNECT("Побыть с кем-то", "одиноко"),
    REWARD("Наградить себя", "заслужил");

    companion object {
        fun of(s: String?): Need? = s?.let { v -> entries.firstOrNull { it.name == v } }

        /** Подсказка потребности по тегу «почему ем» (для разбора записи задним числом). */
        fun forWhy(w: Why): Need = when (w) {
            Why.STRESS -> CALM
            Why.TIRED -> REST
            Why.BOREDOM, Why.HABIT -> DISTRACT
            Why.LOW -> CONNECT
            Why.REWARD -> REWARD
            Why.CELEBRATE -> JOY
            Why.SOCIAL -> CONNECT
            Why.HUNGER -> REST
        }
    }
}

/** Чувства для шага «назови, что сейчас» — короткий список, чтобы выбрать за секунду. */
val FEELINGS = listOf("Напряжение", "Раздражение", "Тревога", "Усталость", "Скука", "Грусть", "Пустота", "Одиночество", "Радость", "Азарт")

enum class Outcome(val ru: String) {
    LET_GO("Отпустило"),
    MINDFUL("Съел осознанно"),
    ATE("Съел"),
    HUNGRY("Это был голод");
}

/** Альтернатива еде. custom — добавлена человеком, её можно удалить. */
@Serializable
data class Alt(val id: String, val text: String, val need: String, val minutes: Int = 10, val custom: Boolean = false)

/** Стартовое меню: короткие действия, у которых есть понятный механизм. Человек правит его под себя. */
val DEFAULT_ALTS = listOf(
    Alt("breath", "Дыхание 4–6: вдох на 4, выдох на 6, три минуты", Need.CALM.name, 3),
    Alt("walk", "Выйти пройтись 10 минут", Need.CALM.name, 10),
    Alt("shower", "Тёплый душ", Need.CALM.name, 10),
    Alt("write", "Написать две строки: что случилось и что чувствую", Need.CALM.name, 3),
    Alt("lie", "Лечь на 15 минут без телефона", Need.REST.name, 15),
    Alt("tea", "Чай или вода и пять минут посидеть в тишине", Need.REST.name, 5),
    Alt("early", "Сегодня лечь на полчаса раньше", Need.REST.name, 30),
    Alt("task", "Короткое дело на 15 минут, которое давно откладывал", Need.DISTRACT.name, 15),
    Alt("move", "Разминка: 20 приседаний, 10 отжиманий, планка", Need.DISTRACT.name, 5),
    Alt("music", "Включить музыку, которую любишь", Need.JOY.name, 10),
    Alt("hobby", "15 минут любимого занятия", Need.JOY.name, 15),
    Alt("call", "Позвонить или написать близкому", Need.CONNECT.name, 10),
    Alt("coach", "Написать коучу, что происходит", Need.CONNECT.name, 5),
    Alt("treat", "Запланировать вкусное на завтра — и съесть с удовольствием, без спешки", Need.REWARD.name, 2),
    Alt("proud", "Записать, чем сегодня горжусь", Need.REWARD.name, 3),
    Alt("buy", "Маленький подарок себе не едой", Need.REWARD.name, 10),
)

/** Состояние программы: хранится в настройках JSON. */
@Serializable
data class PauseProgram(
    val startDay: Long? = null,
    val alts: List<Alt> = DEFAULT_ALTS,
    /** Планы «если — то»: «Если вечером после тяжёлого дня тянет к холодильнику, то я сначала выхожу на 10 минут». */
    val plans: List<String> = emptyList(),
    /** Неделя, по которой уже был разбор с коучем (чтобы не предлагать повторно). */
    val reviewedWeek: Int = 0,
) {
    val active get() = startDay != null
}

/** Этап 8-недельной программы. */
data class Stage(val week: Int, val title: String, val focus: String, val tasks: List<String>)

object Pause {
    const val WEEKS = 8
    const val TIMER_MIN = 10

    /** Голод от 7 из 10 — это голод: надо нормально поесть, а не терпеть. */
    const val HUNGRY_FROM = 7

    private val stages = listOf(
        Stage(1, "Замечать", "Просто отмечать, почему ешь. Ничего не менять — сначала увидеть.",
            listOf("У каждой записи еды ставь «почему ем»", "Собери своё меню альтернатив: что тебе правда помогает расслабиться и порадоваться")),
        Stage(2, "Замечать", "Продолжаем наблюдать. Смотри, какие ситуации повторяются.",
            listOf("Теги у всех записей, в том числе задним числом вечером", "Отметь, в какое время и после чего тянет сильнее всего")),
        Stage(3, "Пауза", "Когда тянет к еде не от голода — нажми «Пауза». Цель — сделать паузу, а не обязательно не съесть.",
            listOf("Хотя бы 3 паузы за неделю", "Составь один план «если — то» на самую частую ситуацию")),
        Stage(4, "Пауза", "Пауза становится привычкой. Пробуй разные альтернативы и смотри, что реально работает.",
            listOf("Пауза при каждой тяге не от голода", "Убери из меню то, что не помогло, добавь своё")),
        Stage(5, "Награды и праздники", "Хорошее можно отмечать не только едой. А вкусное — планировать заранее и есть с удовольствием.",
            listOf("Придумай 2 ритуала награды без еды", "Запланируй одну вкусняшку и съешь её осознанно, без чувства вины")),
        Stage(6, "Награды и причины", "Если еда закрывает недовольство жизнью, разберём саму причину вместе с коучем.",
            listOf("Выбери один повод для недовольства и обсуди его с коучем как задачу", "Продолжай паузы и запланированные удовольствия")),
        Stage(7, "Закрепление", "Собираем личный план: что делаю, когда тянет. Что работает — оставляем.",
            listOf("Допиши планы «если — то» на 2–3 самые частые ситуации", "Отметь ранние признаки: когда тебя обычно «накрывает»")),
        Stage(8, "Закрепление", "Финиш программы. Дальше — те же паузы, но уже без подсказок по этапам.",
            listOf("Разбор итогов с коучем", "Оставь на главном экране то, что работает")),
    )

    fun stage(startDay: Long?, today: Long): Stage? {
        startDay ?: return null
        val w = week(startDay, today)
        return if (w > WEEKS) Stage(w, "Поддержка", "Программа пройдена. Паузы и планы «если — то» остаются с тобой.",
            listOf("Пауза, когда тянет не от голода", "Раз в месяц — короткий разбор с коучем")) else stages[w - 1]
    }

    fun week(startDay: Long, today: Long): Int = ((today - startDay).coerceAtLeast(0) / 7 + 1).toInt()

    /** Совет после шкалы голода. */
    fun isHunger(hunger: Int) = hunger >= HUNGRY_FROM

    /** Альтернативы под потребность: сначала свои, потом короткие. */
    fun altsFor(need: Need, all: List<Alt>): List<Alt> =
        all.filter { it.need == need.name }.sortedWith(compareByDescending<Alt> { it.custom }.thenBy { it.minutes })

    // ---------------- Статистика и триггеры ----------------

    /** Одна запись еды с тегом: день, час, почему. */
    data class Tag(val day: Long, val hour: Int, val why: Why)

    /** Одна пауза: день, час, исход (null — не закончена). */
    data class P(val day: Long, val hour: Int, val outcome: Outcome?)

    /** Garmin за день: средний стресс и сон в ночь перед этим днём. */
    data class Day(val stress: Int?, val sleepMin: Int?)

    data class Stats(
        val entries: Int,          // записей еды за период
        val tagged: Int,           // с тегом
        val emotional: Int,        // с тегом «не от голода»
        val byWhy: Map<Why, Int>,
        val pauses: Int,
        val letGo: Int,
        val mindful: Int,
        val ate: Int,
    ) {
        /** Доля «не от голода» среди помеченных, %. */
        val emotionalPct get() = if (tagged == 0) 0 else (emotional * 100.0 / tagged).roundToInt()
        /** Доля пауз, после которых отпустило или съел осознанно, %. Главная метрика: осознанность, а не воздержание. */
        val awarePct get() = (letGo + mindful).let { if (pauses == 0) 0 else (it * 100.0 / pauses).roundToInt() }
        val top get() = byWhy.filterKeys { it.emotional }.maxByOrNull { it.value }?.key
    }

    fun stats(entries: Int, tags: List<Tag>, pauses: List<P>): Stats = Stats(
        entries = entries,
        tagged = tags.size,
        emotional = tags.count { it.why.emotional },
        byWhy = tags.groupingBy { it.why }.eachCount(),
        pauses = pauses.count { it.outcome != null && it.outcome != Outcome.HUNGRY },
        letGo = pauses.count { it.outcome == Outcome.LET_GO },
        mindful = pauses.count { it.outcome == Outcome.MINDFUL },
        ate = pauses.count { it.outcome == Outcome.ATE },
    )

    /**
     * Карта триггеров: детерминированные находки по тегам и Garmin. ИИ потом только пересказывает их по-человечески,
     * сам «паттерны» не придумывает. Каждая находка требует минимума данных, чтобы не делать выводов из пары случаев.
     * [days] — дни периода (включая дни без заеданий), чтобы сравнивать частоту.
     */
    fun triggers(tags: List<Tag>, days: List<Long>, garmin: Map<Long, Day>): List<String> {
        val emo = tags.filter { it.why.emotional }
        if (emo.size < 4) return emptyList()
        val out = mutableListOf<String>()

        // 1. Главная причина
        val by = emo.groupingBy { it.why }.eachCount().entries.sortedByDescending { it.value }
        by.first().let { (w, n) ->
            if (n * 100 / emo.size >= 35) out += "Чаще всего — «${w.ru.lowercase()}»: $n из ${emo.size} случаев не от голода."
        }

        // 2. Время суток
        val evening = emo.count { it.hour >= 19 || it.hour < 2 }
        if (evening * 100 / emo.size >= 50) out += "Вечер — главное время: $evening из ${emo.size} случаев после 19:00."
        val afternoon = emo.count { it.hour in 14..18 }
        if (afternoon * 100 / emo.size >= 50) out += "Днём, с 14 до 19, — $afternoon из ${emo.size} случаев: похоже на спад сил после обеда."

        // 3. Стресс и сон по Garmin: сравниваем частоту заеданий в «тяжёлые» и обычные дни
        val perDay = emo.groupingBy { it.day }.eachCount()
        fun compare(label: String, isBad: (Day) -> Boolean, why: String) {
            val known = days.filter { garmin[it] != null }
            val bad = known.filter { isBad(garmin[it]!!) }
            val ok = known - bad.toSet()
            if (bad.size < 3 || ok.size < 3) return
            val rBad = bad.sumOf { perDay[it] ?: 0 }.toDouble() / bad.size
            val rOk = ok.sumOf { perDay[it] ?: 0 }.toDouble() / ok.size
            if (rBad >= 0.5 && rBad >= rOk * 1.5) {
                val x = if (rOk > 0) "в ${"%.1f".format(rBad / rOk).replace('.', ',')} раза чаще" else "заметно чаще"
                out += "$label заедание случается $x ($why)."
            }
        }
        compare("В дни с высоким стрессом", { (it.stress ?: -1) >= 40 }, "стресс Garmin от 40")
        compare("После короткого сна", { (it.sleepMin ?: Int.MAX_VALUE) < 390 }, "сон меньше 6,5 ч")

        // 4. Выходные
        val weekend = emo.count { java.time.LocalDate.ofEpochDay(it.day).dayOfWeek.value >= 6 }
        val wdDays = days.count { java.time.LocalDate.ofEpochDay(it).dayOfWeek.value >= 6 }
        if (wdDays >= 2 && days.size - wdDays >= 3) {
            val rWe = weekend.toDouble() / wdDays
            val rWd = (emo.size - weekend).toDouble() / (days.size - wdDays)
            if (rWe >= 0.5 && rWe >= rWd * 1.5) out += "В выходные заедание чаще, чем в будни."
        }
        return out
    }

    /** Есть ли повод для вечерней подсказки «день был напряжённый — что на вечер вместо перекуса?». */
    fun tenseDay(stress: Int?, sleepMin: Int?): Boolean = (stress ?: 0) >= 40 || (sleepMin ?: Int.MAX_VALUE) < 360
}
