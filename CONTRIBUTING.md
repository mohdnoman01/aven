# Contributing to AVEN

This repository is in the foundation stage. Contributions should make the product clearer, safer or easier to build.

## Workflow

1. Read the product vision, requirements and architecture docs before changing scope.
2. For meaningful changes, open an issue describing the problem and proposed outcome.
3. Use focused branches: `feat/<short-name>`, `fix/<short-name>`, `docs/<short-name>`.
4. Keep pull requests small and explain trade-offs, testing and screenshots where relevant.
5. Update the relevant documentation and decision log when behaviour or architecture changes.

## Engineering expectations

- Prefer simple, maintainable solutions over premature abstraction.
- Never commit API keys, service-role keys, signing credentials, private user data or production exports.
- Enforce authorization on the server/database; client-side checks are not security boundaries.
- Add tests for business rules, permissions and expiry behaviour.
- Include accessibility, loading, empty, error and offline states in UI work.

## Commit messages

Use clear imperative messages, for example:

- `docs: define community lifecycle`
- `feat(android): add interest selection`
- `fix(api): enforce room membership`

## Current phase

Phase 0 is documentation and foundation. Do not introduce production infrastructure or claim production readiness without an explicit review.
