package com.tikhomirov.zdorovyak.strength

import com.tikhomirov.zdorovyak.ai.ClaudeClient
import com.tikhomirov.zdorovyak.ai.Msg
import com.tikhomirov.zdorovyak.data.AppDatabase
import com.tikhomirov.zdorovyak.data.ExerciseFeedback
import com.tikhomirov.zdorovyak.data.ExerciseStateEntity
import com.tikhomirov.zdorovyak.data.OtherActivity
import com.tikhomirov.zdorovyak.data.Profile
import com.tikhomirov.zdorovyak.data.ProgramEntity
import com.tikhomirov.zdorovyak.data.SetLog
import com.tikhomirov.zdorovyak.data.TrainingMark
import com.tikhomirov.zdorovyak.data.WorkoutEntity
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate

data class SessionItem(
    val plan: PlanExercise,
    val exercise: Exercise,        // с учётом варианта (облегчённый/усложнённый)
    val state: ExState,
    val sets: Int,                 // с учётом разгрузки
    val skippedReason: String? = null,
)

data class SessionPlan(
    val dayName: String,
    val items: List<SessionItem>,
    val calibration: Boolean,
    val deload: Boolean,
    val labourNote: String?,
    val breakNote: String?,
    val programWeek: Int,
)

/** Дольше трёх часов тренировка не идёт: значит, её просто не закрыли. */
private const val MAX_WORKOUT_MS = 3 * 3600_000L

class TrainingRepo(private val db: AppDatabase, private val claude: ClaudeClient) {
    private val dao = db.training()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun parsePlan(p: ProgramEntity?): ProgramPlan? = p?.let { runCatching { json.decodeFromString<ProgramPlan>(it.json) }.getOrNull() }

    // ---------- Составление программы ----------

    suspend fun buildProgram(profile: Profile, onStatus: (String) -> Unit = {}): Pair<ProgramPlan, List<String>> {
        val banned = Catalog.jointsFromText(profile.limitations)
        val inv = profile.inventory
        val avail = Catalog.available(inv).filter { it.joints.none { j -> j in banned } }
        var plan: ProgramPlan? = null
        val log = mutableListOf<String>()
        if (claude.hasKey) {
            val catalogText = avail.joinToString("\n") { "${it.id} | ${it.nameRu} | ${it.pattern} | ${if (it.isLarge) "крупное" else "мелкое"}" }
            val system = """
Ты составляешь силовую программу для одного человека: мужчина, ${profile.age} лет, рост ${profile.heightCm} см, опыт: ${profile.experience}.
Цель: ${profile.goal}. Тренировок в неделю: ${profile.trainingDays}, длительность до ${profile.sessionMinutes} мин.
Инвентарь: ${inv.describe()}. Ограничения: ${profile.limitations.ifBlank { "нет" }}.

Правила:
- Используй только упражнения из списка ниже, по их id. Не придумывай новых.
- Фулбоди; за неделю закрой паттерны: SQUAT или LUNGE, HINGE, PUSH_H, PUSH_V, PULL_H, PULL_V, CORE.
- Старт: 2–3 подхода, диапазон повторов 8–12 для крупных и 10–15 для мелких упражнений, отдых 60–120 с.
- 4–6 рабочих подходов на группу мышц в неделю. Не больше 6 упражнений за тренировку.
- Для каждого упражнения дай alternativeId из того же списка: вариант на случай дискомфорта или занятого снаряда.
- Не назначай веса. Не ставь работу до отказа.
- Ровно ${profile.trainingDays} дня, назови их A, B, C, D по порядку.
Верни только JSON без пояснений по схеме:
{"days":[{"name":"A","exercises":[{"exerciseId":"goblet_squat","sets":3,"repMin":8,"repMax":12,"restSec":90,"alternativeId":"split_squat_db"}]}],"rationale":"коротко по-русски, почему так"}

Доступные упражнения (id | название | паттерн | размер):
$catalogText
""".trimIndent()
            val messages = mutableListOf(Msg("user", "Составь программу."))
            for (attempt in 1..3) {
                onStatus("ИИ составляет программу, попытка $attempt…")
                try {
                    val obj = claude.completeJson(system, messages, maxTokens = 3000)
                    val candidate = json.decodeFromJsonElement(ProgramPlan.serializer(), obj).copy(source = "ai")
                    val errs = PlanValidator.validate(candidate, inv, profile.trainingDays, profile.sessionMinutes, banned)
                    if (errs.isEmpty()) { plan = candidate; break }
                    log += "Попытка $attempt: ${errs.joinToString("; ")}"
                    messages += Msg("assistant", json.encodeToString(candidate))
                    messages += Msg("user", "План не прошёл проверку:\n- ${errs.joinToString("\n- ")}\nИсправь и верни полный JSON.")
                } catch (e: Exception) {
                    log += "Попытка $attempt: ${e.message}"
                }
            }
        } else log += "Ключ Claude не задан — использую базовый план."
        val final = plan ?: PlanValidator.fallbackPlan(inv, profile.trainingDays, banned)
        saveProgram(final, inv)
        return final to log
    }

    private suspend fun saveProgram(plan: ProgramPlan, inv: Inventory) {
        dao.deactivateAll()
        // Незаконченная тренировка не пропадает: сделанные подходы уходят в дневник как есть
        dao.unfinishedNow()?.let { closeDraft(it, listOf("Программа пересобрана: тренировка закрыта, цели не менялись.")) }
        dao.insertProgram(ProgramEntity(createdAt = System.currentTimeMillis(), json = json.encodeToString(plan)))
        val existing = dao.statesNow().associateBy { it.exerciseId }
        plan.days.flatMap { it.exercises }.distinctBy { it.exerciseId }.forEach { pe ->
            val ex = Catalog[pe.exerciseId] ?: return@forEach
            val old = existing[pe.exerciseId]
            // Прогресс переносится по id упражнения, диапазоны берём из нового плана
            val st = old?.copy(sets = pe.sets, repMin = pe.repMin, repMax = pe.repMax,
                targetReps = old.targetReps.coerceIn(pe.repMin, pe.repMax))
                ?: ExerciseStateEntity(
                    exerciseId = pe.exerciseId,
                    weightKg = Engine.starterWeight(ex, inv.weightsFor(ex.load)),
                    sets = pe.sets, repMin = pe.repMin, repMax = pe.repMax, targetReps = pe.repMin,
                )
            dao.upsertState(st)
        }
    }

    // ---------- Сегодняшняя тренировка ----------

    suspend fun nextSession(profile: Profile): SessionPlan? {
        val prog = dao.activeProgramNow() ?: return null
        val plan = parsePlan(prog) ?: return null
        val done = dao.lastWorkouts(500)
        val sinceProgram = done.filter { it.startedAt >= prog.createdAt }
        val draft = draft()
        // Идёт тренировка — собираем тот же день программы, иначе следующий по кругу
        val day = draft?.let { d -> plan.days.firstOrNull { it.name == d.workout.dayName } } ?: plan.days[sinceProgram.size % plan.days.size]
        val today = LocalDate.now().toEpochDay()
        val programWeek = ((today - LocalDate.ofEpochDay(prog.createdAt / 86_400_000).toEpochDay()) / 7).toInt()
        val deload = Engine.isDeloadWeek(programWeek)
        val states = dao.statesNow().associateBy { it.exerciseId }
        val inv = profile.inventory

        // Перерыв
        val lastDay = done.firstOrNull()?.day
        val gap = lastDay?.let { today - it } ?: 0
        var breakNote: String? = null

        // Прочая активность за последние 2 дня
        val others = dao.othersRange(today - 2, today)
        val heavyZones = others.filter { it.load >= 400 || it.zones.contains("LEGS") || it.zones.contains("BACK") }
        val labourNote = if (heavyZones.isNotEmpty())
            "Недавно: ${heavyZones.joinToString { "${it.title} (${it.load} ед.)" }}. Ноги и спину сегодня не грузим: присед/наклон пропущены, остальное по плану."
        else null

        val items = day.exercises.map { pe ->
            var st = states[pe.exerciseId]?.toModel() ?: ExState(pe.exerciseId, 0.0, pe.sets, pe.repMin, pe.repMax, pe.repMin)
            val baseEx = Catalog[pe.exerciseId]!!
            val ex = st.variantId?.let { Catalog[it] } ?: baseEx
            val exWeights = inv.weightsFor(ex.load)
            if (exWeights.any { it > 0 } && st.weightKg <= 0.0) {
                // Перешли с варианта без веса на вариант с отягощением — нужна новая прикидка
                st = st.copy(weightKg = Engine.starterWeight(ex, exWeights), calibrated = false, calibrationSessions = 0)
            } else if (exWeights.none { it > 0 } && st.weightKg > 0.0) {
                st = st.copy(weightKg = 0.0)
            }
            if (gap > 14 && st.calibrated) {
                val (s2, note) = Engine.afterBreak(gap, st, inv.weightsFor(ex.load))
                // Не сохраняем: план пересчитывается при каждом открытии, и записанная поправка −10% накладывалась бы снова и снова.
                // В базу она попадёт с результатом тренировки.
                st = s2; breakNote = note
            }
            val skip = if (labourNote != null && ex.pattern in setOf(Pattern.SQUAT, Pattern.HINGE, Pattern.LUNGE, Pattern.CARRY))
                "после физработы" else null
            val started = draft?.sets?.containsKey(ex.id) == true
            SessionItem(pe, ex, st, if (deload) Engine.deloadSets(st.sets) else st.sets, skip.takeIf { !started })
        }
        val calibration = items.any { !it.state.calibrated }
        return SessionPlan(day.name, items, calibration, deload && !calibration, labourNote, breakNote, programWeek)
    }

    // ---------- Идущая тренировка: каждый подход сразу в базе ----------

    /** Незаконченная тренировка: подходы и оценки, уже лежащие в базе. */
    data class Draft(val workout: WorkoutEntity, val sets: Map<String, List<SetLog>>, val feedback: Map<String, ExerciseFeedback>) {
        val setCount: Int get() = sets.values.sumOf { it.size }
    }

    suspend fun draft(): Draft? {
        val w = dao.unfinishedNow() ?: return null
        return Draft(w, dao.setsFor(w.id).groupBy { it.exerciseId }.mapValues { (_, l) -> l.sortedBy { it.setIndex } },
            dao.feedbackFor(w.id).associateBy { it.exerciseId })
    }

    private val draftLock = Mutex()

    /** Записать подход. Первый подход создаёт тренировку, поэтому пустых черновиков не бывает. */
    suspend fun saveSet(session: SessionPlan, exerciseId: String, index: Int, weightKg: Double, reps: Int, startedAt: Long) =
        withContext(NonCancellable) {
            draftLock.withLock {
                val wid = dao.unfinishedNow()?.id ?: dao.insertWorkout(
                    WorkoutEntity(day = LocalDate.now().toEpochDay(), startedAt = startedAt, dayName = session.dayName, calibration = session.calibration))
                dao.replaceSet(SetLog(workoutId = wid, exerciseId = exerciseId, setIndex = index, weightKg = weightKg, reps = reps))
            }
        }

    suspend fun saveFeel(exerciseId: String, feel: Feel, pain: Int) = withContext(NonCancellable) {
        draftLock.withLock {
            dao.unfinishedNow()?.let { dao.replaceFeedback(ExerciseFeedback(workoutId = it.id, exerciseId = exerciseId, feel = feel.name, pain = pain)) }
        }
        Unit
    }

    /** Удалить идущую тренировку вместе с подходами (начали по ошибке). Цели не трогаем: они меняются только при завершении. */
    suspend fun discardDraft() = draftLock.withLock {
        dao.unfinishedNow()?.let { dao.deleteSetsOf(it.id); dao.deleteFeedbackOf(it.id); dao.deleteWorkout(it.id) }
        Unit
    }

    /** Подходы этого упражнения в прошлой законченной тренировке. */
    suspend fun previousSets(exerciseId: String): List<SetLog> = dao.previousSets(exerciseId, Long.MAX_VALUE)

    /**
     * Закончить идущую тренировку по тому, что лежит в базе. Прогрессия считается только для упражнений с оценкой;
     * начатые без оценки остаются в дневнике, а их цели не меняются.
     */
    suspend fun finishDraft(profile: Profile): List<String> = withContext(NonCancellable) {
        val d = draft() ?: return@withContext emptyList()
        val session = nextSession(profile)
        val msgs = mutableListOf<String>()
        val rated = session?.items.orEmpty().filter { d.sets.containsKey(it.exercise.id) && d.feedback.containsKey(it.exercise.id) }
        val feels = rated.associate { i -> i.exercise.id to (Feel.entries.firstOrNull { it.name == d.feedback[i.exercise.id]!!.feel } ?: Feel.NORMAL) }
        if (session != null) {
            val freeze = session.deload || Engine.shouldFreeze(feels.values.toList())
            if (freeze && !session.deload) msgs += "Больше половины упражнений «тяжело»: в этот раз ничего не повышаем."
            val heavyLabour = session.labourNote != null
            rated.forEach { i ->
                val ex = i.exercise
                val (weight, reps) = Engine.workingSets(d.sets[ex.id]!!.map { it.weightKg to it.reps })
                val weights = profile.inventory.weightsFor(ex.load)
                val res = ExResult(reps, weight, feels[ex.id]!!, d.feedback[ex.id]!!.pain,
                    afterHeavyLabour = heavyLabour && ex.pattern in setOf(Pattern.SQUAT, Pattern.HINGE, Pattern.LUNGE))
                val out = if (!i.state.calibrated) Engine.calibrate(ex, i.state, res, weights)
                    else Engine.progress(ex, i.state, res, weights, freezeIncreases = freeze)
                dao.upsertState(out.state.toEntity())
                msgs += "${ex.nameRu}: ${out.message}" + if (ex.timed) " Один повтор здесь — $SEC_PER_REP секунд." else ""
            }
        }
        d.sets.keys.filter { it !in feels }.forEach { msgs += "${Catalog[it]?.nameRu ?: it}: записано без оценки, цель не меняем." }
        closeDraft(d.workout, msgs)
        msgs
    }

    private suspend fun closeDraft(w: WorkoutEntity, msgs: List<String>) {
        val sets = dao.setsFor(w.id).size
        if (sets == 0) { dao.deleteWorkout(w.id); return }
        // Забыли закончить и вернулись через полдня: длительность оцениваем по подходам, иначе расход калорий будет выдуманным
        val now = System.currentTimeMillis()
        val end = if (now - w.startedAt > MAX_WORKOUT_MS) w.startedAt + sets * 3 * 60_000L else now
        dao.setWorkoutNote(w.id, msgs.joinToString("\n"))
        dao.finishWorkout(w.id, end)
    }

    // ---------- Дневник ----------

    suspend fun workoutLog(id: Long): WorkoutLog? {
        val w = dao.workout(id) ?: return null
        return WorkoutLog.build(w, dao.setsFor(id), dao.feedbackFor(id)) { ex -> dao.previousSets(ex, w.startedAt) }
    }

    suspend fun workoutLogsOn(day: Long): List<WorkoutLog> = dao.workoutsOn(day).mapNotNull { workoutLog(it.id) }

    /** Что запланировано на день программы [planDay]: упражнения с текущими целями. */
    suspend fun preview(planDay: String): List<PlannedExercise> {
        val plan = parsePlan(dao.activeProgramNow()) ?: return emptyList()
        val day = plan.days.firstOrNull { it.name == planDay } ?: return emptyList()
        val states = dao.statesNow().associateBy { it.exerciseId }
        return day.exercises.map { pe ->
            val st = states[pe.exerciseId]
            val ex = st?.variantId?.let { Catalog[it] } ?: Catalog[pe.exerciseId]
            PlannedExercise(ex?.nameRu ?: pe.exerciseId, st?.sets ?: pe.sets, st?.targetReps ?: pe.repMin, st?.weightKg ?: 0.0, st?.calibrated == true)
        }
    }

    // ---------- Календарь ----------

    /** Какой день программы следующий: по кругу, считая тренировки с момента создания программы. */
    fun nextIndex(prog: ProgramEntity?, workouts: List<WorkoutEntity>): Int =
        prog?.let { p -> workouts.count { it.finishedAt != null && it.startedAt >= p.createdAt } } ?: 0

    /** Календарь [from]..[to] из того, что уже загружено экраном (Flow), — без запросов к базе. */
    fun calendar(
        profile: Profile, prog: ProgramEntity?, workouts: List<WorkoutEntity>, others: List<OtherActivity>,
        marks: List<TrainingMark>, from: Long, to: Long, today: Long = LocalDate.now().toEpochDay(),
    ): List<CalDay> {
        val plan = parsePlan(prog)
        val start = prog?.let { java.time.Instant.ofEpochMilli(it.createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay() } ?: Long.MAX_VALUE
        return Schedule.build(
            from, to, today, profile.weekdays,
            workouts = workouts.filter { it.finishedAt != null }.groupBy({ it.day }, { it.dayName }),
            replaced = others.filter { it.replacesWorkout }.map { it.day }.toSet(),
            marks = marks.associate { it.day to it.status },
            planDays = plan?.days?.map { it.name }.orEmpty(),
            nextIndex = nextIndex(prog, workouts),
            start = start,
        )
    }

    suspend fun calendarNow(profile: Profile, from: Long, to: Long): List<CalDay> =
        calendar(profile, dao.activeProgramNow(), dao.lastWorkouts(1000), dao.othersRange(from, to), dao.marksNow(), from, to)

    suspend fun mark(day: Long, status: String, note: String = "") = dao.upsertMark(TrainingMark(day, status, note))

    /** Снять отметку. Если это был перенос — убрать и «переехавший» день. */
    suspend fun clearMark(day: Long) {
        val all = dao.marksNow()
        all.filter { it.status == Mark.EXTRA && it.note == "из $day" }.forEach { dao.deleteMark(it.day) }
        dao.deleteMark(day)
    }

    /** Перенести тренировку с [day] на следующий день (если он и так плановый — просто освобождаем [day]). */
    suspend fun moveToNextDay(day: Long, weekdays: Set<Int>) {
        val marks = dao.marksNow().associate { it.day to it.status }
        dao.upsertMark(TrainingMark(day, Mark.MOVED))
        val next = day + 1
        if (!Schedule.isPlanned(next, weekdays, marks)) dao.upsertMark(TrainingMark(next, Mark.EXTRA, "из $day"))
    }

    suspend fun addOther(day: Long, title: String, minutes: Int, rpe: Int, zones: Set<String>, replaces: Boolean) {
        dao.insertOther(OtherActivity(day = day, title = title, activeMinutes = minutes, rpe = rpe,
            zones = zones.joinToString(","), load = minutes * rpe, replacesWorkout = replaces))
    }
}

fun ExerciseStateEntity.toModel() = ExState(exerciseId, weightKg, sets, repMin, repMax, targetReps, hardStreak, easyStreak, calibrated, calibrationSessions, variantId)
fun ExState.toEntity() = ExerciseStateEntity(exerciseId, weightKg, sets, repMin, repMax, targetReps, hardStreak, easyStreak, calibrated, calibrationSessions, System.currentTimeMillis(), variantId)
