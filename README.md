# Nothing OS Svitlo Widget (Chernihivoblenergo)

Нативний Android-віджет 4x2 у стилі **Nothing OS** для відстеження графіків погодинних відключень (ГПВ) Чернігівобленерго з локальними сповіщеннями.

## Джерело даних
- `https://raw.githubusercontent.com/yaroslav2901/OE_OUTAGE_DATA/main/data/Chernihivoblenergo.json`
- Усі 12 підчерг (`GPV1.1`–`GPV6.2`), 48 півгодинних слотів на добу (`Europe/Kyiv`).

## Як отримати готовий `.apk` без Android Studio
1. Створіть репозиторій на GitHub і запуште папку `E:\myWork\nothing-svitlo-widget` у гілку `main`.
2. Відкрийте вкладку **Actions** → workflow **Build Android APK**.
3. Після завершення збірки завантажте артефакт **`nothing-svitlo-widget-debug-apk`** (`app-debug.apk`).
4. Встановіть APK на телефон Nothing і додайте віджет **Svitlo Widget (4×2)** на робочий стіл.

## Локальна перевірка бізнес-логіки (`:core`)
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
.\gradlew.bat :core:test --rerun-tasks
```

## Налаштування сповіщень у Nothing OS
У додатку створені два окремі системні канали Android:
- **Outage Alerts** — за 15 хв до відключення, можливого відключення (`Possible outage`) і увімкнення світла.
- **Schedule Updates** — коли змінюється графік на сьогодні або з'являється графік на завтра.

Для кожного каналу можна окремо налаштувати звук, DND та підсвітку **Nothing Glyph** у системних налаштуваннях сповіщень.
