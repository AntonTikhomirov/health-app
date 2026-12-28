package com.tikhomirov.zdorovyak.vitals

import com.tikhomirov.zdorovyak.data.BpReading
import com.tikhomirov.zdorovyak.data.GlucoseReading
import java.time.LocalDate
import kotlin.math.roundToInt

/** Когда измерено давление. Имя хранится в базе. */
enum class BpSlot(val ru: String) { AM("Утро"), PM("Вечер") }

/**
 * Уровни домашнего давления. Пороги — ESC 2024 для измерений дома: до 120/70 не повышено, от 135/85 — гипертония,
 * между ними «повышенное». От 180/110 — тяжёлое повышение. Низкое (<90/60) — обычный бытовой порог.
 * Относится к категории по худшему из двух чисел.
 */
enum class BpLevel(val ru: String) {
    LOW("Низкое"), NORMAL("В норме"), ELEVATED("Чуть выше нормы"), HIGH("Высокое"), SEVERE("Очень высокое")
}

/** Уровни сахара натощак. Пороги зависят от того, как откалиброван глюкометр (см. [Vitals.glucoseLevel]). */
enum class GlucoseLevel(val ru: String) {
    LOW("Низкий"), NORMAL("В норме"), ELEVATED("Выше нормы"), HIGH("Высокий")
}

/** Среднее давление за день и часть дня: повторные замеры усредняются. */
data class BpAvg(val sys: Int, val dia: Int, val pulse: Int?, val count: Int)

/** Строка дневника. */
data class VitalsDay(val day: Long, val am: BpAvg?, val pm: BpAvg?, val glucose: Double?)

/** Итог за период. days — в скольких днях есть замеры. */
data class BpSummary(val all: BpAvg, val am: BpAvg?, val pm: BpAvg?, val days: Int)

/** Чистая логика дневника давления и сахара: средние, уровни, проверка ввода, тексты. */
object Vitals {
    /** ESC: чтобы судить о давлении, нужны утренние и вечерние замеры минимум 3 дня, лучше 7. */
    const val MIN_DAYS = 3
    const val HOME_SYS = 135
    const val HOME_DIA = 85

    fun average(list: List<BpReading>): BpAvg? = if (list.isEmpty()) null else BpAvg(
        list.map { it.sys }.average().roundToInt(), list.map { it.dia }.average().roundToInt(),
        list.mapNotNull { it.pulse }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(), list.size)

    fun bpLevel(sys: Int, dia: Int): BpLevel = when {
        sys >= 180 || dia >= 110 -> BpLevel.SEVERE
        sys >= HOME_SYS || dia >= HOME_DIA -> BpLevel.HIGH
        sys < 90 || dia < 60 -> BpLevel.LOW
        sys >= 120 || dia >= 70 -> BpLevel.ELEVATED
        else -> BpLevel.NORMAL
    }

    /** Верхние границы «нормы» и «выше нормы»: плазма 6,1 / 7,0; цельная капиллярная кровь 5,6 / 6,1 (протокол РК по СД 2 типа). */
    fun glucoseBounds(wholeBlood: Boolean): Pair<Double, Double> = if (wholeBlood) 5.6 to 6.1 else 6.1 to 7.0

    fun glucoseLevel(mmol: Double, wholeBlood: Boolean): GlucoseLevel {
        val (normal, high) = glucoseBounds(wholeBlood)
        return when {
            mmol < 3.9 -> GlucoseLevel.LOW
            mmol < normal -> GlucoseLevel.NORMAL
            mmol < high -> GlucoseLevel.ELEVATED
            else -> GlucoseLevel.HIGH
        }
    }

    /** До 15 часов по умолчанию утро, позже вечер. */
    fun slotFor(hour: Int): BpSlot = if (hour < 15) BpSlot.AM else BpSlot.PM

    /** Дни с записями, новые сверху; сегодняшний и вчерашний есть всегда, чтобы было куда нажать. */
    fun diary(bp: List<BpReading>, glucose: List<GlucoseReading>, today: Long): List<VitalsDay> {
        val byDay = bp.groupBy { it.day }
        val sugar = glucose.associate { it.day to it.mmol }
        return (byDay.keys + sugar.keys + today + (today - 1)).sortedDescending().map { d ->
            val r = byDay[d].orEmpty()
            VitalsDay(d, average(r.filter { it.slot == BpSlot.AM.name }), average(r.filter { it.slot == BpSlot.PM.name }), sugar[d])
        }
    }

    /**
     * Среднее за дни [from]..[to]. Сначала усредняем внутри каждого утра и вечера, потом между ними:
     * иначе день с тремя повторными замерами перевесил бы остальные.
     */
    fun summary(bp: List<BpReading>, from: Long, to: Long): BpSummary? {
        val slots = bp.filter { it.day in from..to }.groupBy { it.day to it.slot }.mapValues { average(it.value)!! }
        if (slots.isEmpty()) return null
        fun mean(l: List<BpAvg>) = if (l.isEmpty()) null else BpAvg(l.map { it.sys }.average().roundToInt(), l.map { it.dia }.average().roundToInt(),
            l.mapNotNull { it.pulse }.takeIf { it.isNotEmpty() }?.average()?.roundToInt(), l.sumOf { it.count })
        return BpSummary(mean(slots.values.toList())!!, mean(slots.filterKeys { it.second == BpSlot.AM.name }.values.toList()),
            mean(slots.filterKeys { it.second == BpSlot.PM.name }.values.toList()), slots.keys.map { it.first }.distinct().size)
    }

    /** Ошибка ввода давления или null. Пустой пульс допустим. */
    fun bpError(sys: Int?, dia: Int?, pulse: Int?): String? = when {
        sys == null || dia == null -> "Введите верхнее и нижнее давление"
        sys !in 60..280 -> "Верхнее должно быть от 60 до 280"
        dia !in 30..180 -> "Нижнее должно быть от 30 до 180"
        dia >= sys -> "Нижнее не может быть больше верхнего"
        pulse != null && pulse !in 30..220 -> "Пульс должен быть от 30 до 220"
        else -> null
    }

    fun glucoseError(mmol: Double?): String? = when {
        mmol == null -> "Введите сахар"
        mmol !in 1.0..33.3 -> "Сахар должен быть от 1 до 33,3 ммоль/л"
        else -> null
    }

    /** Число давления или пульса дописано: дальше курсор сам переходит к следующему полю. 1xx и 2xx — три цифры, остальное две. */
    fun complete(text: String): Boolean = text.length == 3 || (text.length == 2 && text[0] in '3'..'9')

    /** Набор целого числа на своей клавиатуре: до трёх цифр, без ведущего нуля. */
    fun typeInt(text: String, key: Char): String = if (!key.isDigit() || text.length >= 3 || (text.isEmpty() && key == '0')) text else text + key

    /** Набор сахара: одна цифра после запятой; «56» без запятой понимаем как «5,6», потому что больше 33 не бывает. */
    fun typeGlucose(text: String, key: Char): String = when {
        key == ',' -> if (text.isEmpty() || ',' in text) text else "$text,"
        !key.isDigit() || (text.isEmpty() && key == '0') -> text
        ',' in text -> if (text.substringAfter(',').isEmpty()) text + key else text
        text.length >= 2 -> "$text,$key"
        (text + key).toInt() > 33 -> "$text,$key"
        else -> text + key
    }

    /** Что сказать после замера давления. Один замер — не диагноз, поэтому советы только там, где нужно действие. */
    fun bpAdvice(level: BpLevel): String = when (level) {
        BpLevel.SEVERE -> "Посидите спокойно и перемерьте через 5 минут. Если есть боль в груди, одышка, слабость или онемение, нарушение речи или зрения, " +
            "сильная головная боль — звоните 103, не ждите. Если симптомов нет, но давление остаётся таким же, свяжитесь с врачом сегодня."
        BpLevel.HIGH -> "Для дома высокое — от 135/85. Один замер ничего не решает: смотрите среднее за неделю. Если и оно выше, покажите дневник врачу."
        BpLevel.ELEVATED -> "Между 120/70 и 135/85: ещё не гипертония, но уже выше оптимального."
        BpLevel.NORMAL -> "Ниже 120/70, это оптимальный уровень."
        BpLevel.LOW -> "Ниже 90/60. Если чувствуете себя хорошо, это может быть ваша норма. При головокружении или слабости лягте и свяжитесь с врачом."
    }

    fun glucoseAdvice(level: GlucoseLevel, wholeBlood: Boolean): String {
        val (normal, high) = glucoseBounds(wholeBlood)
        fun f(d: Double) = d.toString().replace('.', ',')
        return when (level) {
            GlucoseLevel.LOW -> "Ниже 3,9. Съешьте 15 г быстрых углеводов (полстакана сока или 3 чайные ложки сахара) и перемерьте через 15 минут. Если повторяется, обсудите с врачом."
            GlucoseLevel.NORMAL -> "Натощак норма — ниже ${f(normal)}."
            GlucoseLevel.ELEVATED -> "Между ${f(normal)} и ${f(high)}. Проверьте, что не ели 8 часов. Если так несколько дней подряд, сдайте глюкозу из вены и гликированный гемоглобин."
            GlucoseLevel.HIGH -> "От ${f(high)} натощак. Глюкометр диагноз не ставит, но если такое повторится в другой день, идите к врачу и сдайте анализ из вены."
        }
    }

    /** О чём напомнить: утром давление и сахар, вечером давление. null — всё уже записано. */
    fun reminder(slot: BpSlot, hasBp: Boolean, hasGlucose: Boolean): Pair<String, String>? = when {
        slot == BpSlot.PM -> if (hasBp) null else "Вечернее давление" to "Посидите спокойно 5 минут и запишите замер."
        hasBp && hasGlucose -> null
        hasBp -> "Сахар натощак" to "Измерьте до завтрака."
        hasGlucose -> "Утреннее давление" to "Посидите спокойно 5 минут и запишите замер. До кофе и завтрака."
        else -> "Давление и сахар" to "Измерьте до завтрака: сахар натощак и давление после 5 минут покоя."
    }

    /** Строки для сводки коуча: средние за неделю и последние дни. Пусто — записей нет. */
    fun coachLines(bp: List<BpReading>, glucose: List<GlucoseReading>, today: Long, wholeBlood: Boolean): String {
        val lines = mutableListOf<String>()
        summary(bp, today - 6, today)?.let { s ->
            fun BpAvg.t() = "$sys/$dia${pulse?.let { ", пульс $it" } ?: ""}"
            lines += "Домашнее давление, среднее за 7 дней (дней с замерами ${s.days}): ${s.all.t()}" +
                (s.am?.let { "; утро ${it.t()}" } ?: "") + (s.pm?.let { "; вечер ${it.t()}" } ?: "") +
                (if (s.days >= MIN_DAYS) "; уровень: ${bpLevel(s.all.sys, s.all.dia).ru.lowercase()}" else "; для вывода мало дней") + ". Порог гипертонии дома 135/85."
        }
        val month = glucose.filter { it.day in (today - 29)..today }.sortedByDescending { it.day }
        if (month.isNotEmpty()) {
            val (normal, high) = glucoseBounds(wholeBlood)
            lines += "Сахар натощак по глюкометру, ммоль/л (норма ниже $normal, высокий от $high): " +
                month.take(7).joinToString { "${LocalDate.ofEpochDay(it.day)} ${it.mmol}" } +
                "; среднее за ${month.size} замеров ${(month.map { it.mmol }.average() * 10).roundToInt() / 10.0}"
        }
        return lines.joinToString("\n")
    }
}
