# Graph Report - health-app  (2026-12-28)

## Corpus Check
- 94 files · ~103,317 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 16 file(s) not represented in the graph (top: .xml 8, .ttf 2, .properties 2)

## Summary
- 1664 nodes · 4814 edges · 86 communities (51 shown, 35 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 485 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `4c3163e8`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppDatabase
- LabsScreen.kt
- WorkoutScreen.kt
- TargetsTest
- .progress
- PauseFlowTest.kt
- GarminClient.kt
- Pause
- NutritionRepo
- Inventory
- PauseScreens.kt
- Speaker.kt
- Settings
- WorkoutLogUi.kt
- Step
- MigrationTest
- localdate
- Query
- Vitals
- Muscle
- Tab
- PhotoCompareScreen
- WeightEntry
- FoodFlow.kt
- Entities.kt
- LabParser
- Database.kt
- NutritionRepo.kt
- .progress
- FoodEntry
- TrainingCalendar.kt
- CalDay
- AppRoot.kt
- MealRatingTest
- VitalsScreens.kt
- Helpers.kt
- BpReading
- BodyComp
- CoachRepo.kt
- ActivityBurn
- Need
- Exercise
- Settings
- ActivityBurnTest
- VoiceInput
- Pause.kt
- BodyPhotos.kt
- PauseRepo
- FoodFlowTest.kt
- Силовой модуль: прогрессия, прикидка, план под инвентарь
- Pattern
- Text
- FStep
- Питание: что сломано и что доработать
- 0.5.0: редизайн, активность в норме, фото прогресса
- WStep
- BodyCompTest
- Исходное исследование (версия 1, рамка РПП) — фон
- SmokeTest.kt
- RecognitionListener
- MainActivity.kt
- .diaryWithHistoryAndBackfill
- LabsRepo.kt
- GarminSyncWorker.kt
- Pause
- Why
- TargetInput
- VitalsFlowTest.kt
- VitalsReminder
- Здоровяк — личное приложение здоровья
- .doWork
- NudgeWorker
- NutritionMath
- TrainingReminder
- Feel

## God Nodes (most connected - your core abstractions)
1. `Text` - 93 edges
2. `AppDatabase` - 49 edges
3. `TrainingDao` - 43 edges
4. `Muted()` - 37 edges
5. `Settings` - 34 edges
6. `TrainingRepo` - 33 edges
7. `NutritionRepo` - 31 edges
8. `TrainingScreen()` - 30 edges
9. `BigButton()` - 29 edges
10. `AppRoot()` - 28 edges

## Surprising Connections (you probably didn't know these)
- `OtherActivity` --implements--> `Прочая активность (RPE × активные минуты) разгружает силовую`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/data/Entities.kt → README.md
- `TodayScreen()` --implements--> `Раздел «Сегодня»`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/ui/TodayScreen.kt → README.md
- `Вариант Б. Программа CBT-GSH на 16 недель с ИИ-гидом (рекомендую)` --references--> `VoiceInput`  [INFERRED]
  docs/research/emotional-eating-pause.md → app/src/main/java/com/tikhomirov/zdorovyak/voice/VoiceInput.kt
- `AppDatabase` --implements--> `Здоровяк — личное приложение здоровья`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/data/Database.kt → README.md
- `WeightEntry` --implements--> `Раздел «Тело» (вес, ИМТ, замеры)`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/data/Entities.kt → README.md

## Import Cycles
- None detected.

## Communities (86 total, 35 thin omitted)

### Community 0 - "AppDatabase"
Cohesion: 0.15
Nodes (9): ProgramEntity, SetLog, WorkoutEntity, SessionPlan, TrainingRepo, Draft, LoggedExercise, PlannedExercise (+1 more)

### Community 1 - "LabsScreen.kt"
Cohesion: 0.21
Nodes (6): DynamicsTable(), flagColor(), flagMark(), HeaderCells(), labDate(), RowDialog()

### Community 4 - ".progress"
Cohesion: 0.17
Nodes (5): fmt(), Engine, Outcome, toEntity(), toModel()

### Community 7 - "GarminClient.kt"
Cohesion: 0.12
Nodes (6): AuthFailed, GarminException, GarminTokens, login(), mobileLogin(), postJson()

### Community 8 - "Pause"
Cohesion: 0.26
Nodes (3): Day, PauseTest, Что сделано в 0.7.0

### Community 9 - "NutritionRepo"
Cohesion: 0.16
Nodes (9): FoodItem, DraftFood, FoodOption, MealItem, NutritionRepo, BarcodeResult, ParsedMeal, Open Food Facts (+1 more)

### Community 10 - "Inventory"
Cohesion: 0.18
Nodes (11): Joint, ELBOW, HIP, KNEE, LOWER_BACK, SHOULDER, WRIST, PlanDay (+3 more)

### Community 12 - "Speaker.kt"
Cohesion: 0.06
Nodes (8): CloudTts, GoogleCloudTts, TtsException, YandexTts, Speaker, UtteranceProgressListener, TtsText, TtsTextTest

### Community 13 - "Settings"
Cohesion: 0.17
Nodes (9): ClaudeClient, ClaudeException, Msg, CoachRepo, NudgeRepo, AppDatabase, ChatMessage, Claude API (+1 more)

### Community 14 - "WorkoutLogUi.kt"
Cohesion: 0.26
Nodes (4): feelColor(), LoggedExerciseRow(), WorkoutLogContent(), WorkoutLogSheet()

### Community 15 - "Step"
Cohesion: 0.20
Nodes (10): Step, ALT, CHECK, DONE, FEEL, HUNGER, HUNGRY, MINDFUL (+2 more)

### Community 17 - "localdate"
Cohesion: 0.06
Nodes (8): BaseFood, FoodBase, Portion, Portions, FoodBaseTest, MealRatingTest, PortionsTest, WorkoutFlowTest

### Community 19 - "Vitals"
Cohesion: 0.08
Nodes (19): BpAvg, BpLevel, ELEVATED, HIGH, LOW, NORMAL, SEVERE, BpSlot (+11 more)

### Community 20 - "Muscle"
Cohesion: 0.18
Nodes (11): Muscle, BACK, BICEPS, CALVES, CHEST, CORE, GLUTES, HAMSTRINGS (+3 more)

### Community 21 - "Tab"
Cohesion: 0.13
Nodes (13): Entry, BP, FOOD, GLUCOSE, MEASURE, OTHER_ACTIVITY, WEIGHT, Tab (+5 more)

### Community 23 - "PhotoCompareScreen"
Cohesion: 0.12
Nodes (17): Image, BodyPhotos, Pose, BACK, FRONT, SIDE, BeforeAfter(), DayChips() (+9 more)

### Community 27 - "WeightEntry"
Cohesion: 0.18
Nodes (4): BodyDao, BodyPhoto, Measurement, WeightEntry

### Community 28 - "FoodFlow.kt"
Cohesion: 0.12
Nodes (4): defaultMeal(), newPhotoFile(), photoUri(), Points()

### Community 29 - "Entities.kt"
Cohesion: 0.15
Nodes (9): GarminDao, ExerciseFeedback, ExerciseStateEntity, GarminActivity, GarminDay, LabReport, OtherActivity, PauseLog (+1 more)

### Community 30 - "LabParser"
Cohesion: 0.15
Nodes (6): LabResult, LabParser, Parsed, LabRow, LabTable, LabParserTest

### Community 31 - "Database.kt"
Cohesion: 0.07
Nodes (4): ChatDao, DayKcal, LabDao, PauseDao

### Community 33 - ".progress"
Cohesion: 0.28
Nodes (3): ExResult, ExState, EngineTest

### Community 35 - "TrainingCalendar.kt"
Cohesion: 0.31
Nodes (9): CalendarState, DayDot(), DisciplineRow(), Legend(), rememberCalendar(), StatTile(), statusColor(), WeeksGrid() (+1 more)

### Community 36 - "CalDay"
Cohesion: 0.05
Nodes (38): FoodDay, NudgeCandidate, NudgeGroup, BODY, FOOD, PAUSE, PRAISE, TRAINING (+30 more)

### Community 37 - "AppRoot.kt"
Cohesion: 0.07
Nodes (4): PhotoMode, CAPTURE, COMPARE, Z

### Community 38 - "MealRatingTest"
Cohesion: 0.18
Nodes (9): FoodGroups, FoodTraits, MealRating, Level, GOOD, GREAT, NONE, SOSO (+1 more)

### Community 39 - "VitalsScreens.kt"
Cohesion: 0.10
Nodes (3): Macros, WeekKcalBars(), text()

### Community 41 - "Helpers.kt"
Cohesion: 0.18
Nodes (3): AppRule, scrollTo(), vertical()

### Community 42 - "BpReading"
Cohesion: 0.18
Nodes (3): VitalsDao, BpReading, GlucoseReading

### Community 43 - "BodyComp"
Cohesion: 0.21
Nodes (10): BodyComp, Estimate, Source, MANUAL, NAVY, RFM, SCALE, Sex (+2 more)

### Community 44 - "CoachRepo.kt"
Cohesion: 0.18
Nodes (5): Activity, HIGH, LIGHT, MODERATE, SEDENTARY

### Community 45 - "ActivityBurn"
Cohesion: 0.25
Nodes (9): ActivityBurn, Day, Item, Labour, Source, ESTIMATE, GARMIN, Strength (+1 more)

### Community 46 - "Need"
Cohesion: 0.20
Nodes (8): Need, CALM, CONNECT, DISTRACT, JOY, REST, REWARD, whyFor()

### Community 47 - "Exercise"
Cohesion: 0.08
Nodes (19): Catalog, Equipment, BANDS, BARBELL, BENCH, DUMBBELLS, KETTLEBELL, MACHINES (+11 more)

### Community 50 - "Settings"
Cohesion: 0.13
Nodes (3): EnergyState, Profile, Settings

### Community 53 - "Pause.kt"
Cohesion: 0.22
Nodes (7): Alt, Outcome, ATE, HUNGRY, LET_GO, MINDFUL, PauseProgram

### Community 57 - "Силовой модуль: прогрессия, прикидка, план под инвентарь"
Cohesion: 0.12
Nodes (16): 1. Что говорят источники (и чего не говорят), 2. Правила прогрессии, 3. Прикидочные тренировки (неделя 0), 4. Как ИИ составляет план, 5. Модели данных (Room), 6. Риски и что не делать сейчас, Базовая схема: двойная прогрессия, Валидация движком (при нарушении — повторный запрос с перечнем ошибок, до 3 раз) (+8 more)

### Community 58 - "Pattern"
Cohesion: 0.18
Nodes (11): Pattern, CARRY, CORE, HINGE, ISOLATION, LUNGE, PULL_H, PULL_V (+3 more)

### Community 60 - "Text"
Cohesion: 0.06
Nodes (101): Text, repsText(), SessionItem, DayTarget, rememberDayTarget(), AppRoot(), BottomNav(), ActionButton() (+93 more)

### Community 61 - "FStep"
Cohesion: 0.22
Nodes (9): FStep, CHECK, HOW, ITEM, MEAL, PHOTO, REVIEW, SAY (+1 more)

### Community 62 - "Питание: что сломано и что доработать"
Cohesion: 0.25
Nodes (7): 1. Почему «автоматизация диетологии» сейчас не работает, 2. Что делают аналоги (что брать, что нет), 3. Рекомендация: формула норм, 4. Рекомендация: откуда брать данные о продуктах, 5. Приоритизированный список доработок, 6. Что от вас нужно для согласования, Питание: что сломано и что доработать

### Community 63 - "0.5.0: редизайн, активность в норме, фото прогресса"
Cohesion: 0.33
Nodes (5): 0.5.0: редизайн, активность в норме, фото прогресса, Активность в норме калорий, Контраст WCAG 2.1 (на слоях Bg / Surface / Surface2 / Surface3), Редизайн, Фото прогресса

### Community 64 - "WStep"
Cohesion: 0.25
Nodes (8): WStep, DONE, FEEL, LIST, PICK_REPS, PICK_WEIGHT, REST, SET

### Community 68 - "Исходное исследование (версия 1, рамка РПП) — фон"
Cohesion: 0.10
Nodes (20): 1. Как устроены аналоги, 2. Доказательная база, 3. Риски, разобранные честно, 4. Фундамент для любого варианта (обязателен), 5. Варианты реализации, 6. Сравнение, 7. Моя рекомендация и порядок работ, 8. Решения Антона (2026-12-09, первый ответ; заменено версией 2 наверху) (+12 more)

### Community 72 - ".diaryWithHistoryAndBackfill"
Cohesion: 0.29
Nodes (6): await(), desc(), has(), shot(), tab(), tap()

### Community 73 - "LabsRepo.kt"
Cohesion: 0.14
Nodes (5): Part, Pdf, Images, LabsRepo, ImportResult

### Community 75 - "Pause"
Cohesion: 0.33
Nodes (5): Pause, P, Stats, Tag, Stage

### Community 76 - "Why"
Cohesion: 0.20
Nodes (10): Why, BOREDOM, CELEBRATE, HABIT, HUNGER, LOW, REWARD, SOCIAL (+2 more)

### Community 77 - "TargetInput"
Cohesion: 0.31
Nodes (5): GoalMode, GAIN, LOSE, MAINTAIN, TargetInput

### Community 80 - "Здоровяк — личное приложение здоровья"
Cohesion: 0.25
Nodes (6): Синхронизация Garmin (вручную и раз в 6 часов), python-библиотека garminconnect, Здоровяк — личное приложение здоровья, Настройки (ключ Claude API, нормы КБЖУ, рост, цель, вход в Garmin), Раздел «Сегодня», Раздел «Тело» (вес, ИМТ, замеры)

### Community 85 - "Feel"
Cohesion: 0.40
Nodes (4): Feel, EASY, HARD, NORMAL

## Knowledge Gaps
- **157 isolated node(s):** `CAPTURE`, `COMPARE`, `TODAY`, `FOOD`, `TRAINING` (+152 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 405 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **35 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AppDatabase` connect `Settings` to `AppDatabase`, `GarminClient.kt`, `NutritionRepo`, `PhotoCompareScreen`, `Profile`, `WeightEntry`, `Entities.kt`, `LabParser`, `Database.kt`, `NutritionRepo.kt`, `FoodEntry`, `BpReading`, `Settings`, `Pause.kt`, `BodyPhotos.kt`, `PauseRepo`, `LabsRepo.kt`, `Здоровяк — личное приложение здоровья`?**
  _High betweenness centrality (0.104) - this node is a cross-community bridge._
- **Are the 92 inferred relationships involving `Text` (e.g. with `AppRoot()` and `BottomNav()`) actually correct?**
  _`Text` has 92 INFERRED edges - model-reasoned connections that need verification._
- **What connects `CAPTURE`, `COMPARE`, `TODAY` to the rest of the system?**
  _157 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `WorkoutScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07207207207207207 - nodes in this community are weakly interconnected._
- **Why does `Settings` connect `Settings` to `GarminClient.kt`, `NutritionRepo`, `Speaker.kt`, `Settings`, `NutritionRepo.kt`, `BodyPhotos.kt`, `PauseRepo`, `LabsRepo.kt`, `VitalsReminder`, `Здоровяк — личное приложение здоровья`?**
  _High betweenness centrality (0.065) - this node is a cross-community bridge._
- **Are the 34 inferred relationships involving `Muted()` (e.g. with `BigSwitch()` and `MeasureScreen()`) actually correct?**
  _`Muted()` has 34 INFERRED edges - model-reasoned connections that need verification._
- **Should `PhotoScreens.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.0625 - nodes in this community are weakly interconnected._