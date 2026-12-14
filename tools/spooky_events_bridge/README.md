# SpookyTime Events Telegram Bridge

Лёгкий Python-мост (Telethon + aiohttp), который периодически отправляет `/events` в `@SpookyTimeBot`, парсит список ивентов со всех анархий и отдаёт их по HTTP в клиент.

## Запуск на ПК (Windows)
1. Установи Python 3.10+.
2. Установи зависимости:
   ```bash
   pip install -r requirements.txt
   ```
3. Скопируй `.env.example` в `.env` и заполни `TG_API_ID` и `TG_API_HASH` (с сайта https://my.telegram.org).
4. Запусти `start.bat` (или `python server.py`).
5. При первом запуске Telethon попросит номер телефона и код из Telegram — создастся файл `spooky_events.session`, повторно входить не нужно.
6. В клиенте открой ClickGUI -> **Прочее (Other)** -> **Ивенты (Events)** — по умолчанию уже стоит `http://127.0.0.1:8765/events`.

## Перенос на VDS (Linux)
1. Скопируй папку `spooky_events_bridge` (вместе с готовым `spooky_events.session`, чтобы не авторизовываться заново) на VDS.
2. В `.env` поменяй:
   ```env
   BIND_HOST=0.0.0.0
   BIND_PORT=8765
   API_KEY=придумай_секретный_ключ
   ```
3. Открой порт `8765` в фаерволе (`ufw allow 8765/tcp`) и запусти через `systemd` или `screen`.
4. В клиенте (вкладка **Ивенты**) укажи адрес:
   `http://IP_ТВОЕЙ_VDS:8765/events?key=придумай_секретный_ключ`
   и нажми **Сохранить / Применить**.
