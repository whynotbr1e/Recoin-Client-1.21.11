import os
import shutil
import re

src_root = r'c:\rakej\src\main\java\ru\recoin\common\util\bot'
zenith_root = r'c:\rakej\зенит\zenith'

if os.path.exists(src_root):
    shutil.rmtree(src_root)
os.makedirs(src_root, exist_ok=True)

# 1. Copy base/bot except AutoMine and WarpFarm
bot_src = os.path.join(zenith_root, 'base', 'bot')
for root, dirs, files in os.walk(bot_src):
    for f in files:
        if not f.endswith('.java'):
            continue
        if 'AutoMine' in f or 'WarpFarm' in f:
            continue
        rel = os.path.relpath(os.path.join(root, f), bot_src)
        dst = os.path.join(src_root, rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(os.path.join(root, f), dst)

# 2. Copy supporting files into support/
support_mapping = {
    r'event\BotChatEvent.java': r'support\event\BotChatEvent.java',
    r'event\BotDisconnectEvent.java': r'support\event\BotDisconnectEvent.java',
    r'event\BotPacketEvent.java': r'support\event\BotPacketEvent.java',
    r'event\BotRespawnEvent.java': r'support\event\BotRespawnEvent.java',
    r'event\BotTickEvent.java': r'support\event\BotTickEvent.java',
    r'event\BotWorldJoinEvent.java': r'support\event\BotWorldJoinEvent.java',
    r'core\CloudApiClient.java': r'support\core\CloudApiClient.java',
    r'core\FileLogger.java': r'support\core\FileLogger.java',
    r'core\ItemRegistry.java': r'support\core\ItemRegistry.java',
    r'core\StyledTextBuilder.java': r'support\core\StyledTextBuilder.java',
    r'core\TextAccent.java': r'support\core\TextAccent.java',
    r'core\UiAnimation.java': r'support\core\UiAnimation.java',
    r'core\Easing.java': r'support\core\Easing.java',
    r'rotation\Rotation.java': r'support\rotation\Rotation.java',
    r'util\CryptoUtils.java': r'support\util\CryptoUtils.java',
    r'util\MathUtils.java': r'support\util\MathUtils.java',
    r'util\StopWatch.java': r'support\util\StopWatch.java',
    r'util\WorldUtils.java': r'support\util\WorldUtils.java',
    r'util\ArgbColor.java': r'support\util\ArgbColor.java',
}

for rel_src, rel_dst in support_mapping.items():
    s = os.path.join(zenith_root, rel_src)
    d = os.path.join(src_root, rel_dst)
    if os.path.exists(s):
        os.makedirs(os.path.dirname(d), exist_ok=True)
        shutil.copy2(s, d)

# 3. Refactor packages and imports
replacements = [
    (r'package org\.zenith\.base\.bot\b', 'package ru.recoin.common.util.bot'),
    (r'package org\.zenith\.base\.bot\.([a-zA-Z0-9_]+);', r'package ru.recoin.common.util.bot.\1;'),
    (r'import org\.zenith\.base\.bot\.', 'import ru.recoin.common.util.bot.'),
    (r'package org\.zenith\.event;', 'package ru.recoin.common.util.bot.support.event;'),
    (r'import org\.zenith\.event\.', 'import ru.recoin.common.util.bot.support.event.'),
    (r'package org\.zenith\.core;', 'package ru.recoin.common.util.bot.support.core;'),
    (r'import org\.zenith\.core\.', 'import ru.recoin.common.util.bot.support.core.'),
    (r'package org\.zenith\.rotation;', 'package ru.recoin.common.util.bot.support.rotation;'),
    (r'import org\.zenith\.rotation\.', 'import ru.recoin.common.util.bot.support.rotation.'),
    (r'package org\.zenith\.util;', 'package ru.recoin.common.util.bot.support.util;'),
    (r'import org\.zenith\.util\.', 'import ru.recoin.common.util.bot.support.util.'),
    (r'org\.zenith\.ZenithClient\.ColorAnimator', 'new java.io.File(net.minecraft.client.MinecraftClient.getInstance().runDirectory,  Zenith)'),
    (r'import org\.zenith\.ZenithClient;', ''),
    (r'ZenithClient\.ColorAnimator', 'new java.io.File(net.minecraft.client.MinecraftClient.getInstance().runDirectory, Zenith)'),
    (r'ZenithClient\.on23\(\)\.getCloudClient\(\)', 'new ru.recoin.common.util.bot.support.core.CloudApiClient()'),
]

for root, dirs, files in os.walk(src_root):
    for f in files:
        if not f.endswith('.java'):
            continue
        p = os.path.join(root, f)
        with open(p, 'r', encoding='utf-8', errors='ignore') as fp:
            content = fp.read()
        for pat, repl in replacements:
            content = re.sub(pat, repl, content)
        with open(p, 'w', encoding='utf-8') as fp:
            fp.write(content)

print('All bot files refactored to ru.recoin.common.util.bot!')
