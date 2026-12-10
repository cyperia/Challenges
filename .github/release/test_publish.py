import tempfile
import unittest
from pathlib import Path

import publish


class PublishTest(unittest.TestCase):
    def test_versions_from_the_sources(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "plugin/src/main/resources").mkdir(parents=True)
            (root / "gradle.properties").write_text("group=x\n# note\npluginVersion=3.2.0\n", encoding="utf8")
            (root / "plugin/src/main/resources/plugin.yml").write_text(
                "name: Challenges\nrequire:\n  paper: true\n  version: 26.3\n\npermissions:\n  version: 9\n", encoding="utf8")
            self.assertEqual(publish.plugin_version(root), "3.2.0")
            self.assertEqual(publish.minecraft_version(root), "26.3")

    def test_game_versions_are_the_releases_of_that_major_minor(self):
        tags = [{"version": v, "version_type": t} for v, t in [
            ("26.4", "release"), ("26.3.1", "release"), ("26.3", "release"), ("26.3-rc-1", "snapshot"),
            ("26.31", "release"), ("26.2", "release")]]
        self.assertEqual(publish.game_versions("26.3", tags), ["26.3.1", "26.3"])

    def test_version_type(self):
        self.assertEqual(publish.version_type("3.2.0"), "release")
        self.assertEqual(publish.version_type("3.2.0-beta.1"), "beta")
        self.assertEqual(publish.version_type("3.2.0-ALPHA"), "alpha")

    def test_only_a_merged_release_branch_of_that_version_releases(self):
        def pull(ref, merged=True, base="main"):
            return {"head": {"ref": ref}, "base": {"ref": base}, "merged_at": "2026-12-10T10:00:00Z" if merged else None}
        self.assertIsNone(publish.release_pull_request([pull("renovate/configure")], "3.2.0"))
        self.assertIsNone(publish.release_pull_request([pull("release/3.1.2")], "3.2.0"))
        self.assertIsNone(publish.release_pull_request([pull("release/3.2.0", merged=False)], "3.2.0"))
        self.assertIsNone(publish.release_pull_request([pull("release/3.2.0", base="master")], "3.2.0"))
        found = pull("release/3.2.0")
        self.assertIs(publish.release_pull_request([pull("x"), found], "3.2.0"), found)

    def test_release_notes_must_be_written(self):
        pull = {"html_url": "https://github.com/cyperia/Challenges/pull/1"}
        for body in [None, "  ", "**Needs Paper.**\n\n" + publish.UNWRITTEN_NOTES + ": it becomes the notes._"]:
            with self.assertRaises(SystemExit):
                publish.release_notes({**pull, "body": body})
        self.assertEqual(publish.release_notes({**pull, "body": "## New\n- x"}), "## New\n- x\n")

    def test_thanked_pull_requests_are_links_to_this_repository(self):
        notes = ("Thanks to [@a](https://github.com/a) ([#144](https://github.com/cyperia/Challenges/pull/144)) and "
                 "https://github.com/cyperia/Challenges/pull/150, not https://github.com/other/Repo/pull/7 or #99.")
        self.assertEqual(publish.thanked_pull_requests(notes), [144, 150])

    def test_multipart_parts(self):
        body, content_type = publish.multipart([("data", None, "application/json", b"{}"),
                                                ("jar", "a.jar", "application/java-archive", b"PK")])
        boundary = content_type.split("boundary=")[1]
        self.assertTrue(body.endswith(f"--{boundary}--\r\n".encode()))
        self.assertIn(b'name="jar"; filename="a.jar"\r\nContent-Type: application/java-archive\r\n\r\nPK\r\n', body)

    def test_bbcode(self):
        markdown = ("**Needs Paper.**\n\n## New\n\n- Biome = Effect\n- `/goal` with [docs](https://cyperia.net)\n\n"
                    "## Fixes\n\n* one\n")
        self.assertEqual(publish.bbcode(markdown),
                         "[B]Needs Paper.[/B]\n\n[SIZE=5][B]New[/B][/SIZE]\n\n[LIST]\n[*]Biome = Effect\n"
                         "[*][ICODE]/goal[/ICODE] with [URL='https://cyperia.net']docs[/URL]\n[/LIST]\n"
                         "[SIZE=5][B]Fixes[/B][/SIZE]\n\n[LIST]\n[*]one\n[/LIST]\n")


if __name__ == "__main__":
    unittest.main()
