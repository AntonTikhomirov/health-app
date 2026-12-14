# Graph Report - health-app  (2026-12-14)

## Corpus Check
- 79 files · ~87,502 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 16 file(s) not represented in the graph (top: .xml 8, .ttf 2, .properties 2)

## Summary
- 1427 nodes · 3932 edges · 78 communities (40 shown, 38 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 315 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ba170f98`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- TrainingRepo
- TrainingScreen.kt
- Text
- TargetsTest
- .progress
- SmokeTest.kt
- GarminClient.kt
- PauseRepo
- NutritionRepo
- Inventory
- Text
- UtteranceProgressListener
- Step
- MigrationTest
- TrainingDao
- Inventory
- Tab
- LabDao
- AppDatabase
- WeightEntry
- Entities.kt
- LabParser
- Database.kt
- NutritionRepo.kt
- .progress
- Query
- TodayScreen
- CalDay
- AppRoot.kt
- NutritionScreen
- NutritionRings
- GarminSyncWorker.kt
- TrainingRepo.kt
- BodyComp
- CoachRepo.kt
- ActivityBurn
- PhotoCompareScreen
- Quick
- Settings
- ActivityBurnTest
- .forName
- Speaker
- BodyPhotos.kt
- Muscle
- RecognitionListener
- Силовой модуль: прогрессия, прикидка, план под инвентарь
- Pattern
- TrainingCalendar.kt
- Muted
- .chunks
- Питание: что сломано и что доработать
- 0.5.0: редизайн, активность в норме, фото прогресса
- VoiceInput
- BodyCompTest
- Исходное исследование (версия 1, рамка РПП) — фон
- CloudTts
- .refreshTargets
- MainActivity.kt
- TrainingReminder
- Images.kt
- .doWork
- NutritionMath
- Версия 2 (актуальная): эмоциональное заедание, не РПП

## God Nodes (most connected - your core abstractions)
1. `Text` - 75 edges
2. `AppDatabase` - 46 edges
3. `Muted()` - 37 edges
4. `TrainingDao` - 34 edges
5. `Settings` - 31 edges
6. `NutritionRepo` - 30 edges
7. `NutritionScreen()` - 30 edges
8. `FoodItem` - 28 edges
9. `TrainingScreen()` - 26 edges
10. `TodayScreen()` - 26 edges

## Surprising Connections (you probably didn't know these)
- `Вариант Б. Программа CBT-GSH на 16 недель с ИИ-гидом (рекомендую)` --references--> `VoiceInput`  [INFERRED]
  docs/research/emotional-eating-pause.md → app/src/main/java/com/tikhomirov/zdorovyak/voice/VoiceInput.kt
- `Что сделано в 0.7.0` --references--> `PauseTest`  [INFERRED]
  docs/research/emotional-eating-pause.md → app/src/test/java/com/tikhomirov/zdorovyak/pause/PauseTest.kt
- `1. Почему «автоматизация диетологии» сейчас не работает` --references--> `Profile`  [INFERRED]
  docs/research/nutrition-improvements-plan.md → app/src/main/java/com/tikhomirov/zdorovyak/data/Settings.kt
- `NutritionScreen()` --implements--> `Раздел «Питание» (штрихкод, фото тарелки, справочник)`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/ui/NutritionScreen.kt → README.md
- `SettingsScreen()` --implements--> `Настройки (ключ Claude API, нормы КБЖУ, рост, цель, вход в Garmin)`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/ui/SettingsScreen.kt → README.md

## Import Cycles
- None detected.

## Communities (78 total, 38 thin omitted)

### Community 0 - "TrainingRepo"
Cohesion: 0.19
Nodes (3): ProgramEntity, TrainingMark, TrainingRepo

### Community 2 - "Text"
Cohesion: 0.12
Nodes (20): AppRoot(), BodyScreen(), CoachScreen(), Big(), CardHeader(), dayLabel(), MacroBar(), Pill() (+12 more)

### Community 4 - ".progress"
Cohesion: 0.28
Nodes (3): fmt(), Engine, Outcome

### Community 7 - "GarminClient.kt"
Cohesion: 0.14
Nodes (8): AuthFailed, GarminException, GarminTokens, login(), mobileLogin(), postJson(), Синхронизация Garmin (вручную и раз в 6 часов), python-библиотека garminconnect

### Community 8 - "PauseRepo"
Cohesion: 0.05
Nodes (34): Alt, Need, CALM, CONNECT, DISTRACT, JOY, REST, REWARD (+26 more)

### Community 9 - "NutritionRepo"
Cohesion: 0.07
Nodes (19): ClaudeClient, ClaudeException, Msg, CoachRepo, FoodItem, BaseFood, FoodBase, FoodOption (+11 more)

### Community 10 - "Inventory"
Cohesion: 0.17
Nodes (11): Joint, ELBOW, HIP, KNEE, LOWER_BACK, SHOULDER, WRIST, PlanDay (+3 more)

### Community 11 - "Text"
Cohesion: 0.21
Nodes (20): Text, AltRow(), AuroraBox(), BentoTile(), BigChip(), Breath(), HungerScale(), NeedRow() (+12 more)

### Community 15 - "Step"
Cohesion: 0.20
Nodes (10): Step, ALT, CHECK, DONE, FEEL, HUNGER, HUNGRY, MINDFUL (+2 more)

### Community 18 - "TrainingDao"
Cohesion: 0.12
Nodes (7): TrainingDao, ExerciseFeedback, SetLog, WorkoutEntity, LoggedExercise, PlannedExercise, WorkoutLog

### Community 20 - "Inventory"
Cohesion: 0.10
Nodes (18): Catalog, Equipment, BANDS, BARBELL, BENCH, DUMBBELLS, KETTLEBELL, MACHINES (+10 more)

### Community 21 - "Tab"
Cohesion: 0.22
Nodes (8): FloatingNav(), NavItem(), Tab, BODY, COACH, FOOD, TODAY, TRAINING

### Community 27 - "WeightEntry"
Cohesion: 0.18
Nodes (3): BodyDao, Measurement, WeightEntry

### Community 29 - "Entities.kt"
Cohesion: 0.12
Nodes (5): GarminDao, ExerciseStateEntity, GarminActivity, GarminDay, OtherActivity

### Community 30 - "LabParser"
Cohesion: 0.10
Nodes (17): LabResult, LabParser, Parsed, LabRow, LabTable, LabsRepo, ImportResult, DynamicsTable() (+9 more)

### Community 31 - "Database.kt"
Cohesion: 0.15
Nodes (3): DayKcal, PauseDao, PauseLog

### Community 33 - ".progress"
Cohesion: 0.32
Nodes (3): ExResult, ExState, EngineTest

### Community 34 - "Query"
Cohesion: 0.16
Nodes (4): ChatDao, FoodDao, ChatMessage, FoodEntry

### Community 35 - "TodayScreen"
Cohesion: 0.17
Nodes (17): CalendarState, DayDot(), DisciplineRow(), Legend(), rememberCalendar(), ScheduleDialog(), ScheduleHints(), StatTile() (+9 more)

### Community 36 - "CalDay"
Cohesion: 0.05
Nodes (39): NudgeRepo, FoodDay, NudgeCandidate, NudgeGroup, BODY, FOOD, PAUSE, PRAISE (+31 more)

### Community 37 - "AppRoot.kt"
Cohesion: 0.07
Nodes (3): PhotoMode, CAPTURE, COMPARE

### Community 38 - "NutritionScreen"
Cohesion: 0.17
Nodes (13): DayTarget, rememberDayTarget(), NumField(), TextField1(), defaultMeal(), FoodDialog(), FoodDraft, InputTile() (+5 more)

### Community 39 - "NutritionRings"
Cohesion: 0.27
Nodes (10): lerpWhite(), MacroRow(), MealSplitBar(), NutritionRings(), Over, FINE, WARN, pct() (+2 more)

### Community 42 - "TrainingRepo.kt"
Cohesion: 0.19
Nodes (9): Feel, EASY, HARD, NORMAL, SessionItem, SessionPlan, toEntity(), toModel() (+1 more)

### Community 43 - "BodyComp"
Cohesion: 0.21
Nodes (10): BodyComp, Estimate, Source, MANUAL, NAVY, RFM, SCALE, Sex (+2 more)

### Community 44 - "CoachRepo.kt"
Cohesion: 0.12
Nodes (9): Activity, HIGH, LIGHT, MODERATE, SEDENTARY, GoalMode, GAIN, LOSE (+1 more)

### Community 45 - "ActivityBurn"
Cohesion: 0.25
Nodes (9): ActivityBurn, Day, Item, Labour, Source, ESTIMATE, GARMIN, Strength (+1 more)

### Community 46 - "PhotoCompareScreen"
Cohesion: 0.13
Nodes (17): Image, BodyPhotos, Pose, BACK, FRONT, SIDE, BeforeAfter(), DayChips() (+9 more)

### Community 47 - "Quick"
Cohesion: 0.29
Nodes (7): Quick, FOOD_BARCODE, FOOD_MANUAL, FOOD_PHOTO, FOOD_PHRASE, OTHER_ACTIVITY, WEIGHT

### Community 50 - "Settings"
Cohesion: 0.19
Nodes (4): EnergyState, Profile, Settings, Настройки (ключ Claude API, нормы КБЖУ, рост, цель, вход в Garmin)

### Community 52 - ".forName"
Cohesion: 0.33
Nodes (3): Portion, Portions, PortionsTest

### Community 55 - "Muscle"
Cohesion: 0.18
Nodes (11): Muscle, BACK, BICEPS, CALVES, CHEST, CORE, GLUTES, HAMSTRINGS (+3 more)

### Community 57 - "Силовой модуль: прогрессия, прикидка, план под инвентарь"
Cohesion: 0.12
Nodes (16): 1. Что говорят источники (и чего не говорят), 2. Правила прогрессии, 3. Прикидочные тренировки (неделя 0), 4. Как ИИ составляет план, 5. Модели данных (Room), 6. Риски и что не делать сейчас, Базовая схема: двойная прогрессия, Валидация движком (при нарушении — повторный запрос с перечнем ошибок, до 3 раз) (+8 more)

### Community 58 - "Pattern"
Cohesion: 0.18
Nodes (11): Pattern, CARRY, CORE, HINGE, ISOLATION, LUNGE, PULL_H, PULL_V (+3 more)

### Community 60 - "Muted"
Cohesion: 0.18
Nodes (14): Muted(), SectionTitle(), BodyCompCard(), ChipRow(), SettingsScreen(), DaySheet(), SkipButtons(), feelColor() (+6 more)

### Community 62 - "Питание: что сломано и что доработать"
Cohesion: 0.25
Nodes (7): 1. Почему «автоматизация диетологии» сейчас не работает, 2. Что делают аналоги (что брать, что нет), 3. Рекомендация: формула норм, 4. Рекомендация: откуда брать данные о продуктах, 5. Приоритизированный список доработок, 6. Что от вас нужно для согласования, Питание: что сломано и что доработать

### Community 63 - "0.5.0: редизайн, активность в норме, фото прогресса"
Cohesion: 0.33
Nodes (5): 0.5.0: редизайн, активность в норме, фото прогресса, Активность в норме калорий, Контраст WCAG 2.1 (на слоях Bg / Surface / Surface2 / Surface3), Редизайн, Фото прогресса

### Community 68 - "Исходное исследование (версия 1, рамка РПП) — фон"
Cohesion: 0.12
Nodes (16): 1. Как устроены аналоги, 2. Доказательная база, 3. Риски, разобранные честно, 4. Фундамент для любого варианта (обязателен), 5. Варианты реализации, 6. Сравнение, 7. Моя рекомендация и порядок работ, 8. Решения Антона (2026-12-09, первый ответ; заменено версией 2 наверху) (+8 more)

### Community 69 - "CloudTts"
Cohesion: 0.31
Nodes (4): CloudTts, GoogleCloudTts, TtsException, YandexTts

### Community 76 - "Версия 2 (актуальная): эмоциональное заедание, не РПП"
Cohesion: 0.33
Nodes (5): Версия 2 (актуальная): эмоциональное заедание, не РПП, Предлагаемая функция: «Пауза» — 8 недель работы с заеданием, Цель похудеть: можно вернуть, Чем это отличается от РПП и что из этого следует, Эмоциональное заедание в «Здоровяке»: аналоги, доказательная база, варианты

## Knowledge Gaps
- **128 isolated node(s):** `MANUAL`, `SCALE`, `NAVY`, `RFM`, `M` (+123 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 375 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **38 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AppDatabase` connect `AppDatabase` to `TrainingRepo`, `Text`, `GarminClient.kt`, `PauseRepo`, `NutritionRepo`, `TrainingDao`, `LabDao`, `WeightEntry`, `Entities.kt`, `LabParser`, `Database.kt`, `NutritionRepo.kt`, `Query`, `CalDay`, `TrainingRepo.kt`, `CoachRepo.kt`, `PhotoCompareScreen`, `BodyPhotos.kt`, `PauseRepo.kt`?**
  _High betweenness centrality (0.075) - this node is a cross-community bridge._
- **Are the 74 inferred relationships involving `Text` (e.g. with `AppRoot()` and `NavItem()`) actually correct?**
  _`Text` has 74 INFERRED edges - model-reasoned connections that need verification._
- **What connects `MANUAL`, `SCALE`, `NAVY` to the rest of the system?**
  _128 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TrainingScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.10104529616724739 - nodes in this community are weakly interconnected._
- **Why does `CalDay` connect `CalDay` to `TrainingRepo`, `TrainingScreen.kt`, `TodayScreen`, `localdate`, `TrainingCalendar.kt`, `Muted`?**
  _High betweenness centrality (0.049) - this node is a cross-community bridge._
- **Are the 34 inferred relationships involving `Muted()` (e.g. with `BodyScreen()` and `CoachScreen()`) actually correct?**
  _`Muted()` has 34 INFERRED edges - model-reasoned connections that need verification._
- **Should `Text` be split into smaller, more focused modules?**
  _Cohesion score 0.11827956989247312 - nodes in this community are weakly interconnected._