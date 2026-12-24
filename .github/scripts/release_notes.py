"""Prints the CHANGELOG.md entries added since a git ref, grouped by section, as a release body.

Without new entries it lists the commit titles instead, so a release always says what was done.
"""

import subprocess
import sys
from pathlib import Path


def read_entries(changelog):
    """Returns (section, entry, sub-entries) for every entry under a ### section."""
    entries = []
    section = None
    for line in changelog.splitlines():
        if line.startswith("### "):
            section = line
        elif line.startswith("## "):
            section = None
        elif section and line.startswith("- "):
            entries.append((section, line, []))
        elif section and line.startswith("  - ") and entries:
            entries[-1][2].append(line)
    return entries


def main():
    previous_ref = sys.argv[1]
    previous_changelog = subprocess.run(
        ["git", "show", f"{previous_ref}:CHANGELOG.md"],
        capture_output=True,
        check=True,
        encoding="utf-8",
    ).stdout
    current_changelog = Path("CHANGELOG.md").read_text(encoding="utf-8")

    previous_entries = read_entries(previous_changelog)
    known_entries = {entry for _, entry, _ in previous_entries}
    known_sub_entries = {
        (entry, sub_entry)
        for _, entry, sub_entries in previous_entries
        for sub_entry in sub_entries
    }

    # A known entry is shown again only to place a new sub-entry under it
    added_by_section = {}
    for section, entry, sub_entries in read_entries(current_changelog):
        added_sub_entries = [
            sub_entry for sub_entry in sub_entries if (entry, sub_entry) not in known_sub_entries
        ]
        if entry not in known_entries:
            added_by_section.setdefault(section, []).extend([entry, *sub_entries])
        elif added_sub_entries:
            added_by_section.setdefault(section, []).extend([entry, *added_sub_entries])

    if not added_by_section:
        titles = subprocess.run(
            ["git", "log", "--no-merges", "--reverse", "--format=- %s", f"{previous_ref}..HEAD"],
            capture_output=True,
            check=True,
            encoding="utf-8",
        ).stdout
        print(f"### Other\n{titles.rstrip()}")
        return

    blocks = ["\n".join([section, *lines]) for section, lines in added_by_section.items()]
    print("\n\n".join(blocks))


if __name__ == "__main__":
    main()
