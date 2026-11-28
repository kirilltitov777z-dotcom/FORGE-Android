# FORGE — Android (Kotlin)

Нативный Android-проект на Kotlin без Unity и Godot. Собирается в GitHub Actions без лицензий и ключей в репозитории.

- Скачать APK: https://github.com/kirilltitov777z-dotcom/FORGE-Android/releases
- Сборки: https://github.com/kirilltitov777z-dotcom/FORGE-Android/actions

## Что внутри

- 305 скинов, 36 кейсов, шансы перед открытием.
- Апгрейд с круглым барабаном, ставками x1/x2/x4/x8 и шансами 25/35/55/75.
- Инвентарь с фильтрами, сортировкой и продажей с карточки.
- Мастерская: свои кейсы за 1 500 ₽, импорт JSON, бэкап.
- Приятные звуки в `res/raw`, отключаются кнопкой ♪.
- Жёстко вертикальная ориентация в `AndroidManifest.xml`.
- 3 000 ₽ старта, +500 ₽ раз в сутки, продажа за 65%, комиссия 12%.

## Структура

```
app/src/main/java/com/forge/game/MainActivity.kt  экономика и экраны
app/src/main/java/com/forge/game/Views.kt         процедурная графика и барабан
app/src/main/java/com/forge/game/Models.kt        модели и палитра
app/src/main/assets/*.json                        скины, кейсы, параметры
app/src/main/res/raw/*.wav                        звуки
.github/workflows/build-apk.yml                   сборка APK
```

Ключ подписи создаётся в workflow. Секреты не нужны.
