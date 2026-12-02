# Contributing

Thank you for considering a contribution.

## Development workflow

1. Fork / branch from `develop`.
2. Keep commits small and use Conventional Commits (`feat:`, `fix:`, `docs:`,
   `chore:`).
3. Run before opening a PR:

```bash
cargo fmt --all -- --check
cargo clippy --workspace --all-targets --all-features -- -Dwarnings
cargo test --workspace
```

4. Android changes must keep the GitHub Actions APK build green; PRs are merged
   only with passing checks.

## Code of conduct

Be respectful. Harassment of any kind is not tolerated.

## Licensing

By contributing, you agree that your contributions will be licensed under the
Apache-2.0 license that covers this project.
