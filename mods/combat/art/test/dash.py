"""Launch from a wide draw. Leave the point smoking on the far side."""
from kit import CONTEXTS, Motion, Move, cut

variants = {k: v for k, v in CONTEXTS.items() if k != "forward"}
move = Move(cut(4, 5.5, 14, lean=32, blade=(-6, 0)), live=(4, 7),
            versions={"forward": Motion((0, 1.35), lean=6)} | variants,
            markers={"rush": 4, "brake": 7})
