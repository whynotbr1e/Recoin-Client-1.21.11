import argparse
import csv
import glob
import json
import math
import os
import sys

import numpy as np

from common import (MIX, compare, detector_auc, export, quantize, runs_of, squash, step,
                    stream_stats, train_policy, unsquash, verify, windows, wrap)

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
DATA_DIR = os.path.join(ROOT, "run", "Rockstar", "neuro", "data")
MODEL_PATH = os.path.join(ROOT, "run", "Rockstar", "neuro", "aim.json")

FEATURES = 42
# Channels whose sign changes when a trace is reflected horizontally.
MIRROR = (0, 2, 4, 6, 8, 10, 17, 20, 23, 26, 32)
LIMITS = (179.0, 90.0)
MIN_SIZE = 0.5
MIN_LEN = 24
FREEZE_CUT = 40
MAX_RUN = float(FREEZE_CUT)
ERROR_STEPS = 65
DEFAULTS = (0.70, 4, 0.45)
KNOB = (DEFAULTS, (0.70, 1, 0.45), (0.70, 8, 0.45), (0.70, 4, 1.00))

NUMERIC = ("gcd", "yaw", "pitch", "dyaw", "dpitch", "rx", "ry", "rz", "bw", "bh", "dist", "on", "atk")
COLUMNS = ("t", "clean", "has", "tid") + NUMERIC
DATA_PROBLEM = 2


def warn(message):
    print("! " + message)


def fail(message):
    """Понятный отказ вместо трейсбека: клиент красит такие строки красным и молчит про код."""
    print("!! " + message)
    return DATA_PROBLEM


def geometry(rows):
    col = lambda name: np.array([float(r[name]) for r in rows], dtype=np.float64)
    rx, ry, rz = col("rx"), col("ry"), col("rz")
    bw, bh = col("bw"), col("bh")
    flat = np.maximum(np.hypot(rx, rz), 0.05)
    tyaw = np.degrees(np.arctan2(rz, rx)) - 90.0
    tpitch = -np.degrees(np.arctan2(ry, flat))
    yaw, pitch = col("yaw"), col("pitch")
    dyaw, dpitch = col("dyaw"), col("dpitch")

    atk = col("atk")
    since = np.zeros(len(rows))
    run = np.zeros(len(rows))
    count, streak = 99, 0
    for i in range(len(rows)):
        count = 0 if atk[i] > 0.5 else count + 1
        since[i] = min(count, 20)
        streak = streak + 1 if abs(dyaw[i]) < 1e-9 and abs(dpitch[i]) < 1e-9 else 0
        run[i] = min(streak, MAX_RUN)

    return dict(
        dyaw=dyaw, dpitch=dpitch, gcd=col("gcd"), dist=col("dist"), on=col("on"),
        relative=np.column_stack((rx, ry, rz)), yaw=yaw, pitch=pitch,
        tyaw=tyaw, tpitch=tpitch, ground=col("ground"), sprint=col("sprint"),
        since=since, run=run,
        size_yaw=np.maximum(np.degrees(np.arctan2(bw / 2.0, flat)), MIN_SIZE),
        size_pitch=np.maximum(np.degrees(np.arctan2(bh / 2.0, flat)), MIN_SIZE),
        ey=wrap(tyaw - yaw), ep=tpitch - pitch,
        vyaw=np.concatenate([[0.0], wrap(np.diff(tyaw))]),
        vpitch=np.concatenate([[0.0], np.diff(tpitch)]),
    )


def parse_row(row):
    """Строка датасета в числа или None, если она битая.

    Битая строка — обычное дело, а не редкость: клиент пишет csv на дозапись и сбрасывает буфер раз
    в 256 тиков, поэтому вылет игры обрывает последнюю строку на середине, а следующая сессия
    дописывает свою прямо в этот огрызок. csv.DictReader отдаёт на такой строке None вместо
    значения, и обучение падало трейсбеком `float() argument must be ... not NoneType`.

    Отдельно отсеиваются nan и inf: они парсятся молча, а в обучении дают nan-лосс и модель-мусор.
    """
    if row.get(None) is not None:
        return None  # полей больше, чем в заголовке: две строки слиплись после обрыва записи
    out = {}
    for name in NUMERIC:
        text = row.get(name)
        if text is None:
            return None
        try:
            value = float(text)
        except ValueError:
            return None
        if not math.isfinite(value):
            return None
        out[name] = value
    for name in ("ground", "sprint"):
        out[name] = 1.0 if row.get(name) == "1" else 0.0
    try:
        out["t"] = int(row["t"])
    except (TypeError, ValueError, KeyError):
        return None
    for name in ("clean", "has", "tid"):
        if row.get(name) is None:
            return None
        out[name] = row[name]
    return out


def load_file(path):
    """Эпизоды одного файла: (эпизоды, строк, битых строк, прочитан ли файл)."""
    name = os.path.basename(path)
    try:
        with open(path, newline="", encoding="utf-8", errors="replace") as fh:
            rows = list(csv.DictReader(fh))
    except (OSError, csv.Error) as e:
        warn(f"{name}: файл не читается ({e}) — пропускаю")
        return [], 0, 0, False
    if not rows:
        warn(f"{name}: пустой файл — пропускаю")
        return [], 0, 0, False
    absent = [c for c in COLUMNS if c not in rows[0]]
    if absent:
        warn(f"{name}: " + ("старый формат без геометрии" if "rx" in absent
                            else "нет колонок " + ", ".join(absent)) + " — пропускаю")
        return [], 0, 0, False

    episodes, broken = [], 0
    current, prev_t, prev_id, streak = [], None, None, 0
    for raw in rows:
        row = parse_row(raw)
        if row is None:
            broken += 1  # битая строка рвёт эпизод: непрерывности тиков в этом месте нет
        still = row is not None and abs(row["dyaw"]) < 1e-9 and abs(row["dpitch"]) < 1e-9
        streak = streak + 1 if still else 0
        live = row is not None and row["clean"] == "1" and row["has"] == "1" and streak <= FREEZE_CUT
        tick = row["t"] if live else None
        tid = row["tid"] if live else None
        if tick is None or prev_t is None or tick != prev_t + 1 or tid != prev_id:
            if len(current) >= MIN_LEN:
                episodes.append(current)
            current = []
        if live:
            current.append(row)
        prev_t, prev_id = tick, tid
    if len(current) >= MIN_LEN:
        episodes.append(current)
    if broken:
        share = 100.0 * broken / len(rows)
        warn(f"{name}: битых строк {broken} из {len(rows)}"
             + (f" ({share:.0f}%)" if share >= 1.0 else "") + " — пропущены")
    return episodes, len(rows), broken, True


def load(directory):
    """Все датасеты папки: (сессии, строк всего, битых строк, непрочитанных файлов)."""
    sessions, seen, broken, skipped = {}, 0, 0, 0
    for path in sorted(glob.glob(os.path.join(directory, "*.csv"))):
        episodes, rows, bad, read = load_file(path)
        seen += rows
        broken += bad
        skipped += 0 if read else 1
        if episodes:
            sessions[os.path.basename(path)] = episodes
    return sessions, seen, broken, skipped


def transform(value):
    return math.asinh(value) / 3.0


def features(episode, i, dyaw, dpitch, errors_yaw, errors_pitch, run, on):
    initial_yaw = wrap(episode["tyaw"][0] - episode["yaw"][0] + dyaw[0])
    initial_pitch = episode["tpitch"][0] - episode["pitch"][0] + dpitch[0]
    ey1 = errors_yaw[i - 1] if i else initial_yaw
    ep1 = errors_pitch[i - 1] if i else initial_pitch
    ey2 = errors_yaw[i - 2] if i >= 2 else initial_yaw
    ep2 = errors_pitch[i - 2] if i >= 2 else initial_pitch
    wanted_yaw = wrap(ey1 + episode["vyaw"][i])
    wanted_pitch = ep1 + episode["vpitch"][i]
    yaw = math.radians(episode["tyaw"][i] - wanted_yaw)
    pitch = episode["tpitch"][i] - wanted_pitch
    size_yaw, size_pitch = episode["size_yaw"][i], episode["size_pitch"][i]
    relative = episode["relative"]
    velocity = relative[i] - relative[i - 1] if i else np.zeros(3)
    acceleration = velocity - (relative[i - 1] - relative[i - 2]) if i >= 2 else np.zeros(3)
    sin_yaw, cos_yaw = math.sin(yaw), math.cos(yaw)

    def local(vector):
        x, y, z = vector
        return [transform(x * cos_yaw + z * sin_yaw), transform(y),
                transform(z * cos_yaw - x * sin_yaw)]

    history_yaw = dyaw[max(0, i - 5):i]
    history_pitch = dpitch[max(0, i - 5):i]

    def rms(history):
        return transform(math.sqrt(float(history @ history) / max(len(history), 1)))

    def flips(history):
        return np.count_nonzero(history[:-1] * history[1:] < 0) / 4.0

    return [
        transform(ey1), transform(ep1), transform(wrap(ey1 - ey2)), transform(ep1 - ep2),
        transform(episode["vyaw"][i]), transform(episode["vpitch"][i]),
        transform(dyaw[i - 1]) if i else 0.0, transform(dpitch[i - 1]) if i else 0.0,
        transform(dyaw[i - 2]) if i >= 2 else 0.0, transform(dpitch[i - 2]) if i >= 2 else 0.0,
        transform(ey1 / size_yaw), transform(ep1 / size_pitch),
        math.log(max(episode["dist"][i], 0.05) + 0.5) / 2.0,
        math.log(size_yaw) / 3.0,
        float(on), episode["since"][i - 1] / 20.0 if i else 1.0, run / MAX_RUN,
        *local(relative[i]), *local(velocity), *local(acceleration),
        transform(wanted_yaw), transform(wanted_pitch),
        transform(1.0 - abs(wanted_yaw) / size_yaw),
        transform(1.0 - abs(wanted_pitch) / size_pitch),
        math.log(size_pitch) / 3.0, transform(episode["gcd"][i]),
        transform(dyaw[i - 3]) if i >= 3 else 0.0, transform(dpitch[i - 3]) if i >= 3 else 0.0,
        rms(history_yaw), rms(history_pitch), flips(history_yaw), flips(history_pitch),
        min(i, 40) / 40.0, episode["ground"][i], episode["sprint"][i], pitch / 90.0,
    ]


def build_sequences(episodes, mirror=True):
    out = []
    for episode in episodes:
        n = len(episode["ey"])
        if n <= 4:
            continue
        plain, flipped, ys, flipped_ys = [], [], [], []
        for i in range(n):
            on = i > 0 and abs(episode["ey"][i - 1]) <= episode["size_yaw"][i - 1] \
                and abs(episode["ep"][i - 1]) <= episode["size_pitch"][i - 1]
            row = features(episode, i, episode["dyaw"], episode["dpitch"], episode["ey"],
                           episode["ep"], episode["run"][i - 1] if i else 0.0, on)
            frozen = abs(episode["dyaw"][i]) < 1e-9 and abs(episode["dpitch"][i]) < 1e-9
            live = 0.0 if frozen else 1.0
            plain.append(row)
            ys.append([unsquash(episode["dyaw"][i]), live,
                       unsquash(episode["dpitch"][i]), live, 1.0 if frozen else 0.0, 1.0])
            if mirror:
                reflected = row.copy()
                for index in MIRROR:
                    reflected[index] = -reflected[index]
                flipped.append(reflected)
                flipped_ys.append([unsquash(-episode["dyaw"][i]), live,
                                   unsquash(episode["dpitch"][i]), live,
                                   1.0 if frozen else 0.0, 1.0])
        out.append((np.array(plain, dtype=np.float32), np.array(ys, dtype=np.float32)))
        if mirror:
            out.append((np.array(flipped, dtype=np.float32), np.array(flipped_ys, dtype=np.float32)))
    return out


def residuals(episodes):
    size_yaw = np.concatenate([e["size_yaw"] for e in episodes])
    size_pitch = np.concatenate([e["size_pitch"] for e in episodes])
    r = np.hypot(np.concatenate([e["ey"] for e in episodes]) / size_yaw,
                 np.concatenate([e["ep"] for e in episodes]) / size_pitch)
    return np.quantile(r, np.linspace(0.0, 1.0, ERROR_STEPS))


def quantile(table, u):
    q = min(max(u, 0.0), 1.0) * (len(table) - 1)
    i = int(q)
    if i >= len(table) - 1:
        return float(table[-1])
    return float(table[i] + (table[i + 1] - table[i]) * (q - i))


def rollout(model, episode, rng, temp=1.0, keep=1, scale=0.0, error=None):
    n = len(episode["ey"])
    gcd = episode["gcd"][0]
    ey, ep = np.zeros(n), np.zeros(n)
    dyaw, dpitch = np.zeros(n), np.zeros(n)
    ey[:3], ep[:3] = episode["ey"][:3], episode["ep"][:3]
    dyaw[:3], dpitch[:3] = episode["dyaw"][:3], episode["dpitch"][:3]
    hidden, run = None, 0.0
    for i in range(3):
        on = i > 0 and abs(ey[i - 1]) <= episode["size_yaw"][i - 1] \
            and abs(ep[i - 1]) <= episode["size_pitch"][i - 1]
        *_, hidden = step(model, features(episode, i, dyaw, dpitch, ey, ep, run, on), hidden)
        run = episode["run"][i]
    for i in range(3, n):
        on = 1.0 if abs(ey[i - 1]) <= episode["size_yaw"][i - 1] \
                    and abs(ep[i - 1]) <= episode["size_pitch"][i - 1] else 0.0
        mu, sigma, freeze, rho, weight, hidden = step(
            model, features(episode, i, dyaw, dpitch, ey, ep, run, on), hidden)

        drift_yaw = wrap(ey[i - 1] + episode["vyaw"][i])
        drift_pitch = ep[i - 1] + episode["vpitch"][i]
        forced = run >= MAX_RUN
        if not forced and rng.random() < freeze:
            step_yaw, step_pitch = 0.0, 0.0
        else:
            want = scale * quantile(error, rng.random()) if error is not None else 0.0
            size_yaw = max(episode["size_yaw"][i], 1e-3)
            size_pitch = max(episode["size_pitch"][i], 1e-3)
            edges = np.cumsum(weight)
            best = None
            for _ in range(keep):
                m = min(int(np.searchsorted(edges, rng.random() * edges[-1])), len(weight) - 1)
                blend = math.sqrt(max(0.0, 1.0 - rho[m] * rho[m]))
                zy = rng.standard_normal()
                zp = rho[m] * zy + blend * rng.standard_normal()
                move = (float(quantize(squash(mu[m, 0] + temp * sigma[m, 0] * zy, LIMITS[0]), gcd)),
                        float(quantize(squash(mu[m, 1] + temp * sigma[m, 1] * zp, LIMITS[1]), gcd)))
                left = abs(math.hypot(wrap(drift_yaw - move[0]) / size_yaw,
                                      (drift_pitch - move[1]) / size_pitch) - want)
                if best is None or left < best[0]:
                    best = (left, move)
            step_yaw, step_pitch = best[1]

        if forced and step_yaw == 0.0 and step_pitch == 0.0:
            if abs(drift_yaw) >= abs(drift_pitch):
                step_yaw = math.copysign(gcd, drift_yaw)
            else:
                step_pitch = math.copysign(gcd, drift_pitch)

        run = run + 1 if step_yaw == 0.0 and step_pitch == 0.0 else 0.0
        dyaw[i], dpitch[i] = step_yaw, step_pitch
        ey[i] = wrap(drift_yaw - step_yaw)
        ep[i] = drift_pitch - step_pitch
    return dyaw, dpitch, ey, ep


def measure(model, episodes, error, real):
    print(f"\n{'Доводка':>9}{'Сэмплов':>9}{'Темп':>7}{'на цели':>10}{'AUC':>8}")
    out = []
    for row, (temp, keep, scale) in enumerate(KNOB, start=1):
        rng = np.random.default_rng(row)
        parts = [rollout(model, e, rng, temp=temp, keep=keep, scale=scale, error=error)
                 for e in episodes]
        share = ontarget(episodes, np.concatenate([p[2] for p in parts]),
                         np.concatenate([p[3] for p in parts]))
        fake = np.concatenate([windows(p[0], p[1]) for p in parts])
        score = float(np.mean([detector_auc(real, fake, seed=s) for s in (1, 2, 3)]))
        print(f"{100 * (1 - scale):>8.0f}%{keep:>9}{temp:>7.2f}{100 * share:>9.0f}%{score:>8.3f}")
        out.append(parts)
    return out


def ontarget(episodes, errors_yaw, errors_pitch):
    size_yaw = np.concatenate([e["size_yaw"] for e in episodes])
    size_pitch = np.concatenate([e["size_pitch"] for e in episodes])
    return float(np.mean((np.abs(errors_yaw) <= size_yaw) & (np.abs(errors_pitch) <= size_pitch)))


def split_sessions(sessions):
    if len(sessions) > 1:
        groups = list(sessions.values())
        held = max(1, math.ceil(len(groups) * 0.15))
        return [ep for group in groups[:-held] for ep in group], [
            ep for group in groups[-held:] for ep in group]
    episodes = next(iter(sessions.values()))
    if len(episodes) > 1:
        held = max(1, math.ceil(len(episodes) * 0.15))
        return episodes[:-held], episodes[-held:]
    rows = episodes[0]
    if len(rows) < 32:
        return [], []
    split = min(len(rows) - 16, max(16, int(len(rows) * 0.85)))
    return [rows[:split]], [rows[split:]]


def train_architecture(kind, path, args, sequences, validation, episodes, error, real_windows):
    best_model, best_val = None, float("inf")
    for seed in range(args.seeds):
        print(f"\n{kind.upper()} {seed + 1}/{args.seeds}"
              + (" — авто, пока падает val" if args.epochs <= 0 else f" — {args.epochs} эпох"))
        model, val = train_policy(sequences, validation, FEATURES, args.hidden, args.epochs, seed,
                                  mix=args.mix, kind=kind)
        if val < best_val:
            best_model, best_val = model, val
    if best_model is None:
        return None

    print(f"\n{kind.upper()}  {FEATURES} входов, лучший val {best_val:.4f}")
    picked = measure(best_model, episodes, error, real_windows)[0]
    fake_dy = np.concatenate([p[0] for p in picked])
    fake_dp = np.concatenate([p[1] for p in picked])
    print()
    compare("рука", stream_stats(np.concatenate([e["dyaw"] for e in episodes]),
                                  np.concatenate([e["dpitch"] for e in episodes])),
            "модель", stream_stats(fake_dy, fake_dp))

    count, gap = export(best_model, path, FEATURES, LIMITS, KNOB, FREEZE_CUT,
                        validation[0][0][:12], error)
    print(f"\nвыгружено {count} параметров в {path}, сверка раскладки {gap:.2e}")
    return best_val


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", default=DATA_DIR)
    ap.add_argument("--out", default=MODEL_PATH)
    ap.add_argument("--architecture", choices=("gru", "tcn", "both"), default="both")
    ap.add_argument("--hidden", type=int, default=32)
    ap.add_argument("--mix", type=int, default=MIX)
    ap.add_argument("--epochs", type=int, default=400, help="0 — авто, пока падает val")
    ap.add_argument("--seeds", type=int, default=2)
    ap.add_argument("--no-mirror", action="store_true")
    ap.add_argument("--freeze-cut", type=int, default=FREEZE_CUT)
    ap.add_argument("--traceback", action="store_true", help="полный трейсбек вместо короткой ошибки")
    args = ap.parse_args()

    outputs = {args.architecture: args.out}
    if args.architecture == "both":
        stem, extension = os.path.splitext(args.out)
        tcn_path = stem + "-tcn" + extension
        if os.path.isfile(tcn_path):
            with open(tcn_path, encoding="utf-8") as fh:
                if json.load(fh).get("kind") != "tcn":
                    return fail(f"Путь для TCN уже занят другой моделью: {tcn_path}. Выбери другое имя профиля.")
        outputs = {"gru": args.out, "tcn": tcn_path}

    globals()["FREEZE_CUT"] = args.freeze_cut
    globals()["MAX_RUN"] = float(args.freeze_cut)
    sessions, seen, broken, skipped = load(args.data)
    if not sessions:
        return nothing_to_learn(args.data, seen, broken, skipped)
    train_rows, val_rows = split_sessions(sessions)
    if not train_rows:
        return fail("Нужно минимум 32 последовательных тика или несколько эпизодов записи.")
    train_episodes = [geometry(rows) for rows in train_rows]
    val_episodes = [geometry(rows) for rows in val_rows]
    ticks = sum(len(e) for e in train_rows + val_rows)
    sequences = build_sequences(train_episodes, not args.no_mirror)
    validation = build_sequences(val_episodes, mirror=False)
    val_ticks = sum(len(e) for e in val_rows)
    print(f"сессий {len(sessions)}, эпизодов {len(train_rows) + len(val_rows)}, боевых тиков {ticks} "
          f"({ticks / 1200:.1f} мин), тиков для проверки {val_ticks}"
          + (f", битых строк {broken}" if broken else ""))
    if not all(np.isfinite(x).all() for x, _ in sequences + validation):
        return fail("В датасете есть нечисловые значения. Запиши бой заново через .ai train.")
    real_windows = np.concatenate([windows(e["dyaw"], e["dpitch"]) for e in val_episodes])
    error = residuals(train_episodes)
    scores = {}
    for kind, path in outputs.items():
        val = train_architecture(kind, path, args, sequences, validation, val_episodes, error, real_windows)
        if val is None:
            return fail(f"{kind.upper()}: не удалось получить конечное значение NLL.")
        scores[kind] = val
    print("\nNLL + BCE паузы на проверке  " + "  ".join(f"{kind.upper()} {val:.4f}" for kind, val in scores.items()))
    return 0


def nothing_to_learn(directory, seen, broken, skipped):
    """Почему учиться не на чем — разными словами: одно «нет данных» игроку ничего не объясняет."""
    if seen == 0 and skipped == 0:
        return fail(f"Датасетов нет: в папке {directory} пусто. Запиши бой: .ai train <имя>")
    if seen == 0:
        return fail(f"Ни один датасет не подошёл ({skipped} шт., причины выше). Запиши бой заново:"
                    " .ai train <имя>")
    if broken * 2 >= seen:
        return fail(f"Датасет битый: из {seen} строк повреждено {broken}, а из уцелевших не набралось"
                    " ни одного отрезка боя. Так выглядит оборванная запись — запиши бой заново"
                    " (.ai train <имя>)")
    return fail(f"Учиться не на чем: строк {seen}, а подряд {MIN_LEN} боевых тиков нет ни разу."
                " Тренер берёт только тики, где рядом цель и целится рука, а не клиент — бей руками,"
                " ауру и аим-ассист выключи.")


if __name__ == "__main__":
    try:
        sys.exit(main() or 0)
    except KeyboardInterrupt:
        sys.exit(130)
    except Exception as e:
        if "--traceback" in sys.argv:
            raise
        # трейсбек уезжает игроку в чат восемью строками, из которых ему не следует ничего
        print(f"!! Обучение сорвалось: {type(e).__name__}: {e}")
        print("!! Если повторяется — запиши бой заново через .ai train")
        sys.exit(1)
