"""Разбирает вывод «adb shell dumpsys SurfaceFlinger --latency <слой>».

Показывает реальные моменты показа кадров композитором — то, что видит глаз:
интервалы между показами и число пропущенных синхроимпульсов экрана.

Каждая строка дампа: момент, когда кадр хотели показать; момент фактического показа;
момент готовности кадра. Кадр, который ещё не показан, помечен значением INT64_MAX.

Использование: python -X utf8 -I present-cadence.py <файл-с-выводом-dumpsys>
"""

import sys

VSYNC_NS = 16_666_667  # 60 Гц
NOT_SHOWN = 2**63 - 1  # INT64_MAX — ячейка без показанного кадра


def load(path):
    """Возвращает (период экрана, список пар (желаемый показ, фактический показ) в наносекундах)."""
    with open(path, encoding="utf-8", errors="replace") as stream:
        lines = [line.strip() for line in stream]

    period = int(lines[0]) if lines and lines[0].isdigit() else None

    shown = []
    for line in lines[1:]:
        if line.startswith("---"):
            break
        parts = line.split()
        if len(parts) < 2:
            continue
        try:
            desired, actual = int(parts[0]), int(parts[1])
        except ValueError:
            continue
        if actual == 0 or actual == NOT_SHOWN:
            continue
        shown.append((desired, actual))
    return period, shown


def median(values):
    ordered = sorted(values)
    return ordered[len(ordered) // 2]


def main(argv):
    if len(argv) != 2:
        print(__doc__)
        return 2
    period, shown = load(argv[1])
    if len(shown) < 3:
        print("Слишком мало показанных кадров для оценки.")
        return 1
    vsync = period or VSYNC_NS

    intervals = [b[1] - a[1] for a, b in zip(shown, shown[1:]) if b[1] > a[1]]
    print(f"показанных кадров: {len(shown)}")

    buckets = {}
    for value in intervals:
        missed = round(value / vsync) - 1
        buckets[missed] = buckets.get(missed, 0) + 1
    for missed in sorted(buckets):
        label = "показаны подряд, без пропуска" if missed == 0 else f"пропущено импульсов экрана: {missed}"
        print(f"  {label}: {buckets[missed]}")
    dropped = sum(count for missed, count in buckets.items() if missed > 0)
    print(f"рывков (пропусков): {dropped} из {len(intervals)}")

    span = (shown[-1][1] - shown[0][1]) / 1e9
    if span > 0:
        print(f"средняя частота показа: {(len(shown) - 1) / span:.1f} кадров/с")

    # Задержка показа — расстояние от желаемого момента до фактического. Постоянная задержка
    # глазу не видна; плохо, только когда она скачет. Сравниваем с наименьшей в этом замере.
    delays = [actual - desired for desired, actual in shown if desired not in (0, NOT_SHOWN)]
    if delays:
        shortest = min(delays)
        print(f"задержка показа: не меньше {shortest / 1e6:.1f} мс, медиана {median(delays) / 1e6:.1f} мс")
        jumps = sum(1 for delay in delays if delay - shortest > vsync // 2)
        print(f"кадров показано позже обычного: {jumps} из {len(delays)}")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
