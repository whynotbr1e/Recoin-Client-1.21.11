ZakoOpt (c) 2026 Zako — https://t.me/StarikZako, https://github.com/3ako/ZakoOpt
Licensed under the GNU LGPL-3.0 (see NOTICE, COPYING.LESSER and COPYING in this folder).

Based on the 1.21.11 build of ZakoOpt 1.1.6 (layers common, 1.21.x, 1.21.8+, sodium-0.8, 1.21.9+,
1.21.8-1.21.11, 1.21.9-1.21.11, 1.21.11+ and the 1.21.11 module, with that module's renames.txt applied).

Changes made for Recoin DLC:
- Sources moved from Mojang mappings to Yarn 1.21.11+build.5 (Loom migrateMappings, then manual fixes:
  string constants, descriptors and invoke targets in ChestRendererMixin, BatchableBufferSourceMixin and
  SodiumFarLeavesMixin, KeyBinding calls in MonitorScreen and ZakoOptScreen, a shadowed field in ModelResetPoseMixin).
- Packages renamed: zako.opt -> ru.recoin.api.mods.zakoopt, zako.opt.mixin -> ru.recoin.mixins.zakoopt.
- The per-layer mixin configs are merged into one zakoopt.mixins.json.
- The update check is removed (UpdateCheck, Versions, UpdateCheckFeature, TitleScreenUpdateMixin);
  UpdateUi is kept because the screens use it.
- MixinPlugin: ImmediatelyFast is optional; its three mixins are skipped when it is not installed.
- Entrypoints (sodium:config_api_user, modmenu) are declared in the client's fabric.mod.json.
- ZakoOptions.VERSION is a constant (there is no "zakoopt" mod container); Mods treats the client's mod id as ZakoOpt's own.
