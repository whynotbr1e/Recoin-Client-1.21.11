---
name: recoin-render-system
description: >-
  Guide to the custom 2D/3D rendering pipeline in Recoin DLC.
  Use when developing GUI elements, HUD components, custom shaders, MSDF font rendering,
  or 3D world rendering (ESP, trails, tracers, bounding boxes).
---

# Recoin Render System Guide

Recoin DLC uses a modern, shader-based rendering pipeline running on Minecraft 1.21.11 (Blaze3D / Modern `RenderPipeline` / OpenGL 4.0 Core).

---

## 1. 2D GUI & Shape Rendering

2D drawing is primarily handled through [`ShapeShaderRenderer`](file:///c:/rakej/src/main/java/ru/recoin/common/util/render/ShapeShaderRenderer.java) and [`Render2DUtil`](file:///c:/rakej/src/main/java/ru/recoin/common/util/render/Render2DUtil.java).

### Drawing Rounded Rectangles & Shapes
```java
import ru.recoin.common.util.render.ShapeShaderRenderer;
import ru.recoin.common.util.render.Render2DUtil;
import net.minecraft.client.gui.DrawContext;

// Draw a rounded rectangle with custom radius and color
ShapeShaderRenderer.drawRound(
    matrices, 
    x, y, width, height, 
    radius, 
    color
);

// Draw gradient rounded rect
ShapeShaderRenderer.drawGradientRound(
    matrices, 
    x, y, width, height, 
    radius, 
    color1, color2, color3, color4
);

// Draw outline only
ShapeShaderRenderer.drawRoundOutline(
    matrices, 
    x, y, width, height, 
    radius, 
    outlineThickness, 
    fillColor, outlineColor
);
```

### Kawase Blur & Drop Shadows
```java
// Render post-processing blur under a widget
ShapeShaderRenderer.drawBlur(matrices, x, y, width, height, radius);

// Render drop shadow
ShapeShaderRenderer.drawDropShadow(matrices, x, y, width, height, radius, shadowDistance, shadowAlpha);
```

### Scissor (Clipping)
Always use [`ScissorManager`](file:///c:/rakej/src/main/java/ru/recoin/common/util/render/ScissorManager.java) or `Main.getInstance().getScissorManager()`:
```java
Main.getInstance().getScissorManager().push(x, y, width, height);
// Render elements inside clipped region
Main.getInstance().getScissorManager().pop();
```

---

## 2. MSDF Font Rendering

Fonts are rendered using Multi-channel Signed Distance Field (MSDF) vector atlases via [`Fonts`](file:///c:/rakej/src/main/java/ru/recoin/api/system/font/Fonts.java) and [`FontRenderer`](file:///c:/rakej/src/main/java/ru/recoin/api/system/font/FontRenderer.java).

### Available Fonts
- `Fonts.INTER_REGULAR`
- `Fonts.INTER_BOLD`
- `Fonts.ICONS` (Combined icons atlas)

### Drawing Text
```java
import ru.recoin.api.system.font.Fonts;

// Basic text rendering
Fonts.INTER_BOLD.get(14).drawString(matrices, "Hello World", x, y, 0xFFFFFFFF);

// Centered text
Fonts.INTER_REGULAR.get(12).drawCenteredString(matrices, "Centered", centerX, y, 0xFFAAAAAA);

// Measure text dimensions
float width = Fonts.INTER_BOLD.get(14).getWidth("Hello World");
float height = Fonts.INTER_BOLD.get(14).getHeight();
```

---

## 3. 3D World Rendering

All 3D world overlays (ESP, lines, boxes, tracers) subscribe to `WorldRenderEvent` and use [`Render3DUtil`](file:///c:/rakej/src/main/java/ru/recoin/common/util/render/Render3DUtil.java).

### Event Hook
```java
@EventHandler
public void onWorldRender(WorldRenderEvent event) {
    MatrixStack matrices = event.getMatrices();
    float tickProgress = event.getTickProgress();

    // 1. Draw 3D Box ESP
    Render3DUtil.drawBox(box, fillColor, outlineColor, depthTest);

    // 2. Draw 3D Line / Tracer
    Render3DUtil.drawLine(startVec, endVec, lineColor, lineWidth, depthTest);

    // 3. Draw Gradient Quad
    Render3DUtil.drawGradientQuad(p1, p2, p3, p4, colorTop, colorBottom, depthTest);
}
```

### Iris / Shaderpack Compatibility
World rendering hooks in [`Main.java`](file:///c:/rakej/src/main/java/ru/recoin/core/Main.java) register to:
- `WorldRenderEvents.BEFORE_TRANSLUCENT` (Vanilla / Sodium without shaders)
- `WorldRenderEvents.END_MAIN` (When Iris shaderpacks are enabled, deferred until post-shader stage)
