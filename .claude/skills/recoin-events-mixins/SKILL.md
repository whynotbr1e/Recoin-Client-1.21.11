---
name: recoin-events-mixins
description: Recoin DLC event bus and Mixin layer - how events are declared, fired from mixins and handled, plus mixins.json and access widener rules. Use when adding or changing an event, a mixin/accessor, a @EventHandler, or when a hook "does not fire" or the game crashes on startup with a mixin error.
---

# События и миксины Recoin DLC

## Шина событий (`ru.recoin.api.event`)

- Событие либо реализует `Event`, либо наследует `EventCancellable` (у него есть `cancel()` и `isCancelled()`).
- События без данных делают синглтоном: `TickEvent.INSTANCE`.
- События с данными пишутся на Lombok: `@Getter @Setter @AllArgsConstructor @FieldDefaults(level = PRIVATE)`, как `PacketEvent`.
- Пакеты событий лежат в `implement/events/{block,chat,container,item,keyboard,packet,player,render}`.
- Вызов: `EventManager.callEvent(event)` (статический метод).
- Обработчик: метод с **ровно одним** параметром-событием и `@EventHandler` или `@EventHandler(Priority.LOWEST)`. Аннотация принимает `value`, а не `priority=`. Значения: `HIGHEST=0, HIGH, MEDIUM (по умолчанию), LOW, LOWEST`.
- Регистрация: модули регистрируются сами при включении. Другие объекты регистрируй через `Main.getInstance().getEventManager().register(obj)` и не забывай `unregister`.
- Учитываются только `getDeclaredMethods()`: унаследованные обработчики не видны.

`PacketEvent`: смотри на `getType()` (`SEND`/`RECEIVE`) или `isSend()`/`isReceive()`. Пакет берёшь через `getPacket()`, отменить можно через `cancel()`.

## Как стрелять событием из миксина

Шаблон проекта: пропускаем работу, если на событие никто не подписан.

```java
@Redirect(method = "computeNext", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/BlockView;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/BlockState;"))
private BlockState computeNext(BlockView instance, BlockPos pos) {
    if (!EventManager.hasSubscribers(BlockCollisionEvent.class)) {
        return instance.getBlockState(pos);
    }
    BlockCollisionEvent event = new BlockCollisionEvent(pos, instance.getBlockState(pos));
    EventManager.callEvent(event);
    return event.state();
}
```

Для горячих путей (рендер, коллизии, тики сущностей) проверка `hasSubscribers` обязательна.

## Миксины

- Пакет: `ru.recoin.mixins` (подпапки `geckolib/`, `noclip/`). Конфиг: `src/main/resources/mixins.json`.
- Новый класс **обязательно** добавь в `mixins.json`. Общие классы идут в `"mixins"`, всё клиентское (рендер, экраны, ввод, `MinecraftClient`, `ClientPlayerEntity`…) в `"client"`. Имя пишется относительно пакета, например `"geckolib.common.ItemStackMixin"`.
- `"required": true` и `"injectors": {"defaultRequire": 1}`: если инъекция не нашла цель, игра падает при запуске. Цель и дескриптор сверяй с реальным классом 1.21.11 в Yarn-маппингах: ищи в `net/minecraft` в корне репо, в кэше Loom `.gradle/loom-cache` или `~/.gradle/caches/fabric-loom` (sources jar). Сигнатуры не выдумывай.
- Accessor/Invoker называют `*Accessor` и кладут туда же. Уникальные поля и методы помечают `@Unique` с префиксом `recoin$` (пример: `recoin$getState`).
- Предпочитай `@Inject` и точечный `@Redirect`/`@ModifyArg`. `@Overwrite` не используй.
- Доступ к приватным полям ванили открывай через `src/main/resources/matebal.accesswidener` (формат `accessWidener v1 named`). Это вариант на случай, когда accessor неудобен.

## Чек-лист нового хука

1. Создать класс события в нужной папке `implement/events/...`.
2. Создать или расширить миксин, проверить цель по маппингам.
3. Добавить класс миксина в `mixins.json` (в `client`, если он клиентский).
4. Подписаться в модуле через `@EventHandler`.
5. Скомпилировать (см. скилл `recoin-build`). Сработает ли инъекция, компиляция не докажет: это нужно проверять в игре, вручную.
