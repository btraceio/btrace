<!-- Title: a Conventional Commit subject, e.g. `fix(agent): close the JarFile in FileClient`. PRs are squash-merged, so the title becomes the commit message. The `pr-metadata` check enforces it and the Testing section below. -->

## What does this change do?

<!-- Summarize the user-visible or maintenance change in a few sentences. -->

## Related issue

<!-- Link an issue, discussion, design, or release-plan item. Use "N/A" if none applies. -->

Closes #

## Scope and compatibility

- [ ] I identified the affected module(s) and kept unrelated changes out of this PR.
- [ ] This preserves the supported Java/runtime compatibility tiers, or the change is documented below.
- [ ] This does not change the masked-JAR layout, class-loader boundary, or wire protocol.
- [ ] If it does, I updated the relevant architecture documentation and verification plan.

**Compatibility or migration notes:**

<!-- Mention API, CLI, probe, extension, protocol, packaging, or documentation changes. -->

## Instrumentation backends

<!-- Only if this PR changes one of the two backends (ASM: `Instrumentor` and its helpers; ClassFile API: `btrace-agent/src/main/java24/`) and not the other, add a line `Sibling: <why the other backend needs no change>`. Otherwise delete this section. -->

## Testing

<!-- List the commands you ran and the relevant result lines. Required: the `pr-metadata` check fails a PR whose Testing section has only unticked checkboxes or this template's placeholders. Follow the repository Gradle guidance. -->

- [ ] Unit tests
- [ ] Integration tests (if applicable)
- [ ] `spotlessCheck`
- [ ] Documentation/link or sample verification (if applicable)

**Commands and results:**

```text
# Example:
# GRADLE_USER_HOME=$(pwd)/.gradle-user ./gradlew :<module>:test
```

## Documentation and release impact

- [ ] User-facing documentation is updated, or no documentation change is needed.
- [ ] Samples, distribution contents, or published coordinates are updated if affected.
- [ ] This change is safe to merge independently of a release, or the dependency is explained below.

**Release notes / follow-up work:**

<!-- Merged PRs are listed in the release automatically (label a PR `no-release-notes` to leave it out); no per-PR entry is needed. Call out deprecations, breaking changes, anything the release highlights (`.github/release-notes/`) should mention, follow-up PRs, or release coordination. -->

## Final checklist

- [ ] I reviewed the complete diff and removed unrelated changes.
- [ ] New or changed behavior has appropriate tests, or the reason for not adding them is explained above.
- [ ] User-facing behavior, APIs, samples, and documentation are consistent with this change.
- [ ] I did not include generated build output, local configuration, credentials, or other accidental files.
