"""Разбирает вывод «adb shell dumpsys gfxinfo <приложение> framestats».

Показывает, на каком этапе кадра уходит время:
  поток интерфейса (запись команд отрисовки) → синхронизация (выгрузка текстур, глифов)
  → воспроизведение команд графической системой → буфер показан.

Использование: python -X utf8 -I framestats.py <файл-с-выводом-dumpsys>
"""

import sys


def median(values):
    ordered = sorted(values)
    return ordered[len(ordered) // 2]


def percentile(values, share):
    return sorted(values)[min(len(values) - 1, int(len(values) * share))]


def load_rows(path):
    """Возвращает список кадров: словарь «название колонки → наносекунды»."""
    with open(path, encoding="utf-8", errors="replace") as stream:
        lines = [line.strip() for line in stream]

    header_index = next((i for i, line in enumerate(lines) if line.startswith("Flags,")), None)
    if header_index is None:
        return []

    columns = [name for name in lines[header_index].split(",") if name]
    rows = []
    for line in lines[header_index + 1:]:
        if line.startswith("---"):
            break
        parts = [part for part in line.split(",") if part != ""]
        if len(parts) < len(columns):
            continue
        try:
            numbers = [int(part) for part in parts[1:]]
        except ValueError:
            continue
        if numbers[0] == 0:  # IntendedVsync = 0: строка-заглушка
            continue
        rows.append(dict(zip(columns[1:], numbers)))
    return rows


def describe(rows):
    """Печатает длительности этапов кадра: медиана, 90-й перцентиль, максимум."""
    first = rows[0]
    # Название колонки «начало кадра» зависит от версии Android.
    frame_start = "FrameStartTime" if "FrameStartTime" in first else "HandleInputStart"

    stages = [
        (f"поток интерфейса целиком ({frame_start} -> SyncQueued)", frame_start, "SyncQueued"),
        ("  в том числе запись отрисовки (DrawStart -> SyncQueued)", "DrawStart", "SyncQueued"),
        ("синхронизация (SyncStart -> IssueDrawCommandsStart)", "SyncStart", "IssueDrawCommandsStart"),
        ("команды графической системе (IssueDrawCommandsStart -> SwapBuffers)", "IssueDrawCommandsStart", "SwapBuffers"),
        ("весь кадр (Vsync -> SwapBuffers)", "Vsync", "SwapBuffers"),
        ("весь кадр до показа (Vsync -> FrameCompleted)", "Vsync", "FrameCompleted"),
    ]
    print(f"кадров в профиле: {len(rows)}")
    for title, start, end in stages:
        if start not in first or end not in first:
            continue
        values = [(row[end] - row[start]) / 1e6 for row in rows]
        print(
            f"{title}: медиана {median(values):.1f} мс, "
            f"90% {percentile(values, 0.9):.1f} мс, максимум {max(values):.1f} мс"
        )

    # Сколько кадров уложилось в бюджет 60 Гц (16,7 мс) от синхроимпульса до показа.
    if "FrameCompleted" in first:
        fits = sum(1 for row in rows if row["FrameCompleted"] - row["Vsync"] <= 16_700_000)
        print(f"уложились в бюджет кадра 60 Гц: {fits} из {len(rows)}")
    intervals = [b["Vsync"] - a["Vsync"] for a, b in zip(rows, rows[1:]) if a["Vsync"] and b["Vsync"]]
    if intervals:
        pace = median(intervals) / 1e6
        print(f"интервал между кадрами (медиана): {pace:.1f} мс — примерно {1000 / pace:.0f} кадров/с")


def main(argv):
    if len(argv) != 2:
        print(__doc__)
        return 2
    rows = load_rows(argv[1])
    if not rows:
        print("Не найдено ни одного кадра с данными.")
        return 1
    describe(rows)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
