#!/usr/bin/env python3
"""Release steps of .github/workflows/release.yml, one subcommand per job.

  publish.py plan <commit sha>                  writes version= and release= for $GITHUB_OUTPUT
  publish.py check-notes <event json>           fails while a release pull request has no changelog
  publish.py modrinth <version> <jar> <notes>   uploads to Modrinth unless the version is there already
  publish.py hangar <version> <jar> <notes>     uploads to Hangar unless the version is there already
  publish.py spigot <version> <notes>           prints the SpigotMC update text as BBCode
  publish.py close-contributions <notes>        thanks the contributors the notes name on their pull requests

Every upload checks first, so re-running a failed job never uploads twice.
"""
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid
from pathlib import Path

GITHUB_REPO = "cyperia/Challenges"
MODRINTH_PROJECT = "challengesplugin"
# Creating a version takes the project's base62 id, not its slug
MODRINTH_PROJECT_ID = "TlfibLyb"
MODRINTH_LOADERS = ["paper", "purpur"]
HANGAR_PROJECT = "ChallengesPlugin"
HANGAR_API = "https://hangar.papermc.io/api/v1/"
SPIGOT_RESOURCE_URL = "https://www.spigotmc.org/resources/80548/"
USER_AGENT = "cyperia/Challenges release workflow"
# The start of the text a release pull request is opened with when nobody wrote a changelog yet
UNWRITTEN_NOTES = "_Write the changelog here before merging"


def request(method, url, body=None, headers=None):
    req = urllib.request.Request(url, method=method, data=body, headers={"User-Agent": USER_AGENT, **(headers or {})})
    with urllib.request.urlopen(req, timeout=120) as response:
        data = response.read()
    return json.loads(data) if data else None


def exists(url, headers=None):
    try:
        request("GET", url, headers=headers)
        return True
    except urllib.error.HTTPError as error:
        if error.code == 404:
            return False
        raise


def multipart(parts):
    """parts: (name, filename or None, content type, bytes)"""
    boundary = uuid.uuid4().hex
    body = b""
    for name, filename, content_type, data in parts:
        disposition = f'form-data; name="{name}"' + (f'; filename="{filename}"' if filename else "")
        body += (f"--{boundary}\r\nContent-Disposition: {disposition}\r\nContent-Type: {content_type}\r\n\r\n").encode()
        body += data + b"\r\n"
    body += f"--{boundary}--\r\n".encode()
    return body, f"multipart/form-data; boundary={boundary}"


def plugin_version(root=Path(".")):
    match = re.search(r"^pluginVersion=(\S+)", (root / "gradle.properties").read_text(encoding="utf8"), re.MULTILINE)
    return match.group(1)


def minecraft_version(root=Path(".")):
    """The major.minor of plugin.yml's require.version, the only version the plugin supports."""
    text = (root / "plugin/src/main/resources/plugin.yml").read_text(encoding="utf8")
    return re.search(r"^require:\s*\n(?:[ \t]+.*\n)*?[ \t]+version:\s*['\"]?([\d.]+)", text, re.MULTILINE).group(1)


def version_type(version):
    lowered = version.lower()
    return "alpha" if "alpha" in lowered else "beta" if "beta" in lowered else "release"


def game_versions(minecraft, tags):
    """Every Modrinth release game version of that major.minor: the update check asks for the server's exact one."""
    return [tag["version"] for tag in tags
            if tag["version_type"] == "release" and (tag["version"] == minecraft or tag["version"].startswith(minecraft + "."))]


def release_pull_request(pulls, version):
    """The merged release PR that brought this commit to main, if it was one."""
    for pull in pulls:
        if pull.get("merged_at") and pull["base"]["ref"] == "main" and pull["head"]["ref"] == f"release/{version}":
            return pull
    return None


def github(path, method="GET", body=None):
    return request(method, "https://api.github.com/repos/" + GITHUB_REPO + path,
                   json.dumps(body).encode() if body is not None else None,
                   {"Authorization": "Bearer " + os.environ["GITHUB_TOKEN"], "Accept": "application/vnd.github+json",
                    "Content-Type": "application/json"})


def release_notes(pull):
    notes = (pull.get("body") or "").strip()
    if not notes or UNWRITTEN_NOTES in notes:
        raise SystemExit(f"The description of {pull['html_url']} still has no changelog. Write it there, then re-run "
                         "the workflow.")
    return notes + "\n"


def plan(sha):
    version = plugin_version()
    pull = release_pull_request(github(f"/commits/{sha}/pulls"), version)
    if pull:
        Path("release-notes.md").write_text(release_notes(pull), encoding="utf8")
    print(f"version={version}")
    print(f"release={'true' if pull else 'false'}")


def modrinth(version, jar, notes):
    if exists(f"https://api.modrinth.com/v2/project/{MODRINTH_PROJECT}/version/{urllib.parse.quote(version)}"):
        print(f"Modrinth already has {version}")
        return
    minecraft = minecraft_version()
    tags = request("GET", "https://api.modrinth.com/v2/tag/game_version")
    jar = Path(jar)
    data = {
        "project_id": MODRINTH_PROJECT_ID,
        "version_number": version,
        "name": f"Challenges v{version} ({minecraft})",
        "changelog": Path(notes).read_text(encoding="utf8"),
        "dependencies": [],
        "game_versions": game_versions(minecraft, tags),
        "version_type": version_type(version),
        "loaders": MODRINTH_LOADERS,
        "featured": True,
        "file_parts": ["jar"],
        "primary_file": "jar",
    }
    body, content_type = multipart([("data", None, "application/json", json.dumps(data).encode()),
                                    ("jar", jar.name, "application/java-archive", jar.read_bytes())])
    created = request("POST", "https://api.modrinth.com/v2/version", body,
                      {"Authorization": os.environ["MODRINTH_TOKEN"], "Content-Type": content_type})
    print(f"Modrinth {version}: https://modrinth.com/plugin/{MODRINTH_PROJECT}/version/{created['id']}")


def hangar(version, jar, notes):
    if version_type(version) != "release":
        print(f"{version} is a pre-release: Hangar's project has only the Release channel, so it is not uploaded")
        return
    if exists(f"{HANGAR_API}projects/{HANGAR_PROJECT}/versions/{urllib.parse.quote(version)}"):
        print(f"Hangar already has {version}")
        return
    token = request("POST", f"{HANGAR_API}authenticate?apiKey={urllib.parse.quote(os.environ['HANGAR_API_KEY'])}")["token"]
    jar = Path(jar)
    upload = {
        "version": version,
        "pluginDependencies": {},
        "platformDependencies": {"PAPER": [minecraft_version()]},
        "description": Path(notes).read_text(encoding="utf8"),
        "files": [{"platforms": ["PAPER"]}],
        "channel": "Release",
    }
    body, content_type = multipart([("versionUpload", None, "application/json", json.dumps(upload).encode()),
                                    ("files", jar.name, "application/java-archive", jar.read_bytes())])
    request("POST", f"{HANGAR_API}projects/{HANGAR_PROJECT}/upload", body,
            {"Authorization": token, "Content-Type": content_type})
    print(f"Hangar {version}: https://hangar.papermc.io/Cyperia/{HANGAR_PROJECT}/versions/{version}")


def bbcode(markdown):
    lines = []
    in_list = False
    for line in markdown.replace("\r\n", "\n").split("\n"):
        item = re.match(r"^\s*[-*]\s+(.*)", line)
        if item and not in_list:
            lines.append("[LIST]")
            in_list = True
        if not item and in_list and line.strip():
            lines.append("[/LIST]")
            in_list = False
        heading = re.match(r"^#{1,6}\s+(.*)", line)
        if item:
            line = "[*]" + item.group(1)
        elif heading:
            line = f"[SIZE=5][B]{heading.group(1)}[/B][/SIZE]"
        line = re.sub(r"\*\*(.+?)\*\*", r"[B]\1[/B]", line)
        line = re.sub(r"`([^`]+)`", r"[ICODE]\1[/ICODE]", line)
        line = re.sub(r"\[([^\]]+)\]\((https?://[^)]+)\)", r"[URL='\2']\1[/URL]", line)
        if not (in_list and not line.strip()):
            lines.append(line)
    if in_list:
        lines.append("[/LIST]")
    return "\n".join(lines).strip() + "\n"


def spigot(version, notes):
    print(f"SpigotMC has no upload API: open {SPIGOT_RESOURCE_URL} and use Post Update")
    print(f"Version name, exactly (2.x installs compare it): {version}")
    print("Title: Challenges " + version)
    print("\n```\n" + bbcode(Path(notes).read_text(encoding="utf8")) + "```")


def thanked_pull_requests(notes):
    return sorted({int(n) for n in re.findall(rf"github\.com/{re.escape(GITHUB_REPO)}/pull/(\d+)", notes)})


def close_contributions(notes):
    """The release commit has each contribution's head commit as a parent, so GitHub already shows those pull
    requests as merged; one still open was pushed to after it was taken over and is closed instead."""
    version = plugin_version()
    release = f"https://github.com/{GITHUB_REPO}/releases/tag/{version}"
    for number in thanked_pull_requests(Path(notes).read_text(encoding="utf8")):
        pull = github(f"/pulls/{number}")
        if pull["head"]["ref"].startswith("release/"):
            continue
        if any(release in comment["body"] for comment in github(f"/issues/{number}/comments?per_page=100")):
            continue
        still_open = pull["state"] == "open"
        github(f"/issues/{number}/comments", "POST", {"body": (
            f"Thank you @{pull['user']['login']}! This shipped in [Challenges {version}]({release})"
            + (", so this pull request is closed." if still_open else "."))})
        if still_open:
            github(f"/pulls/{number}", "PATCH", {"state": "closed"})
        print(f"#{number}: {'closed' if still_open else 'merged'}, thanked")


def check_notes(event_file):
    release_notes(json.loads(Path(event_file).read_text(encoding="utf8"))["pull_request"])
    print("The release notes are written")


def main(argv):
    commands = {"plan": plan, "check-notes": check_notes, "modrinth": modrinth, "hangar": hangar, "spigot": spigot,
                "close-contributions": close_contributions}
    if not argv or argv[0] not in commands:
        sys.exit(__doc__)
    commands[argv[0]](*argv[1:])


if __name__ == "__main__":
    main(sys.argv[1:])
