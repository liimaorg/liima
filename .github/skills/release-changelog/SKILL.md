---
name: release-changelog
description: Create a release entry in release-changelog.md from Unreleased notes and a GitHub milestone.
---

# Release changelog

1. Read `release-changelog.md` and follow the existing heading, bullet, and link style.
2. Use the requested version and milestone. Review the milestone's closed issues and merged pull requests; link each relevant item to its issue or PR.
3. Turn `# Unreleased` notes into concise, user-facing descriptions, grouping related changes where useful. Do not invent details; verify operational or compatibility implications from the linked work.
4. Add the new version entry above the previous release. Clearly highlight any required cleanup or migration job and any breaking change in a later version, including when it must happen.
5. Keep unrelated Unreleased notes in place and verify the resulting diff.
