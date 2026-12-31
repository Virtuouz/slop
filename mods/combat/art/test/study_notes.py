"""Keep the old studies' visual checks with the sheet even when a pose crosses a guide."""


class Notes:
    def __init__(self):
        self.lines = {}

    def check(self, ok, what, *where):
        if not ok:
            self.lines.setdefault(what, where)

    def save(self, path):
        lines = [f"{path.name}  {what}  {' '.join(map(str, where))}\n"
                 for what, where in self.lines.items()]
        path.with_suffix(".txt").write_text("".join(lines))
        self.lines.clear()
