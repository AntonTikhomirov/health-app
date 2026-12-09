# Graph Report - health-app  (2026-12-09)

## Corpus Check
- 77 files · ~85,680 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 16 file(s) not represented in the graph (top: .xml 8, .ttf 2, .properties 2)

## Summary
- 1398 nodes · 3864 edges · 59 communities (41 shown, 18 thin omitted)
- Extraction: 92% EXTRACTED · 8% INFERRED · 0% AMBIGUOUS · INFERRED: 310 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `24fcdb2c`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- TrainingRepo
- TrainingScreen.kt
- Text
- TargetsTest
- .progress
- SmokeTest.kt
- PhotoScreens.kt
- GarminClient.kt
- PauseRepo
- NutritionRepo
- Inventory
- Text
- Speaker.kt
- TrainingScreen
- Step
- assertequals
- NudgeRepo
- TrainingDao
- Theme.kt
- Exercise
- Tab
- Equipment
- AppDatabase
- WeightEntry
- GarminDao
- LabParser
- Database.kt
- NutritionRepo.kt
- .progress
- FoodItem
- TodayScreen
- CalDay
- NutritionScreen
- NutritionRings
- TrainingRepo.kt
- Msg
- PhotoCompareScreen
- Quick
- Settings
- BodyPhotos.kt
- Muscle
- Силовой модуль: прогрессия, прикидка, план под инвентарь
- Common.kt
- Muted
- Питание: что сломано и что доработать
- 0.5.0: редизайн, активность в норме, фото прогресса
- PhotoMode
- RecognitionListener

## God Nodes (most connected - your core abstractions)
1. `Text` - 74 edges
2. `AppDatabase` - 46 edges
3. `Muted()` - 36 edges
4. `TrainingDao` - 34 edges
5. `Settings` - 32 edges
6. `NutritionScreen()` - 30 edges
7. `NutritionRepo` - 29 edges
8. `FoodItem` - 28 edges
9. `TodayScreen()` - 26 edges
10. `TrainingScreen()` - 26 edges

## Surprising Connections (you probably didn't know these)
- `TodayScreen()` --implements--> `Раздел «Сегодня»`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/ui/TodayScreen.kt → README.md
- `AppDatabase` --implements--> `Здоровяк — личное приложение здоровья`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/data/Database.kt → README.md
- `1. Почему «автоматизация диетологии» сейчас не работает` --references--> `WeightEntry`  [INFERRED]
  docs/research/nutrition-improvements-plan.md → app/src/main/java/com/tikhomirov/zdorovyak/data/Entities.kt
- `FoodEntry` --implements--> `Раздел «Питание» (штрихкод, фото тарелки, справочник)`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/data/Entities.kt → README.md
- `OtherActivity` --implements--> `Прочая активность (RPE × активные минуты) разгружает силовую`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/data/Entities.kt → README.md

## Import Cycles
- None detected.

## Communities (59 total, 18 thin omitted)

### Community 0 - "TrainingRepo"
Cohesion: 0.13
Nodes (7): TrainingMark, WorkoutEntity, Profile, TrainingRepo, LoggedExercise, PlannedExercise, WorkoutLog

### Community 2 - "Text"
Cohesion: 0.23
Nodes (16): AppRoot(), BodyScreen(), CoachScreen(), Big(), CardHeader(), dayLabel(), MacroBar(), NumField() (+8 more)

### Community 3 - "TargetsTest"
Cohesion: 0.05
Nodes (27): ActivityBurn, Day, Item, Labour, Source, ESTIMATE, GARMIN, Strength (+19 more)

### Community 4 - ".progress"
Cohesion: 0.34
Nodes (4): fmt(), Engine, ExState, Outcome

### Community 5 - "SmokeTest.kt"
Cohesion: 0.07
Nodes (4): MainActivity, ZTheme(), PauseFlowTest, SmokeTest

### Community 7 - "GarminClient.kt"
Cohesion: 0.10
Nodes (7): AuthFailed, GarminException, GarminTokens, login(), mobileLogin(), postJson(), python-библиотека garminconnect

### Community 8 - "PauseRepo"
Cohesion: 0.05
Nodes (35): Alt, Need, CALM, CONNECT, DISTRACT, JOY, REST, REWARD (+27 more)

### Community 9 - "NutritionRepo"
Cohesion: 0.21
Nodes (9): FoodItem, FoodOption, MealItem, NutritionRepo, BarcodeResult, ParsedMeal, toItem(), Open Food Facts (+1 more)

### Community 10 - "Inventory"
Cohesion: 0.24
Nodes (5): Inventory, PlanDay, PlanExercise, PlanValidator, ProgramPlan

### Community 11 - "Text"
Cohesion: 0.21
Nodes (20): Text, AltRow(), AuroraBox(), BentoTile(), BigChip(), Breath(), HungerScale(), NeedRow() (+12 more)

### Community 12 - "Speaker.kt"
Cohesion: 0.06
Nodes (8): CloudTts, GoogleCloudTts, TtsException, YandexTts, Speaker, UtteranceProgressListener, TtsText, TtsTextTest

### Community 13 - "TrainingScreen"
Cohesion: 0.19
Nodes (10): today(), dayName(), CheckRow(), OtherActivityDialog(), ProgramSetup(), TrainingScreen(), Здоровяк — личное приложение здоровья, Настройки (ключ Claude API, нормы КБЖУ, рост, цель, вход в Garmin) (+2 more)

### Community 15 - "Step"
Cohesion: 0.20
Nodes (10): Step, ALT, CHECK, DONE, FEEL, HUNGER, HUNGRY, MINDFUL (+2 more)

### Community 16 - "assertequals"
Cohesion: 0.07
Nodes (7): BaseFood, FoodBase, Portion, Portions, MigrationTest, FoodBaseTest, PortionsTest

### Community 18 - "TrainingDao"
Cohesion: 0.11
Nodes (9): TrainingDao, BodyPhoto, ExerciseFeedback, ExerciseStateEntity, LabReport, OtherActivity, ProgramEntity, SetLog (+1 more)

### Community 20 - "Exercise"
Cohesion: 0.08
Nodes (27): Catalog, Exercise, Joint, ELBOW, HIP, KNEE, LOWER_BACK, SHOULDER (+19 more)

### Community 21 - "Tab"
Cohesion: 0.22
Nodes (8): FloatingNav(), NavItem(), Tab, BODY, COACH, FOOD, TODAY, TRAINING

### Community 23 - "Equipment"
Cohesion: 0.22
Nodes (8): Equipment, BANDS, BARBELL, BENCH, DUMBBELLS, KETTLEBELL, MACHINES, PULLUP_BAR

### Community 27 - "WeightEntry"
Cohesion: 0.16
Nodes (4): BodyDao, Measurement, WeightEntry, Раздел «Тело» (вес, ИМТ, замеры)

### Community 29 - "GarminDao"
Cohesion: 0.20
Nodes (4): GarminDao, GarminActivity, GarminDay, Синхронизация Garmin (вручную и раз в 6 часов)

### Community 30 - "LabParser"
Cohesion: 0.10
Nodes (17): LabResult, LabParser, Parsed, LabRow, LabTable, LabsRepo, ImportResult, DynamicsTable() (+9 more)

### Community 31 - "Database.kt"
Cohesion: 0.10
Nodes (4): ChatDao, PauseDao, ChatMessage, PauseLog

### Community 32 - "NutritionRepo.kt"
Cohesion: 0.09
Nodes (4): Part, Pdf, Images, FoodSource

### Community 34 - "FoodItem"
Cohesion: 0.11
Nodes (4): DayKcal, FoodDao, LabDao, FoodEntry

### Community 35 - "TodayScreen"
Cohesion: 0.21
Nodes (12): CalendarState, DayDot(), DisciplineRow(), Legend(), rememberCalendar(), ScheduleDialog(), ScheduleHints(), StatTile() (+4 more)

### Community 36 - "CalDay"
Cohesion: 0.06
Nodes (37): FoodDay, NudgeCandidate, NudgeGroup, BODY, FOOD, PAUSE, PRAISE, TRAINING (+29 more)

### Community 38 - "NutritionScreen"
Cohesion: 0.25
Nodes (9): TextField1(), defaultMeal(), FoodDialog(), FoodDraft, InputTile(), MealChips(), MealReviewDialog(), NutritionScreen() (+1 more)

### Community 39 - "NutritionRings"
Cohesion: 0.24
Nodes (11): lerpWhite(), MacroRow(), Macros, MealSplitBar(), NutritionRings(), Over, FINE, WARN (+3 more)

### Community 42 - "TrainingRepo.kt"
Cohesion: 0.16
Nodes (9): Feel, EASY, HARD, NORMAL, SessionItem, SessionPlan, toModel(), ItemResult (+1 more)

### Community 44 - "Msg"
Cohesion: 0.20
Nodes (6): ClaudeClient, ClaudeException, Msg, CoachRepo, Claude API, Раздел «Коуч» (чат с Claude, КПТ/коучинг)

### Community 46 - "PhotoCompareScreen"
Cohesion: 0.36
Nodes (11): Image, BeforeAfter(), DayChips(), PhotoCaptureScreen(), PhotoCompareScreen(), PoseGuide(), rememberBitmap(), shortDate() (+3 more)

### Community 47 - "Quick"
Cohesion: 0.29
Nodes (7): Quick, FOOD_BARCODE, FOOD_MANUAL, FOOD_PHOTO, FOOD_PHRASE, OTHER_ACTIVITY, WEIGHT

### Community 54 - "BodyPhotos.kt"
Cohesion: 0.06
Nodes (9): App, PhotoReminder, Pose, BACK, FRONT, SIDE, NudgeWorker, GarminSyncWorker (+1 more)

### Community 55 - "Muscle"
Cohesion: 0.18
Nodes (11): Muscle, BACK, BICEPS, CALVES, CHEST, CORE, GLUTES, HAMSTRINGS (+3 more)

### Community 57 - "Силовой модуль: прогрессия, прикидка, план под инвентарь"
Cohesion: 0.12
Nodes (16): 1. Что говорят источники (и чего не говорят), 2. Правила прогрессии, 3. Прикидочные тренировки (неделя 0), 4. Как ИИ составляет план, 5. Модели данных (Room), 6. Риски и что не делать сейчас, Базовая схема: двойная прогрессия, Валидация движком (при нарушении — повторный запрос с перечнем ошибок, до 3 раз) (+8 more)

### Community 59 - "Common.kt"
Cohesion: 0.09
Nodes (3): DayTarget, rememberDayTarget(), setsText()

### Community 60 - "Muted"
Cohesion: 0.24
Nodes (11): Muted(), SectionTitle(), ChipRow(), SettingsScreen(), DaySheet(), SkipButtons(), LoggedExerciseRow(), PlannedPreview() (+3 more)

### Community 62 - "Питание: что сломано и что доработать"
Cohesion: 0.25
Nodes (7): 1. Почему «автоматизация диетологии» сейчас не работает, 2. Что делают аналоги (что брать, что нет), 3. Рекомендация: формула норм, 4. Рекомендация: откуда брать данные о продуктах, 5. Приоритизированный список доработок, 6. Что от вас нужно для согласования, Питание: что сломано и что доработать

### Community 63 - "0.5.0: редизайн, активность в норме, фото прогресса"
Cohesion: 0.33
Nodes (5): 0.5.0: редизайн, активность в норме, фото прогресса, Активность в норме калорий, Контраст WCAG 2.1 (на слоях Bg / Surface / Surface2 / Surface3), Редизайн, Фото прогресса

### Community 65 - "PhotoMode"
Cohesion: 0.67
Nodes (3): PhotoMode, CAPTURE, COMPARE

### Community 68 - "RecognitionListener"
Cohesion: 0.06
Nodes (22): VoiceInput, RecognitionListener, 1. Как устроены аналоги, 2. Доказательная база, 3. Риски, разобранные честно, 4. Фундамент для любого варианта (обязателен), 5. Варианты реализации, 6. Сравнение (+14 more)

## Knowledge Gaps
- **124 isolated node(s):** `OVEREAT`, `UNDEREAT`, `LOW_PROTEIN`, `NO_LOGGING`, `MISSED_TRAINING` (+119 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 370 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **18 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AppDatabase` connect `AppDatabase` to `TrainingRepo`, `NutritionRepo.kt`, `FoodItem`, `GarminClient.kt`, `PauseRepo`, `NutritionRepo`, `Msg`, `TrainingScreen`, `NudgeRepo`, `TrainingDao`, `BodyPhotos.kt`, `WeightEntry`, `GarminDao`, `LabParser`, `Database.kt`?**
  _High betweenness centrality (0.095) - this node is a cross-community bridge._
- **Are the 73 inferred relationships involving `Text` (e.g. with `AppRoot()` and `NavItem()`) actually correct?**
  _`Text` has 73 INFERRED edges - model-reasoned connections that need verification._
- **What connects `OVEREAT`, `UNDEREAT`, `LOW_PROTEIN` to the rest of the system?**
  _124 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `TrainingRepo` be split into smaller, more focused modules?**
  _Cohesion score 0.12923076923076923 - nodes in this community are weakly interconnected._
- **Why does `Settings` connect `Settings` to `TrainingRepo`, `NutritionRepo.kt`, `GarminClient.kt`, `PauseRepo`, `NutritionRepo`, `Msg`, `TrainingScreen`, `Speaker.kt`, `NudgeRepo`, `LabParser`?**
  _High betweenness centrality (0.048) - this node is a cross-community bridge._
- **Are the 33 inferred relationships involving `Muted()` (e.g. with `BodyScreen()` and `CoachScreen()`) actually correct?**
  _`Muted()` has 33 INFERRED edges - model-reasoned connections that need verification._
- **Should `TrainingScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.07801418439716312 - nodes in this community are weakly interconnected._