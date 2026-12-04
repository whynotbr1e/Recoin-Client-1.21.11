# Imported character models

Source: the user-provided `SystemDLC_Cosmetics_Extracted.zip` archive, `skin/` directory.

- Peter Griffin (`peter-griffin`): BeanieWeenie; original metadata title: Alexey Svoshnik.
- Aria (`aria`): Sparkie_Kat. Library credits: Swinging physics, SquishyAPI.

The original metadata, Lua files, animation data and textures are preserved in
`assets/minecraft/cosmetics/figura/<model>/`. Recoin reads the geometry and animation
data directly; the supplied Lua files are not executed. Original Lua-driven movement
is adapted in Java rather than running a Figura scripting environment.

Aria includes the following original notice in `scripts/license.lua`:

```
Copyright (c) 2025 Sparkie_Kat

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software within restriction, including without limitation the rights
to use, copy, modify, merge for personal use or publish modified copies of the Software without monetization.
No permission is granted to distribute, sublicense, and/or sell copies of the Software.

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.
```

No additional license grant is inferred for the imported resources.

Format reference: https://github.com/FiguraMC/Figura/blob/1.21/common/src/main/java/org/figuramc/figura/model/FiguraModelPartReader.java
