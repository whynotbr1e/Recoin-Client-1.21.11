---
name: recoin-render-hud
description: Recoin DLC 2D/3D rendering, MSDF fonts and HUD draggables. Use when drawing GUI/HUD elements, adding or changing a draggable in implement/features/draggables, using ShapeProperties/rectangle/blur, Fonts, Render3DUtil/Render2DUtil, shaders (.fsh/.vsh), or world overlays like ESP and trails.
---

# Рендер и HUD Recoin DLC

## 2D-фигуры

Рисуем через объекты из `QuickImports`: `rectangle`, `blur`, `arc`, `image`. Параметры собираются через `ShapeProperties`:

```java
blur.render(ShapeProperties.create(matrix, x, y, width, height)
        .round(5).softness(5).thickness(0.0F).quality(50)
        .outlineColor(0x00000000).color(ColorUtil.DARK_BLACK).build());

rectangle.render(ShapeProperties.create(matrix, x, y, w, h).round(4).color(0xFF202020).build());
```

- `round(float)` задаёт одинаковые углы, `round(float...)`/`Vector4f` задаёт каждый угол отдельно. `color(int...)` до 4 цветов делает градиент по углам.
- Внутри всё уходит в `ShapeShaderRenderer.renderRound/renderBlur/renderArc/...`, которые работают с активным `DrawContext` (`Render2DUtil.getActiveContext()`). Если контекста нет (вне фазы GUI-рендера), они вернут `false` и ничего не нарисуют.
- Обрезка (scissor): `Main.getInstance().getScissorManager()` с парой `push(...)`/`pop()`, которые всегда идут в паре.
- Цвета берутся из `ColorUtil` (`getClientColor()`, `getText()`, `DARK_BLACK`…). Не хардкодь цвета темы клиента.

## Шрифты (MSDF)

```java
FontRenderer font = Fonts.getSize(14, Fonts.Type.INTER_BOLD);
font.drawString(matrix, "Текст", x, y, ColorUtil.getText());
FontRenderer icons = Fonts.getSize(18, Fonts.Type.COMBINED_ICONS);
```

Для меню есть `Fonts.getMenuSize(...)`. `FontRenderer` получай в начале отрисовки кадра, а не создавай через `Fonts.create` на каждый кадр.

## HUD-элементы (draggables)

- Наследуй `ru.recoin.api.feature.draggable.AbstractDraggable` с `super(name, x, y, width, height, canDrag)` и реализуй `drawDraggable(DrawContext context)`.
- Можно переопределить `visible()`, `tick()`, `packet(PacketEvent)`, `attack(AttackEvent)`, `setScreen(...)`.
- Регистрация: `register(...)` в `api/feature/draggable/DraggableRepository.setup()`. Доступ: `Instance.getDraggable(X.class)`.
- Позиции сохраняются в конфиг по `getName().toLowerCase()`, поэтому имя не меняй.
- Образцы: `Watermark`, `TargetHud`, `Potions`, `Notifications`.

## 3D (мир)

- Подписывайся на `WorldRenderEvent` (`implement/events/render`). `Main` вызывает его на `WorldRenderEvents.BEFORE_TRANSLUCENT`, а при активном шейдерпаке Iris на `END_MAIN`.
- `Render3DUtil` складывает примитивы в очереди (`LINE`, `QUAD`, `GRADIENT_QUAD`, `*_DEPTH`…) и отрисовывает их пачкой. Готовые методы: `drawShape(BlockPos, VoxelShape, color, width[, fill, depth])` и др. Смотри исходник `common/util/render/Render3DUtil.java`.
- Свои пайплайны и шейдеры лежат в `common/util/render/pipeline`, `.../shader` и `src/main/resources/assets/insidethesystem/shaders/core/` (`.fsh`/`.vsh`).

## Правила

- Рендер и OpenGL трогаем только из render-потока.
- В горячем цикле кадра не создавай объекты, которые можно переиспользовать.
- Визуальные модули меняют только картинку. Нельзя ради скрытия элемента менять состояние игрока, мира или пакетов.
- Совместимость с Iris, Sodium и BadOptimizations уже учтена (`compat/`, `common/compat`). Проверяй, что изменения не ломают эти ветки.
