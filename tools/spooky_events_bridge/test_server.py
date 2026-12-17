import asyncio
import unittest
from types import SimpleNamespace
from unittest.mock import AsyncMock, MagicMock

from server import EventsBridge, parse_mines_message


class MinesTest(unittest.IsolatedAsyncioTestCase):
    def test_timers(self):
        message = """
        Анархия 303:
        Следующая: Легендарная
        Обновится через: 01:04:05
        Анархия 202: Следующая: Обычная
        Анархия 101: Следующая: Мифическая
        Обновится через 00:45
        """
        self.assertEqual(parse_mines_message(message, 5000), [
            {"anarchy": 101, "level": "мифическая", "resetAt": 50000},
            {"anarchy": 303, "level": "легендарная", "resetAt": 3850000},
        ])

    async def test_independent_updates(self):
        client = MagicMock()
        conversation = client.conversation.return_value.__aenter__.return_value
        conversation.get_response = AsyncMock(side_effect=[
            SimpleNamespace(raw_text="Анархия 101: Следующая: Обычная Обновится через 00:30"),
            asyncio.TimeoutError(),
            SimpleNamespace(raw_text="Нет данных"),
            asyncio.TimeoutError(),
            SimpleNamespace(raw_text="Анархия 203:\n[1] До следующего ивента: 2 мин"),
            asyncio.TimeoutError(),
        ])
        bridge = EventsBridge(client)
        await bridge.poll_once(mines=True)
        original = bridge.mines_payload()
        self.assertEqual(len(original["mines"]), 1)
        with self.assertLogs("spooky-events-bridge", level="WARNING"):
            await bridge.poll_once(mines=True)
        await bridge.poll_once()
        payload = bridge.payload()
        self.assertEqual(payload["mines"], original["mines"])
        self.assertEqual(payload["minesUpdatedAtMs"], original["minesUpdatedAtMs"])
        self.assertTrue(payload["minesError"])
        self.assertIsNone(payload["error"])
        self.assertEqual(payload["events"][0]["anarchy"], 203)
