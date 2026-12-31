"""도구: 평가 순서 기록기. Java 쪽 journey.support.Trace 와 같은 역할.

    t = Trace()
    r = t.log("a", 1) + t.log("b", 2)
    t.events        # ['a', 'b']
"""


class Trace:
    def __init__(self) -> None:
        self.events: list[str] = []

    def log(self, event: str, value=None):
        self.events.append(event)
        return value

    def fail(self, event: str):
        """기록을 남긴 뒤 예외를 던진다."""
        self.events.append(event)
        raise RuntimeError(event)
