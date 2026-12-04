# Wheel Islands (Minecraft 1.20.1 / Fabric)

Мод «Колесо островов»: архипелаг из 7 островов, королевства, территории, экономика, армии,
дипломатия, корабли, механическая энергия и Колесо мировых событий.

## Что где лежит

```
mod/                        исходники Fabric-проекта (корень сборки)
  build.gradle, settings.gradle, gradle.properties
  src/main/java/...         серверная логика, данные, генерация мира, сеть
  src/client/java/...       интерфейс, рендереры
  src/main/resources/       ассеты и данные (PNG, модели, рецепты, лут, локализации)
  src/test/java/...         юнит-тесты (JUnit 5) для логики без зависимости от Minecraft
  tools/gen_assets.js       генератор текстур/моделей/рецептов/лута/тегов/пресета мира
  tools/gen_lang.py         генератор и проверка покрытия en_us/ru_ru
  tools/it/*.js             интеграционные тесты на Mineflayer (нужен запущенный сервер + RCON)
BUILD_MOD.bat               сборка в один клик для Windows (скачивает Gradle 8.6 с проверкой SHA-256)
README_BUILD_RU.txt         краткая инструкция по сборке
WheelIslands_fixed_textures_source.zip
                            исходный архив, из которого развёрнут mod/ (оставлен как есть)
```

Рабочая папка проекта — `mod/`. Все команды сборки выполняются оттуда.

## Быстрый старт

```
cd mod
node tools/gen_assets.js      # текстуры, модели, рецепты, лут, теги, пресет мира
python3 tools/gen_lang.py     # en_us.json / ru_ru.json + проверка покрытия ключей
gradle test                   # юнит-тесты
gradle build                  # build/libs/create-wheel-islands-1.20.1.jar
```

Windows: дважды кликнуть `BUILD_MOD.bat` — он сам найдёт/скачает Gradle и проверит контрольную сумму архива.

> В этом снапшоте отсутствует `mod/gradle/wrapper/gradle-wrapper.jar`, поэтому `./gradlew` не работает.
> Один раз выполни `gradle wrapper --gradle-version 8.6` и закоммить jar (после этого CI и `./gradlew` заработают).

## Документация

* `mod/README.md` — механики, конфиг, структура, производительность, сборка.
* Сетевой протокол: пакеты `wheelislands:action`, `wheelislands:snapshot`, `wheelislands:map`
  описаны в `mod/src/main/java/com/wheelislands/net/Net.java` (NBT-ключи — контракт с клиентом,
  менять их нужно синхронно с `mod/src/client/java/com/wheelislands/client/`).
