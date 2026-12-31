"""Weapon frames across a pole, a repeated catch and a change of striking face."""
from dataclasses import replace
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from bake import X, Z, apply, mul
from kit.hammer import CARRY, HAMMER
from kit import Motion, Move, draw, key
from kit.haft import dot, frames, nearest, slerp


class RotationTest(unittest.TestCase):
    def test_half_turn_is_opt_in_and_local(self):
        a = X(51)
        b = mul(a, Z(180))
        self.assertAlmostEqual(dot(a, nearest(a, b, True)), 1)
        self.assertAlmostEqual(dot(a, nearest(a, b, False)), 0)
        self.assertAlmostEqual(dot(a, nearest(a, tuple(-x for x in a), False)), 1)

    def test_export_declares_symmetry_only_for_paired_faces(self):
        for paired in (False, True):
            weapon = replace(HAMMER, half_turn=paired)
            move = Move(tuple(key(t, "rest") for t in (0, 1, 3)), (1, 2), {},
                        style={"rest": CARRY}, weapon=weapon)
            art = draw(move, Motion())["extras"]["slop_support"]
            self.assertEqual("main_half_turn" in art["cosmetic"], paired)

    def test_vertical(self):
        for sign in (-1, 1):
            a = replace(CARRY, blade=(0, sign*80))
            b = replace(a, blade=(180, sign*80))
            body, _ = frames([a, b], HAMMER)
            mid = slerp(*body, .5)
            self.assertAlmostEqual(apply(mid, (0, 0, 1))[1], -sign)
            self.assertAlmostEqual(dot(body[0], mid), dot(mid, body[1]))
            self.assertTrue(HAMMER.same(a, replace(b, blade=(180, sign*100))))

    def test_keep_quarter_turn(self):
        a = replace(CARRY, hold=(-5, 0))
        b = replace(a, hold=(-5, 90))
        c = replace(a, hold=(-5, 270))
        for track in frames([a, b, c], HAMMER):
            self.assertAlmostEqual(dot(track[0], track[1]), .5**.5)
            self.assertAlmostEqual(dot(track[1], track[2]), 1)
        self.assertTrue(HAMMER.same(b, c))
        self.assertFalse(replace(HAMMER, half_turn=False).same(b, c))
