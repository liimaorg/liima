---
name: release-changelog
description: Create a release entry in release-changelog.md from Unreleased notes and a GitHub milestone.
---

# Release changelog

1. Read `release-changelog.md` and follow the existing heading, bullet, and link style.
2. Use the requested version and milestone. Review the milestone's closed issues and merged pull requests; link each relevant item to its issue or PR.
3. Turn `# Unreleased` notes into concise, user-facing descriptions. Check existing references, merge duplicate notes for the same change, and combine issue and PR links when both refer to that change. Add verified references to uncited items; do not invent details.
4. Add the new version entry above the previous release. Clearly highlight any required cleanup or migration job and any breaking change in a later version, including when it must happen.
5. Keep unrelated Unreleased notes in place and verify the resulting diff.
