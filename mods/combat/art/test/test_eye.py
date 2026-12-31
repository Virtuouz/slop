"""Omitting the camera drawing must leave the body and strike data alone."""
from base64 import b64decode
from dataclasses import replace
from pathlib import Path
import runpy
import sys
import unittest

ART = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ART))
from kit import draw


class EyeTest(unittest.TestCase):
    def test_only_the_eye_animation_is_optional(self):
        move = runpy.run_path(str(ART/"trial/eye.py"))["move"]
        motion = move.versions["sprinting"]
        derived = draw(move, motion)
        original = draw(replace(move, derive_eye=False), motion)
        self.assertEqual([row["name"] for row in derived["animations"]], ["body"])
        self.assertEqual(derived["animations"][0], original["animations"][0])
        self.assertEqual(derived["extras"], original["extras"])
        body = b64decode(derived["buffers"][0]["uri"].split(",")[1])
        both = b64decode(original["buffers"][0]["uri"].split(",")[1])
        self.assertEqual(body, both[:len(body)])
