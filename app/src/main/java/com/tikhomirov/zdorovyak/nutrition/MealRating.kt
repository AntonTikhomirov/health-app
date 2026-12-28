package com.tikhomirov.zdorovyak.nutrition

import com.tikhomirov.zdorovyak.data.FoodEntry
import kotlin.math.roundToInt

/** Что нашли в названии продукта. [veg] — доля овощей по массе (в борще — около 40 %). */
data class FoodTraits(val veg: Double = 0.0, val fruit: Boolean = false, val sweet: Boolean = false, val processed: Boolean = false, val alcohol: Boolean = false)

/**
 * В базе нет клетчатки, сахара и соли, поэтому овощи, фрукты, сладкое и колбасу узнаём по названию.
 * Совпадение только с начала слова: «огур» находит «огурцы», но «лук» не находит «Лукум».
 */
object FoodGroups {
    private val dough = listOf("пирож", "пирог", "пельмен", "вареник", "чебурек", "самса", "пицц", "блин", "олад", "бургер", "чизбургер", "хот дог", "наггетс", "чипс", "хошан", "чучвар", "манты", "сырник")
    private val notVeg = listOf("картоф", "картош", "соус", "паста", "кетчуп", "сок", "икра красн", "крабов", "оливье", "аджик")
    private val partVeg = listOf("борщ" to 0.4, "щи" to 0.4, "суп овощ" to 0.5, "суп" to 0.2, "солянк" to 0.2, "рассольник" to 0.25, "окрошк" to 0.4,
        "шурпа" to 0.25, "лагман" to 0.25, "гуйру" to 0.3, "ашлям" to 0.2, "голубц" to 0.4, "цезарь" to 0.5, "селедк" to 0.4, "шаурм" to 0.25,
        "рис с овощ" to 0.4, "рыба тушен" to 0.35, "харчо" to 0.15)
    private val veg = listOf("огур", "помидор", "томат", "черри", "капуст", "брокколи", "морков", "свекл", "лук", "перец болг", "перец слад", "болгарск", "баклаж",
        "кабач", "тыкв", "редис", "редьк", "шпинат", "салат", "зелень", "руккол", "сельдер", "спарж", "овощ", "лечо", "винегрет", "ачичук", "шампиньон", "гриб",
        "укроп", "петруш", "кинза", "фасоль струч", "стручков", "горошек", "рагу")
    private val fruit = listOf("яблок", "груш", "банан", "апельсин", "мандарин", "грейпфрут", "киви", "виноград", "персик", "нектарин", "абрикос", "слива", "сливы", "черешн",
        "вишн", "клубник", "малин", "черник", "голубик", "ежевик", "смородин", "арбуз", "дыня", "дыни", "хурм", "гранат", "ананас", "манго", "ягод", "фрукт", "помело")
    private val drinkOrMix = listOf("сок", "компот", "морс", "смузи", "йогурт", "варень", "коктейл", "напиток", "чай", "кефир", "лимонад")
    private val sweet = listOf("печенье", "печенья", "печенек", "конфет", "шоколад", "торт", "наполеон", "медовик", "пирожн", "зефир", "пастил", "мармелад", "вафл", "пряник", "халв",
        "чак чак", "жент", "сникерс", "батончик", "сгущ", "варень", "джем", "сахар", "мед", "мороженое", "пломбир", "булочк", "круассан", "кекс", "маффин", "эклер",
        "сырок глаз", "кола", "кока", "пепси", "лимонад", "газиров", "сладости", "десерт", "сушки", "лукум", "нектар")
    private val processed = listOf("колбас", "сосиск", "сардел", "ветчин", "бекон", "грудинка копч", "шпикач", "салями", "карбонад", "буженин")
    private val alcohol = listOf("пиво", "вино", "вина", "водк", "коньяк", "виски", "шампанск", "ликер", "ром", "джин")

    fun of(name: String): FoodTraits {
        val n = " " + name.lowercase().replace('ё', 'е').replace(Regex("[^a-zа-я0-9%]+"), " ").trim() + " "
        fun starts(k: String) = n.startsWith(" $k")
        fun has(k: String) = n.contains(" $k")
        /** Короткие слова сравниваем целиком: «мед» — не «медальоны», «ром» — не «ромштекс». */
        fun word(k: String) = if (k.length <= 4 && k in setOf("мед", "ром", "джин", "вино", "вина", "кола", "щи", "лук", "сок")) n.contains(" $k ") else has(k)
        val isDough = dough.any(::starts)
        val part = partVeg.firstOrNull { (k, _) -> starts(k) }?.second
        // «Овсянка с бананом» — это каша: фруктом считаем только то, что с фрукта начинается
        val isFruit = (fruit.any(::starts) || has("фруктовый салат") || has("салат фрукт")) && drinkOrMix.none(::word) && !isDough
        val noSugar = n.contains(" без сахара") || n.contains(" протеин") || n.contains(" зеро ") || n.contains(" zero ")
        val isSweet = sweet.any(::word) && !noSugar
        return FoodTraits(
            veg = when {
                isDough -> 0.0
                part != null -> part
                notVeg.any { if (it == "сок") n.contains(" сок ") else starts(it) } -> 0.0
                veg.any(::word) && !isSweet && !(isFruit && !has("овощ")) ->
                    // «Курица с овощами»: овощи — гарнир, а не всё блюдо
                    if (veg.any { k -> starts(k) } || has("овощной") || has("овощное")) 1.0 else 0.35
                else -> 0.0
            },
            fruit = isFruit && !isSweet,
            sweet = isSweet,
            processed = processed.any(::has),
            alcohol = alcohol.any(::word),
        )
    }
}

/**
 * Оценка приёма пищи (0.9.0): что хорошо, что плохо, один совет. Считается на телефоне сразу после записи, без интернета.
 * Говорит о еде, а не о человеке. Пороги — рабочие договорённости приложения:
 * белок от 30 г в основной приём, овощи от 150 г, жир до 40 % калорий, доля приёма в дневной норме.
 */
data class MealRating(val level: Level, val good: List<String>, val bad: List<String>, val tip: String?, val addVeg: Boolean) {
    enum class Level(val title: String, val short: String) {
        GREAT("Отличная еда", "отлично"), GOOD("Хорошо, но есть что поправить", "хорошо"),
        SOSO("Так себе", "так себе"), WEAK("Слабая еда", "слабо"), NONE("Записано", ""),
    }

    companion object {
        const val SNACK = "Перекус"
        const val BREAKFAST = "Завтрак"
        const val VEG_GOOD = 150.0
        const val PROTEIN_MAIN = 30.0
        const val PROTEIN_SNACK = 10.0
        private val shares = mapOf(BREAKFAST to 0.25, "Обед" to 0.35, "Ужин" to 0.30, SNACK to 0.10)

        fun rate(meal: String, items: List<FoodEntry>, dayKcal: Double): MealRating {
            val kcal = items.sumOf { it.kcal }
            // Чай, вода, помидор: оценивать нечего
            if (kcal < 50) return MealRating(Level.NONE, emptyList(), emptyList(), null, false)
            val traits = items.associateWith { FoodGroups.of(it.name) }
            val protein = items.sumOf { it.protein }
            val fat = items.sumOf { it.fat }
            val snack = meal == SNACK
            val main = meal == "Обед" || meal == "Ужин"
            val vegG = items.sumOf { it.grams * traits[it]!!.veg }
            val fruitG = items.filter { traits[it]!!.fruit }.sumOf { it.grams }
            val good = mutableListOf<String>()
            val bad = mutableListOf<String>()

            val need = if (snack) PROTEIN_SNACK else PROTEIN_MAIN
            val proteinOk = protein >= need
            if (proteinOk) good += "Белка ${r(protein)} г. Надолго сытно и идёт в мышцы."
            else bad += "Белка всего ${r(protein)} г, " + if (snack) "есть захочется скоро." else "в основной приём лучше от ${r(need)}."

            when {
                vegG >= VEG_GOOD -> good += "Овощей около ${r5(vegG)} г" + if (vegG >= 200) ", это половина дневной нормы." else "."
                main && vegG < 30 -> bad += "Овощей почти нет."
                main -> bad += "Овощей маловато, около ${r5(vegG)} г. Хорошо бы от ${r(VEG_GOOD)}."
            }
            if (fruitG >= 80) good += if (vegG >= VEG_GOOD) "И фрукты есть." else "Фрукты: клетчатка и сладкое без сахара."

            val fatShare = fat * 9 / kcal
            val fatTop = items.maxByOrNull { it.fat }
            if (fatShare > 0.4 && fat >= 10) bad += "Жира ${r(fat)} г, это ${r(fatShare * 100)}% калорий." +
                (fatTop?.takeIf { it.fat > fat * 0.45 && items.size > 1 }?.let { " Больше всего даёт ${it.name.lowercaseFirst()}." } ?: "")

            val sweets = items.filter { traits[it]!!.sweet }
            val sweetKcal = sweets.sumOf { it.kcal }
            if (sweetKcal >= 100) bad += "Сладкое на ${r(sweetKcal)} ккал: ${sweets.joinToString { it.name.lowercaseFirst() }}. Много сахара, сытости надолго не хватит."
            val proc = items.filter { traits[it]!!.processed }
            if (proc.isNotEmpty()) bad += "${proc.joinToString { it.name }}: много соли и жира. Обычное мясо лучше."
            if (items.any { traits[it]!!.alcohol }) bad += "Алкоголь даёт калории без пользы и портит сон."

            val limit = dayKcal * (shares[meal] ?: 0.3)
            val over = kcal - limit
            if (limit > 0) {
                if (kcal <= limit * 1.1) good += when {
                    snack -> "Калорий немного, в день вписывается."
                    kcal < limit * 0.5 -> "Калорий немного, запас на день остаётся."
                    else -> "По калориям в норме для приёма."
                }
                else bad += "Калорий на ${r(over)} больше обычной порции."
            }

            val addVeg = main && vegG < VEG_GOOD
            val tip = when {
                bad.isEmpty() -> null
                addVeg -> "Добавь тарелку овощей: объёма больше, калорий почти нет."
                !proteinOk -> if (snack) "В следующий раз творог, кефир или яйцо: сытнее." else "Добавь яйца, творог, рыбу или мясо."
                fatShare > 0.4 && fatTop != null && fatTop.kcal > 0 && fatTop.fat * 9 / fatTop.kcal > 0.8 ->
                    "${fatTop.name}: половины хватит, минус ${r(fatTop.kcal / 2)} ккал."
                sweetKcal >= 100 -> "Фрукт или ягоды с творогом закроют желание сладкого сытнее."
                over > limit * 0.1 -> "В следующий раз порцию можно взять на ${r5(over / kcal * 100)}% меньше."
                else -> null
            }
            val level = when {
                bad.isEmpty() -> Level.GREAT
                good.size >= bad.size -> Level.GOOD
                good.isNotEmpty() -> Level.SOSO
                else -> Level.WEAK
            }
            return MealRating(level, good, bad, tip, addVeg)
        }

        private fun r(v: Double) = v.roundToInt().toString()
        private fun r5(v: Double) = ((v / 5).roundToInt() * 5).toString()
        private fun String.lowercaseFirst() = replaceFirstChar { it.lowercase() }
    }
}
