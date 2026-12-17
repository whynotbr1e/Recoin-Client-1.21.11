import asyncio
import logging
import os
import re
import time
from dataclasses import asdict, dataclass
from typing import List, Optional

from aiohttp import web
from dotenv import load_dotenv
from telethon import TelegramClient
from telethon.errors import FloodWaitError

load_dotenv()

logging.basicConfig(
    level=logging.INFO,
    format="[%(asctime)s] [%(levelname)s] %(message)s",
)
log = logging.getLogger("spooky-events-bridge")

TG_API_ID = int(os.getenv("TG_API_ID", "0"))
TG_API_HASH = os.getenv("TG_API_HASH", "").strip()
TG_SESSION = os.getenv("TG_SESSION", "spooky_events").strip()
TG_BOT_USERNAME = os.getenv("TG_BOT_USERNAME", "SpookyTimeBot").lstrip("@").strip()
POLL_INTERVAL_SECONDS = max(10, int(os.getenv("POLL_INTERVAL_SECONDS", "20")))
MIN_MANUAL_REFRESH_SECONDS = 5
BIND_HOST = os.getenv("BIND_HOST", "127.0.0.1").strip()
BIND_PORT = int(os.getenv("BIND_PORT", "8765"))
API_KEY = os.getenv("API_KEY", "").strip()

ANARCHY_HEADER_RE = re.compile(r"^Анархия\s+(\d+)\s*:\s*$", re.IGNORECASE)
WAITING_RE = re.compile(r"^.*?\[(\d+)\]\s*До следующего ивента\s*:\s*(.+)$", re.IGNORECASE)
ACTIVE_HEADER_RE = re.compile(r"^.*?\[(\d+)\]\s*(.+)$")
TIME_PART_RE = re.compile(r"(\d+)\s*(ч|час\w*|мин\w*|сек\w*)", re.IGNORECASE)


@dataclass
class ServerEvent:
    anarchy: int
    slot: int
    active: bool
    name: str
    lootLevel: str
    status: str
    location: str
    isWarp: bool
    secondsLeft: int
    endsAtMs: int


def parse_duration_seconds(raw: str) -> int:
    total = 0
    for amount_str, unit in TIME_PART_RE.findall(raw or ""):
        amount = int(amount_str)
        u = unit.lower()
        if u.startswith("ч"):
            total += amount * 3600
        elif u.startswith("м"):
            total += amount * 60
        elif u.startswith("с"):
            total += amount
    return total


def parse_events_message(text: str, now_ms: Optional[int] = None) -> List[ServerEvent]:
    if now_ms is None:
        now_ms = int(time.time() * 1000)

    events: List[ServerEvent] = []
    lines = [line.strip() for line in (text or "").splitlines()]

    current_anarchy: Optional[int] = None
    current_event: Optional[ServerEvent] = None

    def flush_current():
        nonlocal current_event
        if current_event is not None:
            # Skip truncated fragments (e.g. "[1] До" at a Telegram 4096-char split)
            if current_event.status or current_event.location or current_event.lootLevel:
                events.append(current_event)
            current_event = None

    for line in lines:
        if not line:
            continue

        anarchy_match = ANARCHY_HEADER_RE.match(line)
        if anarchy_match:
            flush_current()
            current_anarchy = int(anarchy_match.group(1))
            continue

        if current_anarchy is None:
            continue

        waiting_match = WAITING_RE.match(line)
        if waiting_match:
            flush_current()
            slot = int(waiting_match.group(1))
            seconds = parse_duration_seconds(waiting_match.group(2))
            events.append(
                ServerEvent(
                    anarchy=current_anarchy,
                    slot=slot,
                    active=False,
                    name="До следующего ивента",
                    lootLevel="",
                    status="Ожидание",
                    location="",
                    isWarp=False,
                    secondsLeft=seconds,
                    endsAtMs=now_ms + seconds * 1000,
                )
            )
            continue

        if current_event is not None:
            lower = line.lower()
            if lower.startswith("уровень лута:"):
                current_event.lootLevel = line.split(":", 1)[1].strip()
                continue
            if lower.startswith("статус:"):
                raw_status = line.split(":", 1)[1].strip()
                seconds = parse_duration_seconds(raw_status)
                if ":" in raw_status:
                    status_label = raw_status.rsplit(":", 1)[0].strip()
                else:
                    status_label = TIME_PART_RE.sub("", raw_status).strip(" ,:-")
                current_event.status = status_label
                current_event.secondsLeft = seconds
                current_event.endsAtMs = now_ms + seconds * 1000
                continue
            if lower.startswith("локация:"):
                loc = line.split(":", 1)[1].strip()
                current_event.location = loc
                current_event.isWarp = loc.startswith("/")
                continue
            if lower.startswith("координаты:"):
                loc = line.split(":", 1)[1].strip()
                current_event.location = loc
                current_event.isWarp = False
                continue

        active_match = ACTIVE_HEADER_RE.match(line)
        if active_match:
            flush_current()
            slot = int(active_match.group(1))
            name = active_match.group(2).strip()
            if name.lower().startswith("до "):
                continue
            if name.lower() == "до":
                continue
            current_event = ServerEvent(
                anarchy=current_anarchy,
                slot=slot,
                active=True,
                name=name,
                lootLevel="",
                status="",
                location="",
                isWarp=False,
                secondsLeft=0,
                endsAtMs=now_ms,
            )

    flush_current()
    events.sort(key=lambda e: (0 if e.active else 1, e.secondsLeft, e.anarchy, e.slot))
    return events


MINE_HEADER = re.compile(r"Анархия\s*(\d{1,5})\s*:?", re.I)
MINE_LEVEL = re.compile(r"Следующая\s*:?\s*([а-яё]+)", re.I)
MINE_TIME = re.compile(r"Обновится\s+через\s*:?\s*(?:(\d{1,2}):)?(\d{1,2}):([0-5]\d)", re.I)


def parse_mines_message(text: str, now_ms: int) -> list[dict]:
    parts = MINE_HEADER.split(text)
    mines = {}
    for number, body in zip(parts[1::2], parts[2::2]):
        timer = MINE_TIME.search(body)
        if not timer:
            continue
        hours, minutes, seconds = map(int, timer.groups("0"))
        level = MINE_LEVEL.search(body)
        name = level.group(1).lower() if level else None
        for prefix, normalized in (("легенд", "легендарная"), ("миф", "мифическая"), ("обыч", "обычная")):
            if name and name.startswith(prefix):
                name = normalized
                break
        reset = now_ms + (hours * 3600 + minutes * 60 + seconds) * 1000
        mines[int(number)] = {"anarchy": int(number), "level": name, "resetAt": reset}
    return sorted(mines.values(), key=lambda mine: (mine["resetAt"], mine["anarchy"]))


class EventsBridge:
    def __init__(self, client: TelegramClient):
        self.client = client
        self.mines = []
        self.mines_updated_at_ms = 0
        self.mines_error = None
        self.events: List[ServerEvent] = []
        self.updated_at_ms: int = 0
        self.last_error: Optional[str] = None
        self._poll_lock = asyncio.Lock()
        self._last_poll_monotonic: float = 0.0

    async def poll_once(self, force: bool = False, mines: bool = False) -> None:
        command = "/mines" if mines else "/events"
        now_mono = time.monotonic()
        if force and (now_mono - self._last_poll_monotonic) < MIN_MANUAL_REFRESH_SECONDS:
            return

        async with self._poll_lock:
            now_mono = time.monotonic()
            if force and (now_mono - self._last_poll_monotonic) < MIN_MANUAL_REFRESH_SECONDS:
                return
            try:
                async with self.client.conversation(TG_BOT_USERNAME, timeout=15) as conv:
                    await conv.send_message(command)
                    reply = await conv.get_response()
                    now_ms = int(time.time() * 1000)
                    chunks = [reply.raw_text or ""]
                    while True:
                        try:
                            extra = await conv.get_response(timeout=0.8)
                            if extra and extra.raw_text:
                                chunks.append(extra.raw_text)
                        except asyncio.TimeoutError:
                            break
                    raw_text = "\n".join(chunks)
                if mines:
                    parsed = parse_mines_message(raw_text, now_ms)
                    if not parsed:
                        raise ValueError("No mine timers in /mines response")
                    self.mines = parsed
                    self.mines_updated_at_ms = now_ms
                    self.mines_error = None
                else:
                    parsed = parse_events_message(raw_text, now_ms)
                    if not parsed:
                        raise ValueError("No events in /events response")
                    self.events = parsed
                    self.updated_at_ms = now_ms
                    self.last_error = None
                log.info("Updated %d entries from %s", len(parsed), command)
            except Exception as exc:
                error = str(exc) or type(exc).__name__
                if mines:
                    self.mines_error = error
                else:
                    self.last_error = error
                log.warning("%s failed: %s", command, error)
                if isinstance(exc, FloodWaitError):
                    await asyncio.sleep(exc.seconds + 2)
            finally:
                self._last_poll_monotonic = time.monotonic()

    async def poll_loop(self) -> None:
        mines = False
        while True:
            await self.poll_once(mines=mines)
            mines = not mines
            await asyncio.sleep(POLL_INTERVAL_SECONDS / 2)

    def mines_payload(self) -> dict:
        return {"mines": self.mines, "minesUpdatedAtMs": self.mines_updated_at_ms,
                "minesError": self.mines_error}

    def payload(self) -> dict:
        return {
            **self.mines_payload(),
            "ok": self.last_error is None or len(self.events) > 0,
            "bot": f"@{TG_BOT_USERNAME}",
            "updatedAtMs": self.updated_at_ms,
            "error": self.last_error,
            "events": [asdict(e) for e in self.events],
        }


def check_auth(request: web.Request) -> bool:
    if not API_KEY:
        return True
    header_key = request.headers.get("X-API-Key", "")
    query_key = request.query.get("key", "")
    return header_key == API_KEY or query_key == API_KEY


async def handle_events(request: web.Request) -> web.Response:
    if not check_auth(request):
        return web.json_response({"ok": False, "error": "Unauthorized"}, status=401)
    bridge: EventsBridge = request.app["bridge"]
    if request.path == "/mines":
        return web.json_response(bridge.mines_payload())
    return web.json_response(bridge.payload())


async def handle_refresh(request: web.Request) -> web.Response:
    if not check_auth(request):
        return web.json_response({"ok": False, "error": "Unauthorized"}, status=401)
    bridge: EventsBridge = request.app["bridge"]
    await bridge.poll_once(force=True)
    return web.json_response(bridge.payload())


async def handle_health(_request: web.Request) -> web.Response:
    return web.json_response({"ok": True})


async def main() -> None:
    if not TG_API_ID or not TG_API_HASH:
        raise RuntimeError(
            "Укажите TG_API_ID и TG_API_HASH в файле .env (получить можно на https://my.telegram.org)"
        )

    client = TelegramClient(TG_SESSION, TG_API_ID, TG_API_HASH)
    await client.start()
    me = await client.get_me()
    log.info("Authorized in Telegram as %s (@%s)", me.first_name, me.username)

    bridge = EventsBridge(client)
    poll_task = asyncio.create_task(bridge.poll_loop())

    app = web.Application()
    app["bridge"] = bridge
    app.router.add_get("/events", handle_events)
    app.router.add_get("/mines", handle_events)
    app.router.add_post("/refresh", handle_refresh)
    app.router.add_get("/health", handle_health)

    runner = web.AppRunner(app)
    await runner.setup()
    site = web.TCPSite(runner, BIND_HOST, BIND_PORT)
    await site.start()
    log.info("HTTP API listening on http://%s:%d/events", BIND_HOST, BIND_PORT)

    try:
        await asyncio.Event().wait()
    finally:
        poll_task.cancel()
        await runner.cleanup()
        await client.disconnect()


if __name__ == "__main__":
    asyncio.run(main())
