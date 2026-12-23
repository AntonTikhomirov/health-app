# Graph Report - health-app  (2026-12-23)

## Corpus Check
- 88 files · ~94,420 words
- Verdict: corpus is large enough that graph structure adds value.
- Unclassified: 16 file(s) not represented in the graph (top: .xml 8, .ttf 2, .properties 2)

## Summary
- 1561 nodes · 4465 edges · 74 communities (43 shown, 31 thin omitted)
- Extraction: 90% EXTRACTED · 10% INFERRED · 0% AMBIGUOUS · INFERRED: 459 edges (avg confidence: 0.85)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `7b4a6ea4`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- AppDatabase
- LabsScreen.kt
- TargetsTest
- .progress
- PauseFlowTest.kt
- PhotoScreens.kt
- GarminClient.kt
- Pause
- NutritionRepo
- Inventory
- Text
- Speaker.kt
- Settings
- BigControls.kt
- Step
- MigrationTest
- localdate
- Query
- Theme.kt
- Exercise
- Tab
- LabDao
- Profile
- WeightEntry
- FoodFlow.kt
- GarminDao
- LabParser
- Database.kt
- NutritionRepo.kt
- .progress
- FoodEntry
- TrainingCalendar.kt
- CalDay
- AppRoot.kt
- MealRatingTest
- TodayScreen.kt
- Helpers.kt
- SessionItem
- BodyComp
- CoachRepo.kt
- ActivityBurn
- Why
- Inventory
- ActivityBurnTest
- WorkoutScreen.kt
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
- RecognitionListener
- SmokeTest.kt
- FoodBase
- MainActivity.kt
- LabsRepo.kt
- PauseLog

## God Nodes (most connected - your core abstractions)
1. `Text` - 89 edges
2. `AppDatabase` - 46 edges
3. `TrainingDao` - 43 edges
4. `Muted()` - 36 edges
5. `TrainingRepo` - 33 edges
6. `Settings` - 31 edges
7. `NutritionRepo` - 31 edges
8. `TrainingScreen()` - 30 edges
9. `BigButton()` - 28 edges
10. `AppRoot()` - 27 edges

## Surprising Connections (you probably didn't know these)
- `TodayScreen()` --implements--> `Раздел «Сегодня»`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/ui/TodayScreen.kt → README.md
- `OtherActivity` --implements--> `Прочая активность (RPE × активные минуты) разгружает силовую`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/data/Entities.kt → README.md
- `Что сделано в 0.7.0` --references--> `PauseTest`  [INFERRED]
  docs/research/emotional-eating-pause.md → app/src/test/java/com/tikhomirov/zdorovyak/pause/PauseTest.kt
- `AppDatabase` --implements--> `Здоровяк — личное приложение здоровья`  [INFERRED]
  app/src/main/java/com/tikhomirov/zdorovyak/data/Database.kt → README.md
- `1. Почему «автоматизация диетологии» сейчас не работает` --references--> `Profile`  [INFERRED]
  docs/research/nutrition-improvements-plan.md → app/src/main/java/com/tikhomirov/zdorovyak/data/Settings.kt

## Import Cycles
- None detected.

## Communities (74 total, 31 thin omitted)

### Community 0 - "AppDatabase"
Cohesion: 0.14
Nodes (18): AppDatabase, ChatMessage, ExerciseFeedback, ExerciseStateEntity, GarminDay, LabReport, Measurement, OtherActivity (+10 more)

### Community 1 - "LabsScreen.kt"
Cohesion: 0.13
Nodes (8): LabRow, LabTable, DynamicsTable(), flagColor(), flagMark(), HeaderCells(), labDate(), RowDialog()

### Community 3 - "TargetsTest"
Cohesion: 0.21
Nodes (3): NutritionMath, Adaptive, TargetsTest

### Community 4 - ".progress"
Cohesion: 0.17
Nodes (7): fmt(), Engine, Feel, EASY, HARD, NORMAL, Outcome

### Community 7 - "GarminClient.kt"
Cohesion: 0.10
Nodes (7): AuthFailed, GarminException, GarminTokens, login(), mobileLogin(), postJson(), python-библиотека garminconnect

### Community 8 - "Pause"
Cohesion: 0.17
Nodes (7): Pause, Day, P, Stats, Tag, Stage, PauseTest

### Community 9 - "NutritionRepo"
Cohesion: 0.14
Nodes (9): FoodItem, DraftFood, FoodOption, MealItem, NutritionRepo, BarcodeResult, ParsedMeal, Open Food Facts (+1 more)

### Community 10 - "Inventory"
Cohesion: 0.18
Nodes (11): Joint, ELBOW, HIP, KNEE, LOWER_BACK, SHOULDER, WRIST, PlanDay (+3 more)

### Community 11 - "Text"
Cohesion: 0.11
Nodes (17): AltRow(), AuroraBox(), BentoTile(), BigChip(), Breath(), HungerScale(), NeedRow(), Numbered() (+9 more)

### Community 12 - "Speaker.kt"
Cohesion: 0.06
Nodes (8): CloudTts, GoogleCloudTts, TtsException, YandexTts, Speaker, UtteranceProgressListener, TtsText, TtsTextTest

### Community 13 - "Settings"
Cohesion: 0.12
Nodes (9): ClaudeClient, ClaudeException, Msg, CoachRepo, NudgeRepo, NudgeRecord, Settings, Claude API (+1 more)

### Community 15 - "Step"
Cohesion: 0.20
Nodes (10): Step, ALT, CHECK, DONE, FEEL, HUNGER, HUNGRY, MINDFUL (+2 more)

### Community 17 - "localdate"
Cohesion: 0.08
Nodes (5): Portion, Portions, FoodBaseTest, PortionsTest, WorkoutFlowTest

### Community 20 - "Exercise"
Cohesion: 0.10
Nodes (21): Catalog, Equipment, BANDS, BARBELL, BENCH, DUMBBELLS, KETTLEBELL, MACHINES (+13 more)

### Community 21 - "Tab"
Cohesion: 0.15
Nodes (11): Entry, FOOD, MEASURE, OTHER_ACTIVITY, WEIGHT, Tab, BODY, COACH (+3 more)

### Community 26 - "Profile"
Cohesion: 0.18
Nodes (3): EnergyState, Profile, Настройки (ключ Claude API, нормы КБЖУ, рост, цель, вход в Garmin)

### Community 27 - "WeightEntry"
Cohesion: 0.18
Nodes (3): BodyDao, BodyPhoto, WeightEntry

### Community 29 - "GarminDao"
Cohesion: 0.13
Nodes (7): GarminDao, GarminActivity, Синхронизация Garmin (вручную и раз в 6 часов), Здоровяк — личное приложение здоровья, Раздел «Сегодня», Раздел «Тело» (вес, ИМТ, замеры), Раздел «Тренировки»

### Community 30 - "LabParser"
Cohesion: 0.17
Nodes (3): LabParser, Parsed, LabParserTest

### Community 32 - "NutritionRepo.kt"
Cohesion: 0.15
Nodes (4): Part, Pdf, FoodSource, toItem()

### Community 33 - ".progress"
Cohesion: 0.28
Nodes (3): ExResult, ExState, EngineTest

### Community 35 - "TrainingCalendar.kt"
Cohesion: 0.26
Nodes (9): CalendarState, DayDot(), DisciplineRow(), Legend(), rememberCalendar(), StatTile(), statusColor(), WeeksGrid() (+1 more)

### Community 36 - "CalDay"
Cohesion: 0.06
Nodes (37): FoodDay, NudgeCandidate, NudgeGroup, BODY, FOOD, PAUSE, PRAISE, TRAINING (+29 more)

### Community 37 - "AppRoot.kt"
Cohesion: 0.10
Nodes (3): PhotoMode, CAPTURE, COMPARE

### Community 38 - "MealRatingTest"
Cohesion: 0.13
Nodes (10): FoodGroups, FoodTraits, MealRating, Level, GOOD, GREAT, NONE, SOSO (+2 more)

### Community 41 - "Helpers.kt"
Cohesion: 0.13
Nodes (9): AppRule, await(), desc(), has(), scrollTo(), shot(), tab(), tap() (+1 more)

### Community 42 - "SessionItem"
Cohesion: 0.38
Nodes (3): SessionItem, SessionPlan, toModel()

### Community 43 - "BodyComp"
Cohesion: 0.21
Nodes (10): BodyComp, Estimate, Source, MANUAL, NAVY, RFM, SCALE, Sex (+2 more)

### Community 44 - "CoachRepo.kt"
Cohesion: 0.12
Nodes (10): Activity, HIGH, LIGHT, MODERATE, SEDENTARY, GoalMode, GAIN, LOSE (+2 more)

### Community 45 - "ActivityBurn"
Cohesion: 0.25
Nodes (9): ActivityBurn, Day, Item, Labour, Source, ESTIMATE, GARMIN, Strength (+1 more)

### Community 46 - "Why"
Cohesion: 0.11
Nodes (18): Need, CALM, CONNECT, DISTRACT, JOY, REST, REWARD, Why (+10 more)

### Community 47 - "Inventory"
Cohesion: 0.15
Nodes (8): Inventory, Load, BAND, BARBELL, BODYWEIGHT, DUMBBELL, KETTLEBELL, MACHINE

### Community 53 - "Pause.kt"
Cohesion: 0.22
Nodes (7): Alt, Outcome, ATE, HUNGRY, LET_GO, MINDFUL, PauseProgram

### Community 54 - "BodyPhotos.kt"
Cohesion: 0.06
Nodes (10): App, BodyPhotos, PhotoReminder, Pose, BACK, FRONT, SIDE, NudgeWorker (+2 more)

### Community 57 - "Силовой модуль: прогрессия, прикидка, план под инвентарь"
Cohesion: 0.12
Nodes (16): 1. Что говорят источники (и чего не говорят), 2. Правила прогрессии, 3. Прикидочные тренировки (неделя 0), 4. Как ИИ составляет план, 5. Модели данных (Room), 6. Риски и что не делать сейчас, Базовая схема: двойная прогрессия, Валидация движком (при нарушении — повторный запрос с перечнем ошибок, до 3 раз) (+8 more)

### Community 58 - "Pattern"
Cohesion: 0.18
Nodes (11): Pattern, CARRY, CORE, HINGE, ISOLATION, LUNGE, PULL_H, PULL_V (+3 more)

### Community 60 - "Text"
Cohesion: 0.07
Nodes (94): Image, Text, repsText(), DayTarget, rememberDayTarget(), AppRoot(), BottomNav(), ActionButton() (+86 more)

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

### Community 68 - "RecognitionListener"
Cohesion: 0.05
Nodes (23): VoiceInput, RecognitionListener, 1. Как устроены аналоги, 2. Доказательная база, 3. Риски, разобранные честно, 4. Фундамент для любого варианта (обязателен), 5. Варианты реализации, 6. Сравнение (+15 more)

### Community 73 - "LabsRepo.kt"
Cohesion: 0.16
Nodes (5): Images, LabsRepo, ImportResult, newPhotoFile(), photoUri()

## Knowledge Gaps
- **144 isolated node(s):** `GREAT`, `GOOD`, `SOSO`, `WEAK`, `NONE` (+139 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 382 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **31 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `AppDatabase` connect `AppDatabase` to `GarminClient.kt`, `NutritionRepo`, `Settings`, `LabDao`, `Profile`, `WeightEntry`, `GarminDao`, `Database.kt`, `NutritionRepo.kt`, `FoodEntry`, `Pause.kt`, `BodyPhotos.kt`, `PauseRepo`, `LabsRepo.kt`, `PauseLog`?**
  _High betweenness centrality (0.081) - this node is a cross-community bridge._
- **Are the 88 inferred relationships involving `Text` (e.g. with `AppRoot()` and `BottomNav()`) actually correct?**
  _`Text` has 88 INFERRED edges - model-reasoned connections that need verification._
- **What connects `GREAT`, `GOOD`, `SOSO` to the rest of the system?**
  _144 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `AppDatabase` be split into smaller, more focused modules?**
  _Cohesion score 0.14487179487179488 - nodes in this community are weakly interconnected._
- **Why does `App` connect `BodyPhotos.kt` to `PauseFlowTest.kt`, `Settings`, `localdate`, `AppRoot.kt`, `FoodFlowTest.kt`, `Text`?**
  _High betweenness centrality (0.038) - this node is a cross-community bridge._
- **Are the 33 inferred relationships involving `Muted()` (e.g. with `BigSwitch()` and `MeasureScreen()`) actually correct?**
  _`Muted()` has 33 INFERRED edges - model-reasoned connections that need verification._
- **Should `LabsScreen.kt` be split into smaller, more focused modules?**
  _Cohesion score 0.12873563218390804 - nodes in this community are weakly interconnected._