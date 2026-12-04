---
name: recoin-build
description: Project layout, what to edit vs. ignore, and how to verify changes in Recoin DLC (Gradle/Fabric Loom, Windows). Use before editing any code in this repo, when compiling or checking a change, or when a Gradle/Loom build fails.
---

# Сборка и границы проекта Recoin DLC

## Что где

- Код мода: `src/main/java/ru/recoin/` и `com/adl/nativeprotect/`. Ресурсы лежат в `src/main/resources/` (`fabric.mod.json`, `mixins.json`, `matebal.accesswidener`, `assets/recoin`, `assets/insidethesystem`).
- Точка входа: `ru.recoin.core.Main` (`ModInitializer`). Порядок инициализации: модули → draggables → файлы → команды → листенеры → рендер-колбэки.
- Мод id: `insidethesystem`, refmap `insidethesystem-refmap.json`. `archives_base_name = RecoinDLC`.
- Версии берутся из `gradle.properties`: MC `1.21.11`, Yarn `1.21.11+build.5`, Loader `0.18.1`, Fabric API `0.141.3+1.21.11`, Java 21.

## Не трогать

- Папки с исходниками других клиентов (`дельта/`, `срц/`, `зенит/`, `винленд/`, `саднес/`, `цалка/`, `rakedayn/`, `protection/`, `Nightix-1_21_11-master/`, `net/`, `ренеймцелки/`) нужны только как справочник. Их можно читать для идей, но не редактировать и не включать в сборку. Большинство из них в `.gitignore`. `net/minecraft` — это декомпилированные ванильные исходники для справки.
- `run/` хранит рантайм-данные, конфиги, логи и `run/mods` (там Baritone). Ничего туда не записывай.
- `build/` и `.gradle/` содержат сгенерированное.
- `.agents/` содержит старые заметки: `java/SKILL.md` устарел (src/client, AbstractModule, ModuleManager в проекте отсутствуют).

## Поиск

Ищи только по `src/main` (Grep с `path: src/main` или glob `*.java`). Если искать по всему репо, выдача утонет в ~9000 `.class` и справочных папках.

## Проверка изменений

Минимальная проверка — компиляция:

```bash
./gradlew.bat compileJava --console=plain
```

- Запускай в фоне (`run_in_background`), первая сборка Loom долгая.
- `runClient`, `build` и `remapJar` сам не запускай: они стартуют игру, ходят в сеть или переписывают артефакты. Запускай их, только если пользователь попросил.
- Компиляция проверяет только типы. Сработает ли миксин и что будет в игре, она не показывает. Поэтому в конце давай пользователю короткий чек-лист ручной проверки в игре и пиши, что не проверено.
- `run/logs/latest.log` — это лог прошлого запуска. Читать его для диагностики можно, но выдавать за проверку новых изменений нельзя.

## Стиль кода

- Lombok везде: `@FieldDefaults(level = AccessLevel.PRIVATE[, makeFinal = true])`, `@Getter/@Setter`, `@UtilityClass`.
- Копируй стиль соседних файлов. Комментариев минимум. Строки для пользователя пишутся на русском.
- Kotlin подключён, но кода на Kotlin нет. Новое пиши на Java.
- Файлы в UTF-8. Кириллицу в коде и путях не «исправляй».
