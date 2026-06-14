# HabitQuest Architecture & File Walkthrough

HabitQuest is a modern Android application designed using the latest Android architecture principles: **MVVM**, **Jetpack Compose**, **Room Database**, **WorkManager for alerts**, **Hilt for Dependency Injection**, and **OpenAI integration** (with high-quality local simulation fallbacks).

---

## 🏗️ Core Architecture Overview

```mermaid
graph TD
    UI[Jetpack Compose UI Screens] -->|Observe State| VM[HabitViewModel]
    VM -->|Call functions & flows| Repo[TaskRepository]
    Repo -->|Local CRUD| Dao[TaskDao]
    Repo -->|Web completions| AI[OpenAIPredictor]
    Dao -->|Read/Write| DB[(Room SQLite Database)]
    Worker[NotificationWorker] -->|Fetch details| Repo
    Receiver[NotificationActionReceiver] -->|Complete/Postpone| Repo
```

---

## 📂 Key Components & File Directory

Here is the breakdown of all implemented components:

### 1. Data Layer (`com.abyss.habitquest.data`)
*   **Enums (`data.model`)**:
    *   [Category.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/model/Category.kt): Defines CODING, LEARNING, FITNESS, CAREER, READING, and PERSONAL.
    *   [Priority.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/model/Priority.kt): HIGH, MEDIUM, and LOW.
*   **Room Database (`data.local`)**:
    *   [TaskEntity.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/local/TaskEntity.kt): Stores custom task details, reminders, streak, postponement counts, and custom reasons.
    *   [CompletionHistoryEntity.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/local/CompletionHistoryEntity.kt): Logs completion timestamps for weekly/monthly analytics.
    *   [UserStatsEntity.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/local/UserStatsEntity.kt): Gamification system tracker (total XP, current levels, and overall streaks).
    *   [TaskDao.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/local/TaskDao.kt): SQL interface with flow streams.
    *   [AppDatabase.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/local/AppDatabase.kt): Room base configuration.
*   **AI Service (`data.api`)**:
    *   [OpenAIPredictor.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/api/OpenAIPredictor.kt): Handles OkHttp requests to the OpenAI Chat Completion endpoint. If no API key is specified in settings, it gracefully falls back to local simulation mode to return authentic suggestions and analytics templates immediately.
*   **Repository (`data.repository`)**:
    *   [TaskRepository.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/data/repository/TaskRepository.kt): Unifies Room transactions, streak updates, XP awards, and OpenAI service calls.

### 2. Dependency Injection (`com.abyss.habitquest.di`)
*   [DatabaseModule.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/di/DatabaseModule.kt): Configures Room Database instances.
*   [NetworkModule.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/di/NetworkModule.kt): Configures OpenAI API clients.
*   [DatabaseEntryPoint.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/di/DatabaseEntryPoint.kt): Interface enabling repository access inside non-managed components (like WorkManager Workers and BroadcastReceivers).

### 3. Background Services & Alerts (`com.abyss.habitquest.worker`)
*   [ReminderScheduler.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/worker/ReminderScheduler.kt): Dispatches WorkManager alerts for scheduled times and handles custom postponements.
*   [NotificationWorker.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/worker/NotificationWorker.kt): Constructs notification views with custom action intents.
*   [NotificationActionReceiver.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/worker/NotificationActionReceiver.kt): Receiver that handles clicking "[Done]" (updates database and awards XP instantly from context) and "[Do Later]" (schedules a 15-minute postponement worker).

### 4. UI Layer (`com.abyss.habitquest.ui`)
*   **Aesthetics Theme (`ui.theme`)**:
    *   [Color.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/theme/Color.kt): High-end cyberpunk dark styling palette with glassmorphism values.
    *   [Theme.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/theme/Theme.kt): Sets colors and disables standard system dynamic colors to preserve visual identity.
*   **Reusable Components (`ui.components`)**:
    *   [GlassCard.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/components/GlassCard.kt): A translucent card with vertical gradients and borders for the premium glass aesthetic.
    *   [CategoryBadge.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/components/CategoryBadge.kt): Categories displaying specific icons.
    *   [XPProgress.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/components/XPProgress.kt): Level indicator with neon horizontal progress bars.
*   **Screens (`ui.screens`)**:
    *   [DashboardScreen.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/screens/DashboardScreen.kt): Today's tasks, streak flame counts, motivational quote of the day, AI Coach advice, and the "Do Later" delay popup.
    *   [TaskCreationScreen.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/screens/TaskCreationScreen.kt): Forms to define titles, categories, priorities, and custom reminder times.
    *   [AnalyticsScreen.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/screens/AnalyticsScreen.kt): Custom Canvas Bar charts showing weekly completions, category metrics, and most postponed tasks lists.
    *   [AISuggestionsScreen.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/screens/AISuggestionsScreen.kt): Goal/Interest editor that requests recommendations from the AI Coach and inserts them.
    *   [GamificationScreen.kt](file:///c:/Users/gkxp1/AndroidStudioProjects/HabitQuest/app/src/main/java/com/abyss/habitquest/ui/screens/GamificationScreen.kt): Unlocked and locked badge indicators, overall level metrics, and OpenAI API Key setup.

---

## 🛠️ Setup & Execution Instructions

1.  **Notification Permissions**: The application asks for permission automatically on Android 13+ upon launching.
2.  **API Key Configuration**:
    *   By default, the application runs in **Simulation Mode** (fully working mock views).
    *   To use live OpenAI requests, navigate to **Hero (Achievements & Settings)**, tap **Set Key**, enter your OpenAI API key, and hit **Save Key**. The app will now communicate directly with OpenAI's `gpt-4o-mini` API!
