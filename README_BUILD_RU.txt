WHEEL ISLANDS — ИНСТРУКЦИЯ ПО СБОРКЕ
Minecraft Java 1.20.1 / Fabric

1. Установи Java 17 или новее.
2. Распакуй архив в обычную папку (рабочий каталог проекта — mod\).
3. Дважды нажми BUILD_MOD.bat.
4. Скрипт сам скачает Gradle 8.6 (если его нет), проверит SHA-256 архива и соберёт мод.
5. Готовый файл появится здесь:
   mod\build\libs\create-wheel-islands-1.20.1.jar
6. Перемести этот JAR в .minecraft\mods.

Первый запуск требует интернет, потому что Gradle скачивает зависимости Fabric и Minecraft.
Если сборка завершится ошибкой, пришли полный текст ошибки.

Юнит-тесты (JUnit 5) и CI
   gradle test          — только тесты
   gradle build         — тесты + сборка JAR
В корне репозитория лежит .github/workflows/build.yml: он прогоняет тесты и сборку на каждый push.

Текстуры
   Все PNG уже лежат в mod\src\main\resources\assets\wheelislands\textures
   (блоки, предметы, entity/soldier/*.png, misc/white.png) — рендереры колеса, роторов,
   кораблей и солдат ничего не потеряют. Перегенерировать: node tools/gen_assets.js
