import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET
from unittest.mock import patch

source = Path(__file__).resolve().parents[1] / "desktop/contents/code/codex-reserve.py"
spec = importlib.util.spec_from_file_location("reserve", source)
r = importlib.util.module_from_spec(spec)
spec.loader.exec_module(r)
NOW = 1780000000000


def payload(used=50, reset_s=2*86400, count=0):
    root = {"rateLimits":{"limitId":"codex",
                         "primary": {"windowDurationMins":300,"usedPercent":16},
                         "secondary":{"windowDurationMins":10080,"usedPercent":used,"resetsAt":NOW//1000+reset_s}}}
    if count is not None:
        root["rateLimitResetCredits"] = {"availableCount":count, "credits":[{"id":"never-cache"}]}
    return root


class TestReserve(unittest.TestCase):
    def view(self, **opts):
        return r.record(r.parse_result(payload(**opts), NOW), NOW)[0]

    def test_live_earned_count_wins_over_final_day_and_exhaustion(self):
        self.assertEqual(self.view(count=2, reset_s=2, used=100),
                         {"label":"+2", "fraction":1, "reverse":False, "capturedAt":NOW})
        self.assertEqual(self.view(count=2)["fraction"], .5)

    def test_count_unknown_distinct_from_zero_and_not_invented(self):
        for invalid in (None, True, False, -1, 2.0, "2"):
            self.assertIsNone(r.parse_result(payload(count=invalid), NOW)["resetCount"])
            self.assertEqual(self.view(count=invalid)["label"], "+21%")
        self.assertIs(r.parse_result(payload(), NOW)["resetCount"], 0)
        obj = payload(count=None)
        obj["rateLimits"]["credits"] = {"balance":12}
        self.assertEqual(r.record(r.parse_result(obj,NOW),NOW)[0]["label"],"+21%")

    def test_tooltip_details_under_banked_reset_and_final_day(self):
        snap = r.parse_result(payload(used=76, reset_s=54000, count=3), NOW)
        self.assertEqual(r.record(snap, NOW)[0]["label"], "+3")
        self.assertEqual(r.tooltip_details(snap, NOW), {
            "used":76, "reserve":15, "resetAt":NOW+54000000, "bankedResets":3,
        })
        snap["resetCount"] = None
        self.assertIsNone(r.tooltip_details(snap, NOW)["bankedResets"])
        snap["resetCount"] = 0
        self.assertEqual(r.tooltip_details(snap, NOW)["bankedResets"], 0)
        snap["resetsAt"] = None
        self.assertIsNone(r.tooltip_details(snap, NOW)["reserve"])

    def test_reverse_pacing_sample_is_fixed(self):
        state = r.parse_result(payload(used=90), NOW)
        self.assertEqual(r.record(state, NOW)[0]["label"], "-19%")
        self.assertEqual(r.record(state, NOW+600000)[0]["label"], "-19%")
        self.assertTrue(r.record(state, NOW)[0]["reverse"])

    def test_last_day_usage_and_countdown(self):
        self.assertEqual(self.view(used=99, reset_s=54000)["label"], "99%")
        self.assertEqual(self.view(used=100, reset_s=54002)["label"], "16h")
        self.assertEqual(self.view(used=100, reset_s=117)["label"], "2m")
        self.assertEqual(self.view(used=100, reset_s=59)["label"], "59s")
        self.assertEqual(self.view(used=100, reset_s=0)["label"], "—")

    def test_colours_and_svg_transparency(self):
        self.assertEqual(r.palette(0), (57,232,139))
        self.assertEqual(r.palette(.5), (255,209,102))
        self.assertEqual(r.palette(1), (255,80,92))
        data = r.svg(self.view(count=12))
        reverse = r.svg(self.view(used=98))
        self.assertIn('>+12</', data)
        self.assertNotIn('<rect', data)
        self.assertIn('fill="#39e88b"', data)
        self.assertIn('fill="#ff505c"', reverse)
        self.assertTrue(ET.fromstring(data).tag.endswith("svg"))

    def test_cache_private_shape_and_last_good(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d)
            with patch.object(r.time,"time",return_value=NOW/1000), patch.object(r,"read_usage",return_value=payload(count=8)):
                sample = r.cached_output(path)
                self.assertEqual(sample["label"], "+8")
                self.assertEqual(sample["details"]["bankedResets"], 8)
            original = (path/"display.svg").read_bytes()
            data = json.loads((path/"display.json").read_text())
            self.assertTrue(r.valid_public(data))
            self.assertNotIn("details", data)
            self.assertNotIn("never-cache", (path/"snapshot.json").read_text())
            with patch.object(r.time,"time",return_value=(NOW+150000)/1000), patch.object(r,"read_usage",return_value=None):
                self.assertTrue(r.cached_output(path)["stale"])
            self.assertEqual(original, (path/"display.svg").read_bytes())

    def test_codex_bucket_only(self):
        data = payload()
        data["rateLimits"]["limitId"] = "other"
        self.assertIsNone(r.parse_result(data,NOW))
        codex = payload()["rateLimits"]
        data["rateLimitsByLimitId"] = {"codex":codex}
        self.assertEqual(r.parse_result(data,NOW)["used"], 50)


if __name__ == "__main__":
    unittest.main()
