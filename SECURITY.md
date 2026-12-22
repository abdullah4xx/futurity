# Security

Futurity stores private writing, so a security report is always welcome and always read first.

## Reporting a problem

Use GitHub's private reporting: open the **Security** tab of this repository, then **Report a vulnerability**. That opens a private advisory only the owner can see.

Do not open a public issue for a security problem, and do not include a real letter, a password, a session token, a `GITHUB_TOKEN` or a Telegram bot token in the report. A description of the flaw and the steps that reproduce it are enough.

## What is worth reporting

- The encryption wire format: the key envelope, the message and voice formats, the derivation parameters, or anything that would let the server, the private repository or another account open a letter.
- A session, token or invite code that can be reused, guessed, replayed or escalated, including across accounts.
- A path in either worker that reaches another account's message index, ciphertext or settings.
- The app storing a password, a message key or a plaintext letter somewhere it should not be.
- Anything that makes a delivered letter readable before its delivery time, or a deleted letter come back.

## What is not a problem

The server cannot read a letter, and that is the design: the Workers hold ciphertext, the key never leaves the device, and there is no password reset path. A forgotten password means the letters cannot be opened, by anyone, including the owner. That is documented in [README.md](README.md) and is not a bug.

A report that the owner of an account can read their own letters, or that the app needs the account password to open the vault, is also expected behaviour.

## Supported versions

The app updates itself from this repository's releases, so only the newest release is supported. Fixes ship as a new release, and the app refuses an APK that is not signed with the same key as the installed one.
