package com.tikhomirov.zdorovyak.nutrition

import com.tikhomirov.zdorovyak.ai.ClaudeClient
import com.tikhomirov.zdorovyak.ai.Msg
import com.tikhomirov.zdorovyak.ai.Part
import com.tikhomirov.zdorovyak.data.AppDatabase
import com.tikhomirov.zdorovyak.data.EnergyState
import com.tikhomirov.zdorovyak.data.FoodEntry
import com.tikhomirov.zdorovyak.data.FoodItem
import com.tikhomirov.zdorovyak.data.Profile
import com.tikhomirov.zdorovyak.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** Позиция разобранного приёма пищи: продукт на 100 г и масса. */
data class MealItem(val name: String, val grams: Double, val amount: String, val per100: FoodItem) {
    val estimated: Boolean get() = per100.source == FoodSource.AI
    fun entryFor(day: Long, meal: String, grams: Double, source: String, time: Long) = FoodEntry(
        day = day, time = time, meal = meal, name = per100.name, grams = grams,
        kcal = per100.kcal100 * grams / 100, protein = per100.protein100 * grams / 100,
        fat = per100.fat100 * grams / 100, carbs = per100.carbs100 * grams / 100, source = source,
    )
}

/** Продукт в форме записи приёма пищи: ещё не в базе ([entryId] = 0) или открыт для правки. Сериализуется, чтобы пережить выгрузку приложения. */
@kotlinx.serialization.Serializable
data class DraftFood(
    val name: String, val grams: Double,
    val kcal100: Double = 0.0, val p100: Double = 0.0, val f100: Double = 0.0, val c100: Double = 0.0,
    val barcode: String? = null, val source: String = "manual", val itemSource: String = FoodSource.USER,
    /** Класть ли цифры на 100 г в свой справочник. Оценки ИИ по тарелке — нет. */
    val remember: Boolean = true,
    val entryId: Long = 0,
) {
    val kcal get() = kcal100 * grams / 100
    val protein get() = p100 * grams / 100
    val fat get() = f100 * grams / 100
    val carbs get() = c100 * grams / 100
    val empty get() = kcal100 == 0.0 && p100 == 0.0 && f100 == 0.0 && c100 == 0.0

    fun toItem() = FoodItem(name = name, kcal100 = kcal100, protein100 = p100, fat100 = f100, carbs100 = c100, barcode = barcode, source = itemSource)

    fun toEntry(day: Long, meal: String, time: Long, why: String?) = FoodEntry(day = day, time = time, meal = meal, name = name.ifBlank { "Продукт" },
        grams = grams, kcal = kcal, protein = protein, fat = fat, carbs = carbs, source = source, barcode = barcode, why = why)

    companion object {
        fun of(i: FoodItem, grams: Double, source: String, remember: Boolean = true) =
            DraftFood(i.name, grams, i.kcal100, i.protein100, i.fat100, i.carbs100, i.barcode, source, i.source, remember && i.source != FoodSource.AI)

        fun of(e: FoodEntry): DraftFood {
            val k = if (e.grams > 0) 100 / e.grams else 0.0
            return DraftFood(e.name, e.grams, e.kcal * k, e.protein * k, e.fat * k, e.carbs * k, e.barcode, e.source, remember = false, entryId = e.id)
        }
    }
}

data class ParsedMeal(val items: List<MealItem>, val comment: String, val meal: String? = null, val why: String? = null)

fun BaseFood.toItem() = FoodItem(name = name, kcal100 = kcal100, protein100 = protein100, fat100 = fat100, carbs100 = carbs100, source = FoodSource.BASE)

/** Источники данных о продукте, от самого надёжного к наименее. */
object FoodSource {
    const val USER = "user"     // введено руками (с упаковки)
    const val LABEL = "label"   // Claude прочитал этикетку
    const val OFF = "off"       // Open Food Facts
    const val BASE = "base"     // встроенная база
    const val AI = "ai"         // оценка Claude по названию

    fun trust(s: String): Int = when (s) { USER, LABEL -> 4; OFF -> 3; BASE -> 2; AI -> 1; else -> 2 }
    fun label(s: String): String = when (s) {
        USER -> "мой"; LABEL -> "этикетка"; OFF -> "штрихкод"; BASE -> "база"; AI -> "оценка ИИ"; else -> s
    }
}

/** Вариант в поиске: из справочника или из встроенной базы. */
data class FoodOption(val item: FoodItem, val fromHistory: Boolean)

class NutritionRepo(
    private val db: AppDatabase,
    private val claude: ClaudeClient,
    private val settings: Settings,
    baseLoader: () -> FoodBase,
) {
    private val dao = db.food()
    private val http = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
    private val json = Json { ignoreUnknownKeys = true }
    val base: FoodBase by lazy(baseLoader)
    private val targetsLock = Mutex()

    // ---------- Дневник и справочник ----------

    /**
     * Записать еду. [remember] — продукт на 100 г для справочника (null — не запоминать: так для фото тарелки,
     * где цифры — прикидка по целому блюду). Более надёжный источник не затирается менее надёжным.
     */
    suspend fun add(e: FoodEntry, remember: FoodItem?) {
        dao.insert(e)
        remember?.let { rememberItem(it) }
    }

    suspend fun rememberItem(new: FoodItem) {
        if (new.name.isBlank()) return
        val existing = new.barcode?.let { dao.byBarcode(it) } ?: dao.byName(new.name)
        val now = System.currentTimeMillis()
        if (existing != null && FoodSource.trust(existing.source) > FoodSource.trust(new.source)) {
            dao.touchItem(existing.id, now)
            return
        }
        dao.upsertItem(new.copy(id = existing?.id ?: 0, barcode = new.barcode ?: existing?.barcode, lastUsed = now))
    }

    /** Поиск по названию: сначала свой справочник (кроме оценок ИИ), потом встроенная база, потом оценки ИИ. */
    suspend fun search(query: String, limit: Int = 8): List<FoodOption> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val mine = dao.search(q)
        val trusted = mine.filter { it.source != FoodSource.AI }.map { FoodOption(it, true) }
        val ai = mine.filter { it.source == FoodSource.AI }.map { FoodOption(it, true) }
        val taken = mine.map { FoodBase.norm(it.name) }.toMutableSet()
        val fromBase = base.search(q, limit).filter { taken.add(FoodBase.norm(it.name)) }.map { FoodOption(it.toItem(), false) }
        return (trusted.take(4) + fromBase + trusted.drop(4) + ai).take(limit)
    }

    /** Сохранить приём пищи: новые продукты добавить, исправленные обновить, убранные удалить. Продукты с известными цифрами — в справочник. */
    suspend fun saveMeal(day: Long, meal: String, foods: List<DraftFood>, why: String?, before: List<FoodEntry>) = withContext(kotlinx.coroutines.NonCancellable) {
        val now = System.currentTimeMillis()
        val old = before.associateBy { it.id }
        val keep = foods.filter { it.grams > 0 }
        dao.saveMeal(
            insert = keep.filter { it.entryId == 0L }.mapIndexed { i, f -> f.toEntry(day, meal, now + i, why) },
            update = keep.mapNotNull { f -> old[f.entryId]?.let { e -> f.toEntry(day, meal, e.time, why ?: e.why).copy(id = e.id) } },
            delete = before.filter { e -> keep.none { it.entryId == e.id } },
        )
        keep.filter { it.remember && it.entryId == 0L }.forEach { rememberItem(it.toItem()) }
    }

    /** Повторить приём пищи с другого дня. */
    suspend fun repeatMeal(fromDay: Long, toDay: Long, meal: String): Int {
        val src = dao.forDayNow(fromDay).filter { it.meal == meal }
        val now = System.currentTimeMillis()
        src.forEachIndexed { i, e -> dao.insert(e.copy(id = 0, day = toDay, time = now + i, why = null)) }
        return src.size
    }

    // ---------- Штрихкод ----------

    /** Результат поиска по штрихкоду: продукт или хотя бы название без КБЖУ (тогда предлагаем этикетку). */
    data class BarcodeResult(val item: FoodItem?, val nameOnly: String? = null)

    /** Штрихкод: сначала локальный справочник, затем Open Food Facts. */
    suspend fun lookupBarcode(code: String): BarcodeResult {
        dao.byBarcode(code)?.let { return BarcodeResult(it) }
        val found = withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url("https://world.openfoodfacts.org/api/v2/product/$code.json?fields=product_name,product_name_ru,brands,nutriments")
                .header("User-Agent", "Zdorovyak/0.2 (personal Android app)")
                .build()
            runCatching {
                http.newCall(req).execute().use { r ->
                    if (!r.isSuccessful) return@use null
                    val o = json.parseToJsonElement(r.body!!.string()).jsonObject
                    if (o["status"]?.jsonPrimitive?.content != "1") return@use null
                    val p = o["product"]!!.jsonObject
                    val n = p["nutriments"]?.jsonObject ?: JsonObject(emptyMap())
                    fun num(k: String) = n[k]?.jsonPrimitive?.doubleOrNull ?: 0.0
                    val name = listOfNotNull(
                        p["product_name_ru"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                            ?: p["product_name"]?.jsonPrimitive?.content,
                        p["brands"]?.jsonPrimitive?.content?.substringBefore(',')?.takeIf { it.isNotBlank() },
                    ).joinToString(" · ").ifBlank { "Продукт $code" }
                    val prot = num("proteins_100g"); val fat = num("fat_100g"); val carbs = num("carbohydrates_100g")
                    var kcal = num("energy-kcal_100g")
                    if (kcal == 0.0) kcal = num("energy_100g") / 4.184
                    if (kcal == 0.0) kcal = prot * 4 + fat * 9 + carbs * 4
                    FoodItem(name = name, kcal100 = kcal, protein100 = prot, fat100 = fat, carbs100 = carbs, barcode = code, source = FoodSource.OFF)
                }
            }.getOrNull()
        } ?: return BarcodeResult(null)
        // Пустые нутриенты в OFF — частая история: не пишем нули в справочник, просим этикетку
        if (found.kcal100 <= 0.0) return BarcodeResult(null, nameOnly = found.name)
        rememberItem(found)
        return BarcodeResult(found)
    }

    // ---------- Claude: этикетка, оценка по названию, фото тарелки ----------

    /** Фото этикетки → пищевая ценность на 100 г. */
    suspend fun readLabel(file: File): FoodItem {
        val b64 = withContext(Dispatchers.Default) { compress(file) }
        val system = """
Ты читаешь упаковку продукта. Найди таблицу «Пищевая ценность» и верни значения НА 100 г (или 100 мл).
Если на упаковке только «на порцию» и указана масса порции — пересчитай на 100 г. Если на 100 г указано явно — бери как есть.
Энергию бери в ккал (не кДж). Название — коротко, как на упаковке, по-русски, с брендом если виден.
Если таблицу прочитать нельзя — верни "ok": false и объясни в note.
Верни только JSON:
{"ok":true,"name":"Творог 5% Простоквашино","kcal":121,"protein":17.2,"fat":5.0,"carbs":1.8,"note":"коротко, если что-то пересчитывал"}
""".trimIndent()
        val o = claude.completeJson(system, listOf(Msg("user", listOf(Part.Image(b64), Part.Text("Прочитай пищевую ценность на 100 г.")))), maxTokens = 600)
        fun d(k: String) = o[k]?.jsonPrimitive?.doubleOrNull ?: 0.0
        if (o["ok"]?.jsonPrimitive?.content == "false" || d("kcal") <= 0.0) {
            throw IllegalStateException(o["note"]?.jsonPrimitive?.content?.ifBlank { null } ?: "Не удалось прочитать этикетку")
        }
        return FoodItem(name = o["name"]?.jsonPrimitive?.content?.trim().orEmpty(), kcal100 = d("kcal"), protein100 = d("protein"),
            fat100 = d("fat"), carbs100 = d("carbs"), source = FoodSource.LABEL)
    }

    /** Оценка КБЖУ на 100 г по названию, когда в базе ничего нет. Помечается как «оценка ИИ». */
    suspend fun estimateByName(name: String): FoodItem {
        val system = """
Ты нутрициолог. Для продукта или блюда дай типичную пищевую ценность на 100 г готового продукта,
ориентируясь на российские таблицы химсостава (Скурихин) и USDA. Кухня — русская, казахская, среднеазиатская.
Верни только JSON: {"name":"уточнённое название","kcal":0,"protein":0,"fat":0,"carbs":0}
""".trimIndent()
        val o = claude.completeJson(system, listOf(Msg("user", listOf(Part.Text(name)))), maxTokens = 300)
        fun d(k: String) = o[k]?.jsonPrimitive?.doubleOrNull ?: 0.0
        return FoodItem(name = name.trim(), kcal100 = d("kcal"), protein100 = d("protein"), fat100 = d("fat"), carbs100 = d("carbs"),
            source = FoodSource.AI)
    }

    // ---------- Разбор приёма пищи: фраза, голос, фото тарелки ----------
    //
    // Принцип как в силовом модуле: ИИ только называет продукты и оценивает граммы, а КБЖУ берём из справочника
    // и встроенной базы. Свою оценку КБЖУ ИИ даёт лишь для того, чего в базе нет, и такая позиция помечается.

    private fun namesForPrompt(own: List<FoodItem>): String {
        val mine = own.filter { it.source != FoodSource.AI }.map { it.name }
        return (mine + base.foods.map { it.name }).distinctBy { FoodBase.norm(it) }.joinToString("; ")
    }

    private val parseRules = """
Правила:
- Раздели на отдельные продукты/блюда. Гарнир, мясо, соус, хлеб, напиток — отдельными позициями.
- Название бери ИЗ СПИСКА НИЖЕ, если есть подходящее по смыслу и способу приготовления, копируй точно и ставь "fromList": true.
  Если подходящего нет — короткое обычное название, "fromList": false и твоя оценка КБЖУ на 100 г (kcal100, protein100, fat100, carbs100).
- Масса — в граммах готового продукта. Если сказано в штуках/ложках/стаканах — переведи по типовым весам:
  яйцо 55 г, кусок хлеба 30 г, котлета 90 г, сосиска 50 г, пельмень 12 г, блин 45 г, яблоко 180 г, банан 120 г, мандарин 70 г,
  ст. ложка: масло 17 г, сметана 20 г, мёд/варенье 25 г, каша 25 г; ч. ложка сахара 5 г, масла 5 г; стакан молока/кефира 250 г,
  чашка чая/кофе 200 г, тарелка супа 300 г, порция гарнира 200 г.
- "amount" — как сказал человек, по-русски коротко («2 шт.», «тарелка», «200 г»).
- Если приём пищи назван или очевиден (завтрак/обед/ужин/перекус) — верни "meal", иначе null.
- Если человек сам сказал, почему ел, верни "why" одним кодом: HUNGER (голод), STRESS (стресс, нервы, выбесили), BOREDOM (скука),
  TIRED (устал), LOW (грустно, тоска, недоволен жизнью), REWARD (заслужил, награда), CELEBRATE (праздник, отметить), SOCIAL (за компанию),
  HABIT (на автомате, по привычке). Не угадывай: если причина не сказана — null.
Верни только JSON:
{"items":[{"name":"Гречка отварная","grams":200,"amount":"200 г","fromList":true}],"meal":"Обед","why":null,"comment":"коротко, если что-то непонятно"}
""".trimIndent()

    /** «200 г гречки, 2 котлеты и чай с сахаром» → позиции с КБЖУ из базы. */
    suspend fun parsePhrase(text: String): ParsedMeal {
        val own = dao.search("")
        val system = "Ты помогаешь вести дневник питания. Человек описывает словами, что съел (кухня русская, казахская, среднеазиатская).\n" +
            parseRules + "\n\nСписок продуктов:\n" + namesForPrompt(own)
        val o = claude.completeJson(system, listOf(Msg("user", listOf(Part.Text(text)))), maxTokens = 1500)
        return toMeal(o)
    }

    /** Фото тарелки: ИИ называет блюда и массу, КБЖУ — из базы. */
    suspend fun analyzePhoto(file: File, hint: String): ParsedMeal {
        val b64 = withContext(Dispatchers.Default) { compress(file) }
        val own = dao.search("")
        val system = "Ты нутрициолог. По фото еды определи, что на тарелке, и оцени массу каждого компонента в граммах " +
            "по видимому размеру посуды и типичным порциям; масло при жарке — отдельной позицией, если его заметно.\n" +
            parseRules + "\n\nСписок продуктов:\n" + namesForPrompt(own)
        val o = claude.completeJson(system, listOf(Msg("user", listOf(
            Part.Image(b64),
            Part.Text(if (hint.isBlank()) "Что здесь и сколько?" else "Подсказка: $hint"),
        ))), maxTokens = 1500)
        return toMeal(o)
    }

    private suspend fun toMeal(o: JsonObject): ParsedMeal {
        val items = o["items"]?.jsonArray?.mapNotNull { el ->
            val x = el.jsonObject
            fun d(k: String) = x[k]?.jsonPrimitive?.doubleOrNull
            val name = x["name"]?.jsonPrimitive?.content?.trim().orEmpty()
            val grams = d("grams") ?: return@mapNotNull null
            if (name.isEmpty() || grams <= 0) return@mapNotNull null
            val fromList = x["fromList"]?.jsonPrimitive?.content == "true"
            val ai = d("kcal100")?.takeIf { it > 0 }?.let {
                FoodItem(name = name, kcal100 = it, protein100 = d("protein100") ?: 0.0, fat100 = d("fat100") ?: 0.0,
                    carbs100 = d("carbs100") ?: 0.0, source = FoodSource.AI)
            }
            MealItem(name, grams, x["amount"]?.jsonPrimitive?.content?.takeIf { it != "null" } ?: "${grams.toInt()} г",
                resolve(name, fromList, ai))
        } ?: emptyList()
        val meal = o["meal"]?.jsonPrimitive?.content?.takeIf { it in listOf("Завтрак", "Обед", "Ужин", "Перекус") }
        val why = o["why"]?.jsonPrimitive?.content?.takeIf { w -> com.tikhomirov.zdorovyak.pause.Why.of(w) != null }
        return ParsedMeal(items, o["comment"]?.jsonPrimitive?.content?.takeIf { it != "null" }.orEmpty(), meal, why)
    }

    /**
     * Найти продукт на 100 г: свой справочник (кроме оценок ИИ) → встроенная база по точному названию →
     * лучший результат поиска (если ИИ сказал, что взял из списка) → оценка ИИ.
     */
    suspend fun resolve(name: String, fromList: Boolean, ai: FoodItem?): FoodItem {
        dao.byName(name)?.takeIf { it.source != FoodSource.AI }?.let { return it }
        val key = FoodBase.norm(name)
        base.foods.firstOrNull { FoodBase.norm(it.name) == key }?.let { return it.toItem() }
        if (fromList || ai == null) search(name, 1).firstOrNull()?.takeIf { it.item.source != FoodSource.AI }?.let { return it.item }
        return ai ?: estimateByName(name)
    }

    private fun compress(file: File): String = com.tikhomirov.zdorovyak.ai.Images.jpegBase64(file)

    // ---------- Нормы ----------

    /** Лучшая оценка % жира и сухой массы: профиль → весы → талия+шея (US Navy) → талия (RFM). */
    suspend fun bodyComp(p: Profile, weightKg: Double, today: Long = LocalDate.now().toEpochDay()): BodyComp.Estimate? {
        val sex = runCatching { Sex.valueOf(p.sex) }.getOrDefault(Sex.M)
        val body = db.body()
        val scale = body.lastWeights(30).firstOrNull { it.bodyFatPct != null }?.let { it.day to it.bodyFatPct!! }
        val ms = body.lastMeasurements(30)
        fun last(f: (com.tikhomirov.zdorovyak.data.Measurement) -> Double?) =
            ms.firstOrNull { f(it) != null }?.let { it.day to f(it)!! }
        return BodyComp.estimate(sex, p.heightCm, weightKg, today, p.bodyFatPct, scale,
            last { it.waist }, last { it.neck }, last { it.hips })
    }

    fun input(p: Profile, weightKg: Double, lean: BodyComp.Estimate? = null) = TargetInput(
        sex = runCatching { Sex.valueOf(p.sex) }.getOrDefault(Sex.M),
        ageYears = p.age, heightCm = p.heightCm, weightKg = weightKg, targetWeightKg = p.targetWeightKg,
        activity = runCatching { Activity.valueOf(p.activity) }.getOrDefault(Activity.LIGHT),
        goal = runCatching { GoalMode.valueOf(p.goalMode) }.getOrDefault(GoalMode.LOSE),
        rateKgPerWeek = p.rateKgPerWeek, proteinPerKg = p.proteinPerKg,
        activitySeparate = p.activityToTarget,
        leanKg = if (p.useLeanMass) lean?.leanKg else null,
        proteinPerKgLean = p.proteinPerKgLean,
    )

    // ---------- Расход на активность ----------

    /** Расход на активность по дням [from]..[to] (только дни, где что-то было). */
    suspend fun burnRange(from: Long, to: Long, p: Profile = settings.profile.value): Map<Long, ActivityBurn.Day> {
        val weighIns = db.body().weightsSince(to - 180).map { it.day to it.weightKg }
        val weight = if (weighIns.isEmpty()) db.body().lastWeights(1).firstOrNull()?.weightKg ?: return emptyMap()
            else NutritionMath.weightTrend(weighIns).last().second
        val inp = input(p, weight, bodyComp(p, weight, to))
        val bmr = NutritionMath.bmr(inp)
        val t = db.training()
        val workouts = t.workoutsRange(from, to)
        val feels = if (workouts.isEmpty()) emptyMap() else t.feedbackForAll(workouts.map { it.id }).groupBy({ it.workoutId }, { it.feel })
        val strength = workouts.groupBy { it.day }.mapValues { (_, ws) ->
            ws.map { w -> ActivityBurn.Strength(((w.finishedAt!! - w.startedAt) / 60000).toInt(), feels[w.id].orEmpty(), "Силовая, день ${w.dayName}") }
        }.toMutableMap()
        // «Сделал, но не записал»: длительность из профиля, ощущения неизвестны — «нормально»
        t.marksNow().filter { it.day in from..to && it.status == com.tikhomirov.zdorovyak.strength.Mark.DONE && strength[it.day].isNullOrEmpty() }
            .forEach { strength[it.day] = listOf(ActivityBurn.Strength(p.sessionMinutes, emptyList(), "Силовая (без записи)")) }
        val labour = t.othersRange(from, to).groupBy({ it.day }, { ActivityBurn.Labour(it.title.ifBlank { "Прочая активность" }, it.activeMinutes, it.rpe) })
        val watch = db.garmin().activitiesRange(from, to).groupBy({ it.day }, { ActivityBurn.Watch(it.type, it.name, it.durationMin, it.kcal) })
        return (strength.keys + labour.keys + watch.keys).associateWith { d ->
            ActivityBurn.day(weight, bmr, strength[d].orEmpty(), labour[d].orEmpty(), watch[d].orEmpty())
        }.filterValues { !it.isEmpty }
    }

    /** Активность за день как поток: пересчитывается, когда добавились тренировка, работа или данные Garmin. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun dayBurn(day: Long): kotlinx.coroutines.flow.Flow<ActivityBurn.Day> {
        val t = db.training()
        return kotlinx.coroutines.flow.combine(
            t.finishedWorkouts(), t.others(), t.marks(), db.garmin().lastActivities(30), settings.profile,
        ) { _, _, _, _, p -> p }
            .mapLatest { p -> burnRange(day, day, p)[day] ?: ActivityBurn.Day(emptyList()) }
            .flowOn(Dispatchers.IO)
    }

    /**
     * Пересчитать нормы: тренд веса → формула; раз в неделю — адаптивный расход по факту.
     * Если в профиле включены авто-нормы, результат записывается в профиль (его читают все экраны и коуч).
     * Безопасно вызывать часто: без изменений ничего не сохраняет.
     */
    suspend fun refreshTargets(today: Long = LocalDate.now().toEpochDay()): Targets? = targetsLock.withLock {
        val p = settings.profile.value
        val weighIns = db.body().weightsSince(today - 180).map { it.day to it.weightKg }
        if (weighIns.isEmpty()) {
            val e = settings.energy.value
            val note = "Добавьте взвешивание на вкладке «Тело» — нормы посчитаются от вашего веса."
            if (e.note != note) settings.saveEnergy(e.copy(note = note))
            return@withLock null
        }
        val weight = NutritionMath.weightTrend(weighIns).last().second
        val comp = bodyComp(p, weight, today)
        val inp = input(p, weight, comp)
        val formula = NutritionMath.formulaTdee(inp)
        var e = settings.energy.value
        val from = today - NutritionMath.WINDOW_DAYS
        val burn = if (p.activityToTarget) burnRange(from, today - 1, p).mapValues { it.value.kcal } else emptyMap()
        // Переключили режим «активность отдельно»: оценку по факту переводим в новую систему отсчёта
        // (базовый расход = полный − средняя активность за 3 недели) и не ждём недельного пересчёта
        if (e.adaptive && e.tdee != null && e.baseMode != p.activityToTarget) {
            val avg = burnRange(from, today - 1, p).values.sumOf { it.kcal } / NutritionMath.WINDOW_DAYS.toDouble()
            e = e.copy(tdee = e.tdee!! + if (p.activityToTarget) -avg else avg, baseMode = p.activityToTarget)
        }
        if (today - e.lastCheckDay >= 7) {
            val intake = dao.kcalByDay(from, today - 1).associate { it.day to it.kcal }
            val prev = if (e.adaptive && e.tdee != null) e.tdee!! else formula
            val a = NutritionMath.adaptiveTdee(intake, weighIns, today, prev, 0.6 * p.kcalTarget, firstTime = !e.adaptive, burnByDay = burn)
            e = if (a.tdee != null) EnergyState(tdee = a.tdee, adaptive = true, lastCheckDay = today, note = a.explanation, formulaTdee = formula,
                baseMode = p.activityToTarget)
            else e.copy(note = if (e.adaptive) "Оценка расхода не меняется: ${a.explanation.substringAfter("не хватает: ")}" else a.explanation)
        }
        val tdee = if (e.adaptive && e.tdee != null) e.tdee!! else formula
        val t = NutritionMath.targets(inp, tdee)
        e = e.copy(formulaTdee = formula, fatPct = comp?.fatPct, leanKg = comp?.leanKg, fatSource = comp?.source?.name ?: "",
            bmr = NutritionMath.bmr(inp))
        if (e != settings.energy.value) settings.saveEnergy(e)
        if (p.autoTargets) {
            val np = p.copy(kcalTarget = t.kcal, proteinTarget = t.protein, fatTarget = t.fat, carbsTarget = t.carbs)
            if (np != p) settings.saveProfile(np)
        }
        t
    }
}
